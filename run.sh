#!/usr/bin/env bash
set -e

echo "==============================="
echo "    在线网盘系统 - NetDisk"
echo "==============================="
echo ""

# check JDK
if ! command -v javac &>/dev/null; then
    echo "[ERROR] javac not found. Please install JDK 8 or higher."
    exit 1
fi

if ! command -v java &>/dev/null; then
    echo "[ERROR] java not found. Please install JDK 8 or higher."
    exit 1
fi

JAVA_VER=$(java -version 2>&1 | head -1 | cut -d'"' -f2)
echo "[INFO] JDK version: $JAVA_VER"

# dependency check & download
mkdir -p lib

SQLITE_JAR="sqlite-jdbc-3.42.0.0.jar"
GSON_JAR="gson-2.10.1.jar"

if [ ! -f "lib/$SQLITE_JAR" ]; then
    echo "[INFO] Downloading sqlite-jdbc..."
    if command -v curl &>/dev/null; then
        curl -sL -o "lib/$SQLITE_JAR" \
            "https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.42.0.0/sqlite-jdbc-3.42.0.0.jar" || true
    elif command -v wget &>/dev/null; then
        wget -q -O "lib/$SQLITE_JAR" \
            "https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.42.0.0/sqlite-jdbc-3.42.0.0.jar" || true
    fi
    if [ ! -f "lib/$SQLITE_JAR" ]; then
        echo "[WARN] Auto-download failed. Please manually download sqlite-jdbc to lib/"
    fi
fi

if [ ! -f "lib/$GSON_JAR" ]; then
    echo "[INFO] Downloading gson..."
    if command -v curl &>/dev/null; then
        curl -sL -o "lib/$GSON_JAR" \
            "https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar" || true
    elif command -v wget &>/dev/null; then
        wget -q -O "lib/$GSON_JAR" \
            "https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar" || true
    fi
    if [ ! -f "lib/$GSON_JAR" ]; then
        echo "[WARN] Auto-download failed. Please manually download gson to lib/"
    fi
fi

# detect classpath separator (: on Unix, ; on Windows via Cygwin etc.)
if [[ "$OSTYPE" == "msys" || "$OSTYPE" == "cygwin" ]]; then
    CP_SEP=";"
else
    CP_SEP=":"
fi

# compile
echo "[INFO] Compiling source files..."
rm -rf build/classes
mkdir -p build/classes

SRC_DIR="src/main/java/netdisk"
javac -encoding UTF-8 -cp "lib/*" -d build/classes \
    "$SRC_DIR"/*.java \
    "$SRC_DIR"/controller/*.java \
    "$SRC_DIR"/dao/*.java \
    "$SRC_DIR"/model/*.java \
    "$SRC_DIR"/util/*.java

echo "[INFO] Compilation succeeded."

# start server
echo "[INFO] Starting server..."
echo ""

java -Dfile.encoding=UTF-8 -cp "build/classes${CP_SEP}lib/*" netdisk.NetDiskServer
