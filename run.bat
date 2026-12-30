@echo off
setlocal
cd /d "%~dp0"
if exist "%ProgramFiles%\Zulu\zulu-25\bin\javac.exe" (
    set "JAVA_HOME=%ProgramFiles%\Zulu\zulu-25"
    set "PATH=%ProgramFiles%\Zulu\zulu-25\bin;%PATH%"
)
call mvnw.cmd -q compile exec:java
if errorlevel 1 pause
