#!/bin/bash
# 打包为可执行JAR

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SRC_DIR="$SCRIPT_DIR/src"
BIN_DIR="$SCRIPT_DIR/bin"

echo "正在编译..."
mkdir -p "$BIN_DIR"
javac -d "$BIN_DIR" "$SRC_DIR"/*.java
if [ $? -ne 0 ]; then echo "编译失败！"; exit 1; fi

echo "正在打包JAR..."
cd "$BIN_DIR"
jar cfm "$SCRIPT_DIR/BattleCity.jar" "$SCRIPT_DIR/MANIFEST.MF" *.class
echo "打包完成: BattleCity.jar"
echo "运行: java -jar BattleCity.jar"
