package com.remotecontrol.controlled;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Surface;
import android.view.WindowManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.google.gson.JsonObject;
import com.remotecontrol.common.model.ControlMessage;
import com.remotecontrol.common.model.MessageType;
import com.remotecontrol.common.model.ScreenInfo;
import com.remotecontrol.common.model.TouchEvent;
import com.remotecontrol.common.service.AuthorizationManager;
import com.remotecontrol.common.service.WebSocketServerWrapper;
import com.remotecontrol.common.utils.DeviceUtils;
import com.remotecontrol.common.utils.NetworkUtils;

import org.java_websocket.WebSocket;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 被控端服务
 * 负责屏幕捕获、WebSocket通信和控制指令执行
 */
public class ControlledService extends Service {

    private static final String TAG = "ControlledService";
    private static final String CHANNEL_ID = "RemoteControlChannel";
    private static final int NOTIFICATION_ID = 1001;

    private static final int DEFAULT_PORT = 8888;
    private static final int SCREEN_CAPTURE_FPS = 30;
    private static final int SCREEN_QUALITY = 80;

    // 回调接口
    public interface ServiceCallback {
        void onStatusChanged(boolean running, String ip, int port);
        void onAuthorizationRequest(String deviceId, String deviceInfo);
        void onConnectionChanged(int clientCount);
    }

    private final IBinder binder = new LocalBinder();
    private ServiceCallback callback;

    // WebSocket服务
    private WebSocketServerWrapper webSocketServer;
    private int serverPort = DEFAULT_PORT;

    // 授权管理
    private AuthorizationManager authManager;

    // 屏幕捕获
    private MediaProjectionManager projectionManager;
    private MediaProjection mediaProjection;
    private ImageReader imageReader;
    private VirtualDisplay virtualDisplay;
    private ScreenCaptureThread captureThread;
    private final AtomicBoolean isCapturing = new AtomicBoolean(false);

    // 执行器
    private ExecutorService executor = Executors.newCachedThreadPool();
    private Handler mainHandler = new Handler(Looper.getMainLooper());

    // 当前连接的客户端
    private WebSocket currentClient = null;
    private String currentClientId = null;

    // 屏幕信息
    private int screenWidth;
    private int screenHeight;
    private int screenDensity;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Service created");

