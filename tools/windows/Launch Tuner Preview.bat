@echo off
setlocal EnableExtensions
title Echo Warrior - Tuner Preview
set "ECHO_WARRIOR_OPEN_TUNER=1"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\..\scripts\run-test-client.ps1" -RequireExistingWorld
set "RESULT=%ERRORLEVEL%"
if not "%RESULT%"=="0" pause
exit /b %RESULT%
