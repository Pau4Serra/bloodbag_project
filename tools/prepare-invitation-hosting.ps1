param(
    [Parameter(Mandatory = $true)][string]$Apk,
    [Parameter(Mandatory = $true)][string]$ApkSigner,
    [switch]$IncludeInstaller
)

$ErrorActionPreference = 'Stop'
$apkPath = (Resolve-Path -LiteralPath $Apk).Path
$signerPath = (Resolve-Path -LiteralPath $ApkSigner).Path

$signature = & $signerPath verify --print-certs $apkPath
if ($LASTEXITCODE -ne 0) { throw "No s'ha pogut verificar la signatura de l'APK." }
$digests = @(
    foreach ($line in $signature) {
        if ($line -match '^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$') {
            $matches[1].ToUpperInvariant() -replace '(..)(?!$)', '$1:'
        }
    }
)
if ($digests.Count -eq 0) { throw "No s'ha trobat cap certificat de signatura." }

$aapt = Join-Path (Split-Path -Parent $signerPath) 'aapt.exe'
$package = & $aapt dump badging $apkPath | Select-String '^package:'
if ($LASTEXITCODE -ne 0 -or $package -notmatch "^package: name='cat\.tecnocampus\.bloodbag' ") {
    throw "L'APK ha de correspondre al paquet Android de distribució."
}
$manifest = (& $aapt dump xmltree $apkPath AndroidManifest.xml) -join "`n"
if ($LASTEXITCODE -ne 0 -or $manifest -notmatch 'bloodbag-project\.web\.app' -or $manifest -notmatch 'android:autoVerify') {
    throw "L'APK encara no inclou l'App Link verificable de BLOODBAG."
}

$hosting = Join-Path (Split-Path -Parent $PSScriptRoot) 'hosting'
$wellKnown = Join-Path $hosting '.well-known'
New-Item -ItemType Directory -Force $wellKnown | Out-Null
$statement = @{
    relation = @('delegate_permission/common.handle_all_urls')
    target = @{
        namespace = 'android_app'
        package_name = 'cat.tecnocampus.bloodbag'
        sha256_cert_fingerprints = $digests
    }
}
if ($IncludeInstaller) {
    $install = Join-Path $hosting 'install'
    New-Item -ItemType Directory -Force $install | Out-Null
    Copy-Item -LiteralPath $apkPath -Destination (Join-Path $install 'bloodbag.apk')
}
$assetLinks = ConvertTo-Json -InputObject @($statement) -Depth 5
[System.IO.File]::WriteAllText((Join-Path $wellKnown 'assetlinks.json'), $assetLinks, [System.Text.UTF8Encoding]::new($false))
