package com.vkbivp;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class FloatingMusicService extends Service {

    private WindowManager windowManager;
    
    // ================== 悬浮球参数 ==================
    private WindowManager.LayoutParams ballParams;
    private View floatingBallView;
    private ImageView classicBallStar;
    private ObjectAnimator classicBallRotation;
    // 0 = 经典深色，1 = 液态玻璃
    private int uiStyle = 1;

    // ================== 悬浮窗动画（开源「窗影归舟」donghua/ 两套窗口动画） ==================
    // 0 = macOS 精灵动画（GenieWindowManager），1 = 普通模糊动画（NormalBlurAnimator），2 = 简洁淡入淡出
    private int animStyle = 0;
    private com.barbatos.ui.donghua.GenieWindowManager genieWindowManager;
    private com.barbatos.ui.donghua.NormalBlurAnimator blurAnimator;
    private boolean transitionAnimating = false;
    private final android.os.Handler animWatchdog =
            new android.os.Handler(android.os.Looper.getMainLooper());


    // ================== 主面板参数 ==================
    private WindowManager.LayoutParams panelParams;
    private View floatingPanelView;
    private TextView tvSongName;
    private TextView tvDetailTime;
    private com.vkbivp.widget.LiquidOrbButton btnPlay, btnPrev, btnNext, btnLike, btnMode;
    private Button btnSpeed;
    private com.vkbivp.widget.LiquidOrbButton btnClose;
    private com.vkbivp.widget.LiquidSeekBar seekBar;
    private RecyclerView recyclerSongs;
    private FloatingSongAdapter adapter;
    private TextView btnToggleList, btnLyricToggle, btnLyricRotate, btnSearch, btnLyricLock;
    private boolean listVisible = false;

    // ================== 经典样式控件 ==================
    private TextView cTvSongName, cTvDetailTime;
    private Button cBtnPlay, cBtnPrev, cBtnNext, cBtnLike, cBtnMode, cBtnSpeed;
    private TextView cBtnClose, cBtnToggleList, cBtnSearch, cBtnLyricToggle, cBtnLyricRotate, cBtnLyricLock;
    private View cProgressClickArea, cProgressLine, cProgressThumb;
    private RecyclerView cRecyclerSongs;
    private FloatingSongAdapter cAdapter;

    // ================== 独立歌词窗口参数 ==================
    private WindowManager.LayoutParams lyricParams;
    private View lyricWindowView;
    private TextView tvStandaloneLyricPrev;
    private TextView tvStandaloneLyricCurrent;
    private boolean isLyricVisible = true;
    private boolean isLyricLocked = true; 
    private int lyricRotation = 0;

    // 数据状态
    private int lastCurrentPosition = 0;
    private int lastDuration = 0;
    private boolean isUserSeeking = false;
    private float currentSpeed = 1.0f;
    private boolean isBallMode = true;
    private boolean isLiked = false;

    // 本地缓存歌词
    private List<Long> lyricTimes = new ArrayList<>();
    private List<String> lyricTexts = new ArrayList<>();

    private BroadcastReceiver receiver;
    private List<SongItem> floatingSongList = new ArrayList<>();
    private SharedPreferences prefs; 
    private int currentSongIndex = -1;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            prefs = getSharedPreferences("app_settings", MODE_PRIVATE);
            uiStyle = getSharedPreferences("liquid_glass_prefs", MODE_PRIVATE)
                    .getInt("floating_ui_style", 1);
            animStyle = getSharedPreferences("liquid_glass_prefs", MODE_PRIVATE)
                    .getInt("floating_anim_style", 0);
            windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
            loadFloatingSongList();
            createFloatingBall(); 
            createFloatingPanel(); 
            createStandaloneLyricWindow(); 
            startForegroundService();
            registerBroadcastReceiver();
        } catch (Exception e) {
            e.printStackTrace();
            Log.e("FloatingService", "Service onCreate Error", e);
            stopSelf();
        }
    }

    private void rebuildFloatingUi() {
        int style = getSharedPreferences("liquid_glass_prefs", MODE_PRIVATE)
                .getInt("floating_ui_style", 1);
        if (style == uiStyle) return;

        int x = isBallMode ? ballParams.x : panelParams.x;
        int y = isBallMode ? ballParams.y : panelParams.y;
        boolean panelShown = !isBallMode;

        try {
            if (floatingBallView != null && floatingBallView.getParent() != null) {
                windowManager.removeView(floatingBallView);
            }
            if (floatingPanelView != null && floatingPanelView.getParent() != null) {
                windowManager.removeView(floatingPanelView);
            }
        } catch (Exception ignored) {}
        if (classicBallRotation != null) {
            classicBallRotation.cancel();
            classicBallRotation = null;
        }
        cancelWindowAnimation();

        uiStyle = style;
        createFloatingBall();
        createFloatingPanel();

        ballParams.x = x;
        ballParams.y = y;
        panelParams.x = x;
        panelParams.y = y;

        try {
            if (panelShown) {
                if (floatingBallView.getParent() != null) {
                    windowManager.removeView(floatingBallView);
                }
                floatingPanelView.setVisibility(View.INVISIBLE);
                FontUtils.applyToViewTree(floatingPanelView);
                windowManager.addView(floatingPanelView, panelParams);
                isBallMode = false;
                playOpenAnimation(floatingPanelView, x + dpToPx(28), y + dpToPx(28), null);
            } else {
                windowManager.updateViewLayout(floatingBallView, ballParams);
                isBallMode = true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ==================================================================
    // 悬浮窗动画引擎：直接调用开源「窗影归舟」donghua 目录里的两套动画
    //   0 = macOS 精灵动画（GenieWindowManager → GenieController 底层实现）
    //   1 = 普通模糊动画（NormalBlurAnimator，截图 + 三遍盒式模糊 + 缩放淡入）
    //   2 = 简洁淡入淡出（无覆盖层，最省资源）
    // ==================================================================

    private void ensureAnimators() {
        try {
            if (animStyle == 0) {
                if (genieWindowManager == null) {
                    com.barbatos.ui.donghua.AnimationConfig cfg =
                            com.barbatos.ui.donghua.AnimationConfig.createDefault()
                                    .setDurationOpenMs(560)
                                    .setDurationCloseMs(420);
                    genieWindowManager =
                            new com.barbatos.ui.donghua.GenieWindowManager(this, cfg);
                }
            } else if (animStyle == 1 && blurAnimator == null) {
                blurAnimator = new com.barbatos.ui.donghua.NormalBlurAnimator(this);
            }
        } catch (Throwable t) {
            t.printStackTrace();
            genieWindowManager = null;
            blurAnimator = null;
        }
    }

    private void cancelWindowAnimation() {
        try {
            if (genieWindowManager != null) genieWindowManager.cancel();
        } catch (Throwable ignored) {}
        try {
            if (blurAnimator != null) blurAnimator.cancel();
        } catch (Throwable ignored) {}
        animWatchdog.removeCallbacksAndMessages(null);
        transitionAnimating = false;
    }

    private int ballCenterX() {
        int w = floatingBallView != null ? floatingBallView.getWidth() : 0;
        if (w <= 0) w = dpToPx(56);
        int baseX = ballParams != null ? ballParams.x : panelParams.x;
        return baseX + w / 2;
    }

    private int ballCenterY() {
        int h = floatingBallView != null ? floatingBallView.getHeight() : 0;
        if (h <= 0) h = dpToPx(56);
        int baseY = ballParams != null ? ballParams.y : panelParams.y;
        return baseY + h / 2;
    }

    /** 面板入场：从悬浮球中心位置“展开”成完整面板 */
    private void playOpenAnimation(final View panel, final int targetX, final int targetY,
                                   final Runnable onDone) {
        if (panel == null) {
            if (onDone != null) onDone.run();
            return;
        }
        transitionAnimating = true;
        ensureAnimators();
        animWatchdog.removeCallbacksAndMessages(null);
        animWatchdog.postDelayed(new Runnable() {
            @Override
            public void run() {
                transitionAnimating = false;
            }
        }, 2000);

        if (animStyle == 0 && genieWindowManager != null) {
            panel.setVisibility(View.INVISIBLE);
            panel.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        genieWindowManager.animateView(panel, targetX, targetY, true,
                                new com.barbatos.ui.donghua.GenieWindowManager.CompletionListener() {
                                    @Override
                                    public void onCompleted(boolean success) {
                                        finishOpen(panel, success, onDone);
                                    }
                                });
                    } catch (Throwable t) {
                        t.printStackTrace();
                        finishOpen(panel, false, onDone);
                    }
                }
            });
            return;
        }

        if (animStyle == 1 && blurAnimator != null) {
            panel.setVisibility(View.INVISIBLE);
            panel.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        blurAnimator.animate(panel, targetX, targetY, true, 420,
                                new com.barbatos.ui.donghua.NormalBlurAnimator.Listener() {
                                    @Override
                                    public void onCompleted(boolean success) {
                                        finishOpen(panel, success, onDone);
                                    }
                                });
                    } catch (Throwable t) {
                        t.printStackTrace();
                        finishOpen(panel, false, onDone);
                    }
                }
            });
            return;
        }

        finishOpen(panel, false, onDone);
    }

    private void finishOpen(View panel, boolean animated, Runnable onDone) {
        if (panel == null) {
            transitionAnimating = false;
            if (onDone != null) onDone.run();
            return;
        }
        panel.animate().cancel();
        panel.setVisibility(View.VISIBLE);
        if (!animated) {
            panel.setAlpha(0f);
            panel.setScaleX(0.92f);
            panel.setScaleY(0.92f);
            panel.setTranslationY(dpToPx(16));
            panel.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(220)
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            transitionAnimating = false;
                            if (onDone != null) onDone.run();
                        }
                    })
                    .start();
            return;
        }
        panel.setAlpha(1f);
        panel.setScaleX(1f);
        panel.setScaleY(1f);
        panel.setTranslationY(0f);
        transitionAnimating = false;
        if (onDone != null) onDone.run();
    }

    /** 面板退场：收拢回悬浮球所在位置 */
    private void playCloseAnimation(final View panel, final int targetX, final int targetY,
                                    final Runnable onDone) {
        if (panel == null) {
            if (onDone != null) onDone.run();
            return;
        }
        transitionAnimating = true;
        ensureAnimators();
        animWatchdog.removeCallbacksAndMessages(null);
        animWatchdog.postDelayed(new Runnable() {
            @Override
            public void run() {
                transitionAnimating = false;
            }
        }, 2000);

        if (animStyle == 0 && genieWindowManager != null) {
            panel.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        genieWindowManager.animateView(panel, targetX, targetY, false,
                                new com.barbatos.ui.donghua.GenieWindowManager.CompletionListener() {
                                    @Override
                                    public void onCompleted(boolean success) {
                                        finishClose(panel, success, onDone);
                                    }
                                });
                    } catch (Throwable t) {
                        t.printStackTrace();
                        finishClose(panel, false, onDone);
                    }
                }
            });
            return;
        }

        if (animStyle == 1 && blurAnimator != null) {
            panel.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        blurAnimator.animate(panel, targetX, targetY, false, 320,
                                new com.barbatos.ui.donghua.NormalBlurAnimator.Listener() {
                                    @Override
                                    public void onCompleted(boolean success) {
                                        finishClose(panel, success, onDone);
                                    }
                                });
                    } catch (Throwable t) {
                        t.printStackTrace();
                        finishClose(panel, false, onDone);
                    }
                }
            });
            return;
        }

        finishClose(panel, false, onDone);
    }

    private void finishClose(final View panel, boolean animated, final Runnable onDone) {
        if (animated) {
            panel.setAlpha(1f);
            panel.setScaleX(1f);
            panel.setScaleY(1f);
            panel.setTranslationY(0f);
            transitionAnimating = false;
            if (onDone != null) onDone.run();
            return;
        }
        panel.animate().cancel();
        panel.setAlpha(1f);
        panel.setScaleX(1f);
        panel.setScaleY(1f);
        panel.setTranslationY(0f);
        panel.animate()
                .alpha(0f)
                .scaleX(0.92f)
                .scaleY(0.92f)
                .translationY(dpToPx(16))
                .setDuration(180)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        panel.setAlpha(1f);
                        panel.setScaleX(1f);
                        panel.setScaleY(1f);
                        panel.setTranslationY(0f);
                        transitionAnimating = false;
                        if (onDone != null) onDone.run();
                    }
                })
                .start();
    }

    private void updateFloatingAnim() {
        int style = getSharedPreferences("liquid_glass_prefs", MODE_PRIVATE)
                .getInt("floating_anim_style", 0);
        if (style == animStyle) return;
        animStyle = style;
        cancelWindowAnimation();
        try {
            if (genieWindowManager != null) genieWindowManager.release();
        } catch (Throwable ignored) {}
        genieWindowManager = null;
        try {
            if (blurAnimator != null) blurAnimator.release();
        } catch (Throwable ignored) {}
        blurAnimator = null;
    }

    private void loadFloatingSongList() {
        floatingSongList.clear();
        try {
            Set<String> customSet = prefs.getStringSet("custom_songs", new HashSet<>());
            for (String entry : customSet) {
                String[] parts = entry.split("::", 2);
                if (parts.length == 2) floatingSongList.add(new SongItem(parts[0], "custom", parts[1], null));
            }
            if (PlaylistMode.isNetease(this)) {
                for (Song song : PlaylistMode.getNeteaseSongs(this)) {
                    floatingSongList.add(new SongItem(song.getName(), "online", null,
                            song.getOnlineSongId()));
                }
            } else {
                SharedPreferences onlinePrefs = getSharedPreferences("online_songs", MODE_PRIVATE);
                int onlineCount = onlinePrefs.getInt("online_count", 0);
                for (int i = 0; i < onlineCount; i++) {
                    String val = onlinePrefs.getString("online_" + i, null);
                    if (val != null) {
                        String[] parts = val.split("::", 2);
                        if (parts.length == 2) floatingSongList.add(new SongItem(parts[0], "online", null, parts[1]));
                    }
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void createFloatingBall() {
        if (uiStyle == 0) createClassicBall();
        else createLiquidBall();
    }

    private void createClassicBall() {
        floatingBallView = LayoutInflater.from(this).inflate(R.layout.floating_ball, null);
        classicBallStar = floatingBallView.findViewById(R.id.iv_hexagon_star);
        try {
            classicBallRotation = ObjectAnimator.ofFloat(classicBallStar, "rotation", 0f, 360f);
            classicBallRotation.setDuration(2000);
            classicBallRotation.setRepeatCount(ValueAnimator.INFINITE);
            classicBallRotation.start();
        } catch (Exception ignored) {}

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ?
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        ballParams = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        ballParams.gravity = Gravity.TOP | Gravity.START;
        ballParams.x = 100;
        ballParams.y = 200;

        floatingBallView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = ballParams.x;
                        initialY = ballParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        ballParams.x = initialX + (int) (event.getRawX() - initialTouchX);
                        ballParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        if (floatingBallView.getParent() != null) {
                            windowManager.updateViewLayout(floatingBallView, ballParams);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (Math.abs(event.getRawX() - initialTouchX) < 10
                                && Math.abs(event.getRawY() - initialTouchY) < 10) {
                            switchToPanel();
                        }
                        return true;
                }
                return false;
            }
        });

        FontUtils.applyToViewTree(floatingBallView);
        windowManager.addView(floatingBallView, ballParams);
        isBallMode = true;
    }

    private void createLiquidBall() {
        com.barbatos.ui.ModToggleView ball = new com.barbatos.ui.ModToggleView(this);
        ball.setModOpen(false);
        ball.setListener(new com.barbatos.ui.ModToggleView.Listener() {
            @Override
            public void onModToggleRequested() {
                switchToPanel();
            }

            @Override
            public void onModMoved(float deltaX, float deltaY, boolean finished) {
                if (ballParams == null) return;
                ballParams.x += Math.round(deltaX);
                ballParams.y += Math.round(deltaY);
                if (floatingBallView != null && floatingBallView.getParent() != null) {
                    windowManager.updateViewLayout(floatingBallView, ballParams);
                }
            }
        });
        floatingBallView = ball;

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ?
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;

        ballParams = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        ballParams.gravity = Gravity.TOP | Gravity.START;
        ballParams.x = 100;
        ballParams.y = 200;

        FontUtils.applyToViewTree(floatingBallView);
        windowManager.addView(floatingBallView, ballParams);
        isBallMode = true;
    }

    private void createFloatingPanel() {
        cTvSongName = null;
        tvSongName = null;
        if (uiStyle == 0) createClassicPanel();
        else createLiquidPanel();
    }

    private void createClassicPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#FF1E1E1E"));
        bg.setCornerRadius(dpToPx(16));
        panel.setBackground(bg);
        panel.setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(12));
        floatingPanelView = panel;

        View dragHandle = new View(this);
        LinearLayout.LayoutParams dragLp = new LinearLayout.LayoutParams(dpToPx(32), dpToPx(4));
        dragLp.gravity = Gravity.CENTER_HORIZONTAL;
        dragLp.topMargin = dpToPx(4);
        dragLp.bottomMargin = dpToPx(8);
        dragHandle.setLayoutParams(dragLp);
        GradientDrawable dragBg = new GradientDrawable();
        dragBg.setColor(Color.parseColor("#55FFFFFF"));
        dragBg.setCornerRadius(dpToPx(2));
        dragHandle.setBackground(dragBg);
        panel.addView(dragHandle);

        cTvSongName = new TextView(this);
        cTvSongName.setText("未播放");
        cTvSongName.setTextColor(Color.WHITE);
        cTvSongName.setTextSize(15);
        cTvSongName.setTypeface(null, Typeface.BOLD);
        cTvSongName.setGravity(Gravity.CENTER);
        cTvSongName.setSingleLine(true);
        cTvSongName.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        cTvSongName.setMarqueeRepeatLimit(-1);
        cTvSongName.setSelected(true);
        panel.addView(cTvSongName);

        FrameLayout seekContainer = new FrameLayout(this);
        LinearLayout.LayoutParams seekAreaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(24));
        seekAreaLp.topMargin = dpToPx(8);
        seekContainer.setLayoutParams(seekAreaLp);

        View bgLine = new View(this);
        FrameLayout.LayoutParams bgLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(4));
        bgLp.gravity = Gravity.CENTER_VERTICAL;
        GradientDrawable bgLineDrawable = new GradientDrawable();
        bgLineDrawable.setColor(Color.parseColor("#44FFFFFF"));
        bgLineDrawable.setCornerRadius(dpToPx(2));
        bgLine.setBackground(bgLineDrawable);
        bgLine.setLayoutParams(bgLp);
        seekContainer.addView(bgLine);

        cProgressLine = new View(this);
        FrameLayout.LayoutParams pLp = new FrameLayout.LayoutParams(0, dpToPx(4));
        pLp.gravity = Gravity.CENTER_VERTICAL;
        GradientDrawable pLineDrawable = new GradientDrawable();
        pLineDrawable.setColor(Color.parseColor("#8B5CF6"));
        pLineDrawable.setCornerRadius(dpToPx(2));
        cProgressLine.setBackground(pLineDrawable);
        cProgressLine.setLayoutParams(pLp);
        seekContainer.addView(cProgressLine);

        cProgressThumb = new View(this);
        FrameLayout.LayoutParams tLp = new FrameLayout.LayoutParams(dpToPx(12), dpToPx(12));
        tLp.gravity = Gravity.CENTER_VERTICAL;
        GradientDrawable tDrawable = new GradientDrawable();
        tDrawable.setShape(GradientDrawable.OVAL);
        tDrawable.setColor(Color.WHITE);
        cProgressThumb.setBackground(tDrawable);
        cProgressThumb.setLayoutParams(tLp);
        seekContainer.addView(cProgressThumb);

        cProgressClickArea = seekContainer;
        seekContainer.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                float width = v.getWidth();
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        isUserSeeking = true;
                        updateClassicSeekUI(event.getX(), width);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        updateClassicSeekUI(event.getX(), width);
                        return true;
                    case MotionEvent.ACTION_UP:
                        isUserSeeking = false;
                        if (lastDuration > 0) {
                            float percent = Math.max(0f, Math.min(1f, event.getX() / width));
                            int targetMs = (int) (percent * lastDuration);
                            Intent intent = new Intent("ACTION_FLOATING_SEEK");
                            intent.setPackage(getPackageName());
                            intent.putExtra("target_position", targetMs);
                            sendBroadcast(intent);
                        }
                        return true;
                }
                return false;
            }
        });
        panel.addView(seekContainer);

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);

        cTvDetailTime = new TextView(this);
        cTvDetailTime.setText("00:00 / 00:00");
        cTvDetailTime.setTextColor(Color.parseColor("#AAAAAA"));
        cTvDetailTime.setTextSize(11);
        timeRow.addView(cTvDetailTime, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        cBtnSpeed = new Button(this);
        cBtnSpeed.setText("1.0x");
        cBtnSpeed.setTextSize(11);
        cBtnSpeed.setTextColor(Color.parseColor("#8B5CF6"));
        cBtnSpeed.setBackgroundColor(Color.TRANSPARENT);
        cBtnSpeed.setPadding(0, 0, 0, 0);
        cBtnSpeed.setMinWidth(0);
        cBtnSpeed.setMinimumWidth(0);
        cBtnSpeed.setOnClickListener(v -> {
            if (currentSpeed == 1.0f) currentSpeed = 1.25f;
            else if (currentSpeed == 1.25f) currentSpeed = 1.5f;
            else if (currentSpeed == 1.5f) currentSpeed = 2.0f;
            else if (currentSpeed == 2.0f) currentSpeed = 0.75f;
            else if (currentSpeed == 0.75f) currentSpeed = 0.5f;
            else currentSpeed = 1.0f;
            cBtnSpeed.setText(String.format(Locale.getDefault(), "%.2gx", currentSpeed));
            sendCommand("set_speed", null, currentSpeed);
        });
        timeRow.addView(cBtnSpeed);
        panel.addView(timeRow);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams btnRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnRowLp.topMargin = dpToPx(8);

        cBtnPrev = createRoundButton("⏮", "#33FFFFFF");
        cBtnPlay = createRoundButton("▶", "#8B5CF6");
        cBtnNext = createRoundButton("⏭", "#33FFFFFF");
        cBtnLike = createRoundButton("♡", "#33FFFFFF");
        cBtnMode = createRoundButton("🔁", "#33FFFFFF");

        btnRow.addView(cBtnPrev);
        btnRow.addView(cBtnPlay);
        btnRow.addView(cBtnNext);
        btnRow.addView(cBtnLike);
        btnRow.addView(cBtnMode);
        panel.addView(btnRow, btnRowLp);

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams bottomRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(28));
        bottomRowLp.topMargin = dpToPx(10);

        cBtnToggleList = createTextViewButton("展开 ∨");
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        l1.rightMargin = dpToPx(6);
        cBtnToggleList.setLayoutParams(l1);

        cBtnSearch = createTextViewButton("搜");
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(
                dpToPx(36), ViewGroup.LayoutParams.MATCH_PARENT);
        l2.rightMargin = dpToPx(6);
        cBtnSearch.setLayoutParams(l2);

        cBtnLyricToggle = createTextViewButton("词");
        LinearLayout.LayoutParams l3 = new LinearLayout.LayoutParams(
                dpToPx(36), ViewGroup.LayoutParams.MATCH_PARENT);
        l3.rightMargin = dpToPx(6);
        cBtnLyricToggle.setLayoutParams(l3);

        cBtnLyricRotate = createTextViewButton("旋");
        LinearLayout.LayoutParams l4 = new LinearLayout.LayoutParams(
                dpToPx(36), ViewGroup.LayoutParams.MATCH_PARENT);
        l4.rightMargin = dpToPx(6);
        cBtnLyricRotate.setLayoutParams(l4);

        cBtnLyricLock = createTextViewButton("移");
        LinearLayout.LayoutParams l5 = new LinearLayout.LayoutParams(
                dpToPx(36), ViewGroup.LayoutParams.MATCH_PARENT);
        l5.rightMargin = dpToPx(6);
        cBtnLyricLock.setLayoutParams(l5);

        cBtnClose = createTextViewButton("✕");
        cBtnClose.setLayoutParams(new LinearLayout.LayoutParams(
                dpToPx(36), ViewGroup.LayoutParams.MATCH_PARENT));

        bottomRow.addView(cBtnToggleList);
        bottomRow.addView(cBtnSearch);
        bottomRow.addView(cBtnLyricToggle);
        bottomRow.addView(cBtnLyricRotate);
        bottomRow.addView(cBtnLyricLock);
        bottomRow.addView(cBtnClose);
        panel.addView(bottomRow, bottomRowLp);

        cRecyclerSongs = new RecyclerView(this);
        cRecyclerSongs.setLayoutManager(new LinearLayoutManager(this));
        cRecyclerSongs.setVisibility(View.GONE);
        GradientDrawable listBg = new GradientDrawable();
        listBg.setColor(Color.parseColor("#33FFFFFF"));
        listBg.setCornerRadius(dpToPx(8));
        cRecyclerSongs.setBackground(listBg);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(150));
        listLp.topMargin = dpToPx(8);
        cRecyclerSongs.setLayoutParams(listLp);
        cRecyclerSongs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        panel.addView(cRecyclerSongs);

        cBtnPrev.setOnClickListener(v -> sendCommand("prev", null, 0));
        cBtnPlay.setOnClickListener(v -> sendCommand("play_pause", null, 0));
        cBtnNext.setOnClickListener(v -> sendCommand("next", null, 0));
        cBtnLike.setOnClickListener(v -> sendCommand("toggle_like", null, 0));
        cBtnMode.setOnClickListener(v -> sendCommand("switch_mode", null, 0));
        cBtnClose.setOnClickListener(v -> switchToDog());

        cBtnToggleList.setOnClickListener(v -> {
            listVisible = !listVisible;
            cRecyclerSongs.setVisibility(listVisible ? View.VISIBLE : View.GONE);
            cBtnToggleList.setText(listVisible ? "收起 ∧" : "展开 ∨");
            if (listVisible) {
                loadFloatingSongList();
                cAdapter.notifyDataSetChanged();
                if (currentSongIndex >= 0 && currentSongIndex < floatingSongList.size()) {
                    cRecyclerSongs.smoothScrollToPosition(currentSongIndex);
                }
            }
        });

        cBtnLyricToggle.setOnClickListener(v -> {
            isLyricVisible = !isLyricVisible;
            if (lyricWindowView != null) {
                lyricWindowView.setVisibility(isLyricVisible ? View.VISIBLE : View.GONE);
            }
        });
        cBtnLyricRotate.setOnClickListener(v -> rotateLyricWindow());
        cBtnLyricLock.setOnClickListener(v -> toggleLyricLock(cBtnLyricLock));
        cBtnSearch.setOnClickListener(v -> showSearchDialog());

        cAdapter = new FloatingSongAdapter(floatingSongList, v -> {
            SongItem item = (SongItem) v.getTag();
            if (item == null) return;
            Intent intent = new Intent("ACTION_FLOATING_SELECT_SONG");
            intent.setPackage(getPackageName());
            intent.putExtra("type", item.type);
            if ("custom".equals(item.type)) intent.putExtra("customPath", item.customPath);
            else intent.putExtra("onlineId", item.onlineId);
            sendBroadcast(intent);
            cBtnToggleList.performClick();
        }, v -> false);
        cRecyclerSongs.setAdapter(cAdapter);

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ?
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        panelParams = new WindowManager.LayoutParams(
                dpToPx(280),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        panelParams.gravity = Gravity.TOP | Gravity.START;
        panelParams.x = 100;
        panelParams.y = 200;

        dragHandle.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = panelParams.x;
                        initialY = panelParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        panelParams.x = initialX + (int) (event.getRawX() - initialTouchX);
                        panelParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        if (floatingPanelView.getParent() != null) {
                            windowManager.updateViewLayout(floatingPanelView, panelParams);
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void createLiquidPanel() {
        com.vkbivp.widget.LiquidGlassPanelLayout glass = new com.vkbivp.widget.LiquidGlassPanelLayout(this);
        glass.setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(12));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        glass.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        floatingPanelView = glass;

        View dragHandle = new View(this);
        LinearLayout.LayoutParams dragLp = new LinearLayout.LayoutParams(dpToPx(32), dpToPx(4));
        dragLp.gravity = Gravity.CENTER_HORIZONTAL;
        dragLp.topMargin = dpToPx(4);
        dragLp.bottomMargin = dpToPx(8);
        dragHandle.setLayoutParams(dragLp);
        GradientDrawable dragBg = new GradientDrawable();
        dragBg.setColor(Color.parseColor("#55FFFFFF"));
        dragBg.setCornerRadius(dpToPx(2));
        dragHandle.setBackground(dragBg);
        panel.addView(dragHandle);

        tvSongName = new TextView(this);
        tvSongName.setText("未播放");
        tvSongName.setTextColor(Color.WHITE);
        tvSongName.setTextSize(15);
        tvSongName.setTypeface(null, Typeface.BOLD);
        tvSongName.setGravity(Gravity.CENTER);
        tvSongName.setSingleLine(true);
        tvSongName.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        tvSongName.setMarqueeRepeatLimit(-1);
        tvSongName.setSelected(true);
        panel.addView(tvSongName);

        seekBar = new com.vkbivp.widget.LiquidSeekBar(this);
        LinearLayout.LayoutParams seekAreaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(30));
        seekAreaLp.topMargin = dpToPx(6);
        seekBar.setLayoutParams(seekAreaLp);
        seekBar.setOnSeekListener(new com.vkbivp.widget.LiquidSeekBar.OnSeekListener() {
            @Override
            public void onSeeking(float progress) {
                isUserSeeking = true;
                if (lastDuration > 0) {
                    int seekMs = (int) (progress * lastDuration);
                    tvDetailTime.setText(formatTime(seekMs) + " / " + formatTime(lastDuration));
                    if (lyricTimes != null && !lyricTimes.isEmpty()) {
                        int targetIdx = getLyricIndex(seekMs);
                        if (targetIdx >= 0) {
                            tvStandaloneLyricCurrent.setText(lyricTexts.get(targetIdx));
                            tvStandaloneLyricPrev.setText(targetIdx > 0 ? lyricTexts.get(targetIdx - 1) : "");
                        }
                    }
                }
            }

            @Override
            public void onSeekCommitted(float progress) {
                isUserSeeking = false;
                if (lastDuration > 0) {
                    int targetMs = (int) (progress * lastDuration);
                    Intent intent = new Intent("ACTION_FLOATING_SEEK");
                    intent.setPackage(getPackageName());
                    intent.putExtra("target_position", targetMs);
                    sendBroadcast(intent);
                }
            }
        });
        panel.addView(seekBar);

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        
        tvDetailTime = new TextView(this);
        tvDetailTime.setText("00:00 / 00:00");
        tvDetailTime.setTextColor(Color.parseColor("#AAAAAA"));
        tvDetailTime.setTextSize(11);
        timeRow.addView(tvDetailTime, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnSpeed = new Button(this);
        btnSpeed.setText("1.0x");
        btnSpeed.setTextSize(11);
        btnSpeed.setTextColor(Color.parseColor("#8B5CF6"));
        btnSpeed.setBackgroundColor(Color.TRANSPARENT);
        btnSpeed.setPadding(0, 0, 0, 0);
        btnSpeed.setMinWidth(0);
        btnSpeed.setMinimumWidth(0);
        btnSpeed.setOnClickListener(v -> {
            if (currentSpeed == 1.0f) currentSpeed = 1.25f;
            else if (currentSpeed == 1.25f) currentSpeed = 1.5f;
            else if (currentSpeed == 1.5f) currentSpeed = 2.0f;
            else if (currentSpeed == 2.0f) currentSpeed = 0.75f;
            else if (currentSpeed == 0.75f) currentSpeed = 0.5f;
            else currentSpeed = 1.0f;
            btnSpeed.setText(String.format(Locale.getDefault(), "%.2gx", currentSpeed));
            sendCommand("set_speed", null, currentSpeed);
        });
        timeRow.addView(btnSpeed);
        panel.addView(timeRow);

        // 核心控制行
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams btnRowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnRowLp.topMargin = dpToPx(8);

        btnPrev = new com.vkbivp.widget.LiquidOrbButton(this);
        btnPrev.setGlyph("⏮");
        btnPlay = new com.vkbivp.widget.LiquidOrbButton(this);
        btnPlay.setPlayState(false);
        btnPlay.setBig(true);
        btnPlay.setTint(0xFF8B5CF6);
        btnNext = new com.vkbivp.widget.LiquidOrbButton(this);
        btnNext.setGlyph("⏭");
        btnLike = new com.vkbivp.widget.LiquidOrbButton(this);
        btnLike.setGlyph("♡");
        btnMode = new com.vkbivp.widget.LiquidOrbButton(this);
        btnMode.setGlyph("🔁");

        LinearLayout.LayoutParams orbLp = new LinearLayout.LayoutParams(dpToPx(42), dpToPx(42));
        orbLp.setMargins(dpToPx(4), 0, dpToPx(4), 0);
        LinearLayout.LayoutParams bigLp = new LinearLayout.LayoutParams(dpToPx(56), dpToPx(56));
        bigLp.setMargins(dpToPx(6), 0, dpToPx(6), 0);

        btnRow.addView(btnPrev, orbLp);
        btnRow.addView(btnPlay, bigLp);
        btnRow.addView(btnNext, new LinearLayout.LayoutParams(orbLp));
        btnRow.addView(btnLike, new LinearLayout.LayoutParams(orbLp));
        btnRow.addView(btnMode, new LinearLayout.LayoutParams(orbLp));
        panel.addView(btnRow, btnRowLp);

        // 底部工具栏
        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams bottomRowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(36));
        bottomRowLp.topMargin = dpToPx(10);

        btnToggleList = createTextViewButton("展开 ∨");
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        l1.rightMargin = dpToPx(6);
        btnToggleList.setLayoutParams(l1);

        btnSearch = createTextViewButton("搜");
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(dpToPx(36), ViewGroup.LayoutParams.MATCH_PARENT);
        l2.rightMargin = dpToPx(6);
        btnSearch.setLayoutParams(l2);

        btnLyricToggle = createTextViewButton("词");
        LinearLayout.LayoutParams l3 = new LinearLayout.LayoutParams(dpToPx(36), ViewGroup.LayoutParams.MATCH_PARENT);
        l3.rightMargin = dpToPx(6);
        btnLyricToggle.setLayoutParams(l3);

        btnLyricRotate = createTextViewButton("旋");
        LinearLayout.LayoutParams l4 = new LinearLayout.LayoutParams(dpToPx(36), ViewGroup.LayoutParams.MATCH_PARENT);
        l4.rightMargin = dpToPx(6);
        btnLyricRotate.setLayoutParams(l4);

        btnLyricLock = createTextViewButton("移");
        LinearLayout.LayoutParams l5 = new LinearLayout.LayoutParams(dpToPx(36), ViewGroup.LayoutParams.MATCH_PARENT);
        l5.rightMargin = dpToPx(6);
        btnLyricLock.setLayoutParams(l5);

        btnClose = new com.vkbivp.widget.LiquidOrbButton(this);
        btnClose.setGlyph("✕");
        LinearLayout.LayoutParams l6 = new LinearLayout.LayoutParams(dpToPx(36), dpToPx(36));
        btnClose.setLayoutParams(l6);

        bottomRow.addView(btnToggleList);
        bottomRow.addView(btnSearch);
        bottomRow.addView(btnLyricToggle);
        bottomRow.addView(btnLyricRotate);
        bottomRow.addView(btnLyricLock);
        bottomRow.addView(btnClose);
        panel.addView(bottomRow, bottomRowLp);

        recyclerSongs = new RecyclerView(this);
        recyclerSongs.setLayoutManager(new LinearLayoutManager(this));
        recyclerSongs.setVisibility(View.GONE);
        
        GradientDrawable listBg = new GradientDrawable();
        listBg.setColor(Color.parseColor("#33FFFFFF"));
        listBg.setCornerRadius(dpToPx(8));
        recyclerSongs.setBackground(listBg);
        
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(150));
        listLp.topMargin = dpToPx(8);
        recyclerSongs.setLayoutParams(listLp);
        recyclerSongs.setOverScrollMode(View.OVER_SCROLL_NEVER); 
        panel.addView(recyclerSongs);

        // 事件绑定
        btnPrev.setOnClickListener(v -> sendCommand("prev", null, 0));
        btnPlay.setOnClickListener(v -> sendCommand("play_pause", null, 0));
        btnNext.setOnClickListener(v -> sendCommand("next", null, 0));
        btnLike.setOnClickListener(v -> sendCommand("toggle_like", null, 0));
        btnMode.setOnClickListener(v -> sendCommand("switch_mode", null, 0));
        btnClose.setOnClickListener(v -> switchToDog());

        btnToggleList.setOnClickListener(v -> {
            listVisible = !listVisible;
            recyclerSongs.setVisibility(listVisible ? View.VISIBLE : View.GONE);
            btnToggleList.setText(listVisible ? "收起 ∧" : "展开 ∨");
            if (listVisible) {
                loadFloatingSongList();
                adapter.notifyDataSetChanged();
                if (currentSongIndex >= 0 && currentSongIndex < floatingSongList.size()) {
                    recyclerSongs.smoothScrollToPosition(currentSongIndex);
                }
            }
        });

        btnLyricToggle.setOnClickListener(v -> {
            isLyricVisible = !isLyricVisible;
            if (lyricWindowView != null) {
                lyricWindowView.setVisibility(isLyricVisible ? View.VISIBLE : View.GONE);
            }
        });

        btnLyricRotate.setOnClickListener(v -> {
            lyricRotation = (lyricRotation + 90) % 360;
            if (lyricWindowView != null) {
                lyricWindowView.setRotation(lyricRotation);
                if (lyricRotation == 90 || lyricRotation == 270) {
                    lyricParams.width = dpToPx(150);
                    lyricParams.height = dpToPx(320);
                } else {
                    lyricParams.width = dpToPx(320);
                    lyricParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                }
                if (lyricWindowView.getParent() != null) {
                    windowManager.updateViewLayout(lyricWindowView, lyricParams);
                }
            }
        });

        btnLyricLock.setOnClickListener(v -> {
            isLyricLocked = !isLyricLocked;
            if (isLyricLocked) {
                lyricParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                Toast.makeText(this, "歌词已锁定：触摸穿透", Toast.LENGTH_SHORT).show();
                btnLyricLock.setTextColor(Color.WHITE);
            } else {
                lyricParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                Toast.makeText(this, "歌词已解锁：可拖动", Toast.LENGTH_SHORT).show();
                btnLyricLock.setTextColor(Color.parseColor("#8B5CF6"));
            }
            if (lyricWindowView != null && lyricWindowView.getParent() != null) {
                windowManager.updateViewLayout(lyricWindowView, lyricParams);
            }
        });

        btnSearch.setOnClickListener(v -> showSearchDialog());

        adapter = new FloatingSongAdapter(floatingSongList, v -> {
            SongItem item = (SongItem) v.getTag();
            if (item == null) return;
            Intent intent = new Intent("ACTION_FLOATING_SELECT_SONG");
            intent.setPackage(getPackageName());
            intent.putExtra("type", item.type);
            if ("custom".equals(item.type)) intent.putExtra("customPath", item.customPath);
            else intent.putExtra("onlineId", item.onlineId);
            sendBroadcast(intent);
            btnToggleList.performClick();
        }, v -> false);
        recyclerSongs.setAdapter(adapter);

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ?
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        
        panelParams = new WindowManager.LayoutParams(
                dpToPx(300),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        panelParams.gravity = Gravity.TOP | Gravity.START;
        panelParams.x = 100;
        panelParams.y = 200;

        dragHandle.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = panelParams.x;
                        initialY = panelParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        panelParams.x = initialX + (int) (event.getRawX() - initialTouchX);
                        panelParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        if (floatingPanelView.getParent() != null) {
                            windowManager.updateViewLayout(floatingPanelView, panelParams);
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void showSearchDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("搜索歌曲");
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(8));

        final EditText input = new EditText(this);
        input.setHint("输入歌曲名或歌手");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        layout.addView(input);

        builder.setView(layout);
        builder.setPositiveButton("搜索", (dialog, which) -> {
            String query = input.getText().toString().trim();
            if (!query.isEmpty()) {
                Intent intent = new Intent("ACTION_FLOATING_SEARCH");
                intent.setPackage(getPackageName());
                intent.putExtra("query", query);
                sendBroadcast(intent);
                Toast.makeText(this, "正在后台搜索...", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("取消", null);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            } else {
                dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_PHONE);
            }
        }
        dialog.show();
    }

    private TextView createTextViewButton(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(11);
        tv.setTextColor(Color.WHITE);
        tv.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#33FFFFFF"));
        bg.setCornerRadius(dpToPx(6));
        tv.setBackground(bg);
        return tv;
    }

    private void createStandaloneLyricWindow() {
        LinearLayout lyricLayout = new LinearLayout(this);
        lyricLayout.setOrientation(LinearLayout.VERTICAL);
        lyricLayout.setGravity(Gravity.CENTER);
        lyricLayout.setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8));

        tvStandaloneLyricPrev = new TextView(this);
        tvStandaloneLyricPrev.setText("");
        tvStandaloneLyricPrev.setTextColor(Color.parseColor("#DDDDDD"));
        tvStandaloneLyricPrev.setTextSize(13);
        tvStandaloneLyricPrev.setGravity(Gravity.CENTER);
        tvStandaloneLyricPrev.setShadowLayer(4f, 1f, 1f, Color.BLACK);
        lyricLayout.addView(tvStandaloneLyricPrev);

        tvStandaloneLyricCurrent = new TextView(this);
        tvStandaloneLyricCurrent.setText("暂无歌词");
        tvStandaloneLyricCurrent.setTextColor(Color.parseColor("#8B5CF6"));
        tvStandaloneLyricCurrent.setTextSize(16);
        tvStandaloneLyricCurrent.setTypeface(null, Typeface.BOLD);
        tvStandaloneLyricCurrent.setGravity(Gravity.CENTER);
        tvStandaloneLyricCurrent.setShadowLayer(4f, 1f, 1f, Color.BLACK);
        
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dpToPx(6);
        lyricLayout.addView(tvStandaloneLyricCurrent, lp);

        FontUtils.applyToViewTree(lyricLayout);
        lyricWindowView = lyricLayout;

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ?
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;

        int initialFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        if (isLyricLocked) {
            initialFlags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }

        lyricParams = new WindowManager.LayoutParams(
                dpToPx(320),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                initialFlags,
                PixelFormat.TRANSLUCENT
        );
        lyricParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lyricParams.y = 150;

        lyricWindowView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (isLyricLocked) return false;
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = lyricParams.x;
                        initialY = lyricParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lyricParams.x = initialX + (int) (event.getRawX() - initialTouchX);
                        lyricParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        if (lyricWindowView.getParent() != null) {
                            windowManager.updateViewLayout(lyricWindowView, lyricParams);
                        }
                        return true;
                }
                return false;
            }
        });

        lyricWindowView.setVisibility(isLyricVisible ? View.VISIBLE : View.GONE);
        windowManager.addView(lyricWindowView, lyricParams);
    }

    private Button createRoundButton(String text, String bgColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextSize(14);
        btn.setTextColor(Color.WHITE);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(bgColor));
        d.setCornerRadius(dpToPx(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dpToPx(40), dpToPx(36));
        lp.setMargins(dpToPx(2), 0, dpToPx(2), 0);
        btn.setLayoutParams(lp);
        btn.setPadding(0, 0, 0, 0);
        return btn;
    }

    private void updateSeekUI(float touchX, float totalWidth) {
        if (lastDuration <= 0 || totalWidth <= 0) return;
        float percent = Math.max(0f, Math.min(1f, touchX / totalWidth));
        if (seekBar != null) seekBar.setProgress(percent);
        int seekMs = (int) (percent * lastDuration);
        tvDetailTime.setText(formatTime(seekMs) + " / " + formatTime(lastDuration));
    }

    private void updateClassicSeekUI(float touchX, float totalWidth) {
        if (lastDuration <= 0 || totalWidth <= 0) return;
        float percent = Math.max(0f, Math.min(1f, touchX / totalWidth));
        if (cProgressThumb != null) {
            FrameLayout.LayoutParams tLp = (FrameLayout.LayoutParams) cProgressThumb.getLayoutParams();
            tLp.leftMargin = (int) (percent * totalWidth) - dpToPx(6);
            cProgressThumb.setLayoutParams(tLp);
        }
        if (cProgressLine != null) {
            FrameLayout.LayoutParams pLp = (FrameLayout.LayoutParams) cProgressLine.getLayoutParams();
            pLp.width = (int) (percent * totalWidth);
            cProgressLine.setLayoutParams(pLp);
        }
        if (cTvDetailTime != null) {
            int seekMs = (int) (percent * lastDuration);
            cTvDetailTime.setText(formatTime(seekMs) + " / " + formatTime(lastDuration));
        }
    }

    private void rotateLyricWindow() {
        lyricRotation = (lyricRotation + 90) % 360;
        if (lyricWindowView != null && lyricParams != null) {
            lyricWindowView.setRotation(lyricRotation);
            if (lyricRotation == 90 || lyricRotation == 270) {
                lyricParams.width = dpToPx(150);
                lyricParams.height = dpToPx(320);
            } else {
                lyricParams.width = dpToPx(320);
                lyricParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            }
            if (lyricWindowView.getParent() != null) {
                windowManager.updateViewLayout(lyricWindowView, lyricParams);
            }
        }
    }

    private void toggleLyricLock(TextView button) {
        isLyricLocked = !isLyricLocked;
        if (lyricParams == null) return;
        if (isLyricLocked) {
            lyricParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            Toast.makeText(this, "歌词已锁定：触摸穿透", Toast.LENGTH_SHORT).show();
            if (button != null) button.setTextColor(Color.WHITE);
        } else {
            lyricParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            Toast.makeText(this, "歌词已解锁：可拖动", Toast.LENGTH_SHORT).show();
            if (button != null) button.setTextColor(Color.parseColor("#8B5CF6"));
        }
        if (lyricWindowView != null && lyricWindowView.getParent() != null) {
            windowManager.updateViewLayout(lyricWindowView, lyricParams);
        }
    }

    private void updateProgressUI(int currentMs, int totalMs) {
        lastCurrentPosition = currentMs;
        lastDuration = totalMs;

        if (!isUserSeeking && totalMs > 0) {
            float percent = (float) currentMs / totalMs;
            if (seekBar != null) seekBar.setProgress(percent);
            if (cProgressClickArea != null && cProgressClickArea.getWidth() > 0) {
                int width = cProgressClickArea.getWidth();
                if (cProgressThumb != null) {
                    FrameLayout.LayoutParams tLp = (FrameLayout.LayoutParams) cProgressThumb.getLayoutParams();
                    tLp.leftMargin = (int) (percent * width) - dpToPx(6);
                    cProgressThumb.setLayoutParams(tLp);
                }
                if (cProgressLine != null) {
                    FrameLayout.LayoutParams pLp = (FrameLayout.LayoutParams) cProgressLine.getLayoutParams();
                    pLp.width = (int) (percent * width);
                    cProgressLine.setLayoutParams(pLp);
                }
            }

            if (tvDetailTime != null) {
                tvDetailTime.setText(formatTime(currentMs) + " / " + formatTime(totalMs));
            }
            if (cTvDetailTime != null) {
                cTvDetailTime.setText(formatTime(currentMs) + " / " + formatTime(totalMs));
            }

            if (lyricTimes != null && !lyricTimes.isEmpty()) {
                int targetIdx = getLyricIndex(currentMs);
                if (targetIdx >= 0) {
                    tvStandaloneLyricCurrent.setText(lyricTexts.get(targetIdx));
                    tvStandaloneLyricPrev.setText(targetIdx > 0 ? lyricTexts.get(targetIdx - 1) : "");
                }
            }
        }
    }

    private int getLyricIndex(int currentMs) {
        if (lyricTimes == null || lyricTimes.isEmpty()) return -1;
        int idx = -1;
        for (int i = 0; i < lyricTimes.size(); i++) {
            if (currentMs >= lyricTimes.get(i)) {
                idx = i;
            } else {
                break;
            }
        }
        return idx;
    }

    private void updateUI(String songName, boolean isPlaying, boolean liked, String mode) {
        if (tvSongName != null) tvSongName.setText(songName != null ? songName : "未播放");
        if (btnPlay != null) btnPlay.setPlayState(isPlaying);

        isLiked = liked;
        if (btnLike != null) {
            btnLike.setGlyph(isLiked ? "❤" : "♡");
            btnLike.setTint(isLiked ? 0x66FF4081 : 0x33FFFFFF);
        }

        if (btnMode != null) {
            switch (mode) {
                case "0": btnMode.setGlyph("🔁"); break; // 顺序
                case "1": btnMode.setGlyph("🔂"); break; // 单曲
                case "2": btnMode.setGlyph("🔀"); break; // 随机
                case "3": btnMode.setGlyph("➡"); break; // 单次
                default: btnMode.setGlyph("🔁"); break;
            }
        }
        
        // 经典面板同步刷新
        if (cTvSongName != null) cTvSongName.setText(songName != null ? songName : "未播放");
        if (cBtnPlay != null) cBtnPlay.setText(isPlaying ? "Ⅱ" : "▶");
        if (cBtnLike != null) {
            cBtnLike.setText(liked ? "❤" : "♡");
            cBtnLike.setTextColor(liked ? Color.parseColor("#FF4081") : Color.WHITE);
        }
        if (cBtnMode != null) {
            switch (mode) {
                case "0": cBtnMode.setText("🔁"); break;
                case "1": cBtnMode.setText("🔂"); break;
                case "2": cBtnMode.setText("🔀"); break;
                case "3": cBtnMode.setText("➡"); break;
                default: cBtnMode.setText("🔁"); break;
            }
        }

        // 更新列表索引
        for (int i = 0; i < floatingSongList.size(); i++) {
            if (floatingSongList.get(i).name.equals(songName)) {
                currentSongIndex = i;
                break;
            }
        }
    }

    private void switchToPanel() {
        if (!isBallMode || transitionAnimating) return;
        final int targetX = ballCenterX();
        final int targetY = ballCenterY();
        isBallMode = false;

        panelParams.x = ballParams.x;
        panelParams.y = ballParams.y;

        try {
            if (floatingBallView != null
                    && floatingBallView instanceof com.barbatos.ui.ModToggleView) {
                ((com.barbatos.ui.ModToggleView) floatingBallView).setModOpen(true);
            }
            floatingPanelView.setVisibility(View.INVISIBLE);
            floatingPanelView.setAlpha(1f);
            floatingPanelView.setScaleX(1f);
            floatingPanelView.setScaleY(1f);
            floatingPanelView.setTranslationY(0f);
            windowManager.addView(floatingPanelView, panelParams);

            playOpenAnimation(floatingPanelView, targetX, targetY, new Runnable() {
                @Override
                public void run() {
                    try {
                        if (floatingBallView != null && floatingBallView.getParent() != null) {
                            windowManager.removeView(floatingBallView);
                        }
                    } catch (Exception ignored) {}
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
            isBallMode = true;
        }
    }

    private void switchToDog() {
        if (isBallMode || floatingPanelView == null || transitionAnimating) return;
        isBallMode = true;

        ballParams.x = panelParams.x;
        ballParams.y = panelParams.y;

        final View panel = floatingPanelView;
        final int targetX = ballParams.x + dpToPx(28);
        final int targetY = ballParams.y + dpToPx(28);

        Runnable finish = () -> {
            try {
                if (panel.getParent() != null) {
                    windowManager.removeView(panel);
                }
                panel.setVisibility(View.VISIBLE);
                if (floatingBallView.getParent() == null) {
                    floatingBallView.setAlpha(0f);
                    windowManager.addView(floatingBallView, ballParams);
                }
                if (floatingBallView instanceof com.barbatos.ui.ModToggleView) {
                    ((com.barbatos.ui.ModToggleView) floatingBallView).setModOpen(false);
                }
                floatingBallView.setAlpha(0f);
                floatingBallView.setScaleX(0.8f);
                floatingBallView.setScaleY(0.8f);
                floatingBallView.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(180)
                        .start();
            } catch (Exception e) {
                e.printStackTrace();
            }
        };

        // 先把悬浮球（透明）挂上，让面板收拢时能看到它原地“接住”
        try {
            if (floatingBallView.getParent() == null) {
                floatingBallView.setAlpha(0f);
                windowManager.addView(floatingBallView, ballParams);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (panel.getParent() != null) {
            playCloseAnimation(panel, targetX, targetY, finish);
        } else {
            finish.run();
        }
    }

    private void registerBroadcastReceiver() {
        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (action == null) return;
                switch (action) {
                    case "ACTION_UPDATE_FLOATING_STYLE":
                        if (prefs != null) rebuildFloatingUi();
                        break;
                    case "ACTION_UPDATE_FLOATING_ANIM":
                        updateFloatingAnim();
                        break;
                    case "ACTION_UPDATE_FLOATING":
                        String mode = intent.getStringExtra("play_mode");
                        updateUI(intent.getStringExtra("song_name"), 
                                intent.getBooleanExtra("is_playing", false),
                                intent.getBooleanExtra("is_liked", false),
                                mode != null ? mode : "0");
                        break;
                    case "ACTION_UPDATE_PROGRESS":
                        int cur = intent.getIntExtra("current_position", 0);
                        int dur = intent.getIntExtra("duration", 0);
                        updateProgressUI(cur, dur);
                        break;
                    case "ACTION_SYNC_LYRICS":
                        ArrayList<Long> times = (ArrayList<Long>) intent.getSerializableExtra("lyric_times");
                        ArrayList<String> texts = intent.getStringArrayListExtra("lyric_texts");
                        if (times != null && texts != null) {
                            lyricTimes = times;
                            lyricTexts = texts;
                        }
                        break;
                    case "ACTION_SYNC_LYRICS_EMPTY":
                        lyricTimes.clear();
                        lyricTexts.clear();
                        tvStandaloneLyricCurrent.setText("暂无歌词");
                        tvStandaloneLyricPrev.setText("");
                        break;
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction("ACTION_UPDATE_FLOATING");
        filter.addAction("ACTION_UPDATE_FLOATING_STYLE");
        filter.addAction("ACTION_UPDATE_FLOATING_ANIM");
        filter.addAction("ACTION_UPDATE_PROGRESS");
        filter.addAction("ACTION_SYNC_LYRICS");
        filter.addAction("ACTION_SYNC_LYRICS_EMPTY");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
    }

    private void sendCommand(String command, String extraKey, float extraValue) {
        Intent intent = new Intent("ACTION_FLOATING_CONTROL");
        intent.setPackage(getPackageName());
        intent.putExtra("command", command);
        if (extraKey != null) intent.putExtra(extraKey, extraValue);
        sendBroadcast(intent);
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density + 0.5f);
    }

    private String formatTime(int ms) {
        if (ms <= 0) return "00:00";
        int totalSec = ms / 1000;
        int min = totalSec / 60;
        int sec = totalSec % 60;
        return String.format("%02d:%02d", min, sec);
    }

    private void startForegroundService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    "floating_music_channel", "悬浮窗播放", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new NotificationCompat.Builder(this, "floating_music_channel")
                .setContentTitle("柠檬播放器")
                .setContentText("悬浮窗正在运行")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        startForeground(1, notification);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        cancelWindowAnimation();
        try {
            if (genieWindowManager != null) genieWindowManager.release();
        } catch (Throwable ignored) {}
        genieWindowManager = null;
        try {
            if (blurAnimator != null) blurAnimator.release();
        } catch (Throwable ignored) {}
        blurAnimator = null;
        try {
            if (floatingBallView != null && floatingBallView.getParent() != null) 
                windowManager.removeView(floatingBallView);
            if (floatingPanelView != null && floatingPanelView.getParent() != null) 
                windowManager.removeView(floatingPanelView);
            if (lyricWindowView != null && lyricWindowView.getParent() != null) 
                windowManager.removeView(lyricWindowView);
        } catch (Exception ignored) {}
        if (receiver != null) {
            try { unregisterReceiver(receiver); } catch (Exception ignored) {}
        }
    }

    static class SongItem {
        String name, type, customPath, onlineId;
        SongItem(String name, String type, String customPath, String onlineId) {
            this.name = name; this.type = type; this.customPath = customPath; this.onlineId = onlineId;
        }
    }

    class FloatingSongAdapter extends RecyclerView.Adapter<FloatingSongAdapter.ViewHolder> {
        private List<SongItem> songs;
        private View.OnClickListener clickListener;
        private View.OnLongClickListener longClickListener;

        FloatingSongAdapter(List<SongItem> songs, View.OnClickListener click, View.OnLongClickListener longClick) {
            this.songs = songs; this.clickListener = click; this.longClickListener = longClick;
        }

        @NonNull @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            TextView tv = new TextView(FloatingMusicService.this);
            tv.setTextSize(12);
            tv.setTextColor(Color.WHITE);
            tv.setPadding(dpToPx(12), dpToPx(10), dpToPx(12), dpToPx(10));
            tv.setSingleLine(true);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            return new ViewHolder(tv);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            SongItem song = songs.get(position);
            holder.textView.setText(song.name);
            holder.itemView.setTag(song);
            holder.itemView.setOnClickListener(clickListener);
            holder.itemView.setOnLongClickListener(longClickListener);
        }

        @Override
        public int getItemCount() { return songs.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView textView;
            ViewHolder(TextView tv) { super(tv); textView = tv; }
        }
    }
}