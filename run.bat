@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion

echo ===============================
echo     在线网盘系统 - NetDisk
echo ===============================
echo.

:: check JDK
where javac >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] javac not found. Please install JDK 8 or higher.
    pause
    exit /b 1
)

where java >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] java not found. Please install JDK 8 or higher.
    pause
    exit /b 1
)

for /f "tokens=3" %%i in ('java -version 2^>^&1 ^| findstr /i "version"') do set JAVA_VER=%%i
echo [INFO] JDK version: %JAVA_VER%

:: dependency check & download
if not exist lib mkdir lib

set SQLITE_JAR=sqlite-jdbc-3.42.0.0.jar
set GSON_JAR=gson-2.10.1.jar

if not exist "lib\%SQLITE_JAR%" (
    echo [INFO] Downloading sqlite-jdbc...
    powershell -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.42.0.0/sqlite-jdbc-3.42.0.0.jar' -OutFile 'lib\%SQLITE_JAR%'" 2>nul
    if !errorlevel! neq 0 (
        echo [WARN] Auto-download failed. Please manually download sqlite-jdbc to lib/
    )
)

if not exist "lib\%GSON_JAR%" (
    echo [INFO] Downloading gson...
    powershell -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar' -OutFile 'lib\%GSON_JAR%'" 2>nul
    if !errorlevel! neq 0 (
        echo [WARN] Auto-download failed. Please manually download gson to lib/
    )
)

:: compile
echo [INFO] Compiling source files...
if not exist build mkdir build
if not exist build\classes mkdir build\classes

set SRC_DIR=src\main\java\netdisk
javac -encoding UTF-8 -cp "lib\*" -d build\classes %SRC_DIR%\*.java %SRC_DIR%\controller\*.java %SRC_DIR%\dao\*.java %SRC_DIR%\model\*.java %SRC_DIR%\util\*.java

if %errorlevel% neq 0 (
    echo [ERROR] Compilation failed.
    pause
    exit /b 1
)

echo [INFO] Compilation succeeded.

:: start server
echo [INFO] Starting server...
echo.

java -Dfile.encoding=UTF-8 -cp "build\classes;lib\*" netdisk.NetDiskServer

pause
