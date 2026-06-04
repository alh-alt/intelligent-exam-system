@echo off
chcp 65001 >nul
echo ========================================
echo  智能在线考试系统 - 停止后端
echo ========================================
echo.

set killed=0
for /f "tokens=5" %%a in ('netstat -ano ^| findstr :8080 ^| findstr LISTENING') do (
    echo [终止] PID=%%a
    taskkill /F /PID %%a >nul 2>&1
    set /a killed+=1
)

if %killed%==0 (
    echo 8080 端口当前没有进程在监听
) else (
    echo.
    echo 已停止 %killed% 个进程，端口已释放
)
echo.
pause
