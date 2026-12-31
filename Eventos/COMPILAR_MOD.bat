@echo off
setlocal
cd /d "%~dp0"
powershell.exe -NoProfile -File "%~dp0COMPILAR_MOD.ps1"
if errorlevel 1 echo FALHA: veja o erro acima e confirme Java 21 e acesso a internet.
pause
