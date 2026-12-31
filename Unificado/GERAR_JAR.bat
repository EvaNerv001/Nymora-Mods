@echo off
cd /d "%~dp0"
call gradlew.bat build
echo.
echo O .jar fica em build\libs
pause
