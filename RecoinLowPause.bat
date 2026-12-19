@echo off
setlocal
cd /d "%~dp0"
call "%~dp0gradlew.bat" -PrecoinLowPause runClient
if errorlevel 1 (
    echo Recoin failed to start. Check the Java 21 toolchain and JVM options.
    pause
    exit /b 1
)
