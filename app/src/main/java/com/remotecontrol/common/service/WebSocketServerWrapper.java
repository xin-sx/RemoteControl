package com.remotecontrol.common.service;

import android.content.Context;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.remotecontrol.common.model.ControlMessage;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * WebSocket 服务端封装
 */
public abstract class WebSocketServerWrapper extends WebSocketServer {

    private static final String TAG = "WebSocketServer";
    protected final Gson gson = new Gson();
    protected final CopyOnWriteArrayList<WebSocket> clients = new CopyOnWriteArrayList<>();

    public WebSocketServerWrapper(int port) {
        super(new InetSocketAddress(port));
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        clients.add(conn);
        Log.d(TAG, "Client connected: " + conn.getRemoteSocketAddress());
        onClientConnected(conn, handshake);
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        clients.remove(conn);
        Log.d(TAG, "Client disconnected: " + conn.getRemoteSocketAddress());
        onClientDisconnected(conn, code, reason);
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        Log.d(TAG, "Received from " + conn.getRemoteSocketAddress() + ": " + message);
        try {
            ControlMessage msg = ControlMessage.fromJson(message);
            onMessageReceived(conn, msg);
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse message", e);
        }
    }

    @Override
    public void onMessage(WebSocket conn, ByteBuffer buffer) {
        onBinaryMessageReceived(conn, buffer);
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        Log.e(TAG, "WebSocket error", ex);
        onErrorOccurred(conn, ex);
    }

    @Override
    public void onStart() {
        Log.d(TAG, "WebSocket server started on port: " + getPort());
    }

    /**
     * 广播消息给所有客户端
     */
    public void broadcast(ControlMessage message) {
        String json = message.toJson();
        for (WebSocket client : clients) {
            if (client.isOpen()) {
                client.send(json);
            }
        }
    }

    /**
     * 发送消息给指定客户端
     */
    public void sendToClient(WebSocket conn, ControlMessage message) {
        if (conn.isOpen()) {
            conn.send(message.toJson());
        }
    }

    /**
     * 发送二进制数据给指定客户端
     */
    public void sendBinaryToClient(WebSocket conn, byte[] data) {
        if (conn.isOpen()) {
            conn.send(data);
        }
    }

    /**
     * 发送二进制数据给指定客户端
     */
    public void sendBinaryToClient(WebSocket conn, ByteBuffer buffer) {
        if (conn.isOpen()) {
            conn.send(buffer);
        }
    }

    /**
     * 获取客户端数量
     */
    public int getClientCount() {
        return clients.size();
    }

    /**
     * 是否有客户端连接
     */
    public boolean hasClients() {
        return !clients.isEmpty();
    }

    // 回调方法
    public abstract void onClientConnected(WebSocket conn, ClientHandshake handshake);
    public abstract void onClientDisconnected(WebSocket conn, int code, String reason);
    public abstract void onMessageReceived(WebSocket conn, ControlMessage message);
    public abstract void onBinaryMessageReceived(WebSocket conn, ByteBuffer buffer);
    public abstract void onErrorOccurred(WebSocket conn, Exception ex);
}
