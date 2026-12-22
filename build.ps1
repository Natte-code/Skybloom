$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location $PSScriptRoot
$root = "build/$([guid]::NewGuid())"
$pack = "build/generated/pack"
# Recipes and item names for Skybloom items; only the mod jars carry them, never the data pack.
$mod = "build/generated/mod"
New-Item -ItemType Directory -Force "$root/tools", "build/libs" | Out-Null
# Each run compiles and tests in its own folder so stale classes never leak into a build; it is
# removed afterwards, whether the build passed or failed. The generated data pack stays in
# build/generated/pack for the loader projects, and the release jars in build/libs.
try {
    $sources = Get-ChildItem common/*.java, *.java | ForEach-Object { $_.FullName }
    javac --release 21 -d "$root/tools" $sources
    # Every test is a program that fails with an exit code. PackTest needs a finished jar, see below.
    foreach ($test in Get-ChildItem *Test.java, Tests.java | Where-Object { $_.BaseName -ne 'PackTest' }) {
        java -ea -cp "$root/tools" $test.BaseName
    }
    jar --create --file build/preview.jar --main-class Preview -C "$root/tools" .
    foreach ($dir in $pack, $mod) {
        if (Test-Path $dir) { Remove-Item -LiteralPath $dir -Recurse -Force }
        New-Item -ItemType Directory -Force $dir | Out-Null
    }
    java -cp "$root/tools" Generate $pack $mod
    java -ea -cp "$root/tools" WillowRegression $pack
    $packDir = (Resolve-Path $pack).Path
    $modDir = (Resolve-Path $mod).Path

    # Each loader is its own Gradle project with a pinned, checksum-verified wrapper:
    # Loom 1.9.2 on Gradle 8.12 for Fabric, NeoGradle 7.1.38 on Gradle 9.2.1 for NeoForge.
    foreach ($loader in 'fabric','neoforge') {
        $version = (Get-Content "$loader/gradle.properties" | Where-Object { $_ -match '^mod_version=' }) -replace '^mod_version=', ''
        $gradlew = if ($IsWindows) { "./$loader/gradlew.bat" } else { "./$loader/gradlew" }
        & $gradlew -p $loader --no-daemon --console=plain "-PpackDir=$packDir" "-PmodDir=$modDir" clean build
        $jar = "build/libs/skybloom-$version-$loader.jar"
        Copy-Item "$loader/build/libs/skybloom-$version-$loader.jar" $jar -Force
        java -ea -cp "$root/tools" PackTest $jar $packDir
        # Nothing a dedicated server can load may refer to client-only classes.
        java -cp "$root/tools" SideCheck $jar $loader
        Write-Output "Built $jar"
    }
}
finally {
    Remove-Item -LiteralPath $root -Recurse -Force -ErrorAction SilentlyContinue
}
