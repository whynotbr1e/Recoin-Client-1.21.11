@echo off
cd /d "%~dp0"
start "Recoin" powershell -NoExit -Command "./gradlew.bat runClient"
