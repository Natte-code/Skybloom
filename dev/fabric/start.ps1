$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location $PSScriptRoot
$env:JAVA_HOME="$PSScriptRoot\.tools\jdk"
$env:GRADLE_USER_HOME="$PSScriptRoot\.tools\gradle-home"
$env:TEMP="$PSScriptRoot\.tools\tmp"
$env:TMP=$env:TEMP
New-Item -ItemType Directory -Force $env:TEMP | Out-Null
$id=Get-Date -Format yyyyMMdd-HHmmss
& "$PSScriptRoot\.tools\gradle-8.12\bin\gradle.bat" --no-daemon --console=plain "-PsmokeId=$id" runClient
