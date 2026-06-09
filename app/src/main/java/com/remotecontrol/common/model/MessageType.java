package com.remotecontrol.common.model;

/**
 * 消息类型枚举
 */
public class MessageType {
    // 连接相关
    public static final String CONNECT_REQUEST = "connect_request";      // 连接请求
    public static final String CONNECT_RESPONSE = "connect_response";     // 连接响应
    public static final String DISCONNECT = "disconnect";                 // 断开连接

    // 屏幕相关
    public static final String SCREEN_FRAME = "screen_frame";             // 屏幕帧数据
    public static final String SCREEN_INFO = "screen_info";               // 屏幕信息

    // 控制相关
    public static final String CONTROL_TOUCH = "control_touch";           // 触摸控制
    public static final String CONTROL_KEY = "control_key";              // 按键控制
    public static final String CONTROL_TEXT = "control_text";            // 文本输入

    // 授权相关
    public static final String AUTH_REQUEST = "auth_request";           // 授权请求
    public static final String AUTH_RESPONSE = "auth_response";          // 授权响应

    // 心跳
    public static final String HEARTBEAT = "heartbeat";                  // 心跳包
}
