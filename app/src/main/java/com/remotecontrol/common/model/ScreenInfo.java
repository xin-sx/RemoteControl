package com.remotecontrol.common.model;

/**
 * 屏幕信息
 */
public class ScreenInfo {
    public int width;       // 屏幕宽度
    public int height;     // 屏幕高度
    public int rotation;   // 屏幕旋转角度
    public float density;  // 屏幕密度

    public ScreenInfo() {}

    public ScreenInfo(int width, int height, int rotation, float density) {
        this.width = width;
        this.height = height;
        this.rotation = rotation;
        this.density = density;
    }
}
