#!/bin/bash

# Gradle Wrapper 下载脚本
# 下载 gradle-wrapper.jar

set -e

GRADLE_VERSION=8.2
GRADLE_WRAPPER_JAR="gradle/wrapper/gradle-wrapper.jar"
GRADLE_WRAPPER_PROPERTIES="gradle/wrapper/gradle-wrapper.properties"

mkdir -p "gradle/wrapper"

echo "正在下载 Gradle Wrapper..."

# 下载 gradle-wrapper.jar
if command -v curl &> /dev/null; then
    curl -L -o "$GRADLE_WRAPPER_JAR" \
        "https://github.com/gradle/gradle/raw/v${GRADLE_VERSION}/gradle/wrapper/gradle-wrapper.jar" \
        --progress-bar
elif command -v wget &> /dev/null; then
    wget -O "$GRADLE_WRAPPER_JAR" \
        "https://github.com/gradle/gradle/raw/v${GRADLE_VERSION}/gradle/wrapper/gradle-wrapper.jar" \
        --show-progress
else
    echo "错误: 需要 curl 或 wget 来下载文件"
    exit 1
fi

# 创建 gradle-wrapper.properties
cat > "$GRADLE_WRAPPER_PROPERTIES" << EOF
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\\://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
EOF

echo ""
echo "Gradle Wrapper 下载完成!"
echo ""
echo "现在可以运行以下命令来构建项目:"
echo "  Linux/Mac: chmod +x gradlew && ./gradlew assembleDebug"
echo "  Windows:   gradlew.bat assembleDebug"
