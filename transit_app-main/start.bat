@echo off
REM Lance la simulation (Maven doit etre installe)
cd /d "%~dp0"
call mvn -q compile exec:java
pause
