@echo off
cd /d "%~dp0"
start "RecoinDLC" powershell -NoExit -Command "./gradlew.bat runClient"
