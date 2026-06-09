@echo off
REM 远程控制 APK 构建脚本 (Windows)
REM 使用方法: build_apk.bat [debug|release] [arm64-v8a|armeabi-v7a|x86_64|x86|all]

setlocal enabledelayedexpansion

set "PROJECT_DIR=%~dp0"
cd /d "%PROJECT_DIR%"

echo ==========================================
echo   远程控制 APK 构建脚本
echo ==========================================
echo.

REM 检查 Gradle
where gradle >nul 2>&1
if %ERRORLEVEL% neq 0 (
    echo 错误: 未找到 Gradle
    echo 请安装 Gradle 或确保 Android Studio 的 gradle 命令可用
    echo.
    echo 或者下载 Gradle:
    echo   https://services.gradle.org/distributions/gradle-8.2-bin.zip
    exit /b 1
)

REM 检查 Java
where java >nul 2>&1
if %ERRORLEVEL% neq 0 (
    echo 错误: 未找到 Java
    exit /b 1
)

REM 检查 ANDROID_HOME
if "%ANDROID_HOME%"=="" (
    REM 尝试常见位置
    if exist "%USERPROFILE%\AppData\Local\Android\Sdk" (
        set "ANDROID_HOME=%USERPROFILE%\AppData\Local\Android\Sdk"
    ) else if exist "C:\Android\Sdk" (
        set "ANDROID_HOME=C:\Android\Sdk"
    ) else (
        echo 警告: ANDROID_HOME 未设置
        echo 请设置 ANDROID_HOME 环境变量
    )
)

echo 环境信息:
echo   Java: !JAVA_HOME!
java -version 2>&1 | findstr /C:"version"
echo   Gradle:
gradle --version | findstr /C:"Gradle"
echo   ANDROID_HOME: %ANDROID_HOME%
echo.

REM 解析参数
set "BUILD_TYPE=%~1"
if "%BUILD_TYPE%"=="" set "BUILD_TYPE=debug"

set "ABI_FILTER=%~2"
if "%ABI_FILTER%"=="" set "ABI_FILTER=all"

echo 构建配置:
echo   构建类型: %BUILD_TYPE%
echo   ABI 过滤: %ABI_FILTER%
echo.

REM 设置 Gradle 属性
set GRADLE_OPTS=-Xmx2048m

REM 构建命令
set BUILD_CMD=gradle.bat assemble%BUILD_TYPE%

echo 开始构建...
echo.

REM 执行构建
call %BUILD_CMD%

if %ERRORLEVEL% equ 0 (
    echo.
    echo ==========================================
    echo   构建成功!
    echo ==========================================
    echo.
    echo APK 文件位置:
    for /r "%PROJECT_DIR%app\build\outputs\apk" %%F in (*.apk) do (
        echo   %%F
        for %%A in ("%%F") do echo   大小: %%~zA bytes
    )
    echo.
    echo 复制到项目根目录:
    copy /y "%PROJECT_DIR%app\build\outputs\apk\%BUILD_TYPE%\app-%BUILD_TYPE%.apk" "%PROJECT_DIR%RemoteControl-%BUILD_TYPE%.apk"
    echo   %PROJECT_DIR%RemoteControl-%BUILD_TYPE%.apk
) else (
    echo.
    echo ==========================================
    echo   构建失败!
    echo ==========================================
    exit /b 1
)

endlocal
