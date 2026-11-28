@echo off
setlocal
if "%~1"=="" (
  echo Usage: run.bat ^<file.jack or directory^>
  exit /b 1
)
javac -encoding UTF-8 "%~dp0JackTokenizer.java" "%~dp0SymbolTable.java" "%~dp0VMWriter.java" "%~dp0CompilationEngine.java" "%~dp0JackCompiler.java"
if errorlevel 1 exit /b 1
java -cp "%~dp0." JackCompiler %*
