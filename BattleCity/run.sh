#!/bin/bash
# 坦克大战无敌版 - 启动脚本 (Mac/Linux)

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SRC_DIR="$SCRIPT_DIR/src"
BIN_DIR="$SCRIPT_DIR/bin"

# 检查Java
if ! command -v java &> /dev/null; then
    echo "错误: 未找到Java运行时，请先安装JDK 8+"
    exit 1
fi

echo "================================="
echo "  坦克大战 - 无敌版"
echo "================================="

# 编译
echo "正在编译..."
mkdir -p "$BIN_DIR"
javac -d "$BIN_DIR" "$SRC_DIR"/*.java
if [ $? -ne 0 ]; then
    echo "编译失败！"
    exit 1
fi
echo "编译完成！"

# 运行
echo "启动游戏..."
java -cp "$BIN_DIR" Game
