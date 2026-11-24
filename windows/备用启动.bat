@echo off
rem Fallback launcher: use bundled JRE directly, no EduMaster.exe needed.
cd /d "%~dp0"
start "" "runtime\bin\javaw.exe" -Xms64m -Xmx512m -Dfile.encoding=UTF-8 -jar "EduMaster.jar" --server.port=8080 --server.address=127.0.0.1
timeout /t 10 >nul
start "" "http://127.0.0.1:8080/"
