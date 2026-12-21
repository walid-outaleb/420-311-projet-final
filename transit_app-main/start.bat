@echo off
setlocal enabledelayedexpansion
REM Lance la simulation CarNBus sans Maven : compile avec javac et lance avec java.
REM Au premier lancement, telecharge la librairie SQLite (et slf4j) dans lib\.
cd /d "%~dp0"

where java >nul 2>nul || (
    echo [Erreur] Java est introuvable. Installez un JDK 21 ou plus recent ^(ex. Temurin 21^).
    pause & exit /b 1
)
where javac >nul 2>nul || (
    echo [Erreur] javac est introuvable : il faut un JDK, pas seulement un JRE.
    pause & exit /b 1
)

set SQLITE=lib\sqlite-jdbc-3.45.1.0.jar
set SLF4J=lib\slf4j-api-1.7.36.jar
if not exist lib mkdir lib
if not exist "%SQLITE%" (
    echo Telechargement de sqlite-jdbc...
    curl -fsSL -o "%SQLITE%" https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.45.1.0/sqlite-jdbc-3.45.1.0.jar || (echo [Erreur] telechargement impossible & del "%SQLITE%" 2>nul & pause & exit /b 1)
)
if not exist "%SLF4J%" (
    echo Telechargement de slf4j-api...
    curl -fsSL -o "%SLF4J%" https://repo1.maven.org/maven2/org/slf4j/slf4j-api/1.7.36/slf4j-api-1.7.36.jar || (echo [Erreur] telechargement impossible & del "%SLF4J%" 2>nul & pause & exit /b 1)
)

echo Compilation...
if exist target\classes rmdir /s /q target\classes
mkdir target\classes
if exist target\sources.txt del target\sources.txt
REM javac lit les \ entre guillemets comme des echappements : on ecrit les chemins avec des /
for /r src\main\java %%f in (*.java) do (
    set "P=%%f"
    echo "!P:\=/!">> target\sources.txt
)
javac -encoding UTF-8 -d target\classes -cp "%SQLITE%;%SLF4J%" @target\sources.txt
if errorlevel 1 (
    echo [Erreur] la compilation a echoue.
    pause & exit /b 1
)

echo Lancement de la simulation...
java -cp "target\classes;src\main\resources;%SQLITE%;%SLF4J%" com.transit.Main %*
pause