        authManager = new AuthorizationManager(this);
        projectionManager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);

        // 获取屏幕信息
        WindowManager windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(metrics);
        screenWidth = metrics.widthPixels;
        screenHeight = metrics.heightPixels;
        screenDensity = metrics.densityDpi;

        createNotificationChannel();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "Service started");
        startForeground(NOTIFICATION_ID, createNotification());
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopAll();
        Log.d(TAG, "Service destroyed");
    }

    public void setCallback(ServiceCallback callback) {
        this.callback = callback;
    }

    /**
     * 启动服务
     */
    public void startServer(int port) {
        this.serverPort = port;
        executor.execute(() -> {
            try {
                // 创建并启动WebSocket服务器
                webSocketServer = new WebSocketServerWrapper(serverPort) {
                    @Override
                    public void onClientConnected(WebSocket conn, org.java_websocket.handshake.ClientHandshake handshake) {
                        mainHandler.post(() -> {
                            if (callback != null) {
                                callback.onConnectionChanged(getClientCount());
                            }
                        });
                    }

                    @Override
                    public void onClientDisconnected(WebSocket conn, int code, String reason) {
                        if (conn == currentClient) {
                            currentClient = null;
                            currentClientId = null;
                        }
                        mainHandler.post(() -> {
                            if (callback != null) {
                                callback.onConnectionChanged(getClientCount());
                            }
                        });
                    }

                    @Override
                    public void onMessageReceived(WebSocket conn, ControlMessage message) {
                        handleMessage(conn, message);
                    }

                    @Override
                    public void onBinaryMessageReceived(WebSocket conn, ByteBuffer buffer) {
                        // 不处理二进制消息
                    }

                    @Override
                    public void onErrorOccurred(WebSocket conn, Exception ex) {
                        Log.e(TAG, "WebSocket error", ex);
                    }
                };

                webSocketServer.start();

                String localIp = NetworkUtils.getLocalIpAddress(this);
                mainHandler.post(() -> {
                    if (callback != null) {
                        callback.onStatusChanged(true, localIp, serverPort);
                    }
                });

                Log.d(TAG, "Server started on port " + serverPort);

            } catch (Exception e) {
                Log.e(TAG, "Failed to start server", e);
            }
        });
    }

    /**
     * 停止服务
     */
    public void stopServer() {
        executor.execute(() -> {
            stopScreenCapture();
            if (webSocketServer != null) {
                webSocketServer.stop();
                webSocketServer = null;
            }
            mainHandler.post(() -> {
                if (callback != null) {
                    callback.onStatusChanged(false, "", 0);
                }
            });
        });
    }

    /**
     * 开始屏幕捕获
     */
    public void startScreenCapture(Intent projectionData, int resultCode) {
        if (isCapturing.get()) {
            return;
        }

        executor.execute(() -> {
            try {
                mediaProjection = projectionManager.getMediaProjection(resultCode, projectionData);

                if (mediaProjection == null) {
                    Log.e(TAG, "Failed to get media projection");
                    return;
                }

                imageReader = ImageReader.newInstance(
                        screenWidth, screenHeight, PixelFormat.RGBA_8888, 2);

                virtualDisplay = mediaProjection.createVirtualDisplay(
                        "RemoteControl",
                        screenWidth, screenHeight, screenDensity,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                        imageReader.getSurface(), null, null);

                isCapturing.set(true);

                // 启动屏幕捕获线程
                captureThread = new ScreenCaptureThread();
                captureThread.start();

                Log.d(TAG, "Screen capture started");

            } catch (Exception e) {
                Log.e(TAG, "Failed to start screen capture", e);
            }
        });
    }

    /**
     * 停止屏幕捕获
     */
    public void stopScreenCapture() {
        isCapturing.set(false);

        if (captureThread != null) {
            captureThread.stopCapture();
            captureThread = null;
        }

        if (virtualDisplay != null) {
            virtualDisplay.release();
            virtualDisplay = null;
        }

        if (imageReader != null) {
            imageReader.close();
            imageReader = null;
        }

        if (mediaProjection != null) {
            mediaProjection.stop();
            mediaProjection = null;
        }

        Log.d(TAG, "Screen capture stopped");
    }

    /**
     * 获取屏幕信息
     */
    public ScreenInfo getScreenInfo() {
        return new ScreenInfo(screenWidth, screenHeight, 0, screenDensity);
    }

    /**
     * 获取当前IP地址
     */
    public String getLocalIp() {
        return NetworkUtils.getLocalIpAddress(this);
    }

    /**
     * 获取服务端口
     */
    public int getServerPort() {
        return serverPort;
    }

    /**
     * 是否正在运行
     */
    public boolean isRunning() {
        return webSocketServer != null && webSocketServer.hasClients();
    }

    /**
     * 是否正在捕获屏幕
     */
    public boolean isCapturing() {
        return isCapturing.get();
    }

    /**
     * 获取授权管理器
     */
    public AuthorizationManager getAuthManager() {
        return authManager;
    }

    /**
     * 处理消息
     */
    private void handleMessage(WebSocket conn, ControlMessage message) {
        String type = message.type;

        switch (type) {
            case MessageType.CONNECT_REQUEST:
                handleConnectRequest(conn, message);
                break;

            case MessageType.DISCONNECT:
                handleDisconnect(conn);
                break;

            case MessageType.CONTROL_TOUCH:
                handleTouchControl(message);
                break;

            case MessageType.CONTROL_KEY:
                handleKeyControl(message);
                break;

            case MessageType.HEARTBEAT:
                // 心跳响应
                sendToClient(conn, MessageType.HEARTBEAT, new JsonObject());
                break;

            default:
                Log.w(TAG, "Unknown message type: " + type);
        }
    }

    /**
     * 处理连接请求
     */
    private void handleConnectRequest(WebSocket conn, ControlMessage message) {
        String deviceId = message.deviceId;
        JsonObject data = message.data;

        if (data == null) {
            data = new JsonObject();
        }

        String deviceInfo = data.has("deviceInfo") ?
                data.get("deviceInfo").getAsString() : "Unknown Device";

        // 检查是否已记住授权
        if (authManager.isDeviceAuthorized(deviceId)) {
            // 已授权，直接允许连接
            Log.d(TAG, "Device authorized: " + deviceId);
            currentClient = conn;
            currentClientId = deviceId;

            JsonObject responseData = new JsonObject();
            responseData.addProperty("authorized", true);
            responseData.addProperty("screenWidth", screenWidth);
            responseData.addProperty("screenHeight", screenHeight);
            responseData.addProperty("screenDensity", screenDensity);

            sendToClient(conn, MessageType.CONNECT_RESPONSE, responseData);

            // 开始屏幕捕获
            if (!isCapturing.get()) {
                // 需要先请求屏幕捕获权限
                mainHandler.post(() -> {
                    if (callback != null) {
                        callback.onAuthorizationRequest(deviceId, deviceInfo);
                    }
                });
            }

        } else {
            // 需要授权
            mainHandler.post(() -> {
                if (callback != null) {
                    callback.onAuthorizationRequest(deviceId, deviceInfo);
                }
            });
        }
    }

    /**
     * 授权请求响应
     */
    public void onAuthorizationResult(String deviceId, boolean authorized, boolean rememberAuth) {
        if (authorized) {
            // 授权成功
            if (rememberAuth) {
                authManager.addAuthorizedDevice(deviceId, "Remote Device");
            }

            if (currentClient != null && currentClient.isOpen()) {
                JsonObject responseData = new JsonObject();
                responseData.addProperty("authorized", true);
                responseData.addProperty("screenWidth", screenWidth);
                responseData.addProperty("screenHeight", screenHeight);
                responseData.addProperty("screenDensity", screenDensity);

                sendToClient(currentClient, MessageType.CONNECT_RESPONSE, responseData);
            }

        } else {
            // 授权失败
            if (currentClient != null && currentClient.isOpen()) {
                JsonObject responseData = new JsonObject();
                responseData.addProperty("authorized", false);
                responseData.addProperty("reason", "Authorization denied");
                sendToClient(currentClient, MessageType.CONNECT_RESPONSE, responseData);
                currentClient.close();
            }
        }

        currentClient = null;
        currentClientId = null;
    }

    /**
     * 处理断开连接
     */
    private void handleDisconnect(WebSocket conn) {
        if (conn == currentClient) {
            currentClient = null;
            currentClientId = null;
        }
    }

    /**
     * 处理触摸控制
     */
    private void handleTouchControl(ControlMessage message) {
        if (currentClient == null || message.data == null) {
            return;
        }

        try {
            TouchEvent event = message.getData(TouchEvent.class);

            // 使用 input 命令模拟触摸
            String inputCmd = String.format("input touchscreen tap %f %f", event.x, event.y);
            if (event.action == 1) {
                inputCmd = String.format("input touchscreen release %f %f", event.x, event.y);
            } else if (event.action == 2) {
                inputCmd = String.format("input touchscreen swipe %f %f %f %f", event.x, event.y, event.x, event.y);
            }

            Runtime.getRuntime().exec(inputCmd);

        } catch (IOException e) {
            Log.e(TAG, "Failed to execute touch command", e);
        }
    }

    /**
     * 处理按键控制
     */
    private void handleKeyControl(ControlMessage message) {
        if (currentClient == null || message.data == null) {
            return;
        }

        try {
            String keyCode = message.data.has("keyCode") ?
                    message.data.get("keyCode").getAsString() : "KEYCODE_HOME";

            String inputCmd = "input keyevent " + keyCode;
            Runtime.getRuntime().exec(inputCmd);

        } catch (IOException e) {
            Log.e(TAG, "Failed to execute key command", e);
        }
    }

    /**
     * 发送消息给客户端
     */
    private void sendToClient(WebSocket conn, String type, JsonObject data) {
        if (conn != null && conn.isOpen()) {
            ControlMessage message = ControlMessage.create(type, data);
            message.deviceId = DeviceUtils.getDeviceId();
            conn.send(message.toJson());
        }
    }

    /**
     * 屏幕捕获线程
     */
    private class ScreenCaptureThread extends Thread {
        private final AtomicBoolean running = new AtomicBoolean(true);

        public void stopCapture() {
            running.set(false);
            interrupt();
        }

        @Override
        public void run() {
            while (running.get() && isCapturing.get()) {
                try {
                    if (imageReader != null) {
                        android.media.Image image = imageReader.acquireLatestImage();
                        if (image != null) {
                            // 发送屏幕数据
                            sendScreenFrame(image);
                            image.close();
                        }
                    }

                    // 控制帧率
                    Thread.sleep(1000 / SCREEN_CAPTURE_FPS);

                } catch (Exception e) {
                    if (running.get()) {
                        Log.e(TAG, "Screen capture error", e);
                    }
                }
            }
        }

        private void sendScreenFrame(android.media.Image image) {
            if (currentClient == null || !currentClient.isOpen()) {
                return;
            }

            try {
                // 获取图像数据
                ByteBuffer buffer = image.getPlanes()[0].getBuffer();
                byte[] data = new byte[buffer.remaining()];
                buffer.get(data);

                // 压缩为JPEG
                Bitmap bitmap = Bitmap.createBitmap(
                        image.getWidth(), image.getHeight(), Bitmap.Config.ARGB_8888);
                bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(data));

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.JPEG, SCREEN_QUALITY, baos);
                byte[] compressedData = baos.toByteArray();
                bitmap.recycle();

                // 发送帧头 + 数据
                ByteBuffer sendBuffer = ByteBuffer.allocate(compressedData.length + 8);
                sendBuffer.putInt(compressedData.length);
                sendBuffer.put(compressedData);
                sendBuffer.flip();

                currentClient.send(sendBuffer);

            } catch (Exception e) {
                Log.e(TAG, "Failed to send screen frame", e);
            }
        }
    }

    /**
     * 停止所有服务
     */
    private void stopAll() {
        stopScreenCapture();
        if (webSocketServer != null) {
            webSocketServer.stop();
            webSocketServer = null;
        }
    }

    /**
     * 创建通知渠道
     */
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "远程控制服务", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("用于保持远程控制服务在后台运行");

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    /**
     * 创建通知
     */
    private Notification createNotification() {
        Intent notificationIntent = new Intent(this, ControlledActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.notification_title))
                .setContentText(getString(R.string.notification_content))
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    /**
     * Binder
     */
    public class LocalBinder extends Binder {
        public ControlledService getService() {
            return ControlledService.this;
        }
    }
}
