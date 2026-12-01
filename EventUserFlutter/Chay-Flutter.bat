@echo off
cd /d "%~dp0"
if exist "%~dp0..\.tooling\flutter\bin\flutter.bat" (
    call "%~dp0..\.tooling\flutter\bin\flutter.bat" run
) else (
    where flutter >nul 2>nul
    if errorlevel 1 (
        echo Install Flutter SDK and add flutter to PATH, then run this file again.
        pause
        exit /b 1
    )
    call flutter run
)
