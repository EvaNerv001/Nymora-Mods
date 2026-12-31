$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$modsPath = 'C:\Users\menin\Downloads\Raca_v241_animacao_nova\Raca_v152\Raca_v111\run\mods'
$jarPath = Join-Path $projectRoot 'build\libs\nymora-events-1.6.0.jar'
$editedSources = @(
    (Join-Path $projectRoot 'src\main\java\br\com\nymora\events\TabernaWorld.java'),
    (Join-Path $projectRoot 'src\main\java\br\com\nymora\events\tavernclient\TavernDrinkState.java'),
    (Join-Path $projectRoot 'src\main\java\br\com\nymora\events\tavernclient\TavernDrinkRendering.java'),
    (Join-Path $projectRoot 'src\main\java\br\com\nymora\events\mixin\TavernPlayerModelMixin.java'),
    (Join-Path $projectRoot 'src\main\java\br\com\nymora\events\tavern\client\DemonModel.java'),
    (Join-Path $projectRoot 'src\main\java\br\com\nymora\events\TabernaRules.java'),
    (Join-Path $projectRoot 'src\main\java\br\com\nymora\events\DrinkMotion.java')
)

if (-not (Test-Path -LiteralPath $jarPath -PathType Leaf)) { throw "Build JAR not found: $jarPath" }
if (-not (Test-Path -LiteralPath $modsPath -PathType Container)) { throw "Test mods folder not found: $modsPath" }
$sourceTime = ($editedSources | Get-Item | Measure-Object -Property LastWriteTimeUtc -Maximum).Maximum
if ((Get-Item -LiteralPath $jarPath).LastWriteTimeUtc -lt $sourceTime) {
    throw 'The JAR predates the edited Taberna sources. Run the required Gradle build first.'
}

$backupDir = Join-Path $projectRoot 'backups\test-mod-jars'
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null
$oldJars = @(Get-ChildItem -LiteralPath $modsPath -File -Filter 'nymora-events-*.jar')
foreach ($old in $oldJars) {
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss-fff'
    Copy-Item -LiteralPath $old.FullName -Destination (Join-Path $backupDir "$($old.BaseName)-$stamp.jar")
}

$staged = Join-Path $modsPath 'nymora-events-installing.jar'
Copy-Item -LiteralPath $jarPath -Destination $staged -Force
$sourceHash = (Get-FileHash -LiteralPath $jarPath -Algorithm SHA256).Hash
$stagedHash = (Get-FileHash -LiteralPath $staged -Algorithm SHA256).Hash
if ($sourceHash -ne $stagedHash) { Remove-Item -LiteralPath $staged -Force; throw 'Staged JAR hash mismatch; previous mod JARs were preserved.' }

$destination = Join-Path $modsPath (Split-Path -Leaf $jarPath)
Move-Item -LiteralPath $staged -Destination $destination -Force
Get-ChildItem -LiteralPath $modsPath -File -Filter 'nymora-events-*.jar' |
    Where-Object { $_.FullName -ne $destination } |
    Remove-Item -Force
$installedHash = (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash
if ($sourceHash -ne $installedHash) { throw 'Installed JAR hash mismatch.' }
Write-Output "Installed: $destination"
Write-Output "SHA-256: $installedHash"
