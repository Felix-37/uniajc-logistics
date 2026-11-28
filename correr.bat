@echo off
rem Compila el codigo y corre el Main con el flujo completo del pedido.
rem chcp 65001 y stdout.encoding=UTF-8 son para que las tildes salgan bien en la consola.
setlocal enabledelayedexpansion
set "JAVAC=javac"
set "JAVA=java"
if defined JAVA_HOME (
    set "JAVAC=%JAVA_HOME%\bin\javac"
    set "JAVA=%JAVA_HOME%\bin\java"
)

cd /d "%~dp0"
if exist out\main rmdir /s /q out\main

set "base=%CD%\"
(for /r src %%f in (*.java) do (
    set "f=%%f"
    set "f=!f:%base%=!"
    echo !f:\=/!
)) > out-fuentes.txt

"%JAVAC%" -encoding UTF-8 -d out/main @out-fuentes.txt || goto :error
del out-fuentes.txt
chcp 65001 >nul
"%JAVA%" -Dstdout.encoding=UTF-8 -cp out/main logistics.Main
exit /b %errorlevel%

:error
del out-fuentes.txt 2>nul
echo Error de compilacion.
exit /b 1
