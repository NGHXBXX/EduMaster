@echo off
rem Stop EduMaster backend (started by EduMaster.exe). ASCII-only content for cmd compatibility.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0stop.ps1"
pause
