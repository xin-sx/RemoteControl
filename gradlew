#!/usr/bin/env bash
# Gradle Wrapper 脚本

# 设置默认的 Gradle 版本
GRADLE_VERSION=8.2

# 设置 Gradle Wrapper 路径
GRADLE_WRAPPER_JAR="gradle/wrapper/gradle-wrapper.jar"
GRADLE_WRAPPER_PROPERTIES="gradle/wrapper/gradle-wrapper.properties"

# 检查是否存在 gradle wrapper jar
if [ ! -f "$GRADLE_WRAPPER_JAR" ]; then
    echo "下载 Gradle Wrapper..."
    mkdir -p gradle/wrapper
    curl -L -o "$GRADLE_WRAPPER_JAR" \
        "https://github.com/gradle/gradle/raw/v${GRADLE_VERSION}/gradle/wrapper/gradle-wrapper.jar" 2>/dev/null || \
    wget -O "$GRADLE_WRAPPER_JAR" \
        "https://github.com/gradle/gradle/raw/v${GRADLE_VERSION}/gradle/wrapper/gradle-wrapper.jar" 2>/dev/null
fi

# 创建 Gradle Wrapper Properties
echo "distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\\://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists" > "$GRADLE_WRAPPER_PROPERTIES"

# 执行 Gradle
exec java -jar "$GRADLE_WRAPPER_JAR" "$@"
