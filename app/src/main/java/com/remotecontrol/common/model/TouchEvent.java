package com.remotecontrol.common.model;

/**
 * 触摸事件数据
 */
public class TouchEvent {
    public int action;     // 动作 (0=down, 1=up, 2=move)
    public float x;       // X坐标
    public float y;       // Y坐标
    public int pressure;  // 压力 (0-255)

    public TouchEvent() {}

    public TouchEvent(int action, float x, float y) {
        this.action = action;
        this.x = x;
        this.y = y;
        this.pressure = 255;
    }

    public TouchEvent(int action, float x, float y, int pressure) {
        this.action = action;
        this.x = x;
        this.y = y;
        this.pressure = pressure;
    }
}
