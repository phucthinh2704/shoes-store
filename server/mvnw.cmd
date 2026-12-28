@echo off
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\bootstrap-maven.ps1"
if errorlevel 1 exit /b %errorlevel%
set "MAVEN_HOME=%USERPROFILE%\.m2\wrapper\dists\shoes-store\3.9.12\apache-maven-3.9.12"
call "%MAVEN_HOME%\bin\mvn.cmd" -f "%~dp0pom.xml" %*
exit /b %errorlevel%
