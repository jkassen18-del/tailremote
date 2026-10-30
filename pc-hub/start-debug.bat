@echo off
rem Runs the hub in a visible window so you can see errors. Close the window to stop it.
cd /d "%~dp0hub"
".venv\Scripts\python.exe" server.py
pause
