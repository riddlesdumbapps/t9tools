@echo off
title X320 Starter Kit
if not exist "%~dp0kit\setup.ps1" goto unzip
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0kit\setup.ps1"
goto :eof
:unzip
echo Unzip the whole kit first: right-click the zip file and choose Extract All.
echo Then open the new folder and run this again from there.
echo.
pause
