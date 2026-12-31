$ErrorActionPreference = 'Stop'
Push-Location "$PSScriptRoot\.."
try {
    New-Item -ItemType Directory -Force build | Out-Null
    python tools\runes.py
    if($LASTEXITCODE){throw 'Glifos invalidos'}
    foreach($source in 'Assets','Gui','Rites','Art06'){
        java "tools\$source.java"
        if($LASTEXITCODE){throw "Erro em $source"}
    }
} finally { Pop-Location }
