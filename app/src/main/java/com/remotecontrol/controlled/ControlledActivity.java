package com.remotecontrol.controlled;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.remotecontrol.R;
import com.remotecontrol.common.service.AuthorizationManager;

/**
 * 被控端 Activity
 */
public class ControlledActivity extends AppCompatActivity {

    private static final String TAG = "ControlledActivity";
    private static final int DEFAULT_PORT = 8888;
    private static final int PERMISSION_REQUEST_CODE = 1001;

    private MaterialCardView infoCard;
    private TextView statusText;
    private TextView ipText;
    private TextView portText;
    private MaterialButton startBtn;
    private MaterialButton copyIpBtn;

    private ControlledService controlledService;
    private boolean isServiceBound = false;
    private Intent serviceIntent;

    // 授权回调相关
    private String pendingDeviceId = null;
    private String pendingDeviceInfo = null;

    // 屏幕捕获权限
    private ActivityResultLauncher<Intent> screenCaptureLauncher;

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            ControlledService.LocalBinder binder = (ControlledService.LocalBinder) service;
            controlledService = binder.getService();
            isServiceBound = true;

            controlledService.setCallback(new ControlledService.ServiceCallback() {
                @Override
                public void onStatusChanged(boolean running, String ip, int port) {
                    runOnUiThread(() -> updateStatus(running, ip, port));
                }

                @Override
                public void onAuthorizationRequest(String deviceId, String deviceInfo) {
                    runOnUiThread(() -> showAuthorizationDialog(deviceId, deviceInfo));
                }

                @Override
                public void onConnectionChanged(int clientCount) {
                    Log.d(TAG, "Client count: " + clientCount);
                }
            });
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            isServiceBound = false;
            controlledService = null;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_controlled);

        initViews();
        initLauncher();
        checkPermissions();

        // 绑定服务
        serviceIntent = new Intent(this, ControlledService.class);
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isServiceBound) {
            controlledService.setCallback(null);
            unbindService(serviceConnection);
            isServiceBound = false;
        }
    }

    private void initViews() {
        infoCard = findViewById(R.id.infoCard);
        statusText = findViewById(R.id.statusText);
        ipText = findViewById(R.id.ipText);
        portText = findViewById(R.id.portText);
        startBtn = findViewById(R.id.startBtn);
        copyIpBtn = findViewById(R.id.copyIpBtn);

        startBtn.setOnClickListener(v -> toggleService());
        copyIpBtn.setOnClickListener(v -> copyConnectionInfo());
    }

    private void initLauncher() {
        screenCaptureLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        // 权限被授予，开始屏幕捕获
                        if (controlledService != null) {
                            controlledService.startScreenCapture(
                                    result.getData(), result.getResultCode());
                        }
                    }
                }
        );
    }

    private void checkPermissions() {
        // 检查 SYSTEM_ALERT_WINDOW 权限
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission();
        }
    }

    private void requestOverlayPermission() {
        Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        startActivity(intent);
    }

    private void toggleService() {
        if (controlledService == null) {
            Toast.makeText(this, "服务未就绪", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "需要悬浮窗权限", Toast.LENGTH_SHORT).show();
            requestOverlayPermission();
            return;
        }

        if (controlledService.isRunning()) {
            // 停止服务
            controlledService.stopServer();
            stopService(serviceIntent);
            startBtn.setText(R.string.start_service);
        } else {
            // 启动服务
            startService(serviceIntent);
            controlledService.startServer(DEFAULT_PORT);
            startBtn.setText(R.string.stop_service);

            // 请求屏幕捕获权限
            requestScreenCapturePermission();
        }
    }

    private void requestScreenCapturePermission() {
        ControlledService tempService = controlledService; // 保存引用
        if (tempService == null) return;

        // 创建虚拟服务来请求权限
        Intent intent = new Intent(this, ControlledService.class);
        startService(intent);

        // 使用 MediaProjectionManager 请求权限
        android.media.projection.MediaProjectionManager manager =
                (android.media.projection.MediaProjectionManager)
                        getSystemService(Context.MEDIA_PROJECTION_SERVICE);

        Intent captureIntent = manager.createScreenCaptureIntent();

        // 显示说明对话框
        new AlertDialog.Builder(this)
                .setTitle("屏幕捕获权限")
                .setMessage("为了实现屏幕共享功能，需要获取屏幕捕获权限。请点击\"开始录制\"按钮选择本应用。")
                .setPositiveButton("继续", (dialog, which) -> {
                    screenCaptureLauncher.launch(captureIntent);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void updateStatus(boolean running, String ip, int port) {
        if (running) {
            statusText.setText(R.string.service_running);
            statusText.setTextColor(ContextCompat.getColor(this, R.color.green));
            ipText.setText(ip);
            portText.setText(String.valueOf(port));
            startBtn.setText(R.string.stop_service);
        } else {
            statusText.setText(R.string.service_stopped);
            statusText.setTextColor(ContextCompat.getColor(this, R.color.red));
            ipText.setText("---");
            portText.setText("---");
            startBtn.setText(R.string.start_service);
        }
    }

    private void showAuthorizationDialog(String deviceId, String deviceInfo) {
        pendingDeviceId = deviceId;
        pendingDeviceInfo = deviceInfo;

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_authorize, null);
        TextView deviceText = dialogView.findViewById(R.id.controlIpText);
        CheckBox rememberCheck = dialogView.findViewById(R.id.rememberCheck);

        deviceText.setText("设备ID: " + deviceId + "\n设备信息: " + deviceInfo);

        new AlertDialog.Builder(this)
                .setTitle(R.string.authorize_request)
                .setView(dialogView)
                .setPositiveButton(R.string.authorize_allow, (dialog, which) -> {
                    boolean remember = rememberCheck.isChecked();
                    handleAuthorizationResult(true, remember);
                })
                .setNegativeButton(R.string.authorize_deny, (dialog, which) -> {
                    handleAuthorizationResult(false, false);
                })
                .setCancelable(false)
                .show();
    }

    private void handleAuthorizationResult(boolean authorized, boolean remember) {
        if (controlledService != null) {
            controlledService.onAuthorizationResult(pendingDeviceId, authorized, remember);
        }

        if (authorized && !controlledService.isCapturing()) {
            // 需要开始屏幕捕获
            requestScreenCapturePermission();
        }

        pendingDeviceId = null;
        pendingDeviceInfo = null;
    }

    private void copyConnectionInfo() {
        if (controlledService == null) {
            Toast.makeText(this, "服务未启动", Toast.LENGTH_SHORT).show();
            return;
        }

        String ip = controlledService.getLocalIp();
        int port = controlledService.getServerPort();
        String info = ip + ":" + port;

        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("RemoteControl", info);
        clipboard.setPrimaryClip(clip);

        Toast.makeText(this, "已复制连接信息", Toast.LENGTH_SHORT).show();
    }
}
