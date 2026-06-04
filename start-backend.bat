@echo off
chcp 65001 >nul
echo ========================================
echo  智能在线考试系统 - 后端启动
echo ========================================
echo.

:: 1. 强制清理 8080 端口所有残留进程
echo [1/3] 清理 8080 端口残留进程...
for /f "tokens=5" %%a in ('netstat -ano ^| findstr :8080 ^| findstr LISTENING') do (
    echo   终止 PID=%%a
    taskkill /F /PID %%a >nul 2>&1
)
timeout /t 2 /nobreak >nul
echo   8080 端口已释放

:: 2. 编译打包
echo.
echo [2/3] 编译打包...
cd /d "%~dp0backend"
call mvn package -DskipTests -q
if %errorlevel% neq 0 (
    echo   编译失败！请检查错误信息
    pause
    exit /b %errorlevel%
)
echo   打包完成

:: 3. 启动应用
echo.
echo [3/3] 启动应用...
echo   http://localhost:8080
echo   Ctrl+C 停止
echo ========================================
echo.
java -jar target\online-exam-backend-1.0.0.jar

pause
