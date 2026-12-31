@echo off
setlocal
cd /d "%~dp0"
if exist "C:\Program Files\Java\jdk-21.0.12\bin\java.exe" set "JAVA_HOME=C:\Program Files\Java\jdk-21.0.12"
if exist "C:\Program Files\Google\Chrome\Application\chrome.exe" set "CHROME_BINARY=C:\Program Files\Google\Chrome\Application\chrome.exe"
for /r "%~dp0chromedriver" %%D in (chromedriver.exe) do if exist "%%D" set "CHROMEDRIVER=%%D"
if exist "..\tools\apache-maven-3.9.9\bin\mvn.cmd" (
  call "..\tools\apache-maven-3.9.9\bin\mvn.cmd" -B -ntp -Dmaven.repo.local=../m2 %* test
) else (
  call mvn -B -ntp %* test
)
exit /b %errorlevel%
