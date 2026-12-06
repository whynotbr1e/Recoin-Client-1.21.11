@echo off
cd /d "%~dp0"
set "JAVA_HOME=C:\Program Files\Java\jdk-21"
mkdir bin 2>nul
"%JAVA_HOME%\bin\javac.exe" -encoding UTF-8 -d bin src\CelestialDumper.java
"%JAVA_HOME%\bin\java.exe" -cp bin CelestialDumper "%~dp0."
pause
