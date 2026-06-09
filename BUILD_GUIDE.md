# 快速构建指南

## 方法一: Android Studio (推荐)

### 1. 打开项目
1. 启动 Android Studio
2. 选择 File → Open
3. 选择 `RemoteControl` 文件夹
4. 点击 OK

### 2. 同步项目
Android Studio 会自动提示同步 Gradle，点击 "Sync Now"

### 3. 构建 APK
- Debug 版本: Build → Build Bundle(s) / APK(s) → Build APK(s)
- Release 版本: Build → Generate Signed Bundle / APK → APK

### 4. APK 输出位置
```
app/build/outputs/apk/debug/app-debug.apk
app/build/outputs/apk/release/app-release.apk
```

---

## 方法二: 命令行构建

### 前提条件
1. **Java JDK 17** 或更高版本
2. **Android SDK** (包含 build-tools 和 platform-tools)
3. **Gradle 8.2** (可选，如果使用 wrapper)

### 环境变量配置

**Linux/Mac** (`~/.bashrc` 或 `~/.zshrc`):
```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export PATH=$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/tools
```

**Windows** (系统环境变量):
```
JAVA_HOME=C:\path\to\jdk-17
ANDROID_HOME=C:\path\to\android-sdk
Path追加: %ANDROID_HOME%\platform-tools;%ANDROID_HOME%\tools
```

### 构建步骤

```bash
# 进入项目目录
cd RemoteControl

# 下载 Gradle Wrapper (如果需要)
chmod +x download_gradle_wrapper.sh
./download_gradle_wrapper.sh

# 构建 Debug APK
chmod +x gradlew
./gradlew assembleDebug

# 或构建 Release APK (需要签名配置)
./gradlew assembleRelease
```

---

## 方法三: Docker 构建

创建 `Dockerfile`:
```dockerfile
FROM ubuntu:22.04

RUN apt-get update && apt-get install -y \
    openjdk-17-jdk \
    wget \
    unzip

ENV JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
ENV ANDROID_HOME=/opt/android-sdk
ENV PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools

# 下载 Android SDK Command Line Tools
RUN wget -q https://dl.google.com/android/repository/commandlinetools-linux-9477386_latest.zip -O /tmp/cmdline-tools.zip && \
    mkdir -p $ANDROID_HOME/cmdline-tools && \
    unzip -q /tmp/cmdline-tools.zip -d $ANDROID_HOME/cmdline-tools && \
    mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest && \
    rm /tmp/cmdline-tools.zip

# 安装 Android SDK 组件
RUN yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses || true
RUN $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "platforms;android-34" "build-tools;34.0.0" "platform-tools"

WORKDIR /app
COPY . .
RUN chmod +x gradlew
RUN ./gradlew assembleDebug

CMD ["bash"]
```

构建:
```bash
docker build -t remote-control-builder .
docker run --rm -v $(pwd):/app remote-control-builder
```

---

## 签名配置 (Release APK)

创建 `keystore.properties`:
```properties
storePassword=your_store_password
keyPassword=your_key_password
keyAlias=your_key_alias
storeFile=/path/to/your/keystore.jks
```

在 `app/build.gradle` 添加:
```groovy
android {
    ...
    signingConfigs {
        release {
            storeFile file(rootProject.file("keystore.properties"))
            storePassword.properties['storePassword']
            keyAlias rootProject.property("keyAlias")
            keyPassword rootProject.property("keyPassword")
            file rootProject.file("keystore.properties")
            storeFile rootProject.file("keystore.jks")
        }
    }
    buildTypes {
        release {
            signingConfig signingConfigs.release
        }
    }
}
```

---

## 常见问题

### Q: Gradle 同步失败
**A**: 检查网络连接，或使用国内镜像。在 `build.gradle` 中添加:
```groovy
allprojects {
    repositories {
        maven { url 'https://maven.aliyun.com/repository/google' }
        maven { url 'https://maven.aliyun.com/repository/central' }
        maven { url 'https://maven.aliyun.com/repository/public' }
    }
}
```

### Q: SDK 版本不兼容
**A**: 确保已安装 Android SDK 34 (API 34) 或更高版本

### Q: NDK 构建失败
**A**: 如果不需要原生库支持，可以移除 `ndk` 配置或安装 NDK

---

## 安装 APK

### USB 安装
```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

### 直接安装
1. 将 APK 文件复制到手机
2. 打开文件管理器
3. 点击 APK 文件安装

### 注意
首次安装可能需要:
- 开启"安装未知应用"权限
- 允许来自此来源的应用
