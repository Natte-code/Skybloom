$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location $PSScriptRoot
$root = "build/$([guid]::NewGuid())"
New-Item -ItemType Directory -Force "$root/tools", "$root/data", "build/libs" | Out-Null
function Get-LoaderLibrary($name,$url,$hash) {
    $file = "build/$name.jar"
    if (!(Test-Path $file)) { Invoke-WebRequest $url -OutFile $file }
    if ((Get-FileHash $file).Hash -ne $hash) { throw "Checksum mismatch for $name" }
}
# Each run works in its own folder so stale classes never leak into a build; it is removed
# afterwards, whether the build passed or failed. Only build/libs and build/preview.jar remain.
try {
    Get-LoaderLibrary fabric https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.16.14/fabric-loader-0.16.14.jar 9ED7B7F4197153AD97D71B4B9CD9148989E8F0C600934B035CE45F3EF003EFC0
    Get-LoaderLibrary neoforge https://maven.neoforged.net/releases/net/neoforged/fancymodloader/loader/4.0.42/loader-4.0.42.jar 182FCEE7ED6E2BE4C815BD08D2C766D355C58AB1E227B6FFD84ED26A0F71B6D6
    Get-LoaderLibrary api https://maven.neoforged.net/releases/net/neoforged/mergetool/2.0.0/mergetool-2.0.0-api.jar 0260881294D8B218AFE3D673F084D3745A55C28B35205D07D5E62D7F22202A00
    javac --release 21 -d "$root/tools" common/Willow.java common/Ring.java common/ParticleEngine.java common/Palm.java common/Peony.java common/Colors.java common/ClientRenderer.java common/BurstQueue.java common/ParticleBudget.java common/LaunchEvent.java common/LaunchLimiter.java Generate.java Tests.java RingTest.java EngineTest.java Preview.java ClientRendererTest.java BurstQueueTest.java ParticleBudgetTest.java LaunchEventTest.java ColorsTest.java GeometryTest.java PackTest.java WillowRegression.java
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
    java -cp "$root/tools" Generate "$root/data"
    java -ea -cp "$root/tools" WillowRegression "$root/data"
    foreach ($loader in 'fabric','neoforge') {
        $target = "$root/$loader"
        Copy-Item "$root/data" $target -Recurse
        Copy-Item LICENSE $target
        if ($loader -eq 'fabric') { Copy-Item fabric/fabric.mod.json $target }
        else { Copy-Item neoforge/META-INF $target -Recurse }
        javac --release 21 -proc:none -cp "build/$loader.jar$([IO.Path]::PathSeparator)build/api.jar" -d $target "$loader/Skybloom.java" common/Willow.java common/Ring.java common/ParticleEngine.java common/Palm.java common/Peony.java common/Colors.java common/ClientRenderer.java common/BurstQueue.java common/ParticleBudget.java common/LaunchEvent.java common/LaunchLimiter.java
        $jar = "build/libs/skybloom-0.1.0-alpha.3-$loader.jar"
        jar --create --file $jar -C $target .
        java -ea -cp "$root/tools" PackTest $jar
        Write-Output "Built $jar"
    }
}
finally {
    Remove-Item -LiteralPath $root -Recurse -Force -ErrorAction SilentlyContinue
}
