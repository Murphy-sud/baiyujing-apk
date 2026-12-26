@echo off
chcp 65001 >nul
cd /d "%~dp0"
where pythonw >nul 2>nul
if %errorlevel%==0 (
  start "" pythonw "%~dp0image_studio.py"
) else (
  python "%~dp0image_studio.py"
)
