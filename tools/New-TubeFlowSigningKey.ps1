# Run once on a trusted private PC with JDK 17 installed.
$ErrorActionPreference = 'Stop'
$keytool = (Get-Command keytool -ErrorAction Stop).Source
$dir = Join-Path $env:LOCALAPPDATA 'TubeFlowSigning'
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$key = Join-Path $dir 'tubeflow.p12'
if (Test-Path -LiteralPath $key) { throw 'Signing key already exists. Never regenerate an established key.' }
& $keytool -genkeypair -storetype PKCS12 -keystore $key -alias tubeflow -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=TubeFlow TV'
if ($LASTEXITCODE -ne 0) { throw 'Key generation failed' }
Write-Host "Key saved locally: $key"
Write-Host 'Keep a secure offline backup. Do not commit the key or share its password.'
Write-Host 'Configure GitHub Actions secrets TUBEFLOW_KEYSTORE_B64 and TUBEFLOW_STORE_PASSWORD locally.'
