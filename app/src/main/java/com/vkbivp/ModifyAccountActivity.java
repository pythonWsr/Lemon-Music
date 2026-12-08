package com.vkbivp;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

public class ModifyAccountActivity extends AppCompatActivity {

    private TextInputLayout tilUsername, tilPassword;
    private SharedPreferences loginPrefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_modify_account);

        tilUsername = findViewById(R.id.til_username);
        tilPassword = findViewById(R.id.til_password);
        MaterialButton btnSave = findViewById(R.id.btn_save);
        MaterialButton btnLogout = findViewById(R.id.btn_logout);

        loginPrefs = getSharedPreferences("login_data", MODE_PRIVATE);

        // 预填当前账号信息
        String currentUsername = loginPrefs.getString("username", "");
        String currentPassword = loginPrefs.getString("password", "");
        if (tilUsername.getEditText() != null) tilUsername.getEditText().setText(currentUsername);
        if (tilPassword.getEditText() != null) tilPassword.getEditText().setText(currentPassword);

        // 保存修改
        btnSave.setOnClickListener(v -> {
            String newUsername = tilUsername.getEditText().getText().toString().trim();
            String newPassword = tilPassword.getEditText().getText().toString().trim();

            // 密码不能为空
            if (newPassword.isEmpty()) {
                Toast.makeText(this, "请输入密码", Toast.LENGTH_SHORT).show();
                return;
            }

            // 密码不能仅包含特殊符号
            if (!ProfanityFilter.isPasswordValid(newPassword)) {
                Toast.makeText(this, "密码不能仅包含特殊符号", Toast.LENGTH_SHORT).show();
                return;
            }

            // 用户名违禁词检测
            if (ProfanityFilter.containsProfanity(newUsername)) {
                String filtered = ProfanityFilter.filter(newUsername);
                tilUsername.getEditText().setText(filtered);
                Toast.makeText(this, "用户名包含违规词，已自动过滤", Toast.LENGTH_LONG).show();
                return;
            }

            if (newUsername.isEmpty()) {
                Toast.makeText(this, "用户名不能为空", Toast.LENGTH_SHORT).show();
                return;
            }

            loginPrefs.edit()
                    .putString("username", newUsername)
                    .putString("password", newPassword)
                    .apply();
            Toast.makeText(this, "账号信息已更新", Toast.LENGTH_SHORT).show();
        });

        // 退出登录
        btnLogout.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("退出登录")
                    .setMessage("确定要退出当前账号吗？")
                    .setPositiveButton("退出", (dialog, which) -> {
                        loginPrefs.edit().clear().apply();
                        Toast.makeText(this, "已退出登录", Toast.LENGTH_SHORT).show();
                        finish(); // 返回设置页面
                    })
                    .setNegativeButton("取消", null)
                    .show();
        });

        LiquidUi.upgradeButtons(findViewById(android.R.id.content));
    }
}