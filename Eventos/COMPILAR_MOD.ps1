$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
# The included Gradle wrapper downloads the pinned distribution and checks SHA-256.
& (Join-Path $PSScriptRoot 'gradlew.bat') --no-daemon build
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$jar = Join-Path $PSScriptRoot 'build\libs\nymora-events-1.6.0.jar'
if (!(Test-Path -LiteralPath $jar)) { throw 'JAR esperado nao encontrado.' }
Write-Host "JAR compilado: $jar" -ForegroundColor Green
Write-Host 'Instale no cliente e servidor; teste em um mundo separado.'
