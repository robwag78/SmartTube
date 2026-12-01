# Install an explicitly selected TubeFlow APK on one authorized Android TV.
param(
    [Parameter(Mandatory=$true)][string]$Apk,
    [Parameter(Mandatory=$true)][string]$Device,
    [Parameter(Mandatory=$true)][string]$ExpectedSha256
)
$ErrorActionPreference = 'Stop'
$adb = (Get-Command adb -ErrorAction Stop).Source
$apkPath = (Resolve-Path -LiteralPath $Apk).Path
if ($ExpectedSha256 -notmatch '^[a-fA-F0-9]{64}$') { throw 'Invalid expected SHA-256' }
if ((Get-FileHash -LiteralPath $apkPath -Algorithm SHA256).Hash -ne $ExpectedSha256) { throw 'APK hash mismatch' }
$state = & $adb -s $Device get-state
if ($LASTEXITCODE -ne 0 -or $state -ne 'device') { throw 'Selected device is not connected and authorized' }
& $adb -s $Device shell getprop ro.product.model
if ($LASTEXITCODE -ne 0) { throw 'Could not identify device' }
Write-Host "APK: $apkPath"
Write-Host "Target: $Device"
if ((Read-Host 'Type INSTALL to approve this installation') -cne 'INSTALL') { throw 'Installation cancelled' }
& $adb -s $Device install -r $apkPath
if ($LASTEXITCODE -ne 0) { throw 'Installation failed. Do not uninstall or clear data to bypass a signature mismatch.' }
& $adb -s $Device shell pm path org.tubeflow.tv
if ($LASTEXITCODE -ne 0) { throw 'TubeFlow package not found after installation' }
Write-Host 'TubeFlow installation finished. Launch from the TV home screen.'
