param([Parameter(Mandatory=$true,Position=0)]
    [ValidateSet('Start','Seed','Serve','Security','Build','Install','Device','Outages','Verify')]
    [string]$Action)
$ErrorActionPreference='Stop'
$previous=@{}
foreach($key in 'CI','TEMP','TMP','JAVA_TOOL_OPTIONS','QUEUENOVA_DISPOSABLE'){
    $previous[$key]=[Environment]::GetEnvironmentVariable($key,'Process')
}
Push-Location (Split-Path -Parent $PSScriptRoot)
function Assert-ProcessSuccess([string]$operation){
    if($LASTEXITCODE -ne 0){throw "$operation failed ($LASTEXITCODE)"}
}
function Assert-FreeDemoPorts {
    $bound=[Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    foreach($port in 9299,8085,4405,4200,4505,9155,8189){
        if($bound.Port -contains $port){throw "Port $port occupied. Leave unrelated sessions intact."}
    }
}
function Invoke-DemoBuild {
    & .\gradlew.bat --max-workers=3 testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug
    Assert-ProcessSuccess 'Android regression'
    python scripts/Check-Atelier.py
    Assert-ProcessSuccess 'APK inspection'
}
function Confirm-InstalledDemoApk([string]$PackageName, [string]$Artifact) {
    $location = @(adb -s emulator-5554 shell pm path $PackageName)
    if ($LASTEXITCODE -or $location.Count -ne 1 -or $location[0] -notmatch '^package:(/data/app/[A-Za-z0-9.=_/~-]+/base\.apk)$') {
        throw "Cannot identify single installed APK for $PackageName"
    }
    $remotePath = $Matches[1]
    $digest = adb -s emulator-5554 shell sha256sum $remotePath
    if ($LASTEXITCODE -or $digest -notmatch '^([a-fA-F0-9]{64})\s') { throw "Cannot hash installed $PackageName" }
    $expected = (Get-FileHash -LiteralPath $Artifact -Algorithm SHA256).Hash
    if ($Matches[1] -ne $expected) { throw "Installed APK differs from build for $PackageName" }
    "Verified installed $PackageName SHA256 $expected"
}
function Install-DemoApp {
    $apk='app/build/outputs/apk/debug/app-debug.apk'
    $tools=Join-Path $env:LOCALAPPDATA 'Android/Sdk/build-tools/36.0.0'
    $badging=& "$tools/aapt.exe" dump badging $apk
    if ($badging[0] -notlike "package: name='com.ubaid.queuepilot.local' *"){throw 'Unexpected package'}
    $badging[0]
    & "$tools/zipalign.exe" -c -P 16 4 $apk
    if($LASTEXITCODE){throw 'ZIP alignment'}
    'Verified ZIP alignment'
    foreach ($property in 'ro.build.version.sdk','ro.product.cpu.abi','ro.product.model') { adb -s emulator-5554 shell getprop $property }
    adb -s emulator-5554 shell getconf PAGE_SIZE
    adb -s emulator-5554 install -r $apk
    if($LASTEXITCODE){throw 'install'}
    $testApk='app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'
    adb -s emulator-5554 install -r $testApk
    if($LASTEXITCODE){throw 'test install'}
    Confirm-InstalledDemoApk 'com.ubaid.queuepilot.local' $apk
    Confirm-InstalledDemoApk 'com.ubaid.queuepilot.local.test' $testApk
    if([int](adb -s emulator-5554 shell getprop ro.build.version.sdk) -ge 37){
        adb -s emulator-5554 shell pm grant com.ubaid.queuepilot.local android.permission.ACCESS_LOCAL_NETWORK
        if($LASTEXITCODE){throw 'Debug local network permission'}
    }
    adb -s emulator-5554 shell am start -W -n com.ubaid.queuepilot.local/com.ubaid.queuepilot.MainActivity
    Start-Sleep -Seconds 4
    $appPid=adb -s emulator-5554 shell pidof com.ubaid.queuepilot.local
    if(!$appPid){throw 'Startup failed'}
    "PID $appPid"
    $crashes=adb -s emulator-5554 logcat -d --pid=$appPid -t 600 | Select-String 'FATAL EXCEPTION|ANR in|AndroidRuntime: Process:'
    if($crashes){throw 'Check app startup log'}
    'No startup crash or ANR in scoped log'
}
function Invoke-DeviceTests {
    $tests='com.ubaid.queuepilot.local.test/androidx.test.runner.AndroidJUnitRunner'
    $result=adb -s emulator-5554 shell am instrument -w $tests
    $result
    if(-not ($result -match 'OK \(\d+ tests\)')){throw 'Instrumentation failure'}
}
function Invoke-OutageTests {
    $tests='com.ubaid.queuepilot.local.test/androidx.test.runner.AndroidJUnitRunner'
    foreach ($item in 'auth','firestore','command','restored'){
        $port=@{auth=9299;firestore=8085;command=8189}[$item]
        if($port){
            if(-not (adb -s emulator-5554 reverse --list | Select-String " tcp:$port tcp:$port")){throw 'Missing local tunnel'}
            adb -s emulator-5554 reverse --remove "tcp:$port"
            if($LASTEXITCODE){throw "Unable to isolate $item"}
        }
        try{
            Write-Output "Transport probe $item"
            $result=adb -s emulator-5554 shell am instrument -w -e offline $item -e class 'com.ubaid.queuepilot.LocalWorkflowTest#transport' $tests
            $result
            if(-not ($result -match 'OK \(1 test\)')){throw "Probe failed for $item"}
        }finally{
            if($port){adb -s emulator-5554 reverse --no-rebind "tcp:$port" "tcp:$port"}
        }
    }
}
try {
    $env:CI='true'
    $env:JAVA_TOOL_OPTIONS='-XX:ActiveProcessorCount=4'
    $env:TEMP=(New-Item -ItemType Directory -Force 'build/atelier-temp').FullName
    $env:TMP=$env:TEMP
    $firebase='.\security-tests\node_modules\.bin\firebase.cmd'
    $params='--project','demo-queuenova','--config','firebase.test.json','--only','auth,firestore'
    node security-tests/static.test.mjs
    Assert-ProcessSuccess 'Static configuration'
    if($Action -in 'Start','Security','Verify'){Assert-FreeDemoPorts}
    if($Action -eq 'Start'){
        & $firebase emulators:start @params
        Assert-ProcessSuccess 'Demo suite'
    }
    if($Action -eq 'Seed'){node security-tests/seed.mjs; Assert-ProcessSuccess 'Seed'}
    if($Action -eq 'Serve'){node security-tests/server.mjs; Assert-ProcessSuccess 'Command service'}
    if($Action -in 'Security','Verify'){
        node security-tests/migration.test.mjs
        Assert-ProcessSuccess 'Synthetic migration'
        $env:QUEUENOVA_DISPOSABLE='yes'
        & $firebase emulators:exec @params 'node security-tests/seed.mjs && node security-tests/seed.mjs && node security-tests/security.test.mjs && node security-tests/contention.test.mjs && node security-tests/transactions.test.mjs'
        Assert-ProcessSuccess 'Rules and transaction tests'
    }
    if($Action -in 'Verify','Build'){Invoke-DemoBuild}
    if($Action -in 'Install','Device','Outages'){
        node security-tests/ready.mjs
        Assert-ProcessSuccess 'Seeded local service check'
        if((adb -s emulator-5554 get-state) -ne 'device'){throw 'Expected emulator-5554'}
        if($Action -eq 'Outages'){
            $created=@()
            try {
                foreach($port in 8085,9299,8189){
                    $mapping=adb -s emulator-5554 reverse --list | Select-String " tcp:$port "
                    if($mapping){throw "Existing tunnel $port. Run outage probes on an AVD with these ports free."}
                    adb -s emulator-5554 reverse --no-rebind "tcp:$port" "tcp:$port"
                    Assert-ProcessSuccess "Tunnel $port"
                    $created+=$port
                }
                & .\gradlew.bat --max-workers=3 -PqueueNovaReverse=true assembleDebug assembleDebugAndroidTest
                Assert-ProcessSuccess 'Outage build'
                Install-DemoApp
                Invoke-OutageTests
            } finally {
                foreach($port in $created){
                    if(adb -s emulator-5554 reverse --list | Select-String " tcp:$port tcp:$port"){
                        adb -s emulator-5554 reverse --remove "tcp:$port"
                    }
                }
                if($created.Count -eq 3){
                    & .\gradlew.bat --max-workers=3 assembleDebug assembleDebugAndroidTest
                    Assert-ProcessSuccess 'Restore direct debug'
                    Install-DemoApp
                }
            }
        } else {
            & .\gradlew.bat --max-workers=3 assembleDebug assembleDebugAndroidTest
            Assert-ProcessSuccess 'Direct debug'
            Install-DemoApp
            if($Action -eq 'Device'){Invoke-DeviceTests}
        }
    }
}finally{
    Pop-Location
    foreach($key in $previous.Keys){[Environment]::SetEnvironmentVariable($key,$previous[$key],'Process')}
}
