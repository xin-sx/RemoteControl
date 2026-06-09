package com.remotecontrol;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.remotecontrol.controlled.ControlledActivity;
import com.remotecontrol.controller.ControllerActivity;

/**
 * 主 Activity - 选择启动控制端或被控端
 */
public class MainActivity extends AppCompatActivity {

    private Button controllerBtn;
    private Button controlledBtn;
    private TextView titleText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();

        // 检查启动参数
        String action = getIntent().getAction();
        if ("android.intent.action.MAIN".equals(action)) {
            // 正常启动，显示选择界面
        }
    }

    private void initViews() {
        titleText = findViewById(R.id.titleText);
        controllerBtn = findViewById(R.id.controllerBtn);
        controlledBtn = findViewById(R.id.controlledBtn);

        controllerBtn.setOnClickListener(v -> {
            Intent intent = new Intent(this, ControllerActivity.class);
            startActivity(intent);
        });

        controlledBtn.setOnClickListener(v -> {
            Intent intent = new Intent(this, ControlledActivity.class);
            startActivity(intent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 可以在这里检测服务状态
    }
}
