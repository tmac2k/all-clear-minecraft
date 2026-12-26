@echo off
rem All Clear server: installs or updates itself, then starts.
setlocal
cd /d "%~dp0"
set "NEO=@NEOFORGE@"
if not defined JAVA set "JAVA=java"

"%JAVA%" -version 2>&1 | findstr /r /c:"version .21" >nul
if errorlevel 1 (
    echo Java 21 is needed: https://adoptium.net. Set JAVA to its path if it isn't the default.
    goto stop
)
if not exist mods mkdir mods
if not exist server.properties copy defaults\server.properties server.properties >nul
if not exist user_jvm_args.txt copy defaults\user_jvm_args.txt user_jvm_args.txt >nul

set "ARGS=libraries/net/neoforged/neoforge/%NEO%/win_args.txt"
if exist "%ARGS%" goto mods
echo Installing NeoForge %NEO%...
curl.exe -fL -o neoforge-installer.jar "https://maven.neoforged.net/releases/net/neoforged/neoforge/%NEO%/neoforge-%NEO%-installer.jar"
if errorlevel 1 goto stop
"%JAVA%" -jar neoforge-installer.jar --installServer .
if errorlevel 1 goto stop
del neoforge-installer.jar

:mods
echo Checking the mods...
"%JAVA%" -jar packwiz-installer-bootstrap.jar -g -s server pack/pack.toml
if errorlevel 1 (
    echo Some mods are missing. If the list above names files to download by hand, see README.txt.
    goto stop
)

findstr /i /b /c:"eula=true" eula.txt >nul 2>&1
if errorlevel 1 (
    if not exist eula.txt echo eula=false> eula.txt
    echo Read https://aka.ms/MinecraftEULA. If you agree, set eula=true in eula.txt and start again.
    goto stop
)
"%JAVA%" @user_jvm_args.txt "@%ARGS%" nogui

:stop
if not defined NOPAUSE pause
