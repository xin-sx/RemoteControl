package com.remotecontrol.controller;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.gson.JsonObject;
import com.remotecontrol.R;
import com.remotecontrol.common.model.ControlMessage;
import com.remotecontrol.common.model.MessageType;
import com.remotecontrol.common.model.TouchEvent;
import com.remotecontrol.common.service.WebSocketClientWrapper;
import com.remotecontrol.common.utils.DeviceUtils;

import org.java_websocket.handshake.ServerHandshake;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.net.URI;
import java.nio.ByteBuffer;

/**
 * 控制端 Activity
 */
public class ControllerActivity extends AppCompatActivity {

    private static final String TAG = "ControllerActivity";

    private TextInputEditText ipInput;
    private TextInputEditText portInput;
    private MaterialButton connectBtn;
    private TextView statusText;
    private FrameLayout screenContainer;
    private ImageView screenView;

    private WebSocketClientWrapper webSocketClient;
    private boolean isConnected = false;

    private Handler mainHandler = new Handler(Looper.getMainLooper());

    // 屏幕信息
    private int remoteScreenWidth = 0;
    private int remoteScreenHeight = 0;
    private float remoteScreenDensity = 1.0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_controller);

        initViews();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        disconnect();
    }

    private void initViews() {
        ipInput = findViewById(R.id.ipInput);
        portInput = findViewById(R.id.portInput);
        connectBtn = findViewById(R.id.connectBtn);
        statusText = findViewById(R.id.statusText);
        screenContainer = findViewById(R.id.screenContainer);
        screenView = findViewById(R.id.screenView);

        connectBtn.setOnClickListener(v -> {
            if (isConnected) {
                disconnect();
            } else {
                connect();
            }
        });

        // 设置触摸监听
        screenView.setOnTouchListener((v, event) -> {
            if (!isConnected) return false;

            float x = event.getX();
            float y = event.getY();

            // 转换为远程屏幕坐标
            float remoteX = x * remoteScreenWidth / screenView.getWidth();
            float remoteY = y * remoteScreenHeight / screenView.getHeight();

            TouchEvent touchEvent = new TouchEvent();
            touchEvent.action = (int) event.getAction();
            touchEvent.x = remoteX;
            touchEvent.y = remoteY;
            touchEvent.pressure = 255;

            sendTouchEvent(touchEvent);

            return true;
        });
    }

    private void connect() {
        String ip = ipInput.getText().toString().trim();
        String portStr = portInput.getText().toString().trim();

        if (ip.isEmpty() || portStr.isEmpty()) {
            Toast.makeText(this, "请输入IP地址和端口", Toast.LENGTH_SHORT).show();
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portStr);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "端口格式错误", Toast.LENGTH_SHORT).show();
            return;
        }

        String serverUri = "ws://" + ip + ":" + port;
        Log.d(TAG, "Connecting to: " + serverUri);

        statusText.setText(R.string.connecting);
        connectBtn.setEnabled(false);

        try {
            webSocketClient = new WebSocketClientWrapper(new URI(serverUri)) {

                @Override
                public void onConnected() {
                    mainHandler.post(() -> {
                        isConnected = true;
                        statusText.setText(R.string.connected);
                        statusText.setTextColor(getColor(R.color.green));
                        connectBtn.setText(R.string.disconnect);
                        connectBtn.setEnabled(true);
                        screenContainer.setVisibility(View.VISIBLE);

                        // 发送连接请求
                        sendConnectRequest();
                    });
                }

                @Override
                public void onDisconnected(int code, String reason) {
                    mainHandler.post(() -> {
                        isConnected = false;
                        statusText.setText(R.string.connection_failed);
                        statusText.setTextColor(getColor(R.color.red));
                        connectBtn.setText(R.string.connect);
                        connectBtn.setEnabled(true);
                        screenContainer.setVisibility(View.GONE);
                    });
                }

                @Override
                public void onMessageReceived(ControlMessage message) {
                    handleMessage(message);
                }

                @Override
                public void onBinaryMessage(ByteBuffer buffer) {
                    handleScreenFrame(buffer);
                }

                @Override
                public void onErrorOccurred(Exception ex) {
                    mainHandler.post(() -> {
                        isConnected = false;
                        statusText.setText("连接错误: " + ex.getMessage());
                        statusText.setTextColor(getColor(R.color.red));
                        connectBtn.setText(R.string.connect);
                        connectBtn.setEnabled(true);
                        screenContainer.setVisibility(View.GONE);
                    });
                }
            };

            webSocketClient.connect();

        } catch (Exception e) {
            Toast.makeText(this, "连接失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            statusText.setText(R.string.connection_failed);
            statusText.setTextColor(getColor(R.color.red));
            connectBtn.setEnabled(true);
        }
    }

    private void disconnect() {
        if (webSocketClient != null) {
            webSocketClient.close();
            webSocketClient = null;
        }
        isConnected = false;
        statusText.setText(R.string.service_stopped);
        statusText.setTextColor(getColor(R.color.red));
        connectBtn.setText(R.string.connect);
        screenContainer.setVisibility(View.GONE);
    }

    private void sendConnectRequest() {
        JsonObject data = new JsonObject();
        data.addProperty("deviceId", DeviceUtils.getDeviceId());
        data.addProperty("deviceInfo", DeviceUtils.getDeviceModel());
        data.addProperty("androidVersion", DeviceUtils.getAndroidVersion());

        ControlMessage message = ControlMessage.create(MessageType.CONNECT_REQUEST, data);
        message.deviceId = DeviceUtils.getDeviceId();
        webSocketClient.sendMessage(message);
    }

    private void handleMessage(ControlMessage message) {
        String type = message.type;

        mainHandler.post(() -> {
            switch (type) {
                case MessageType.CONNECT_RESPONSE:
                    handleConnectResponse(message);
                    break;

                case MessageType.HEARTBEAT:
                    // 发送心跳响应
                    webSocketClient.sendJson(MessageType.HEARTBEAT, new JsonObject());
                    break;

                case MessageType.AUTH_REQUEST:
                    Toast.makeText(ControllerActivity.this,
                            "需要被控端授权", Toast.LENGTH_SHORT).show();
                    break;

                default:
                    Log.d(TAG, "Unknown message type: " + type);
            }
        });
    }

    private void handleConnectResponse(ControlMessage message) {
        JsonObject data = message.data;
        if (data == null) {
            Toast.makeText(this, "连接响应格式错误", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean authorized = data.has("authorized") && data.get("authorized").getAsBoolean();

        if (authorized) {
            // 获取远程屏幕信息
            if (data.has("screenWidth")) {
                remoteScreenWidth = data.get("screenWidth").getAsInt();
            }
            if (data.has("screenHeight")) {
                remoteScreenHeight = data.get("screenHeight").getAsInt();
            }
            if (data.has("screenDensity")) {
                remoteScreenDensity = data.get("screenDensity").getAsInt();
            }

            Log.d(TAG, "Connected. Remote screen: " + remoteScreenWidth + "x" + remoteScreenHeight);

            // 开始定期发送心跳
            startHeartbeat();

            Toast.makeText(this, "连接成功，开始接收屏幕", Toast.LENGTH_SHORT).show();

        } else {
            String reason = data.has("reason") ? data.get("reason").getAsString() : "未知原因";
            Toast.makeText(this, "连接被拒绝: " + reason, Toast.LENGTH_SHORT).show();
            disconnect();
        }
    }

    private void handleScreenFrame(ByteBuffer buffer) {
        try {
            // 读取帧长度
            buffer.order(java.nio.ByteOrder.BIG_ENDIAN);
            int frameLength = buffer.getInt();

            if (frameLength <= 0 || frameLength > 10 * 1024 * 1024) {
                // 帧数据过大或无效
                return;
            }

            // 读取帧数据
            byte[] frameData = new byte[frameLength];
            buffer.get(frameData);

            // 解码为 Bitmap
            Bitmap bitmap = BitmapFactory.decodeByteArray(frameData, 0, frameData.length);
            if (bitmap != null) {
                mainHandler.post(() -> {
                    screenView.setImageBitmap(bitmap);
                });
            }

        } catch (Exception e) {
            Log.e(TAG, "Failed to handle screen frame", e);
        }
    }

    private void sendTouchEvent(TouchEvent event) {
        JsonObject data = new JsonObject();
        data.addProperty("action", event.action);
        data.addProperty("x", event.x);
        data.addProperty("y", event.y);
        data.addProperty("pressure", event.pressure);

        ControlMessage message = ControlMessage.create(MessageType.CONTROL_TOUCH, data);
        message.deviceId = DeviceUtils.getDeviceId();
        webSocketClient.sendMessage(message);
    }

    private void startHeartbeat() {
        new Thread(() -> {
            while (isConnected && webSocketClient != null && webSocketClient.isOpen()) {
                try {
                    JsonObject data = new JsonObject();
                    data.addProperty("timestamp", System.currentTimeMillis());
                    webSocketClient.sendJson(MessageType.HEARTBEAT, data);
                    Thread.sleep(5000); // 每5秒发送一次心跳
                } catch (InterruptedException e) {
                    break;
                }
            }
        }).start();
    }
}
