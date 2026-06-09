package com.remotecontrol.common.model;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

/**
 * 控制消息
 */
public class ControlMessage {
    public String type;           // 消息类型
    public String deviceId;      // 设备ID
    public long timestamp;       // 时间戳
    public JsonObject data;      // 消息数据

    private static final Gson gson = new Gson();

    public ControlMessage() {}

    public ControlMessage(String type) {
        this.type = type;
        this.timestamp = System.currentTimeMillis();
        this.data = new JsonObject();
    }

    public ControlMessage(String type, JsonObject data) {
        this.type = type;
        this.timestamp = System.currentTimeMillis();
        this.data = data;
    }

    public String toJson() {
        return gson.toJson(this);
    }

    public static ControlMessage fromJson(String json) {
        return gson.fromJson(json, ControlMessage.class);
    }

    public static ControlMessage create(String type) {
        return new ControlMessage(type);
    }

    public static ControlMessage create(String type, JsonObject data) {
        return new ControlMessage(type, data);
    }

    public <T> T getData(Class<T> clazz) {
        return gson.fromJson(data, clazz);
    }
}
