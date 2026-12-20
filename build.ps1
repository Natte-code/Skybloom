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
Get-LoaderLibrary fabric https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.16.14/fabric-loader-0.16.14.jar 9ED7B7F4197153AD97D71B4B9CD9148989E8F0C600934B035CE45F3EF003EFC0
Get-LoaderLibrary neoforge https://maven.neoforged.net/releases/net/neoforged/fancymodloader/loader/4.0.42/loader-4.0.42.jar 182FCEE7ED6E2BE4C815BD08D2C766D355C58AB1E227B6FFD84ED26A0F71B6D6
Get-LoaderLibrary api https://maven.neoforged.net/releases/net/neoforged/mergetool/2.0.0/mergetool-2.0.0-api.jar 0260881294D8B218AFE3D673F084D3745A55C28B35205D07D5E62D7F22202A00
javac --release 21 -d "$root/tools" common/Willow.java Generate.java Tests.java
java -ea -cp "$root/tools" Tests
java -cp "$root/tools" Generate "$root/data"
$frames = Get-ChildItem "$root/data/data/skybloom/function/frame" -File
if ($frames.Count -ne 46) { throw 'Incomplete animation' }
foreach ($frame in $frames) {
    if ((Get-Content $frame).Count -ne 24) { throw "Invalid frame $frame" }
}
foreach ($loader in 'fabric','neoforge') {
    $target = "$root/$loader"
    Copy-Item "$root/data" $target -Recurse
    Copy-Item LICENSE $target
    if ($loader -eq 'fabric') { Copy-Item fabric/fabric.mod.json $target }
    else { Copy-Item neoforge/META-INF $target -Recurse }
    javac --release 21 -proc:none -cp "build/$loader.jar$([IO.Path]::PathSeparator)build/api.jar" -d $target "$loader/Skybloom.java" common/Willow.java
    $jar = "build/libs/skybloom-0.1.0-alpha.1-$loader.jar"
    jar --create --file $jar -C $target .
    if (!(jar tf $jar | Select-String 'data/skybloom/function/step.mcfunction')) { throw "Missing functions" }
    Write-Output "Built $jar"
}

