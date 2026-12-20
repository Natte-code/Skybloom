$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location $PSScriptRoot

$tools = Join-Path $PSScriptRoot '.tools'
New-Item -ItemType Directory -Force $tools | Out-Null

if (!(Test-Path (Join-Path $tools 'jdk\bin\javac.exe'))) {
    $asset = (Invoke-RestMethod 'https://api.adoptium.net/v3/assets/latest/21/hotspot?architecture=x64&image_type=jdk&os=windows&jvm_impl=hotspot')[0].binary.package
    $archive = Join-Path $tools 'jdk.zip'
    curl.exe -fsSL --max-time 300 $asset.link -o $archive
    if ((Get-FileHash $archive).Hash -ne $asset.checksum) { throw 'JDK checksum mismatch' }
    $jdk = Join-Path $tools 'jdk'
    New-Item -ItemType Directory -Force $jdk | Out-Null
    tar.exe -xf $archive --strip-components 1 -C $jdk
    if ($LASTEXITCODE -ne 0) { throw "JDK extraction failed: $LASTEXITCODE" }
}

$gradleVersion = '9.2.1'
$gradleDir = Join-Path $tools "gradle-$gradleVersion"
if (!(Test-Path (Join-Path $gradleDir 'bin\gradle.bat'))) {
    $url = "https://services.gradle.org/distributions/gradle-$gradleVersion-bin.zip"
    $checksum = (curl.exe -fsSL "$url.sha256").Trim().Split()[0]
    $archive = Join-Path $tools 'gradle.zip'
    curl.exe -fsSL --max-time 300 $url -o $archive
    if ((Get-FileHash $archive).Hash -ne $checksum) { throw 'Gradle checksum mismatch' }
    tar.exe -xf $archive -C $tools
    if ($LASTEXITCODE -ne 0) { throw "Gradle extraction failed: $LASTEXITCODE" }
}

Write-Output "JDK and Gradle $gradleVersion are ready in $tools"
