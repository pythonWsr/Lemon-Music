package com.vkbivp;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.app.Activity;
import android.widget.Toast;
import android.os.Environment;
import android.os.PowerManager;
import androidx.fragment.app.Fragment;   // 关键：解决 Fragment 无法识别
import android.content.Intent;         // 如果还没有
import android.net.Uri;
import android.provider.Settings;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputLayout;

public class OnboardingActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private SharedPreferences prefs;
    private SharedPreferences loginPrefs;

    // 权限状态标记
    private boolean storageGranted = false;
    private boolean overlayGranted = false;
    private boolean backgroundGranted = false;
    private boolean manageStorageGranted = false;

    // 权限页面的按钮引用（用于更新勾选状态）
    private Button btnStorage, btnOverlay;
    private Button btnBackground;
    private Button btnManage;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("app_settings", MODE_PRIVATE);
        loginPrefs = getSharedPreferences("login_data", MODE_PRIVATE);

        if (prefs.getBoolean("onboarding_complete", false)) {
            startHomeFragment();
            return;
        }

        setContentView(R.layout.activity_onboarding);
        viewPager = findViewById(R.id.viewPager);
        viewPager.setAdapter(new OnboardingAdapter(this));
        viewPager.setUserInputEnabled(false);
    }

    // ================= 页面导航（共4页） =================
    public void nextPage() {
        int current = viewPager.getCurrentItem();
        if (current < 3) {   // 最后一页索引为3（开发者介绍）
            viewPager.setCurrentItem(current + 1, true);
        } else {
            prefs.edit().putBoolean("onboarding_complete", true).apply();
            startHomeFragment();
        }
    }

    public void previousPage() {
        int current = viewPager.getCurrentItem();
        if (current > 0) {
            viewPager.setCurrentItem(current - 1, true);
        }
    }

    private void startHomeFragment() {
        startActivity(new Intent(this, HomeFragment.class));
        finish();
    }

    // ================= 权限请求 =================
    public void requestStoragePermission() {
    String permission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ?
            Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
    if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
        storageGranted = true;
        updatePermissionButtons();
        return;
    }
    ActivityCompat.requestPermissions(this, new String[]{permission}, 100);
}

    public void requestOverlayPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this)) {
        overlayGranted = true;
        updatePermissionButtons();
        return;
    }
    try {
        startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())), 101);
    } catch (Exception ignored) {}
}

    // 更新权限按钮为绿色勾
    public void updatePermissionButtons() {
    // --- 存储权限 ---
    if (btnStorage != null) {
        if (storageGranted) {
            btnStorage.setText("");
            btnStorage.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
            btnStorage.setCompoundDrawablesWithIntrinsicBounds(
                    R.drawable.ic_check_green, 0, 0, 0);
            btnStorage.setBackgroundColor(Color.TRANSPARENT);
            btnStorage.setOnClickListener(v ->
                    Toast.makeText(OnboardingActivity.this, "存储权限已授予", Toast.LENGTH_SHORT).show());
        }
    }

    // --- 悬浮窗权限 ---
    if (btnOverlay != null) {
        if (overlayGranted) {
            btnOverlay.setText("");
            btnOverlay.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
            btnOverlay.setCompoundDrawablesWithIntrinsicBounds(
                    R.drawable.ic_check_green, 0, 0, 0);
            btnOverlay.setBackgroundColor(Color.TRANSPARENT);
            btnOverlay.setOnClickListener(v ->
                    Toast.makeText(OnboardingActivity.this, "悬浮窗权限已授予", Toast.LENGTH_SHORT).show());
        }
    }

    // --- 后台权限（新增） ---
    if (btnBackground != null) {
        if (backgroundGranted) {
            btnBackground.setText("");
            btnBackground.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
            btnBackground.setCompoundDrawablesWithIntrinsicBounds(
                    R.drawable.ic_check_green, 0, 0, 0);
            btnBackground.setBackgroundColor(Color.TRANSPARENT);
            btnBackground.setOnClickListener(v ->
                    Toast.makeText(OnboardingActivity.this, "后台权限已授予", Toast.LENGTH_SHORT).show());
        }
    }

    // --- 管理所有文件权限（新增） ---
    if (btnManage != null) {
        if (manageStorageGranted) {
            btnManage.setText("");
            btnManage.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
            btnManage.setCompoundDrawablesWithIntrinsicBounds(
                    R.drawable.ic_check_green, 0, 0, 0);
            btnManage.setBackgroundColor(Color.TRANSPARENT);
            btnManage.setOnClickListener(v ->
                    Toast.makeText(OnboardingActivity.this, "管理所有文件权限已授予", Toast.LENGTH_SHORT).show());
        }
    }
}

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 101) {
            overlayGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this);
            updatePermissionButtons();
            if (overlayGranted) {
                Toast.makeText(this, "悬浮窗权限已授予", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "未授予悬浮窗权限", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 100 && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            storageGranted = true;
            updatePermissionButtons();
            Toast.makeText(this, "存储权限已授予", Toast.LENGTH_SHORT).show();
        }
    }
    
    public void requestBackgroundPermission() {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (!pm.isIgnoringBatteryOptimizations(getPackageName())) {
                startActivityForResult(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())), 102);
            } else {
                Toast.makeText(this, "后台运行权限已授予", Toast.LENGTH_SHORT).show();
            }
        }
    } catch (Exception e) { e.printStackTrace(); }
}

