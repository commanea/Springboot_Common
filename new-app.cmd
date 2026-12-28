@echo off
setlocal
cd /d "%~dp0"
set "JAVA_CMD=java"
if defined JAVA_HOME set "JAVA_CMD=%JAVA_HOME%\bin\java.exe"
"%JAVA_CMD%" -Dfile.encoding=UTF-8 tools\NewApp.java %*
exit /b %ERRORLEVEL%
