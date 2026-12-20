@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0Stop-Reverde-Platform.ps1"
exit /b %errorlevel%
