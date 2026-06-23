<#
.SYNOPSIS  Builds the Nocturne Android debug APK with the local toolchain.
.NOTES     JDK 17 + Android SDK (compileSdk 35) + standalone Gradle 8.9.
           Gradle routes through the local system proxy (127.0.0.1:10809) — see
           gradle.properties — because the JVM doesn't use the Windows proxy by default.
           First build downloads deps through that flaky proxy; retries are configured.
           APK -> app\build\outputs\apk\debug\app-debug.apk
#>
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$env:JAVA_HOME = (Get-ChildItem "X:\Claude\android-tools\jdk17" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:GRADLE_USER_HOME = "X:\Claude\android-tools\gradle-home"
Set-Location $root
& "X:\Claude\android-tools\gradle-8.9\bin\gradle.bat" assembleDebug --no-daemon --console=plain @args
$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
if (Test-Path $apk) { Write-Host ("APK: {0} ({1:N1} MB)" -f $apk, ((Get-Item $apk).Length / 1MB)) -ForegroundColor Green }
