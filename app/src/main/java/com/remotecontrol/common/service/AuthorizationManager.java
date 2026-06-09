package com.remotecontrol.common.service;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 授权管理器
 * 管理记住授权功能
 */
public class AuthorizationManager {

    private static final String PREFS_NAME = "authorization_prefs";
    private static final String KEY_AUTHORIZED_DEVICES = "authorized_devices";
    private static final String KEY_DEVICE_PREFIX = "device_";

    private final SharedPreferences prefs;

    public AuthorizationManager(Context context) {
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * 添加授权设备
     */
    public void addAuthorizedDevice(String deviceId, String deviceInfo) {
        prefs.edit()
                .putString(KEY_DEVICE_PREFIX + deviceId, deviceInfo)
                .apply();
        updateAuthorizedDevicesList(deviceId, true);
    }

    /**
     * 移除授权设备
     */
    public void removeAuthorizedDevice(String deviceId) {
        prefs.edit()
                .remove(KEY_DEVICE_PREFIX + deviceId)
                .apply();
        updateAuthorizedDevicesList(deviceId, false);
    }

    /**
     * 检查设备是否已授权
     */
    public boolean isDeviceAuthorized(String deviceId) {
        return prefs.contains(KEY_DEVICE_PREFIX + deviceId);
    }

    /**
     * 获取已授权设备的信息
     */
    public String getAuthorizedDeviceInfo(String deviceId) {
        return prefs.getString(KEY_DEVICE_PREFIX + deviceId, null);
    }

    /**
     * 清除所有授权
     */
    public void clearAllAuthorizations() {
        SharedPreferences.Editor editor = prefs.edit();
        String[] deviceIds = getAuthorizedDeviceIds();
        for (String deviceId : deviceIds) {
            editor.remove(KEY_DEVICE_PREFIX + deviceId);
        }
        editor.putString(KEY_AUTHORIZED_DEVICES, "");
        editor.apply();
    }

    /**
     * 获取所有已授权的设备ID列表
     */
    public String[] getAuthorizedDeviceIds() {
        String devices = prefs.getString(KEY_AUTHORIZED_DEVICES, "");
        if (devices == null || devices.isEmpty()) {
            return new String[0];
        }
        return devices.split(",");
    }

    /**
     * 更新授权设备列表
     */
    private void updateAuthorizedDevicesList(String deviceId, boolean add) {
        String devices = prefs.getString(KEY_AUTHORIZED_DEVICES, "");
        String[] deviceArray = devices.isEmpty() ? new String[0] : devices.split(",");

        StringBuilder newDevices = new StringBuilder();
        for (String id : deviceArray) {
            if (!id.equals(deviceId) && !id.isEmpty()) {
                if (newDevices.length() > 0) {
                    newDevices.append(",");
                }
                newDevices.append(id);
            }
        }

        if (add) {
            if (newDevices.length() > 0) {
                newDevices.append(",");
            }
            newDevices.append(deviceId);
        }

        prefs.edit().putString(KEY_AUTHORIZED_DEVICES, newDevices.toString()).apply();
    }

    /**
     * 撤销单个设备的授权（下次连接需要重新授权）
     * 注意：这只是临时撤销，设备信息仍然保留在列表中
     */
    public void revokeAuthorization(String deviceId) {
        // 从授权列表中移除
        String devices = prefs.getString(KEY_AUTHORIZED_DEVICES, "");
        String[] deviceArray = devices.isEmpty() ? new String[0] : devices.split(",");
        StringBuilder newDevices = new StringBuilder();

        for (String id : deviceArray) {
            if (!id.equals(deviceId) && !id.isEmpty()) {
                if (newDevices.length() > 0) {
                    newDevices.append(",");
                }
                newDevices.append(id);
            }
        }

        prefs.edit().putString(KEY_AUTHORIZED_DEVICES, newDevices.toString()).apply();
    }
}
