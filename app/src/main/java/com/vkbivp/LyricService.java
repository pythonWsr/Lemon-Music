// ============= LyricService.java 完整修复版 =============
package com.vkbivp;

import android.animation.ObjectAnimator;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class LyricService extends Service {

    private WindowManager windowManager;
    private View lyricView;
    private TextView tvLyric;
    private List<LyricLoader.LyricLine> timedLyrics;
    private float currentSpeed = 1.0f;
    private long lastProgressTime = 0;
    private ObjectAnimator colorAnim;
    private boolean isShowing = false;

    private BroadcastReceiver lyricReceiver;
    private BroadcastReceiver progressReceiver;

    // 拖动相关变量
    private WindowManager.LayoutParams lyricParams;
    private int initialX, initialY;
    private float initialTouchX, initialTouchY;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createLyricView();
        registerReceivers();
        LyricLoader.preloadLyrics(this);
    }

    private void createLyricView() {
    // 只包含歌词文本，无关闭按钮
    tvLyric = new TextView(this);
    tvLyric.setTextSize(18);
    tvLyric.setTextColor(Color.WHITE);
    tvLyric.setShadowLayer(4, 2, 2, Color.BLACK);
    tvLyric.setGravity(Gravity.CENTER);
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(Color.parseColor("#AA000000"));
    tvLyric.setBackground(bg);
    tvLyric.setPadding(20, 12, 20, 12);

    lyricView = tvLyric;  // 直接将 TextView 作为悬浮视图

    // 设置拖动（整个 TextView 可拖动）
    lyricView.setOnTouchListener(new View.OnTouchListener() {
        @Override
        public boolean onTouch(View v, MotionEvent event) {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    initialX = lyricParams.x;
                    initialY = lyricParams.y;
                    initialTouchX = event.getRawX();
                    initialTouchY = event.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    lyricParams.x = initialX + (int)(event.getRawX() - initialTouchX);
                    lyricParams.y = initialY + (int)(event.getRawY() - initialTouchY);
                    windowManager.updateViewLayout(lyricView, lyricParams);
                    return true;
            }
            return false;
        }
    });
}

    private void registerReceivers() {
        lyricReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (!"ACTION_SHOW_LYRIC".equals(intent.getAction())) return;
                String name = intent.getStringExtra("song_name");
                String singer = intent.getStringExtra("singer");
                if (name == null) return;
                // 先本地再在线
                List<LyricLoader.LyricLine> lines = LyricLoader.searchLocalTimedLyric(name, singer);
                if (lines != null && !lines.isEmpty()) {
                    showTimedLyric(lines);
                    return;
                }
                new Thread(() -> {
                    List<LyricLoader.LyricLine> onlineLines = LyricLoader.fetchOnlineTimedLyric(name, singer);
                    if (onlineLines != null && !onlineLines.isEmpty()) {
                        new Handler(Looper.getMainLooper()).post(() -> showTimedLyric(onlineLines));
                    } else {
                        new Handler(Looper.getMainLooper()).post(() ->
                                Toast.makeText(LyricService.this, "未找到歌词", Toast.LENGTH_SHORT).show());
                    }
                }).start();
            }
        };
        registerReceiver(lyricReceiver, new IntentFilter("ACTION_SHOW_LYRIC"));

        progressReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if ("ACTION_UPDATE_PROGRESS".equals(intent.getAction())) {
                    int current = intent.getIntExtra("current_position", 0);
                    float speed = intent.getFloatExtra("speed", 1.0f);
                    currentSpeed = speed;
                    lastProgressTime = System.currentTimeMillis();
                    if (timedLyrics != null && !timedLyrics.isEmpty() && isShowing) {
                        long virtualPos = (long)(current * currentSpeed);
                        updateLyricByProgress(virtualPos);
                    }
                }
            }
        };
        registerReceiver(progressReceiver, new IntentFilter("ACTION_UPDATE_PROGRESS"));
    }

    private void showTimedLyric(List<LyricLoader.LyricLine> lines) {
        this.timedLyrics = lines;
        if (lyricView.getParent() != null) {
            windowManager.removeView(lyricView);
        }
        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ?
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY :
                WindowManager.LayoutParams.TYPE_PHONE;
        lyricParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        lyricParams.gravity = Gravity.TOP | Gravity.START;
        lyricParams.x = 100;
        lyricParams.y = 400;
        windowManager.addView(lyricView, lyricParams);
        isShowing = true;
        startColorAnimation();
    }

    private void updateLyricByProgress(long virtualPosition) {
        if (timedLyrics == null || timedLyrics.isEmpty()) return;
        int index = 0;
        for (int i = 0; i < timedLyrics.size(); i++) {
            if (virtualPosition >= timedLyrics.get(i).time) {
                index = i;
            } else break;
        }
        if (tvLyric != null) tvLyric.setText(timedLyrics.get(index).text);
    }

    private void startColorAnimation() {
        if (colorAnim != null) colorAnim.cancel();
        colorAnim = ObjectAnimator.ofArgb(tvLyric, "textColor",
                Color.BLUE, Color.CYAN, Color.GREEN, Color.YELLOW, Color.RED, Color.MAGENTA);
        colorAnim.setDuration(4000);
        colorAnim.setRepeatCount(ObjectAnimator.INFINITE);
        colorAnim.setRepeatMode(ObjectAnimator.REVERSE);
        colorAnim.start();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (lyricView.getParent() != null) windowManager.removeView(lyricView);
        if (colorAnim != null) colorAnim.cancel();
        if (lyricReceiver != null) unregisterReceiver(lyricReceiver);
        if (progressReceiver != null) unregisterReceiver(progressReceiver);
    }
}