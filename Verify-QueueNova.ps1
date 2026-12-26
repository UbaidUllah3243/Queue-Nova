[CmdletBinding()]
param([string]$FirebaseConfig)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if ($FirebaseConfig) {
    if (!(Test-Path -LiteralPath $FirebaseConfig -PathType Leaf)) { throw 'Firebase configuration file not found.' }
    $json = Get-Content -LiteralPath $FirebaseConfig -Raw | ConvertFrom-Json
    $matches = @($json.client | Where-Object { $_.client_info.android_client_info.package_name -eq 'com.ubaid.queuepilot' })
    if ($matches.Count -eq 0) { throw 'Firebase configuration does not contain com.ubaid.queuepilot.' }
    if (Test-Path app\google-services.json) { throw 'app/google-services.json already exists; verify and replace manually if intended.' }
    Copy-Item -LiteralPath $FirebaseConfig -Destination app\google-services.json
}
if (!(Test-Path app\google-services.json)) { throw 'Copy your registered Firebase Android configuration to app/google-services.json or pass -FirebaseConfig.' }
& .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
if ($LASTEXITCODE -ne 0) { throw "Gradle verification failed (exit $LASTEXITCODE)." }
Write-Host 'Gradle checks finished. This does not prove runtime, Firebase rules, or device compatibility.'
Write-Host 'APK: app\build\outputs\apk\debug\app-debug.apk'
Write-Host 'Run the local Firestore and device checks described in README.md before using a live project.'
