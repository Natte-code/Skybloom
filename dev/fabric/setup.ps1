$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location $PSScriptRoot
$tools="$PSScriptRoot/.tools"
New-Item -ItemType Directory -Force $tools | Out-Null
if (!(Test-Path "$tools/jdk/bin/javac.exe")) {
    $pkg=(Invoke-RestMethod 'https://api.adoptium.net/v3/assets/latest/21/hotspot?architecture=x64&image_type=jdk&os=windows&jvm_impl=hotspot')[0].binary.package
    curl.exe -fsSL --max-time 100 $pkg.link -o "$tools/jdk.zip"
    if ((Get-FileHash "$tools/jdk.zip").Hash -ne $pkg.checksum) {throw 'JDK checksum'}
    New-Item -ItemType Directory -Force "$tools/jdk" | Out-Null
    tar.exe -xf "$tools/jdk.zip" --strip-components 1 -C "$tools/jdk"
}
if (!(Test-Path "$tools/gradle-8.12/bin/gradle.bat")) {
    $url='https://services.gradle.org/distributions/gradle-8.12-bin.zip'
    $sha=(curl.exe -fsSL "$url.sha256").Trim()
    curl.exe -fsSL --max-time 100 $url -o "$tools/gradle.zip"
    if ((Get-FileHash "$tools/gradle.zip").Hash -ne $sha){throw 'Gradle checksum'}
    tar.exe -xf "$tools/gradle.zip" -C $tools
}

