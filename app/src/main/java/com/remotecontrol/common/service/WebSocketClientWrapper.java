package com.remotecontrol.common.service;

import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.remotecontrol.common.model.ControlMessage;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import java.net.URI;
import java.nio.ByteBuffer;

/**
 * WebSocket 客户端封装
 */
public abstract class WebSocketClientWrapper extends WebSocketClient {

    private static final String TAG = "WebSocketClient";
    protected final Gson gson = new Gson();

    public WebSocketClientWrapper(URI serverUri) {
        super(serverUri);
    }

    @Override
    public void onOpen(ServerHandshake handshakedata) {
        Log.d(TAG, "WebSocket connected");
        onConnected();
    }

    @Override
    public void onMessage(String message) {
        Log.d(TAG, "Received message: " + message);
        try {
            ControlMessage msg = ControlMessage.fromJson(message);
            onMessageReceived(msg);
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse message", e);
        }
    }

    @Override
    public void onMessage(ByteBuffer buffer) {
        // 处理二进制数据（如屏幕帧）
        onBinaryMessage(buffer);
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        Log.d(TAG, "WebSocket closed: " + code + ", " + reason);
        onDisconnected(code, reason);
    }

    @Override
    public void onError(Exception ex) {
        Log.e(TAG, "WebSocket error", ex);
        onErrorOccurred(ex);
    }

    /**
     * 发送文本消息
     */
    public void sendMessage(ControlMessage message) {
        if (isOpen()) {
            send(message.toJson());
        }
    }

    /**
     * 发送JSON对象
     */
    public void sendJson(String type, JsonObject data) {
        ControlMessage message = ControlMessage.create(type, data);
        sendMessage(message);
    }

    // 回调方法
    public abstract void onConnected();
    public abstract void onDisconnected(int code, String reason);
    public abstract void onMessageReceived(ControlMessage message);
    public abstract void onBinaryMessage(ByteBuffer buffer);
    public abstract void onErrorOccurred(Exception ex);
}
