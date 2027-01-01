@echo off
setlocal
cd /d "%~dp0"
if exist "%ProgramFiles%\Zulu\zulu-25\bin\javac.exe" (
    set "JAVA_HOME=%ProgramFiles%\Zulu\zulu-25"
) else (
    for /d %%D in ("%ProgramFiles%\Java\jdk-25*" "%ProgramFiles%\Eclipse Adoptium\jdk-25*") do (
        if exist "%%~fD\bin\javac.exe" set "JAVA_HOME=%%~fD"
    )
)
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
call mvnw.cmd -q compile exec:java
if errorlevel 1 pause
