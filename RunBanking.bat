@echo off
cd /d "%~dp0"
if not exist out mkdir out
javac --release 17 -encoding UTF-8 --module-path lib --add-modules javafx.controls -d out *.java
if errorlevel 1 goto end
java --module-path lib --add-modules javafx.controls -cp "out;.;lib/h2.jar" BankingApp
if not errorlevel 1 exit /b 0
:end
pause
exit /b 1
