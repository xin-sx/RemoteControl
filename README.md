# 远程控制应用

一个支持网络远程控制的 Android 应用，包含控制端和被控端。

## 功能特性

### 控制端
- 输入被控端 IP 和端口进行连接
- 实时查看被控端屏幕
- 触摸控制支持
- 心跳保活机制

### 被控端
- 开启服务等待控制端连接
- 显示当前 IP 地址和端口
- **用户授权机制**：每次连接需要用户确认
- **记住授权**：可选择记住授权设备，下次无需重复确认
- 屏幕捕获和共享

## 技术架构

### 核心组件
- **WebSocket**: 实现实时双向通信
- **MediaProjection API**: Android 10+ 屏幕捕获
- **Shell 命令**: 模拟触摸和按键事件

### 网络通信
- 使用 WebSocket 协议进行数据传输
- 支持屏幕帧二进制传输
- JSON 格式控制消息

## 项目结构

```
RemoteControl/
├── app/
│   ├── src/main/
│   │   ├── java/com/remotecontrol/
│   │   │   ├── common/           # 共用模块
│   │   │   │   ├── model/        # 数据模型
│   │   │   │   ├── service/      # WebSocket、授权管理
│   │   │   │   └── utils/        # 工具类
│   │   │   ├── controller/       # 控制端
│   │   │   └── controlled/       # 被控端
│   │   └── res/                  # 资源文件
│   └── build.gradle
├── build.gradle
├── settings.gradle
└── gradle.properties
```

## 构建说明

### 环境要求
- Android Studio Hedgehog (2023.1.1) 或更高版本
- JDK 17
- Android SDK 34 (API 34)
- 支持 Android 16 (API 36)

### 64 位支持
项目已配置支持以下 ABI：
- `arm64-v8a` (64位 ARM)
- `armeabi-v7a` (32位 ARM)
- `x86_64` (64位 x86)
- `x86` (32位 x86)

### 构建步骤

1. **使用 Android Studio 打开项目**
   ```
   打开 Android Studio -> File -> Open -> 选择 RemoteControl 文件夹
   ```

2. **同步 Gradle**
   ```
   Android Studio 会自动提示同步，点击 Sync Now
   ```

3. **构建 Debug APK**
   ```
   Build -> Build Bundle(s) / APK(s) -> Build APK(s)
   ```

4. **或使用命令行构建**
   ```bash
   # 进入项目目录
   cd RemoteControl

   # 同步依赖
   ./gradlew dependencies

   # 构建 Debug APK
   ./gradlew assembleDebug

   # 构建 Release APK (需要签名配置)
   ./gradlew assembleRelease
   ```

### 生成的文件

构建完成后，APK 文件位于：
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

按 ABI 分离的 APK:
- `app/build/outputs/apk/arm64-v8a/debug/app-arm64-v8a-debug.apk`
- `app/build/outputs/apk/x86_64/debug/app-x86_64-debug.apk`

## 安装说明

### 安装到设备

1. **通过 USB 安装**
   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

2. **直接传输安装**
   - 将 APK 文件传输到手机
   - 打开文件管理器
   - 点击 APK 文件进行安装

### 首次使用权限

首次启动被控端时，需要授权以下权限：
1. **悬浮窗权限** - 用于显示服务通知
2. **屏幕录制权限** - 用于捕获屏幕内容

## 使用说明

### 被控端设置

1. 打开应用，选择"被控端"
2. 点击"开启服务"
3. 首次使用会请求屏幕录制权限
4. 记录显示的 IP 地址和端口
5. 点击"复制连接信息"可快速复制

### 控制端连接

1. 打开应用，选择"控制端"
2. 输入被控端的 IP 地址
3. 输入端口号（默认 8888）
4. 点击"连接"

### 授权流程

1. **首次连接**：
   - 被控端会弹出授权对话框
   - 显示控制端设备信息
   - 可勾选"记住授权"方便下次使用
   - 点击"允许"开始控制

2. **已记住授权**：
   - 直接建立连接，无需再次确认

### 撤销授权

如需撤销已记住的授权：
1. 在被控端应用中
2. 进入设置（未来版本）
3. 找到"已授权设备"列表
4. 选择要撤销的设备

## ADB 网络连接

如需通过 ADB 远程调试：
```bash
# 启用 ADB 网络监听
adb tcpip 5555

# 连接到远程设备
adb connect <被控端IP>:5555

# 查看屏幕分辨率（用于配置）
adb -s <设备ID> shell wm size
```

## 注意事项

1. **网络安全**: 建议在可信网络环境下使用
2. **防火墙**: 确保目标设备端口未被防火墙阻止
3. **电池优化**: 被控端建议关闭电池优化以保持后台运行
4. **屏幕录制**: 部分设备可能需要额外的权限配置

## 技术限制

- 屏幕帧率受网络带宽限制
- 触摸坐标转换可能存在微小误差
- 部分设备的厂商定制系统可能影响兼容性

## 未来计划

- [ ] 支持剪贴板同步
- [ ] 添加文件传输功能
- [ ] 优化屏幕编码效率
- [ ] 支持多个控制端同时连接
- [ ] 授权设备管理界面

## License

MIT License
