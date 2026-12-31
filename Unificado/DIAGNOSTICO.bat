@echo off
cd /d "%~dp0"
echo Rodando o Minecraft... o log vai para erro_build.txt
call gradlew.bat runClient --stacktrace > erro_build.txt 2>&1
echo Terminou. Envie o arquivo erro_build.txt
pause
