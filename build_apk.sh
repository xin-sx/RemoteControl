#!/bin/bash

# 远程控制 APK 构建脚本
# 使用方法: ./build_apk.sh

set -e

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$PROJECT_DIR"

echo "=========================================="
echo "  远程控制 APK 构建脚本"
echo "=========================================="
echo ""

# 检查 Gradle
if ! command -v gradle &> /dev/null; then
    echo "错误: 未找到 Gradle"
    echo "请安装 Gradle 或确保 Android Studio 的 gradle 命令可用"
    echo ""
    echo "或者下载 Gradle:"
    echo "  wget https://services.gradle.org/distributions/gradle-8.2-bin.zip"
    echo "  unzip gradle-8.2-bin.zip"
    echo "  export PATH=\$PATH:/path/to/gradle/bin"
    exit 1
fi

# 检查 Java
if ! command -v java &> /dev/null; then
    echo "错误: 未找到 Java"
    exit 1
fi

# 检查 ANDROID_HOME
if [ -z "$ANDROID_HOME" ]; then
    # 尝试常见位置
    if [ -d "$HOME/Android/Sdk" ]; then
        export ANDROID_HOME="$HOME/Android/Sdk"
    elif [ -d "/opt/android-sdk" ]; then
        export ANDROID_HOME="/opt/android-sdk"
    else
        echo "警告: ANDROID_HOME 未设置"
        echo "请设置 ANDROID_HOME 环境变量"
    fi
fi

echo "环境信息:"
echo "  Java: $(java -version 2>&1 | head -1)"
echo "  Gradle: $(gradle --version | head -1)"
echo "  ANDROID_HOME: ${ANDROID_HOME:-未设置}"
echo ""

# 解析参数
BUILD_TYPE="${1:-debug}"
ABI_FILTER="${2:-all}"

echo "构建配置:"
echo "  构建类型: $BUILD_TYPE"
echo "  ABI 过滤: $ABI_FILTER"
echo ""

# 设置 Gradle 属性
export GRADLE_OPTS="-Xmx2048m -Dorg.gradle.daemon=true"

# 构建命令
BUILD_CMD="./gradlew assemble${BUILD_TYPE^}"

if [ "$ABI_FILTER" != "all" ]; then
    BUILD_CMD="$BUILD_CMD -PABI_FILTER=$ABI_FILTER"
fi

echo "开始构建..."
echo ""

# 执行构建
eval $BUILD_CMD

# 检查结果
if [ $? -eq 0 ]; then
    echo ""
    echo "=========================================="
    echo "  构建成功!"
    echo "=========================================="
    echo ""
    echo "APK 文件位置:"
    find "$PROJECT_DIR/app/build/outputs/apk" -name "*.apk" -type f | while read apk; do
        echo "  $apk"
        echo "  大小: $(du -h "$apk" | cut -f1)"
    done
    echo ""
    echo "复制到项目根目录:"
    cp "$PROJECT_DIR/app/build/outputs/apk/${BUILD_TYPE}/app-${BUILD_TYPE}.apk" "$PROJECT_DIR/RemoteControl-${BUILD_TYPE}.apk"
    echo "  $PROJECT_DIR/RemoteControl-${BUILD_TYPE}.apk"
else
    echo ""
    echo "=========================================="
    echo "  构建失败!"
    echo "=========================================="
    exit 1
fi
