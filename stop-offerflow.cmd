@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0stop-offerflow.ps1" %*
pause
