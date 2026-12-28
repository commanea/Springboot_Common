@echo off
setlocal
cd /d "%~dp0"
java -Dfile.encoding=UTF-8 tools\NewApp.java %*
exit /b %ERRORLEVEL%
