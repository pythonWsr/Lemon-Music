package com.vkbivp;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONObject;

/**
 * 登录 / 注册 —— 邮箱 + 验证码（无密码）。
 * 验证码由后端发送；当前阶段后端会直接把验证码打印到日志里。
 */
public class LoginRegisterActivity extends AppCompatActivity {

    private TextInputLayout tilEmail, tilCode;
    private MaterialButton btnLogin, btnRegister, btnSendCode;
    private SharedPreferences loginPrefs;
    private CountDownTimer countDown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login_register);

        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(ThemeUtils.color(this, R.color.window_background));
        if (ThemeUtils.isNight(this)) {
            window.getDecorView().setSystemUiVisibility(0);
        } else {
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }

        tilEmail = findViewById(R.id.til_email);
        tilCode = findViewById(R.id.til_code);
        btnLogin = findViewById(R.id.btn_login);
        btnRegister = findViewById(R.id.btn_register);
        btnSendCode = findViewById(R.id.btn_send_code);

        loginPrefs = getSharedPreferences(UserSession.PREFS, MODE_PRIVATE);

        TextView hint = findViewById(R.id.tv_server_hint);
        hint.setText("服务器：" + ApiClient.BASE_URL);

        String lastEmail = loginPrefs.getString("email", "");
        if (!lastEmail.isEmpty() && tilEmail.getEditText() != null) {
            tilEmail.getEditText().setText(lastEmail);
        }

        btnSendCode.setOnClickListener(v -> sendCode());
        btnLogin.setOnClickListener(v -> submit(false));
        btnRegister.setOnClickListener(v -> submit(true));
    }

    // ---------------- 发送验证码 ----------------
    private void sendCode() {
        String email = text(tilEmail);
        if (!isEmail(email)) {
            toast("请输入正确的邮箱");
            return;
        }
        setSending(true);
        JSONObject body = new JSONObject();
        try { body.put("email", email); body.put("purpose", "login"); } catch (Exception ignored) {}
        ApiClient.postAsync("/api/send-code", body, new ApiClient.Callback() {
            @Override public void onSuccess(JSONObject data) {
                setSending(false);
                startCountdown();
                toast("验证码已发送（本地调试：请看后端日志）");
            }
            @Override public void onError(String msg) {
                // 邮箱还没注册 → 自动改发注册验证码
                if (msg != null && msg.contains("还未注册")) {
                    JSONObject b2 = new JSONObject();
                    try { b2.put("email", email); b2.put("purpose", "register"); } catch (Exception ignored) {}
                    ApiClient.postAsync("/api/send-code", b2, new ApiClient.Callback() {
                        @Override public void onSuccess(JSONObject data) {
                            setSending(false);
                            startCountdown();
                            toast("该邮箱未注册，已发送注册验证码，请点「注册新账号」");
                        }
                        @Override public void onError(String m2) {
                            setSending(false);
                            toast(m2);
                        }
                    });
                } else {
                    setSending(false);
                    toast(msg);
                }
            }
        });
    }

    private void startCountdown() {
        if (countDown != null) countDown.cancel();
        countDown = new CountDownTimer(60000, 1000) {
            @Override public void onTick(long ms) {
                btnSendCode.setEnabled(false);
                btnSendCode.setText((ms / 1000) + "s 后重发");
            }
            @Override public void onFinish() {
                btnSendCode.setEnabled(true);
                btnSendCode.setText("发送验证码");
            }
        }.start();
    }

    // ---------------- 登录 / 注册 ----------------
    private void submit(boolean isRegister) {
        String email = text(tilEmail);
        String code = text(tilCode);
        if (!isEmail(email)) {
            toast("请输入正确的邮箱");
            return;
        }
        if (code.isEmpty()) {
            toast("请输入验证码");
            return;
        }

        setLoading(true);
        JSONObject body = new JSONObject();
        try {
            body.put("email", email);
            body.put("code", code);
        } catch (Exception ignored) {}

        String path = isRegister ? "/api/register" : "/api/login";
        ApiClient.postAsync(path, body, new ApiClient.Callback() {
            @Override public void onSuccess(JSONObject data) {
                setLoading(false);
                UserSession.save(LoginRegisterActivity.this, data);
                loginPrefs.edit().putString("email", email).apply();
                toast(isRegister ? "注册成功" : "登录成功");
                finish();
            }
            @Override public void onError(String msg) {
                setLoading(false);
                toast(msg);
            }
        });
    }

    private void setSending(boolean sending) {
        btnSendCode.setEnabled(!sending);
        btnSendCode.setText(sending ? "发送中…" : "发送验证码");
    }

    private void setLoading(boolean loading) {
        btnLogin.setEnabled(!loading);
        btnRegister.setEnabled(!loading);
        btnLogin.setText(loading ? "请稍候…" : "登录");
    }

    private boolean isEmail(String s) {
        return s != null && s.matches("^[\\w.+-]+@[\\w-]+\\.[\\w.-]+$");
    }

    private String text(TextInputLayout til) {
        return til.getEditText() != null ? til.getEditText().getText().toString().trim() : "";
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        if (countDown != null) countDown.cancel();
        super.onDestroy();
    }
}