public void requestManageStoragePermission() {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())), 103);
            } else {
                Toast.makeText(this, "所有文件权限已授予", Toast.LENGTH_SHORT).show();
            }
        }
    } catch (Exception e) { e.printStackTrace(); }
}

    // ================= 登录保存 =================
    public void saveLogin(String username, String password, boolean remember) {
        loginPrefs.edit()
                .putString("username", username)
                .putString("password", password)
                .putBoolean("remember", remember)
                .apply();
    }

    // ================= ViewPager2 适配器 =================
    private class OnboardingAdapter extends androidx.viewpager2.adapter.FragmentStateAdapter {
        public OnboardingAdapter(@NonNull AppCompatActivity activity) {
            super(activity);
        }

        @NonNull
        @Override
        public androidx.fragment.app.Fragment createFragment(int position) {
            switch (position) {
                case 0: return new WelcomeFragment();
                case 1: return new PermissionFragment();
                case 2: return new LoginFragment();
                case 3: return new DeveloperFragment();   // 新增第四页
                default: return new WelcomeFragment();
            }
        }

        @Override
        public int getItemCount() { return 4; }   // 总共四页
    }

    // ================= Fragment 定义 =================
    public static class WelcomeFragment extends androidx.fragment.app.Fragment {
        @Nullable
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                                 @Nullable Bundle savedInstanceState) {
            View view = inflater.inflate(R.layout.fragment_welcome, container, false);
            FloatingActionButton fabNext = view.findViewById(R.id.fab_next);
            if (fabNext != null) {
                fabNext.setOnClickListener(v -> {
                    if (getActivity() instanceof OnboardingActivity) {
                        ((OnboardingActivity) getActivity()).nextPage();
                    }
                });
            }
            return view;
        }
    }

    // PermissionFragment 优化版（减少间接引用，加快绑定）
    public static class PermissionFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_permission, container, false);
        FloatingActionButton fabBack = view.findViewById(R.id.fab_back);
        FloatingActionButton fabNext = view.findViewById(R.id.fab_next);
        Button btnStorage = view.findViewById(R.id.btn_request_storage);
        Button btnOverlay = view.findViewById(R.id.btn_request_overlay);
        Button btnBackground = view.findViewById(R.id.btn_request_background);
        Button btnManage = view.findViewById(R.id.btn_request_manage_storage);

        if (fabBack != null) fabBack.setOnClickListener(v -> {
            if (getActivity() instanceof OnboardingActivity)
                ((OnboardingActivity) getActivity()).previousPage();
        });
        if (fabNext != null) fabNext.setOnClickListener(v -> {
            if (getActivity() instanceof OnboardingActivity)
                ((OnboardingActivity) getActivity()).nextPage();
        });

        if (getActivity() instanceof OnboardingActivity) {
            OnboardingActivity act = (OnboardingActivity) getActivity();
            act.btnStorage = btnStorage;
            act.btnOverlay = btnOverlay;

            if (btnStorage != null)
                btnStorage.setOnClickListener(v -> act.requestStoragePermission());
            if (btnOverlay != null)
                btnOverlay.setOnClickListener(v -> act.requestOverlayPermission());
            if (btnBackground != null)
                btnBackground.setOnClickListener(v -> act.requestBackgroundPermission());
            if (btnManage != null)
                btnManage.setOnClickListener(v -> act.requestManageStoragePermission());

            // 立即更新按钮状态（如果权限已授予，直接显示绿色勾）
            act.updatePermissionButtons();
        }
        return view;
    }
}

