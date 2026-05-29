@echo off
chcp 65001 >nul
REM 坦克大战无敌版 - 启动脚本 (Windows)

echo =================================
echo   坦克大战 - 无敌版
echo =================================

REM 检查Java
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo 错误: 未找到Java运行时，请先安装JDK 8+
    pause
    exit /b 1
)

REM 编译
echo 正在编译...
if not exist bin mkdir bin
javac -d bin src\*.java
if %errorlevel% neq 0 (
    echo 编译失败！
    pause
    exit /b 1
)
echo 编译完成！

REM 运行
echo 启动游戏...
java -cp bin Game
pause
