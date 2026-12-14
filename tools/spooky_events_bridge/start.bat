@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not exist ".env" (
    copy ".env.example" ".env" >nul
    echo Создан файл .env — впиши в него TG_API_ID и TG_API_HASH и запусти start.bat ещё раз.
    pause
    exit /b 1
)

set "PY_EXE="
for /d %%D in ("%LOCALAPPDATA%\Programs\Python\Python3*") do (
    if exist "%%D\python.exe" set "PY_EXE=%%D\python.exe"
)
if "%PY_EXE%"=="" set "PY_EXE=python"

"%PY_EXE%" server.py
pause
