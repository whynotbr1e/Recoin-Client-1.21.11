@echo off
cd /d "%~dp0"
set "JAVA_HOME=C:\Users\danil\.jdks\jdk-25.0.5+8"
set "PATH=%JAVA_HOME%\bin;%PATH%"
call gradlew.bat runClient
pause
