package com.remotecontrol.common.utils;

import android.os.Build;

/**
 * 设备信息工具类
 */
public class DeviceUtils {

    private static String deviceId;

    /**
     * 获取设备唯一标识
     */
    public static String getDeviceId() {
        if (deviceId == null) {
            deviceId = Build.SERIAL + "_" + Build.MODEL;
        }
        return deviceId;
    }

    /**
     * 获取设备型号
     */
    public static String getDeviceModel() {
        return Build.MODEL;
    }

    /**
     * 获取Android版本
     */
    public static int getAndroidVersion() {
        return Build.VERSION.SDK_INT;
    }

    /**
     * 获取Android版本名称
     */
    public static String getAndroidVersionName() {
        return Build.VERSION.RELEASE;
    }

    /**
     * 是否支持指定API级别
     */
    public static boolean supportsApi(int apiLevel) {
        return Build.VERSION.SDK_INT >= apiLevel;
    }
}
