[CmdletBinding()]
param([Parameter(Mandatory=$true)][string]$ProjectId, [switch]$Rules)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if (!(Test-Path app\google-services.json)) { throw 'First configure the Android Firebase project.' }
$config=Get-Content app\google-services.json -Raw | ConvertFrom-Json
if ($ProjectId -ne $config.project_info.project_id) { throw 'Project does not match app/google-services.json.' }
if (!(Get-Command firebase -ErrorAction SilentlyContinue)) { throw 'Firebase CLI is required.' }
Write-Host "Target Firebase project: $ProjectId"
Write-Host 'Back up current rules/index definitions and verify the local emulator and separate test project before deploying.'
Write-Host 'If Firebase asks whether to delete additional indexes, answer NO. Do not use --force.'
$confirm=Read-Host "Type the exact project ID to continue"
if ($confirm -ne $ProjectId) { throw 'Deployment cancelled.' }
& firebase deploy --only firestore:indexes --config firebase.deploy.json --project $ProjectId
if ($LASTEXITCODE -ne 0) { throw 'Index deployment failed.' }
if ($Rules) {
    $verify=Read-Host 'Type VERIFIED if emulator tests have passed, existing rules are backed up and all clients are ready'
    if ($verify -ne 'VERIFIED') { throw 'Rules were not deployed.' }
    & firebase deploy --only firestore:rules --config firebase.deploy.json --project $ProjectId
    if ($LASTEXITCODE -ne 0) { throw 'Rules deployment failed.' }
}
Write-Host 'Check Firestore Indexes in Firebase Console and wait for all required indexes to be enabled.'
