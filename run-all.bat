@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0Start-Reverde-Platform.ps1" %*
exit /b %errorlevel%
