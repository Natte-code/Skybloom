$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location $PSScriptRoot

$tools = Join-Path $PSScriptRoot '.tools'
$env:JAVA_HOME = Join-Path $tools 'jdk'
$env:PATH = (Join-Path $env:JAVA_HOME 'bin') + [IO.Path]::PathSeparator + $env:PATH
$env:GRADLE_USER_HOME = Join-Path $tools 'gradle-home'
$env:TEMP = Join-Path $tools 'tmp'
$env:TMP = $env:TEMP
New-Item -ItemType Directory -Force $env:TEMP, $env:GRADLE_USER_HOME | Out-Null

$id = Get-Date -Format 'yyyyMMdd-HHmmss-fff'
$gradle = Join-Path $tools 'gradle-9.2.1\bin\gradle.bat'
$log = Join-Path $PSScriptRoot "launch-$id.log"
$command = 'call "{0}" --no-daemon --console=plain "-PsmokeId={1}" runClient 1>"{2}" 2>&1' -f $gradle, $id, $log
$process = Start-Process -FilePath $env:ComSpec -ArgumentList @('/d', '/c', $command) -WorkingDirectory $PSScriptRoot -WindowStyle Hidden -PassThru

Write-Output "Started NeoForge client launch: PID $($process.Id)"
Write-Output "Fresh game directory: run-$id"
Write-Output "Log: $log"
