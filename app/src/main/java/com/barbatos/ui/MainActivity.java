/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;

public class MainActivity extends Activity {
    private static final int OVERLAY_REQ = 1001;
    private static final int IMAGE_PICK_REQ = 1002;
    public static final String EXTRA_PICK_TYPE = "pick_type";
    public static final String PICK_TYPE_BACKGROUND = "background";
    public static final String PICK_TYPE_AVATAR = "avatar";
    private String pendingPickType;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(0xFF1F2024);
        root.setPadding(40, 40, 40, 40);

        TextView title = new TextView(this);
        title.setText("窗影归舟");
        title.setTextSize(36f);
        title.setTextColor(0xFF0A84FF);
        title.setGravity(Gravity.CENTER);

        TextView owner = new TextView(this);
        owner.setText("默檐 · Hush");
        owner.setTextSize(18f);
        owner.setTextColor(0xFFD0D0D5);
        owner.setGravity(Gravity.CENTER);
        owner.setPadding(0, 14, 0, 20);

        final TextView statusText = new TextView(this);
        statusText.setText("(ᐡ⦁⩊⦁⸝⸝ᐡ )+୭");
        statusText.setTextSize(16f);
        statusText.setTextColor(0xFF9A9AA1);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, 20, 0, 28);

        Button button = new Button(this);
        button.setText("启动");
        button.setTextSize(18f);
        button.setTextColor(Color.WHITE);
        button.setBackgroundColor(0xFF0A84FF);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(MainActivity.this)) {
                    Intent permission = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName()));
                    startActivityForResult(permission, OVERLAY_REQ);
                    statusText.setText("请授予悬浮窗权限");
                } else {
                    Intent serviceIntent = new Intent(MainActivity.this, OverlayService.class);
                    if (Build.VERSION.SDK_INT >= 26 && hasForegroundServicePermission()) {
                        startForegroundService(serviceIntent);
                    } else {
                        startService(serviceIntent);
                    }
                    Toast.makeText(MainActivity.this, "窗影归舟启动", Toast.LENGTH_SHORT).show();
                    statusText.setText("嘻嘻");
                }
            }
        });

        root.addView(title);
        root.addView(owner);
        root.addView(statusText);
        root.addView(button);
        setContentView(root);
        handlePickerIntent(getIntent());
    }

    private boolean hasForegroundServicePermission() {
        if (Build.VERSION.SDK_INT < 28) return true;
        return getPackageManager().checkPermission(
                "android.permission.FOREGROUND_SERVICE", getPackageName())
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handlePickerIntent(intent);
    }

    private void handlePickerIntent(Intent intent) {
        if (intent == null) return;
        String type = intent.getStringExtra(EXTRA_PICK_TYPE);
        if (!PICK_TYPE_BACKGROUND.equals(type) && !PICK_TYPE_AVATAR.equals(type)) return;
        intent.removeExtra(EXTRA_PICK_TYPE);
        pendingPickType = type;
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("image/*");
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(picker, IMAGE_PICK_REQ);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != IMAGE_PICK_REQ || resultCode != RESULT_OK
                || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        ContentResolver resolver = getContentResolver();
        try {
            resolver.takePersistableUriPermission(uri,
                    data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {}

        InputStream stream = null;
        Bitmap bitmap = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            stream = resolver.openInputStream(uri);
            BitmapFactory.decodeStream(stream, null, bounds);
            if (stream != null) stream.close();
            stream = null;
            int maxDimension = PICK_TYPE_AVATAR.equals(pendingPickType) ? 1024 : 2048;
            int sample = 1;
            while (bounds.outWidth / sample > maxDimension
                    || bounds.outHeight / sample > maxDimension) sample *= 2;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = Math.max(1, sample);
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            stream = resolver.openInputStream(uri);
            bitmap = BitmapFactory.decodeStream(stream, null, options);
            OverlayService service = OverlayService.instance;
            if (service == null || bitmap == null) {
                if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
                Toast.makeText(this, "请先启动 MOD 开关", Toast.LENGTH_SHORT).show();
                return;
            }
            if (PICK_TYPE_AVATAR.equals(pendingPickType)) {
                service.applyAvatarBitmap(bitmap);
                if (!bitmap.isRecycled()) bitmap.recycle();
                Toast.makeText(this, "头像已保存", Toast.LENGTH_SHORT).show();
            } else {
                service.applyBackgroundBitmap(bitmap, uri.toString());
                if (!bitmap.isRecycled()) bitmap.recycle();
                Toast.makeText(this, "背景图片已保存", Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable error) {
            if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
            Toast.makeText(this, "图片读取失败", Toast.LENGTH_SHORT).show();
        } finally {
            pendingPickType = null;
            if (stream != null) try { stream.close(); } catch (Throwable ignored) {}
        }
    }
}
