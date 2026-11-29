param([switch]$Check)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location -LiteralPath $root
try {
    & npm --prefix functions install --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { throw "No s'han pogut instal·lar les dependències de les funcions." }
    if ($Check) {
        $command = 'node functions/integration/seed-demo.mjs && npm --prefix backend run test:rules'
    } else {
        $command = 'npm --prefix functions run demo'
    }
    & firebase emulators:exec --config firebase.spark.json --only auth,firestore,hosting --project demo-bloodbag $command
    if ($LASTEXITCODE -ne 0) { throw "La demostració de Firebase no s'ha pogut completar." }
} finally {
    Pop-Location
}
