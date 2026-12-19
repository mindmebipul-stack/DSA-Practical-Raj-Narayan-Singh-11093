@echo off
REM Build + run on Windows.  Usage: run.bat [--demo]   |   run.bat test
if not exist out mkdir out
dir /s /b src\*.java > sources.txt
javac -d out @sources.txt || exit /b 1
del sources.txt
if "%1"=="test" (java -cp out bloodbank.TestRunner) else (java -cp out bloodbank.Main %*)
