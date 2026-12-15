<#
.SYNOPSIS
Makes OSTIE's release key once, outside the repository, and gives it to GitHub as four secrets (D-107).

.DESCRIPTION
Run once, on Hugo's PC, from the repository folder:  powershell -ExecutionPolicy Bypass -File tools\release\set-up-release-key.ps1
You type the password yourself; it is never shown, written to a file, logged or put on a command line: keytool reads it
from this process's environment and gh from its input. The script refuses to overwrite a key that exists.
-DryRun makes the key and checks it, but sets no secret (for a test with a throwaway folder).
#>
param(
    [string]$Keystore = (Join-Path $HOME 'OSTIE-release\ostie-release.p12'),
    [string]$Alias = 'ostie',
    [string]$Repo = 'head0/OSTIE2',
    [switch]$DryRun,
    # For the script's own test only, with -DryRun: a password given instead of typed.
    [System.Security.SecureString]$TestPassword
)
$ErrorActionPreference = 'Stop'

function Get-Plain([System.Security.SecureString]$s) {
    $p = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($p) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($p) }
}

if (Test-Path $Keystore) { throw "A key is already there: $Keystore. Nothing done: a new key could never update the app installed with the old one." }
if ($TestPassword -and -not $DryRun) { throw '-TestPassword is for -DryRun only.' }

$keytool = (Get-Command keytool -ErrorAction SilentlyContinue).Source
if (-not $keytool) {
    $keytool = Get-ChildItem "$env:LOCALAPPDATA\Programs\Temurin\*\bin\keytool.exe", "$env:JAVA_HOME\bin\keytool.exe" -ErrorAction SilentlyContinue |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $keytool) { throw 'keytool not found: install a JDK (Temurin 17) first.' }
if (-not $DryRun -and -not (Get-Command gh -ErrorAction SilentlyContinue)) { throw 'gh not found: install GitHub CLI and run "gh auth login" first.' }

if ($TestPassword) { $password = Get-Plain $TestPassword } else {
    $first = Get-Plain (Read-Host 'Password for the release key (at least 12 characters, not shown)' -AsSecureString)
    $again = Get-Plain (Read-Host 'The same password again' -AsSecureString)
    if ($first -ne $again) { throw 'The two passwords differ. Nothing done.' }
    $password = $first
}
if ($password.Length -lt 12) { throw 'At least 12 characters. Nothing done.' }

New-Item -ItemType Directory -Force (Split-Path $Keystore) | Out-Null
$env:OSTIE_KEY_PW = $password
try {
    # :env makes keytool read the password from this process's environment, not from its command line.
    & $keytool -genkeypair -keystore $Keystore -storetype PKCS12 -alias $Alias -keyalg RSA -keysize 4096 `
        -validity 10000 -dname 'CN=OSTIE' -storepass:env OSTIE_KEY_PW -keypass:env OSTIE_KEY_PW
    if ($LASTEXITCODE -ne 0) { throw 'keytool could not make the key.' }
    & $keytool -list -keystore $Keystore -storetype PKCS12 -alias $Alias -storepass:env OSTIE_KEY_PW | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'keytool could not read the key back.' }
} finally { Remove-Item Env:OSTIE_KEY_PW }

$secrets = [ordered]@{
    OSTIE_KEYSTORE_BASE64   = [Convert]::ToBase64String([IO.File]::ReadAllBytes($Keystore))
    OSTIE_KEYSTORE_PASSWORD = $password
    OSTIE_KEY_ALIAS         = $Alias
    OSTIE_KEY_PASSWORD      = $password  # a PKCS12 key has the store's password
}
if ($DryRun) {
    Write-Host "Dry run: key made and read back at $Keystore. Secrets NOT set: $($secrets.Keys -join ', ')."
} else {
    # gh reads each value from its input (no --body): nothing on a command line, nothing printed.
    $OutputEncoding = New-Object System.Text.UTF8Encoding $false
    foreach ($name in $secrets.Keys) {
        $secrets[$name] | gh secret set $name --repo $Repo
        if ($LASTEXITCODE -ne 0) { throw "gh could not set $name." }
    }
    Write-Host "The four secrets are set on $Repo."
}
$password = $null; $secrets = $null

Write-Host ''
Write-Host 'IMPORTANT: copy the key file and its password somewhere safe, apart from this PC (a USB key in a drawer, a'
Write-Host 'password manager). Without both, no update can ever be installed over the app: every user would have to'
Write-Host "uninstall it and lose their maps, points and tracks. The key: $Keystore"
