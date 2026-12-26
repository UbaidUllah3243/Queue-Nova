[CmdletBinding()]
param([string]$FirebaseConfig, [switch]$Install)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (!(Test-Path app\google-services.json)) {
    if (!$FirebaseConfig) {
        $candidates = @(
          "$env:USERPROFILE\AndroidStudioProjects\QueueNovaUpdated\QueueNova\app\google-services.json",
          "$env:USERPROFILE\AndroidStudioProjects\QueueNovaOriginal\Queue-Nova-main\app\google-services.json"
        )
        $FirebaseConfig = $candidates | Where-Object { Test-Path -LiteralPath $_ -PathType Leaf } | Select-Object -First 1
    }
    if (!$FirebaseConfig -or !(Test-Path -LiteralPath $FirebaseConfig -PathType Leaf)) { throw 'Pass -FirebaseConfig with the actual google-services.json file.' }
    $config = Get-Content -LiteralPath $FirebaseConfig -Raw | ConvertFrom-Json
    if (!($config.client | Where-Object { $_.client_info.android_client_info.package_name -eq 'com.ubaid.queuepilot' })) { throw 'Incorrect Firebase Android package.' }
    Copy-Item -LiteralPath $FirebaseConfig -Destination app\google-services.json
}
$config = Get-Content app\google-services.json -Raw | ConvertFrom-Json
if (!($config.client | Where-Object { $_.client_info.android_client_info.package_name -eq 'com.ubaid.queuepilot' })) { throw 'Incorrect Firebase Android package.' }
Write-Host "Firebase project: $($config.project_info.project_id)"
if (!$env:JAVA_HOME) { $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr' }
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk" }
if (!(Test-Path "$env:JAVA_HOME\bin\java.exe")) { throw 'Set JAVA_HOME to your Android Studio JBR or compatible JDK.' }
if (!(Test-Path $env:ANDROID_HOME)) { throw 'Set ANDROID_HOME to your Android SDK.' }
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"
& .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
if ($LASTEXITCODE -ne 0) { throw "Build/verification failed: $LASTEXITCODE. No APK copied." }
$apk = Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (!(Test-Path -LiteralPath $apk -PathType Leaf)) { throw 'Expected APK was not produced.' }
$out = Join-Path ([Environment]::GetFolderPath('UserProfile')) 'Downloads\QueueNova_NovaAI_V19.apk'
Copy-Item -LiteralPath $apk -Destination $out -Force
Write-Host "APK: $out"
if ($Install) {
    & adb devices
    & adb install -r $apk
    if ($LASTEXITCODE -ne 0) { throw 'ADB install failed. Check USB debugging or existing APK signing key.' }
    & adb shell monkey -p com.ubaid.queuepilot -c android.intent.category.LAUNCHER 1
    if ($LASTEXITCODE -ne 0) { throw 'APK installed but auto-launch failed.' }
}