// 优化 requestStoragePermission 方法（增加快速检查）


// 优化 requestOverlayPermission 方法


// 在 onActivityResult 和 onRequestPermissionsResult 中确保更新（已存在，无需额外操作）

    public static class LoginFragment extends androidx.fragment.app.Fragment {
    private TextInputLayout tilUsername, tilPassword;
    private MaterialCheckBox cbRemember;
    private MaterialButton btnLogin;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_login, container, false);
        tilUsername = view.findViewById(R.id.til_username);
        tilPassword = view.findViewById(R.id.til_password);
        cbRemember = view.findViewById(R.id.cb_remember);
        btnLogin = view.findViewById(R.id.btn_login);
        FloatingActionButton fabBack = view.findViewById(R.id.fab_back);
        FloatingActionButton fabNext = view.findViewById(R.id.fab_next);

        OnboardingActivity activity = (OnboardingActivity) getActivity();
        if (activity != null) {
            if (fabBack != null) fabBack.setOnClickListener(v -> activity.previousPage());
            if (fabNext != null) fabNext.setOnClickListener(v -> activity.nextPage());

            btnLogin.setOnClickListener(v -> {
                String username = tilUsername.getEditText().getText().toString().trim();
                String password = tilPassword.getEditText().getText().toString().trim();

                // 1. 密码不能为空
                if (password.isEmpty()) {
                    Toast.makeText(getContext(), "请输入密码", Toast.LENGTH_SHORT).show();
                    return;
                }

                // 2. 密码不能仅包含特殊符号
                if (!ProfanityFilter.isPasswordValid(password)) {
                    Toast.makeText(getContext(), "密码不能仅包含特殊符号", Toast.LENGTH_SHORT).show();
                    return;
                }

                // 3. 用户名违禁词检测
                if (ProfanityFilter.containsProfanity(username)) {
                    // 清除违规词并重新设置到输入框
                    String filtered = ProfanityFilter.filter(username);
                    tilUsername.getEditText().setText(filtered);
                    Toast.makeText(getContext(), "用户名包含违规词，已自动过滤", Toast.LENGTH_LONG).show();
                    return;  // 不允许登录
                }

                if (username.isEmpty()) {
                    Toast.makeText(getContext(), "用户名不能为空", Toast.LENGTH_SHORT).show();
                    return;
                }

                activity.saveLogin(username, password, cbRemember.isChecked());
                activity.nextPage();
            });
        }
        return view;
    }
}

    // ================= 开发者介绍页面（带音效） =================
    public static class DeveloperFragment extends androidx.fragment.app.Fragment {
    private MediaPlayer mediaPlayer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_developer, container, false);

        // 绑定导航按钮
        FloatingActionButton fabBack = view.findViewById(R.id.fab_back);
        FloatingActionButton fabNext = view.findViewById(R.id.fab_next);

        OnboardingActivity activity = (OnboardingActivity) getActivity();
        if (activity != null) {
            if (fabBack != null) fabBack.setOnClickListener(v -> activity.previousPage());
            if (fabNext != null) fabNext.setOnClickListener(v -> activity.nextPage());
        }

        // 播放音效
        try {
            mediaPlayer = new MediaPlayer();
            AssetFileDescriptor afd = requireActivity().getAssets().openFd("sound/developer_intro.mp3");
            mediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            mediaPlayer.prepare();
            mediaPlayer.start();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return view;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}
}