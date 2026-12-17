# Compatibility entry point for existing local verification commands.
param([string]$ProjectRoot=(Split-Path -Parent $PSScriptRoot))
$ErrorActionPreference='Stop'
$checkout=(Resolve-Path -LiteralPath (Split-Path -Parent $PSScriptRoot)).Path
if((Resolve-Path -LiteralPath $ProjectRoot).Path -ne $checkout){
    throw 'Run the verification script inside the intended checkout.'
}
$launcher=Join-Path $PSScriptRoot 'Atelier.ps1'
if($PSVersionTable.PSVersion.Major -lt 7){
    & pwsh.exe -NoProfile -File $launcher Verify
    if($LASTEXITCODE -ne 0){throw 'QueueNova verification failed.'}
}else{
    & $launcher Verify
}
