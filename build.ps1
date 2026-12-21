$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location $PSScriptRoot
$root = "build/$([guid]::NewGuid())"
$pack = "build/generated/pack"
New-Item -ItemType Directory -Force "$root/tools", "build/libs" | Out-Null
# Each run compiles and tests in its own folder so stale classes never leak into a build; it is
# removed afterwards, whether the build passed or failed. The generated data pack stays in
# build/generated/pack for the loader projects, and the release jars in build/libs.
try {
    javac --release 21 -d "$root/tools" common/Willow.java common/Ring.java common/ParticleEngine.java common/Palm.java common/Peony.java common/Colors.java common/ClientRenderer.java common/BurstQueue.java common/ParticleBudget.java common/LaunchEvent.java common/LaunchLimiter.java common/BurstSound.java common/Distribution.java common/Modifier.java common/Star.java common/Rocket.java common/Dyes.java common/StarPalette.java Generate.java Tests.java RingTest.java EngineTest.java Preview.java ClientRendererTest.java BurstQueueTest.java ParticleBudgetTest.java LaunchEventTest.java ColorsTest.java GeometryTest.java PackTest.java WillowRegression.java SideCheck.java SideCheckTest.java BurstSoundTest.java StarTest.java RocketTest.java DyesTest.java StarPaletteTest.java
    java -ea -cp "$root/tools" Tests
    java -ea -cp "$root/tools" RingTest
    java -ea -cp "$root/tools" EngineTest
    java -ea -cp "$root/tools" BurstQueueTest
    java -ea -cp "$root/tools" ParticleBudgetTest
    java -ea -cp "$root/tools" ClientRendererTest
    java -ea -cp "$root/tools" LaunchEventTest
    jar --create --file build/preview.jar --main-class Preview -C "$root/tools" .
    java -ea -cp "$root/tools" GeometryTest
    java -ea -cp "$root/tools" ColorsTest
    java -ea -cp "$root/tools" SideCheckTest
    java -ea -cp "$root/tools" BurstSoundTest
    java -ea -cp "$root/tools" StarTest
    java -ea -cp "$root/tools" RocketTest
    java -ea -cp "$root/tools" DyesTest
    java -ea -cp "$root/tools" StarPaletteTest
    if (Test-Path $pack) { Remove-Item -LiteralPath $pack -Recurse -Force }
    New-Item -ItemType Directory -Force $pack | Out-Null
    java -cp "$root/tools" Generate $pack
    java -ea -cp "$root/tools" WillowRegression $pack
    $packDir = (Resolve-Path $pack).Path

    # Each loader is its own Gradle project with a pinned, checksum-verified wrapper:
    # Loom 1.9.2 on Gradle 8.12 for Fabric, NeoGradle 7.1.38 on Gradle 9.2.1 for NeoForge.
    foreach ($loader in 'fabric','neoforge') {
        $version = (Get-Content "$loader/gradle.properties" | Where-Object { $_ -match '^mod_version=' }) -replace '^mod_version=', ''
        $gradlew = if ($IsWindows) { "./$loader/gradlew.bat" } else { "./$loader/gradlew" }
        & $gradlew -p $loader --no-daemon --console=plain "-PpackDir=$packDir" clean build
        $jar = "build/libs/skybloom-$version-$loader.jar"
        Copy-Item "$loader/build/libs/skybloom-$version-$loader.jar" $jar -Force
        java -ea -cp "$root/tools" PackTest $jar
        # Nothing a dedicated server can load may refer to client-only classes.
        java -cp "$root/tools" SideCheck $jar $loader
        Write-Output "Built $jar"
    }
}
finally {
    Remove-Item -LiteralPath $root -Recurse -Force -ErrorAction SilentlyContinue
}
