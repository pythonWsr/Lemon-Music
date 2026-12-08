/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

import com.barbatos.ui.yetaiboli.RealtimeBlurEngine;
import com.barbatos.ui.zuj.IOS26PillControls;
import com.barbatos.ui.zuj.IOSMotion;
import com.barbatos.ui.zuj.IOSTheme;

import java.util.ArrayList;

public final class BarbatosView extends View implements CardKeyVerificationPage.Host, UpdatesPage.Host {

    private static final String PREF_UI = "window_boat_ui";

    private static final int PAGE_HOME = 0;
    private static final int PAGE_MAIN = 1;
    private static final int PAGE_AIM = 2;
    private static final int PAGE_SETTINGS = 3;
    private static final int PAGE_UPDATES = 4;

    private static final int HIT_NAV = 1;
    private static final int HIT_TOGGLE = 2;
    private static final int HIT_SLIDER = 3;
    private static final int HIT_ACTION = 4;
    private static final int HIT_RADIO = 5;
    private static final int HIT_CLOSE = 6;
    private static final int HIT_CUSTOM_LANDING = 7;

    private static final int GESTURE_NONE = 0;
    private static final int GESTURE_PENDING = 1;
    private static final int GESTURE_SCROLL = 2;
    private static final int GESTURE_SLIDER = 3;
    private static final int GESTURE_WINDOW = 4;
    private static final int GESTURE_CUSTOM = 5;
    private static final int GESTURE_RESIZE = 6;

    private static final int INVALID_POINTER = -1;

    private static final String ID_MATERIAL_PANEL = "material_panel";
    private static final String ID_BACKGROUND_BLUR = "background_blur";
    private static final String ID_BACKGROUND_BLUR_STRENGTH = "background_blur_strength";
    private static final String ID_BACKGROUND_PICK = "background_pick";
    private static final String ID_BACKGROUND_CLEAR = "background_clear";
    private static final String ID_AVATAR_PICK = "avatar_pick";
    private static final String ID_AVATAR_RESET = "avatar_reset";
    private static final String ID_CORNER = "corner";
    private static final String ID_ANIMATION = "animation";
    private static final String ID_LANDING = "landing";
    private static final String ID_MODAL_CLOSE = "modal_close";
    private static final String ID_CUSTOM_CONFIRM = "custom_confirm";

    private static final String[] NAV_LABELS = {
            "主页声明", "主要功能", "瞄准功能", "程序设置", "更新公告"
    };

    private static final String[] LANDING_LABELS = {
            "左上", "右上", "左下", "右下", "中间", "正下方", "正上方", "自定义"
    };

    private static final OverlaySettings.LandingPreset[] LANDING_VALUES = {
            OverlaySettings.LandingPreset.TOP_LEFT,
            OverlaySettings.LandingPreset.TOP_RIGHT,
            OverlaySettings.LandingPreset.BOTTOM_LEFT,
            OverlaySettings.LandingPreset.BOTTOM_RIGHT,
            OverlaySettings.LandingPreset.CENTER,
            OverlaySettings.LandingPreset.BOTTOM_CENTER,
            OverlaySettings.LandingPreset.TOP_CENTER,
            OverlaySettings.LandingPreset.CUSTOM
    };

    private static final class Hit {
        final RectF bounds = new RectF();
        String id;
        int type;
        int value;

        void set(String newId, int newType, int newValue,
                 float left, float top, float right, float bottom) {
            id = newId;
            type = newType;
            value = newValue;
            bounds.set(left, top, right, bottom);
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint.FontMetrics fontMetrics = new Paint.FontMetrics();
    private final Path windowPath = new Path();
    private final Path avatarPath = new Path();
    private final RectF windowRect = new RectF();
    private final RectF scratchRect = new RectF();
    private final ArrayList<Hit> hits = new ArrayList<Hit>();
    private final ArrayList<String> declarationLines = new ArrayList<String>();
    private final IOSMotion.Spring navSelectionSpring =
            new IOSMotion.Spring(0f).configure(0.30f, 0.82f, true);
    private int hitCount;
    private int modalHitStart;

    private final float density;
    private final float scaledDensity;
    private final float touchSlop;
    private final UnifiedConfigStore preferences;
    private final OverlaySettings overlaySettings;
    private final RealtimeBlurEngine popupBlurEngine = new RealtimeBlurEngine();
    private final RealtimeBlurEngine backgroundBlurEngine = new RealtimeBlurEngine();
    private final IOSTheme iosTheme;
    private final IOS26PillControls pillControls = new IOS26PillControls();
    private final CardKeyVerificationPage cardKeyPage;
    private final UpdatesPage updatesPage;

    private Bitmap avatarBitmap;
    private Bitmap backgroundBitmap;
    private Bitmap blurredBackgroundBitmap;
    private boolean backgroundBlurDirty;
    private boolean backgroundBlurRefreshPosted;
    private String backgroundId = "";
    private final Runnable refreshBackgroundBlur = new Runnable() {
        @Override public void run() {
            backgroundBlurRefreshPosted = false;
            backgroundBlurDirty = true;
            invalidate();
        }
    };

    private int windowScreenX;
    private int windowScreenY;
    private int declaredWidth;
    private int declaredHeight;
    private int page = PAGE_HOME;
    private float pageTransition = 1f;
    private int pageTransitionDirection = 1;
    private long pageTransitionStart;

    private float cornerRadiusDp;
    private float cornerRadiusPx;
    private float sidebarWidth;
    private float topBarHeight;
    private float contentLeft;
    private float contentTop;
    private float contentRight;
    private float contentBottom;
    private float contentScroll;
    private float maxContentScroll;

    private boolean modalRequested;
    private boolean modalVisible;
    private float modalProgress;
    private long modalAnimationStart;
    private float modalAnimationFrom;
    private float modalAnimationTo;
    private final RectF modalRect = new RectF();
    private Bitmap popupSceneBitmap;
    private Bitmap popupBlurBitmap;
    private float modalScroll;
    private float modalMaxScroll;
    private float customLandingX;
    private float customLandingY;
    private boolean backgroundBlurEnabled;
    private float backgroundBlurStrength = 0.72f;

    private boolean authLocked = true;

    private int activePointerId = INVALID_POINTER;
    private int gesture = GESTURE_NONE;
    private Hit capturedHit;
    private float downX;
    private float downY;
    private float downRawX;
    private float downRawY;
    private float lastRawX;
    private float lastRawY;
    private float lastX;
    private float lastY;
    private float downScroll;
    private int downWindowX;
    private int downWindowY;
    private int downWindowWidth;
    private int downWindowHeight;

    private boolean attached;
    private boolean released;
    private boolean resizeInProgress;
    private boolean keyboardRequested;
    private int keyboardAttempt;
    private boolean windowMovePosted;
    private int pendingWindowX;
    private int pendingWindowY;
    private final Runnable applyWindowMove = new Runnable() {
        @Override public void run() {
            windowMovePosted = false;
            OverlayService service = OverlayService.instance;
            if (service != null) service.moveModTo(pendingWindowX, pendingWindowY);
        }
    };
    private final Runnable showKeyboardAttempt = new Runnable() {
        @Override public void run() {
            if (!keyboardRequested || !authLocked || !isAttachedToWindow()) return;
            Object value = getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (value instanceof InputMethodManager && hasWindowFocus() && hasFocus()) {
                InputMethodManager manager = (InputMethodManager) value;
                if (keyboardAttempt == 0) manager.restartInput(BarbatosView.this);
                boolean shown = manager.showSoftInput(BarbatosView.this,
                        InputMethodManager.SHOW_FORCED);
                if (shown) {
                    keyboardRequested = false;
                    keyboardAttempt = 0;
                    return;
                }
            }
            if (++keyboardAttempt < 10) postDelayed(this, 120L);
            else keyboardRequested = false;
        }
    };
    private long lastMotionFrameNanos;
    private float currentMotionDt = 0.016f;
    private float uiScale = 1f;
    private float uiOffsetX;
    private float uiOffsetY;

    public BarbatosView(Context context) {
        super(context);
        cardKeyPage = new CardKeyVerificationPage(this);
        updatesPage = new UpdatesPage(context, this);
        density = Math.max(1f, getResources().getDisplayMetrics().density);
        scaledDensity = Math.max(1f, getResources().getDisplayMetrics().scaledDensity);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        preferences = UnifiedConfigStore.get(context);
        migrateLegacyUiPreferences(context);
        overlaySettings = new OverlaySettings(context);
        cornerRadiusDp = overlaySettings.getWindowCornerRadiusDp();
        cornerRadiusPx = cornerRadiusDp * density;

        iosTheme = new IOSTheme(density, scaledDensity);
        syncMaterialTheme();
        pillControls.setAccentColor(iosTheme.getAccentColor());

        customLandingX = overlaySettings.getCustomNormalizedX();
        customLandingY = overlaySettings.getCustomNormalizedY();
        backgroundBlurEnabled = preferences.getBoolean("background_blur_enabled", true);
        backgroundBlurStrength = clamp(preferences.getFloat(
                "background_blur_strength", 0.72f), 0f, 1f);
        authLocked = !cardKeyPage.isProcessVerified();

        paint.setStyle(Paint.Style.FILL);
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        setBackgroundColor(Color.TRANSPARENT);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setClickable(true);
    }

    private void migrateLegacyUiPreferences(Context context) {
        if (preferences.contains("ui_settings_legacy_migrated")) return;
        SharedPreferences legacy = context.getSharedPreferences(PREF_UI, Context.MODE_PRIVATE);
        UnifiedConfigStore.Editor editor = preferences.edit();
        if (!preferences.contains("background_blur_enabled")
                && legacy.contains("background_blur_enabled")) {
            editor.putBoolean("background_blur_enabled",
                    legacy.getBoolean("background_blur_enabled", true));
        }
        if (!preferences.contains("background_blur_strength")
                && legacy.contains("background_blur_strength")) {
            editor.putFloat("background_blur_strength",
                    legacy.getFloat("background_blur_strength", 0.72f));
        }
        editor.putBoolean("ui_settings_legacy_migrated", true).apply();
    }

    public void setModBounds(int width, int height, int x, int y) {
        declaredWidth = Math.max(1, width);
        declaredHeight = Math.max(1, height);
        windowScreenX = x;
        windowScreenY = y;
        invalidate();
    }

    public void setModPosition(int x, int y) {
        windowScreenX = x;
        windowScreenY = y;
    }

    public void applyBackgroundBitmap(Bitmap bitmap, String id) {
        if (bitmap == null || bitmap.isRecycled()) return;
        backgroundBitmap = bitmap;
        blurredBackgroundBitmap = null;
        backgroundBlurDirty = true;
        backgroundId = id == null ? "" : id;
        invalidate();
    }

    public void clearBackground() {
        backgroundBitmap = null;
        blurredBackgroundBitmap = null;
        backgroundBlurDirty = false;
        backgroundId = "";
        invalidate();
    }

    public void setAvatarBitmap(Bitmap bitmap) {
        avatarBitmap = bitmap != null && !bitmap.isRecycled() ? bitmap : null;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        cardKeyPage.setInputTarget(this);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredW = declaredWidth > 0 ? declaredWidth : dpInt(760f);
        int desiredH = declaredHeight > 0 ? declaredHeight : dpInt(700f);
        setMeasuredDimension(resolveSize(desiredW, widthMeasureSpec),
                resolveSize(desiredH, heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        windowRect.set(0f, 0f, width, height);
        uiScale = Math.min(width / 533.0f, height / 417.0f);
        uiOffsetX = (width - 533.0f * uiScale) * 0.5f;
        uiOffsetY = (height - 417.0f * uiScale) * 0.5f;
        cornerRadiusPx = cornerRadiusDp * uiScale;
        sidebarWidth = width * (162.0f / 533.0f);
        topBarHeight = dp(42f);
        contentLeft = sidebarWidth;
        contentTop = topBarHeight;
        contentRight = width;
        contentBottom = height;
        rebuildWindowPath();
        clampScrolls();
        if (!resizeInProgress) {
            backgroundBlurDirty = true;
            releasePopupScene();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() <= 0 || getHeight() <= 0) return;
        if (authLocked) {
            canvas.drawColor(0xFFF1F1F3);
            drawVerificationPage(canvas);
            return;
        }
        updateModalAnimation();
        updatePageTransition();
        currentMotionDt = updateMotionDeltaSeconds();
        beginHits();

        int saveWindow = canvas.save();
        canvas.clipPath(windowPath);
        drawBase(canvas);
        drawSidebar(canvas);
        drawTopBar(canvas);
        drawPage(canvas);
        drawGlassEdges(canvas);
        drawResizeHandle(canvas);
        canvas.restoreToCount(saveWindow);

        if (modalVisible || modalProgress > 0f) {
            int modalClip = canvas.save();
            canvas.clipPath(windowPath);
            drawModal(canvas);
            canvas.restoreToCount(modalClip);
        }
        if (modalProgress > 0f && modalProgress < 1f) postInvalidateOnAnimation();
    }

    private void drawBase(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFF1F1F3);
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), paint);
        if (backgroundBitmap != null && !backgroundBitmap.isRecycled()) {
            Bitmap source = backgroundBitmap;
            if (backgroundBlurEnabled) {
                ensureBackgroundBlurCache();
                if (blurredBackgroundBitmap != null && !blurredBackgroundBitmap.isRecycled()) {
                    source = blurredBackgroundBitmap;
                }
            }
            canvas.drawBitmap(source, null, windowRect, paint);
            paint.setColor(0x48FFFFFF);
            canvas.drawRect(sidebarWidth, 0f, getWidth(), getHeight(), paint);
        }
        paint.setColor(0xEAD5D5D8);
        canvas.drawRect(0f, 0f, sidebarWidth, getHeight(), paint);
    }

    private void ensureBackgroundBlurCache() {
        if (!backgroundBlurDirty || backgroundBitmap == null || backgroundBitmap.isRecycled()) return;
        backgroundBlurDirty = false;
        float curvedStrength = backgroundBlurStrength * backgroundBlurStrength;
        blurredBackgroundBitmap = backgroundBlurEngine.blur(backgroundBitmap,
                curvedStrength <= 0.001f ? 0f : 2f + 50f * curvedStrength, 5, false);
    }

    private void drawGlassEdges(Canvas canvas) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, density));
        paint.setColor(iosTheme.hasGlassMaterial() ? 0x9AFFFFFF : 0x38FFFFFF);
        scratchRect.set(density * 0.5f, density * 0.5f,
                getWidth() - density * 0.5f, getHeight() - density * 0.5f);
        canvas.drawRoundRect(scratchRect, cornerRadiusPx, cornerRadiusPx, paint);
        paint.setColor(0x26000000);
        canvas.drawLine(sidebarWidth, topBarHeight, sidebarWidth, getHeight(), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawResizeHandle(Canvas canvas) {
        float size = dp(26f);
        float left = getWidth() - size;
        float top = getHeight() - size;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Math.max(dp(1.4f), 1f));
        paint.setColor(0x8AFFFFFF);
        canvas.drawLine(left + dp(9f), top + dp(20f), left + dp(20f), top + dp(9f), paint);
        canvas.drawLine(left + dp(14f), top + dp(21f), left + dp(21f), top + dp(14f), paint);
        paint.setColor(0x553B4852);
        canvas.drawLine(left + dp(8f), top + dp(19f), left + dp(19f), top + dp(8f), paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawTopBar(Canvas canvas) {
        paint.setColor(iosTheme.hasGlassMaterial() ? 0x90FFFFFF : 0xFFF8F8FA);
        canvas.drawRect(sidebarWidth, 0f, getWidth(), topBarHeight, paint);
        paint.setColor(0x1F787880);
        canvas.drawRect(sidebarWidth, topBarHeight - Math.max(1f, density),
                getWidth(), topBarHeight, paint);

        float dotR = dp(6.3f);
        float startX = dp(18f);
        float cy = topBarHeight * 0.5f;
        int[] colors = {0xFFFF5F57, 0xFFFFBD2E, 0xFF28C840};
        for (int i = 0; i < 3; i++) {
            paint.setColor(colors[i]);
            canvas.drawCircle(startX + i * dp(20f), cy, dotR, paint);
        }
        addHit(ID_MODAL_CLOSE, HIT_CLOSE, 0,
                startX - dp(15f), cy - dp(20f), startX + dp(55f), cy + dp(20f));

        setText(0xFF2B2B30, sp(17f), true, Paint.Align.CENTER);
        drawCenteredText(canvas, NAV_LABELS[page], (sidebarWidth + getWidth()) * 0.5f,
                0f, topBarHeight);
    }

    private void drawSidebar(Canvas canvas) {
    float pad = dp(16f);
    float avatarSize = clamp(sidebarWidth * 0.32f, dp(34f), dp(58f));
    float avatarX = pad;
    float avatarY = dp(58f);
    drawAvatar(canvas, avatarX, avatarY, avatarSize);

    setText(0xFF29292D, sp(16f), true, Paint.Align.LEFT);
    canvas.drawText("窗影归舟", avatarX + avatarSize + dp(11f),
            avatarY + avatarSize * 0.43f, textPaint);
    setText(0xFF626268, sp(11.5f), false, Paint.Align.LEFT);
    canvas.drawText("默檐 / Hush", avatarX + avatarSize + dp(11f),
            avatarY + avatarSize * 0.72f, textPaint);
    setText(0xFF3E3E44, sp(10.5f), true, Paint.Align.LEFT);
    canvas.drawText("Shadowbound Voyage", pad, avatarY + avatarSize + dp(18f), textPaint);
    drawSidebarStatus(canvas, "运行状态", "正常", pad,
            avatarY + avatarSize + dp(28f), sidebarWidth - pad * 2f, 0xFF30D158);
    drawSidebarStatus(canvas, "组件版本", "         2.0", pad,
            avatarY + avatarSize + dp(51f), sidebarWidth - pad * 2f, 0xFF0A84FF);

    float navTop = Math.max(dp(188f), avatarY + avatarSize + dp(84f));
    float navHeight = dp(36f);
    float navStep = navHeight + dp(5f);
    navSelectionSpring.setTarget(page);
    float selectedPosition = navSelectionSpring.update(currentMotionDt);
    if (!navSelectionSpring.isAtRest()) postInvalidateOnAnimation();
    float selectedY = navTop + selectedPosition * navStep;
    paint.setColor(0x667A7A80);
    scratchRect.set(dp(10f), selectedY, sidebarWidth - dp(10f), selectedY + navHeight);
    canvas.drawRoundRect(scratchRect, dp(9f), dp(9f), paint);
    for (int i = 0; i < NAV_LABELS.length; i++) {
        float y = navTop + i * navStep;
        boolean selected = page == i;
        // 绘制图标
        drawNavIcon(canvas, i, dp(22f), y + dp(13f), dp(22f), dp(22f));
        setText(0xFF2C2C31, sp(14.5f), selected, Paint.Align.LEFT);
        drawCenteredText(canvas, NAV_LABELS[i], dp(54f), y, y + navHeight);
        addHit("nav_" + i, HIT_NAV, i, dp(8f), y - dp(2f),
                sidebarWidth - dp(6f), y + navHeight + dp(2f));
    }
}

/**
 * 根据索引绘制对应的导航图标
 */
private void drawNavIcon(Canvas canvas, int index, float left, float top,
                         float width, float height) {
    int resId;
    switch (index) {
        case PAGE_MAIN: resId = android.R.drawable.ic_menu_compass; break;
        case PAGE_AIM: resId = android.R.drawable.ic_menu_mylocation; break;
        case PAGE_SETTINGS: resId = android.R.drawable.ic_menu_manage; break;
        case PAGE_UPDATES: resId = android.R.drawable.ic_menu_info_details; break;
        case PAGE_HOME:
        default: resId = android.R.drawable.ic_menu_myplaces; break;
    }
    android.graphics.drawable.Drawable d = getResources().getDrawable(resId);
    d.setBounds(Math.round(left), Math.round(top),
            Math.round(left + width), Math.round(top + height));
    d.draw(canvas);
}

    private void drawSidebarStatus(Canvas canvas, String label, String value,
                                   float x, float y, float width, int accent) {
        float height = dp(18f);
        paint.setColor(0xB8FFFFFF);
        scratchRect.set(x, y, x + width, y + height);
        canvas.drawRoundRect(scratchRect, height * 0.5f, height * 0.5f, paint);
        paint.setColor(accent);
        canvas.drawCircle(x + width - dp(8f), y + height * 0.5f, dp(3f), paint);
        setText(0xFF3A3A40, sp(9.5f), false, Paint.Align.LEFT);
        drawCenteredText(canvas, label, x + dp(7f), y, y + height);
        setText(0xFF66666D, sp(8.5f), false, Paint.Align.RIGHT);
        drawCenteredText(canvas, value, x + width - dp(15f), y, y + height);
    }

    private int navColor(int index) {
        switch (index) {
            case PAGE_MAIN: return 0xFF30D158;
            case PAGE_AIM: return 0xFFFF9F0A;
            case PAGE_SETTINGS: return 0xFFBF5AF2;
            case PAGE_UPDATES: return 0xFF64D2FF;
            case PAGE_HOME:
            default: return 0xFF0A84FF;
        }
    }

    private void drawAvatar(Canvas canvas, float x, float y, float size) {
        scratchRect.set(x, y, x + size, y + size);
        if (avatarBitmap != null && !avatarBitmap.isRecycled()) {
            int save = canvas.save();
            avatarPath.reset();
            avatarPath.addOval(scratchRect, Path.Direction.CW);
            canvas.clipPath(avatarPath);
            canvas.drawBitmap(avatarBitmap, null, scratchRect, paint);
            canvas.restoreToCount(save);
        } else {
            paint.setColor(0xFF3A8DFF);
            canvas.drawCircle(x + size * 0.5f, y + size * 0.5f, size * 0.5f, paint);
            paint.setColor(0x42FFFFFF);
            canvas.drawCircle(x + size * 0.35f, y + size * 0.30f, size * 0.29f, paint);
            setText(Color.WHITE, sp(18f), true, Paint.Align.CENTER);
            drawCenteredText(canvas, "默", x + size * 0.5f, y, y + size);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, density));
        paint.setColor(0x8AFFFFFF);
        canvas.drawOval(scratchRect, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawPage(Canvas canvas) {
        float viewportHeight = Math.max(1f, contentBottom - contentTop);
        int save = canvas.save();
        canvas.clipRect(contentLeft, contentTop, contentRight, contentBottom);
        float easedTransition = IOSMotion.smootherstep(pageTransition);
        float transitionOffset = (1f - easedTransition) * dp(24f) * pageTransitionDirection;
        canvas.translate(transitionOffset, 0f);
        paint.setAlpha(Math.round(255f * easedTransition));
        textPaint.setAlpha(Math.round(255f * easedTransition));
        float pad = dp(12f);
        float x = contentLeft + pad;
        float width = Math.max(dp(120f), contentRight - contentLeft - pad * 2f);
        float y = contentTop + dp(10f) - contentScroll;
        float startY = y;

        if (page == PAGE_HOME) y = drawHomePage(canvas, x, y, width);
        else if (page == PAGE_MAIN) y = drawMainPage(canvas, x, y, width);
        else if (page == PAGE_AIM) y = drawAimPage(canvas, x, y, width);
        else if (page == PAGE_SETTINGS) y = drawSettingsPage(canvas, x, y, width);
        else {
            RectF updateBounds = new RectF(contentLeft, contentTop, contentRight, contentBottom);
            updatesPage.draw(canvas, updateBounds);
            y = contentBottom;
        }

        float contentHeight = Math.max(0f, y - startY + dp(26f));
        maxContentScroll = Math.max(0f, contentHeight - viewportHeight);
        contentScroll = clamp(contentScroll, 0f, maxContentScroll);
        paint.setAlpha(255);
        textPaint.setAlpha(255);
        canvas.restoreToCount(save);
        drawScrollIndicator(canvas, contentScroll, maxContentScroll,
                contentLeft, contentTop, contentRight, contentBottom);
    }

    private float drawHomePage(Canvas canvas, float x, float y, float width) {
        y = drawSectionHeader(canvas, "关于窗影归舟", 0xFF0A84FF, x, y, width);
String declaration = "窗影归舟是一套悬浮窗交互与视觉演示界面。\n"
                   + "界面由默檐(Hush)设计与维护。\n"
                   + "窗影归舟来自·默檐 -  2026 默檐 版权所有2026/8/2 10:48。\n"
                   + "免责声明：本项目仅供学习、交流与合法用途，开发者本意不在于造成任何不良影响。\n"
                   + "使用者应遵守适用法律法规，并自行承担因不当使用所产生的责任。";
        setText(0xFF66666E, sp(14f), false, Paint.Align.LEFT);
        float wrapWidth = Math.max(1f, width - dp(36f));
        // 断行结果缓存:主页声明文本每帧重排会反复调用 breakText,滚动/动画期间浪费 CPU。
        float declarationWrapWidth = 0;
		if (Math.abs(wrapWidth - declarationWrapWidth) > 0.5f) {
            wrapDeclaration(declaration, wrapWidth);
            declarationWrapWidth = wrapWidth;
        }
        float lineHeight = dp(25f);
        float cardH = dp(58f) + Math.max(1, declarationLines.size()) * lineHeight;
        drawCard(canvas, x, y, width, cardH);
        setText(0xFF202124, sp(18f), true, Paint.Align.LEFT);
        canvas.drawText("声明", x + dp(18f), y + dp(34f), textPaint);
        setText(0xFF66666E, sp(14f), false, Paint.Align.LEFT);
        float lineY = y + dp(67f);
        for (int i = 0; i < declarationLines.size(); i++) {
            canvas.drawText(declarationLines.get(i), x + dp(18f), lineY, textPaint);
            lineY += lineHeight;
        }
        float cardBottom = y + cardH;
        
		return 0;
	}

    private float drawMainPage(Canvas canvas, float x, float y, float width) {
        return y;
    }

    private float drawAimPage(Canvas canvas, float x, float y, float width) {
        return y;
    }

    private float drawSettingsPage(Canvas canvas, float x, float y, float width) {
        y = drawSectionHeader(canvas, "界面设置", 0xFFBF5AF2, x, y, width);
        drawCard(canvas, x, y, width, dp(54f + 68f + 54f));
        y = drawToggleRow(canvas, ID_BACKGROUND_BLUR, "背景模糊",
                "二级页面打开时使用缓存高斯模糊", backgroundBlurEnabled, x, y, width);
        y = drawSliderRow(canvas, ID_BACKGROUND_BLUR_STRENGTH, "模糊强度",
                backgroundBlurStrength, 0f, 1f, x, y, width);
        y = drawNavigationRow(canvas, ID_MATERIAL_PANEL, "调节",
                "组件、窗口圆角、动画与关闭落点", x, y, width);

        y += dp(12f);
        y = drawSectionHeader(canvas, "个性化", 0xFF0A84FF, x, y, width);
        drawCard(canvas, x, y, width, dp(4f * 54f));
        y = drawActionRow(canvas, ID_BACKGROUND_PICK, "从相册选择背景",
                "图片只作为界面背景,不启动实时模糊", true, x, y, width);
        y = drawActionRow(canvas, ID_BACKGROUND_CLEAR, "清除背景图片",
                backgroundBitmap == null ? "当前没有图片背景" : "恢复系统浅色背景",
                backgroundBitmap != null, x, y, width);
        y = drawActionRow(canvas, ID_AVATAR_PICK, "更换用户头像",
                "只保留当前头像,下次启动继续使用", true, x, y, width);
        y = drawActionRow(canvas, ID_AVATAR_RESET, "恢复默认头像",
                "删除已保存的自定义头像", avatarBitmap != null, x, y, width);
        return y;
    }

    private float drawSectionHeader(Canvas canvas, String title, int color,
                                    float x, float y, float width) {
        paint.setColor(color);
        canvas.drawRoundRect(x, y + dp(2f), x + dp(28f), y + dp(30f),
                dp(7f), dp(7f), paint);
        paint.setColor(0x5AFFFFFF);
        canvas.drawCircle(x + dp(14f), y + dp(16f), dp(4f), paint);
        setText(0xFF2B2B30, sp(17f), true, Paint.Align.LEFT);
        canvas.drawText(title, x + dp(40f), y + dp(23f), textPaint);
        return y + dp(44f);
    }

    private float drawInfoRow(Canvas canvas, String title, String detail,
                              float x, float y, float width) {
        float height = dp(54f);
        drawRowSurface(canvas, x, y, width, height, false);
        setText(0xFF202124, sp(15f), true, Paint.Align.LEFT);
        canvas.drawText(title, x + dp(16f), y + dp(29f), textPaint);
        setText(0xFF74747C, sp(12.5f), false, Paint.Align.LEFT);
        canvas.drawText(detail, x + dp(16f), y + dp(40f), textPaint);
        drawSeparator(canvas, x + dp(12f), y + height, width - dp(24f));
        return y + height;
    }

    private float drawToggleRow(Canvas canvas, String id, String title, String detail,
                                boolean checked, float x, float y, float width) {
        float height = dp(54f);
        drawRowSurface(canvas, x, y, width, height, isCaptured(id));
        setText(0xFF202124, sp(13.5f), true, Paint.Align.LEFT);
        canvas.drawText(title, x + dp(12f), y + dp(21f), textPaint);
        setText(0xFF74747C, sp(10.5f), false, Paint.Align.LEFT);
        canvas.drawText(detail, x + dp(12f), y + dp(40f), textPaint);
        float controlWidth = dp(38f);
        float controlHeight = dp(18f);
        boolean animating = pillControls.drawToggle(canvas, id, checked, isCaptured(id),
                x + width - dp(50f), y + (height - controlHeight) * 0.5f,
                controlWidth, controlHeight, currentMotionDt);
        if (animating) postInvalidateOnAnimation();
        drawSeparator(canvas, x + dp(12f), y + height, width - dp(24f));
        addHit(id, HIT_TOGGLE, 0, x, y, x + width, y + height);
        return y + height;
    }

    private float drawSliderRow(Canvas canvas, String id, String title, float value,
                                float min, float max, float x, float y, float width) {
        float height = dp(68f);
        drawRowSurface(canvas, x, y, width, height, isCaptured(id));
        setText(0xFF202124, sp(15f), true, Paint.Align.LEFT);
        canvas.drawText(title, x + dp(16f), y + dp(29f), textPaint);
        setText(0xFF74747C, sp(12f), false, Paint.Align.RIGHT);
        canvas.drawText(formatValue(value), x + width - dp(16f), y + dp(29f), textPaint);
        float trackLeft = x + dp(18f);
        float trackRight = x + width - dp(18f);
        float trackY = y + dp(49f);
        float normalized = max > min ? clamp((value - min) / (max - min), 0f, 1f) : 0f;
        pillControls.drawSlider(canvas, normalized, isCaptured(id),
                trackLeft, trackY, trackRight, dp(6f), dp(40f), dp(24f));
        drawSeparator(canvas, x + dp(16f), y + height, width - dp(32f));
        addHit(id, HIT_SLIDER, 0, trackLeft - dp(8f), y + dp(30f),
                trackRight + dp(8f), y + height);
        return y + height;
    }

    private float drawNavigationRow(Canvas canvas, String id, String title, String detail,
                                    float x, float y, float width) {
        float height = dp(54f);
        drawRowSurface(canvas, x, y, width, height, isCaptured(id));
        setText(0xFF202124, sp(15.5f), true, Paint.Align.LEFT);
        canvas.drawText(title, x + dp(12f), y + dp(21f), textPaint);
        setText(0xFF74747C, sp(12f), false, Paint.Align.LEFT);
        canvas.drawText(detail, x + dp(12f), y + dp(40f), textPaint);
        setText(0xFF9A9AA2, sp(25f), false, Paint.Align.CENTER);
        drawCenteredText(canvas, "›", x + width - dp(22f), y, y + height);
        drawSeparator(canvas, x + dp(16f), y + height, width - dp(32f));
        addHit(id, HIT_ACTION, 0, x, y, x + width, y + height);
        return y + height;
    }

    private float drawActionRow(Canvas canvas, String id, String title, String detail,
                                boolean enabled, float x, float y, float width) {
        float height = dp(54f);
        drawRowSurface(canvas, x, y, width, height, enabled && isCaptured(id));
        int alphaColor = enabled ? 0xFF202124 : 0xFFAAAAAF;
        setText(alphaColor, sp(15.5f), true, Paint.Align.LEFT);
        canvas.drawText(title, x + dp(12f), y + dp(21f), textPaint);
        setText(enabled ? 0xFF74747C : 0xFFB4B4B9, sp(12f), false, Paint.Align.LEFT);
        canvas.drawText(detail, x + dp(12f), y + dp(40f), textPaint);
        paint.setColor(enabled ? iosTheme.getAccentColor() : 0xFFBEBEC4);
        canvas.drawCircle(x + width - dp(24f), y + height * 0.5f, dp(5f), paint);
        drawSeparator(canvas, x + dp(16f), y + height, width - dp(32f));
        if (enabled) addHit(id, HIT_ACTION, 0, x, y, x + width, y + height);
        return y + height;
    }

    private void drawCard(Canvas canvas, float x, float y, float width, float height) {
        paint.setColor(0xC8FFFFFF);
        scratchRect.set(x, y, x + width, y + height);
        canvas.drawRoundRect(scratchRect, dp(9f), dp(9f), paint);
    }

    private void drawRowSurface(Canvas canvas, float x, float y, float width,
                                float height, boolean pressed) {
        if (pressed) {
            paint.setColor(0x24FFFFFF);
            scratchRect.set(x, y, x + width, y + height);
            canvas.drawRoundRect(scratchRect, dp(8f), dp(8f), paint);
        }
    }

    private float updateMotionDeltaSeconds() {
        long now = System.nanoTime();
        float delta = lastMotionFrameNanos == 0L ? 0.016f
                : Math.min(0.05f, (now - lastMotionFrameNanos) / 1000000000f);
        lastMotionFrameNanos = now;
        return delta;
    }

    private static int blendColor(int from, int to, float amount) {
        float t = clamp(amount, 0f, 1f);
        int a = (int) (((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * t);
        int r = (int) (((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * t);
        int g = (int) (((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * t);
        int b = (int) ((from & 255) + ((to & 255) - (from & 255)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private void drawSeparator(Canvas canvas, float x, float y, float width) {
        paint.setColor(0x4D8A8A8F);
        canvas.drawRect(x, y - Math.max(1f, density * 0.6f), x + width, y, paint);
    }

    private void drawScrollIndicator(Canvas canvas, float scroll, float max,
                                     float left, float top, float right, float bottom) {
        if (max <= 0f) return;
        float viewport = bottom - top;
        float thumbH = Math.max(dp(34f), viewport * viewport / (viewport + max));
        float travel = Math.max(0f, viewport - thumbH - dp(12f));
        float y = top + dp(6f) + travel * (scroll / max);
        paint.setColor(0x50787880);
        canvas.drawRoundRect(right - dp(5f), y, right - dp(2f), y + thumbH,
                dp(2f), dp(2f), paint);
    }

    private void drawVerificationPage(Canvas canvas) {
        float targetWidth = getWidth() * 0.66f;
        float targetHeight = getHeight() * 0.66f;
        float designWidth = Math.max(1f, 400f * density);
        float designHeight = Math.max(1f, 370f * density);
        float scale = Math.min(targetWidth / designWidth, targetHeight / designHeight);
        float left = (getWidth() - designWidth * scale) * 0.5f;
        float top = (getHeight() - designHeight * scale) * 0.5f;
        int save = canvas.save();
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        cardKeyPage.draw(canvas, new android.graphics.Rect(0, 0,
                Math.max(1, Math.round(designWidth)), Math.max(1, Math.round(designHeight))));
        canvas.restoreToCount(save);
    }

    private boolean dispatchVerificationTouch(MotionEvent event) {
        float targetWidth = getWidth() * 0.66f;
        float targetHeight = getHeight() * 0.66f;
        float designWidth = Math.max(1f, 400f * density);
        float designHeight = Math.max(1f, 370f * density);
        float scale = Math.min(targetWidth / designWidth, targetHeight / designHeight);
        float left = (getWidth() - designWidth * scale) * 0.5f;
        float top = (getHeight() - designHeight * scale) * 0.5f;
        MotionEvent transformed = MotionEvent.obtain(event);
        transformed.setLocation((event.getX() - left) / scale, (event.getY() - top) / scale);
        boolean handled = cardKeyPage.onTouchEvent(transformed);
        transformed.recycle();
        return handled;
    }

    private void drawModal(Canvas canvas) {
    float visible = modalProgress;
    if (visible <= 0f) return;
    modalHitStart = hitCount;
    if (popupBlurBitmap != null && !popupBlurBitmap.isRecycled()) {
        paint.setAlpha(Math.round(235f * visible));
        canvas.drawBitmap(popupBlurBitmap, null, windowRect, paint);
        paint.setAlpha(255);
    } else {
        paint.setColor(withAlpha(0xB8E8E8EA, Math.round(184f * visible)));
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), paint);
    }

    float modalWidth = Math.min(getWidth() - dp(20f), getWidth() * 0.68f);
    float modalHeight = Math.min(getHeight() - dp(24f), getHeight() * 0.68f);
    float left = (getWidth() - modalWidth) * 0.5f;
    float top = (getHeight() - modalHeight) * 0.5f;
    modalRect.set(left, top, left + modalWidth, top + modalHeight);

    int save = canvas.save();
    paint.setShadowLayer(dp(22f), 0f, dp(8f), 0x70000000);
    paint.setColor(iosTheme.getModalPanelColor());
    canvas.drawRoundRect(modalRect, dp(22f), dp(22f), paint);
    paint.clearShadowLayer();
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(Math.max(1f, dp(1f)));
    paint.setColor(0x40787880);
    canvas.drawRoundRect(modalRect, dp(22f), dp(22f), paint);
    paint.setStyle(Paint.Style.FILL);

    float headerH = dp(42f);
    setText(0xFF202124, sp(18f), true, Paint.Align.LEFT);
    drawCenteredText(canvas, "材质与窗口设置", modalRect.left + dp(22f),
            modalRect.top, modalRect.top + headerH);
    paint.setColor(0x1F787880);
    canvas.drawRect(modalRect.left, modalRect.top + headerH - Math.max(1f, density),
            modalRect.right, modalRect.top + headerH, paint);
    setText(0xFF0A84FF, sp(14f), true, Paint.Align.CENTER);
    drawCenteredText(canvas, "完成", modalRect.right - dp(42f),
            modalRect.top, modalRect.top + headerH);
    // 修复：使用 HIT_CLOSE 类型，并收紧点击热区到按钮实际范围
    addHit(ID_MODAL_CLOSE, HIT_CLOSE, 0, modalRect.right - dp(60f), modalRect.top,
            modalRect.right, modalRect.top + headerH);

    float bodyLeft = modalRect.left + dp(18f);
    float bodyRight = modalRect.right - dp(18f);
    float bodyTop = modalRect.top + headerH;
    float bodyBottom = modalRect.bottom - dp(12f);
    int bodySave = canvas.save();
    canvas.clipRect(modalRect.left, bodyTop, modalRect.right, bodyBottom);
    float y = bodyTop + dp(18f) - modalScroll;
    float startY = y;
    y = drawSectionHeader(canvas, "调节", 0xFFBF5AF2, bodyLeft, y,
            bodyRight - bodyLeft);
    y = drawToggleRow(canvas, ID_BACKGROUND_BLUR, "背景模糊",
            "打开二级页面时模糊后方主界面", backgroundBlurEnabled,
            bodyLeft, y, bodyRight - bodyLeft);
    y = drawSliderRow(canvas, ID_BACKGROUND_BLUR_STRENGTH, "模糊强度",
            backgroundBlurStrength, 0f, 1f, bodyLeft, y, bodyRight - bodyLeft);
    y = drawSliderRow(canvas, ID_CORNER, "圆角大小",
            cornerRadiusDp, 8f, 40f, bodyLeft, y, bodyRight - bodyLeft);

    y += dp(18f);
    y = drawSectionHeader(canvas, "开合动画", 0xFF0A84FF, bodyLeft, y,
            bodyRight - bodyLeft);
    y = drawRadioRow(canvas, ID_ANIMATION, 0, "神奇效果动画",
            serviceAnimationMode() == OverlaySettings.AnimationMode.GENIE,
            bodyLeft, y, bodyRight - bodyLeft);
    y = drawRadioRow(canvas, ID_ANIMATION, 1, "普通模糊动画",
            serviceAnimationMode() == OverlaySettings.AnimationMode.BLUR,
            bodyLeft, y, bodyRight - bodyLeft);

    y += dp(18f);
    y = drawSectionHeader(canvas, "关闭动画落点", 0xFFFF9F0A, bodyLeft, y,
            bodyRight - bodyLeft);
    for (int i = 0; i < LANDING_LABELS.length; i++) {
        y = drawRadioRow(canvas, ID_LANDING, i, LANDING_LABELS[i],
                overlaySettings.getLandingPreset() == LANDING_VALUES[i],
                bodyLeft, y, bodyRight - bodyLeft);
    }
    if (overlaySettings.getLandingPreset() == OverlaySettings.LandingPreset.CUSTOM) {
        y = drawCustomLanding(canvas, bodyLeft, y, bodyRight - bodyLeft);
    }

    y += dp(18f);
    y = drawSectionHeader(canvas, "头像与背景", 0xFF30D158, bodyLeft, y,
            bodyRight - bodyLeft);
    y = drawActionRow(canvas, ID_AVATAR_PICK, "选择头像", "从系统相册选择",
            true, bodyLeft, y, bodyRight - bodyLeft);
    y = drawActionRow(canvas, ID_AVATAR_RESET, "恢复默认头像", "删除当前自定义头像",
            avatarBitmap != null, bodyLeft, y, bodyRight - bodyLeft);
    y = drawActionRow(canvas, ID_BACKGROUND_PICK, "选择背景图片",
            "从系统相册选择", true, bodyLeft, y, bodyRight - bodyLeft);
    y = drawActionRow(canvas, ID_BACKGROUND_CLEAR, "清除背景图片", "恢复默认背景",
            backgroundBitmap != null, bodyLeft, y, bodyRight - bodyLeft);

    modalMaxScroll = Math.max(0f, y - startY - (bodyBottom - bodyTop) + dp(24f));
    modalScroll = clamp(modalScroll, 0f, modalMaxScroll);
    canvas.restoreToCount(bodySave);
    drawScrollIndicator(canvas, modalScroll, modalMaxScroll,
            modalRect.left, bodyTop, modalRect.right, bodyBottom);
    canvas.restoreToCount(save);
}

    private float drawRadioRow(Canvas canvas, String id, int value, String label,
                               boolean selected, float x, float y, float width) {
        float height = dp(42f);
        drawRowSurface(canvas, x, y, width, height,
                capturedHit != null && id.equals(capturedHit.id) && capturedHit.value == value);
        float cx = x + dp(22f);
        float cy = y + height * 0.5f;
        paint.setColor(selected ? iosTheme.getAccentColor() : 0xFFD1D1D6);
        canvas.drawCircle(cx, cy, dp(10f), paint);
        if (selected) {
            paint.setColor(Color.WHITE);
            canvas.drawCircle(cx, cy, dp(4f), paint);
        }
        setText(0xFF202124, sp(14.5f), false, Paint.Align.LEFT);
        drawCenteredText(canvas, label, x + dp(42f), y, y + height);
        drawSeparator(canvas, x + dp(16f), y + height, width - dp(32f));
        addHit(id, HIT_RADIO, value, x, y, x + width, y + height);
        return y + height;
    }

    private float drawCustomLanding(Canvas canvas, float x, float y, float width) {
        float height = dp(210f);
        drawCard(canvas, x, y, width, height);
        float areaLeft = x + dp(20f);
        float areaTop = y + dp(18f);
        float areaRight = x + width - dp(20f);
        float areaBottom = y + height - dp(58f);
        paint.setColor(0x120A84FF);
        canvas.drawRoundRect(areaLeft, areaTop, areaRight, areaBottom,
                dp(12f), dp(12f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, density));
        paint.setColor(0x480A84FF);
        canvas.drawRoundRect(areaLeft, areaTop, areaRight, areaBottom,
                dp(12f), dp(12f), paint);
        paint.setStyle(Paint.Style.FILL);
        float ballX = areaLeft + (areaRight - areaLeft) * customLandingX;
        float ballY = areaTop + (areaBottom - areaTop) * customLandingY;
        paint.setShadowLayer(dp(8f), 0f, dp(2f), 0x50000000);
        paint.setColor(0xD8FFFFFF);
        canvas.drawCircle(ballX, ballY, dp(16f), paint);
        paint.clearShadowLayer();
        paint.setColor(0xFF0A84FF);
        canvas.drawCircle(ballX, ballY, dp(6f), paint);
        addHit("custom_ball", HIT_CUSTOM_LANDING, 0,
                areaLeft, areaTop, areaRight, areaBottom);

        float buttonLeft = x + width - dp(100f);
        float buttonTop = y + height - dp(46f);
        float buttonBottom = y + height - dp(12f);
        float buttonRadius = (buttonBottom - buttonTop) * 0.5f;
        paint.setColor(iosTheme.getAccentColor());
        canvas.drawRoundRect(buttonLeft, buttonTop, x + width - dp(16f),
                buttonBottom, buttonRadius, buttonRadius, paint);
        setText(Color.WHITE, sp(13f), true, Paint.Align.CENTER);
        drawCenteredText(canvas, "确定", (buttonLeft + x + width - dp(16f)) * 0.5f,
                buttonTop, y + height - dp(12f));
        addHit(ID_CUSTOM_CONFIRM, HIT_ACTION, 0, buttonLeft, buttonTop,
                x + width - dp(16f), y + height - dp(12f));
        return y + height;
    }

    @Override
    public boolean onKeyPreIme(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && event != null
                && event.getAction() == KeyEvent.ACTION_UP) {
            if (isModalActive()) {
                closeModal();
                return true;
            }
            if (!authLocked) {
                if (page != PAGE_HOME) onBackRequested();
                else {
                    OverlayService service = OverlayService.instance;
                    if (service != null) service.collapseMainWindow();
                }
                return true;
            }
        }
        return super.onKeyPreIme(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (isModalActive()) {
                closeModal();
                return true;
            }
            if (!authLocked) {
                if (page != PAGE_HOME) onBackRequested();
                else {
                    OverlayService service = OverlayService.instance;
                    if (service != null) service.collapseMainWindow();
                }
                return true;
            }
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        if (authLocked) return dispatchVerificationTouch(event);
        if (page == PAGE_UPDATES && !isModalActive()
                && event.getX() >= contentLeft && event.getY() >= contentTop
                && !isInResizeHandle(event.getX(), event.getY())) {
            boolean handled = updatesPage.onTouchEvent(event);
            if (handled) invalidate();
            return handled;
        }
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            activePointerId = event.getPointerId(0);
            downX = lastX = event.getX();
            downY = lastY = event.getY();
            downRawX = lastRawX = event.getRawX();
            downRawY = lastRawY = event.getRawY();
            downScroll = isModalActive() ? modalScroll : contentScroll;
            downWindowX = windowScreenX;
            downWindowY = windowScreenY;
            downWindowWidth = getWidth();
            downWindowHeight = getHeight();
            capturedHit = findHit(downX, downY);
            if (!isModalActive() && isInResizeHandle(downX, downY)) {
                capturedHit = null;
                resizeInProgress = true;
                gesture = GESTURE_RESIZE;
            } else if (isModalActive() && !modalRect.contains(downX, downY)) {
                capturedHit = null;
                gesture = GESTURE_PENDING;
            } else {
                gesture = shouldStartWindowDrag(downX, downY, capturedHit)
                        ? GESTURE_WINDOW : GESTURE_PENDING;
            }
            invalidate();
            return true;
        }
        if (activePointerId == INVALID_POINTER) return false;

        if (action == MotionEvent.ACTION_POINTER_UP
                && event.getPointerId(event.getActionIndex()) == activePointerId) {
            cancelGesture();
            return true;
        }
        if (action == MotionEvent.ACTION_CANCEL) {
            cancelGesture();
            return true;
        }

        int pointerIndex = event.findPointerIndex(activePointerId);
        if (pointerIndex < 0) {
            cancelGesture();
            return true;
        }
        float x = event.getX(pointerIndex);
        float y = event.getY(pointerIndex);
        float dx = x - downX;
        float dy = y - downY;
        float rawX = event.getRawX() + x - event.getX(0);
        float rawY = event.getRawY() + y - event.getY(0);
        float rawDx = rawX - downRawX;
        float rawDy = rawY - downRawY;

        if (action == MotionEvent.ACTION_MOVE) {
            if (gesture == GESTURE_PENDING && dx * dx + dy * dy > touchSlop * touchSlop) {
                boolean horizontal = Math.abs(dx) > Math.abs(dy) * 1.15f;
                if (capturedHit != null && capturedHit.type == HIT_SLIDER && horizontal) {
                    gesture = GESTURE_SLIDER;
                    updateSlider(capturedHit.id, x, capturedHit.bounds);
                } else if (capturedHit != null && capturedHit.type == HIT_CUSTOM_LANDING) {
                    gesture = GESTURE_CUSTOM;
                    updateCustomLanding(x, y, capturedHit.bounds);
                } else if ((!isModalActive() || modalRect.contains(downX, downY))
                        && canScrollCurrentPage()) {
                    gesture = GESTURE_SCROLL;
                    capturedHit = null;
                } else {
                    capturedHit = null;
                }
            }
            if (gesture == GESTURE_SCROLL) {
                float max = isModalActive() ? modalMaxScroll : maxContentScroll;
                float value = clamp(downScroll - dy, 0f, max);
                if (isModalActive()) modalScroll = value;
                else contentScroll = value;
                invalidate();
            } else if (gesture == GESTURE_SLIDER && capturedHit != null) {
                updateSlider(capturedHit.id, x, capturedHit.bounds);
            } else if (gesture == GESTURE_CUSTOM && capturedHit != null) {
                updateCustomLanding(x, y, capturedHit.bounds);
            } else if (gesture == GESTURE_WINDOW) {
                float stepRawX = rawX - lastRawX;
                float stepRawY = rawY - lastRawY;
                OverlayService service = OverlayService.instance;
                if (service != null) service.moveMainWindowBy(stepRawX, stepRawY);
            } else if (gesture == GESTURE_RESIZE) {
                OverlayService service = OverlayService.instance;
                if (service != null) service.resizeMainWindow(
                        Math.round(downWindowWidth + rawDx),
                        Math.round(downWindowHeight + rawDy), false);
            }
            lastX = x;
            lastY = y;
            lastRawX = rawX;
            lastRawY = rawY;
            return true;
        }

        if (action == MotionEvent.ACTION_UP) {
            Hit original = capturedHit;
            int finishedGesture = gesture;
            boolean click = finishedGesture == GESTURE_PENDING
                    && original != null && original.bounds.contains(x, y);
            boolean dismissModal = finishedGesture == GESTURE_PENDING
                    && original == null && isModalActive() && !modalRect.contains(x, y);
            if (finishedGesture == GESTURE_WINDOW) flushWindowMove();
            clearTouchState();
            if (finishedGesture == GESTURE_SLIDER) {
                if (original != null && ID_BACKGROUND_BLUR_STRENGTH.equals(original.id)) {
                    removeCallbacks(refreshBackgroundBlur);
                    backgroundBlurRefreshPosted = false;
                    backgroundBlurDirty = true;
                    invalidate();
                }
                saveAllSettings();
            }
            else if (finishedGesture == GESTURE_RESIZE) {
                resizeInProgress = false;
                backgroundBlurDirty = true;
                releasePopupScene();
                OverlayService service = OverlayService.instance;
                if (service != null) service.resizeMainWindow(
                        Math.round(downWindowWidth + rawDx),
                        Math.round(downWindowHeight + rawDy), true);
            } else if (click) performHit(original);
            else if (dismissModal) closeModal();
            invalidate();
            return true;
        }
        return true;
    }

    private boolean isInResizeHandle(float x, float y) {
        float hit = dp(42f);
        return x >= getWidth() - hit && y >= getHeight() - hit;
    }

    private boolean shouldStartWindowDrag(float x, float y, Hit hit) {
        return !isModalActive() && hit == null && y >= 0f && y <= topBarHeight;
    }

    private boolean canScrollCurrentPage() {
        return isModalActive() ? modalMaxScroll > 0f : maxContentScroll > 0f;
    }

    private void updateSlider(String id, float x, RectF bounds) {
        float normalized = bounds.width() > 0f
                ? clamp((x - bounds.left) / bounds.width(), 0f, 1f) : 0f;
        if (ID_BACKGROUND_BLUR_STRENGTH.equals(id)) {
            backgroundBlurStrength = normalized;
            if (!backgroundBlurRefreshPosted) {
                backgroundBlurRefreshPosted = true;
                postDelayed(refreshBackgroundBlur, 80L);
            }
            preferences.edit().putFloat("background_blur_strength", normalized).apply();
        } else if (ID_CORNER.equals(id)) {
            cornerRadiusDp = lerp(8f, 40f, normalized);
            cornerRadiusPx = cornerRadiusDp * Math.max(0.25f, uiScale);
            overlaySettings.setWindowCornerRadiusDp(cornerRadiusDp);
            rebuildWindowPath();
        }
        syncMaterialTheme();
        invalidate();
    }

    private void updateCustomLanding(float x, float y, RectF bounds) {
        customLandingX = bounds.width() > 0f ? clamp((x - bounds.left) / bounds.width(), 0f, 1f) : 0.5f;
        customLandingY = bounds.height() > 0f ? clamp((y - bounds.top) / bounds.height(), 0f, 1f) : 0.5f;
        invalidate();
    }

    private void performHit(Hit hit) {
    if (hit == null) return;
    String id = hit.id;
    if (authLocked) return;
    if (hit.type == HIT_NAV) {
        int nextPage = clampInt(hit.value, PAGE_HOME, PAGE_UPDATES);
        if (nextPage == PAGE_UPDATES) updatesPage.reset();
        if (nextPage != page) {
            pageTransitionDirection = nextPage > page ? 1 : -1;
            page = nextPage;
            pageTransition = 0f;
            pageTransitionStart = SystemClock.uptimeMillis();
        }
        contentScroll = 0f;
        maxContentScroll = 0f;
        return;
    }
    if (hit.type == HIT_CLOSE || ID_MODAL_CLOSE.equals(id)) {
        if (isModalActive()) {
            closeModal();
        } else {
            OverlayService service = OverlayService.instance;
            if (service != null) service.collapseMainWindow();
        }
        // 关键：关闭弹窗后立即返回，避免继续执行后续的 HIT_ACTION 分支
        return;
    }
    if (hit.type == HIT_TOGGLE) {
        toggleValue(id);
    } else if (hit.type == HIT_RADIO) {
        selectRadio(id, hit.value);
    } else if (hit.type == HIT_ACTION) {
        runAction(id);
    }
    saveAllSettings();
}

    public boolean isCardKeyVerificationRequired() {
        authLocked = cardKeyPage.isVerificationRequired();
        return authLocked;
    }

    public void requireCardKeyVerification() {
        authLocked = cardKeyPage.requireVerification();
        keyboardRequested = false;
        removeCallbacks(showKeyboardAttempt);
        modalRequested = false;
        modalVisible = false;
        modalProgress = 0f;
        clearTouchState();
        if (authLocked) requestFocus();
        invalidate();
    }

    @Override
    public boolean onCheckIsTextEditor() {
        return authLocked && cardKeyPage.onCheckIsTextEditor();
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        if (authLocked) return cardKeyPage.onCreateInputConnection(this, outAttrs);
        return super.onCreateInputConnection(outAttrs);
    }

    @Override
    public void showKeyboard() {
        OverlayService service = OverlayService.instance;
        if (service != null) {
            keyboardRequested = false;
            removeCallbacks(showKeyboardAttempt);
            service.showCardKeyKeyboard(cardKeyPage.getInputText());
            return;
        }
        keyboardRequested = true;
        keyboardAttempt = 0;
        if (!hasFocus()) {
            requestFocusFromTouch();
            requestFocus();
        }
        removeCallbacks(showKeyboardAttempt);
        postDelayed(showKeyboardAttempt, 80L);
    }

    @Override
    public void hideKeyboard() {
        keyboardRequested = false;
        keyboardAttempt = 0;
        removeCallbacks(showKeyboardAttempt);
        OverlayService service = OverlayService.instance;
        if (service != null) service.hideCardKeyKeyboard();
        Object value = getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (value instanceof InputMethodManager) {
            ((InputMethodManager) value).hideSoftInputFromWindow(getWindowToken(), 0);
        }
    }

    public void onNativeCardKeyChanged(CharSequence value) {
        if (authLocked) cardKeyPage.setInputTextFromNative(value);
    }

    public void onNativeCardKeyDone() {
        if (authLocked) cardKeyPage.submitFromNativeIme();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus && keyboardRequested) {
            removeCallbacks(showKeyboardAttempt);
            post(showKeyboardAttempt);
        }
    }

    @Override
    public void onVerificationSucceeded() {
        authLocked = false;
        keyboardRequested = false;
        removeCallbacks(showKeyboardAttempt);
        requestFocus();
        invalidate();
    }

    @Override
    public void onBackRequested() {
        if (page != PAGE_HOME) {
            pageTransitionDirection = -1;
            page = PAGE_HOME;
            pageTransition = 0f;
            pageTransitionStart = SystemClock.uptimeMillis();
            contentScroll = 0f;
            invalidate();
        }
    }

    private void toggleValue(String id) {
        if (ID_BACKGROUND_BLUR.equals(id)) {
            backgroundBlurEnabled = !backgroundBlurEnabled;
            backgroundBlurDirty = backgroundBlurEnabled;
            if (!backgroundBlurEnabled) blurredBackgroundBitmap = null;
            preferences.edit().putBoolean("background_blur_enabled", backgroundBlurEnabled).apply();
        }
        syncMaterialTheme();
    }

    private void selectRadio(String id, int value) {
        OverlayService service = OverlayService.instance;
        if (ID_ANIMATION.equals(id) && service != null) {
            service.setAnimationMode(value == 1
                    ? OverlaySettings.AnimationMode.BLUR : OverlaySettings.AnimationMode.GENIE);
        } else if (ID_LANDING.equals(id) && value >= 0 && value < LANDING_VALUES.length) {
            overlaySettings.setLandingPreset(LANDING_VALUES[value]);
            if (service != null) service.applyLandingSettings(LANDING_VALUES[value],
                    customLandingX, customLandingY);
        }
    }

    private void runAction(String id) {
        OverlayService service = OverlayService.instance;
        if (ID_MATERIAL_PANEL.equals(id)) openModal();
        else if (ID_BACKGROUND_PICK.equals(id) && service != null) {
            service.requestBackgroundImagePicker();
        } else if (ID_BACKGROUND_CLEAR.equals(id) && service != null) {
            service.clearBackgroundBitmap();
        } else if (ID_AVATAR_PICK.equals(id) && service != null) {
            service.requestAvatarImagePicker();
        } else if (ID_AVATAR_RESET.equals(id) && service != null) {
            service.resetAvatar();
        } else if (ID_CUSTOM_CONFIRM.equals(id)) {
            overlaySettings.setCustomNormalizedPosition(customLandingX, customLandingY);
            overlaySettings.setLandingPreset(OverlaySettings.LandingPreset.CUSTOM);
            if (service != null) service.applyLandingSettings(
                    OverlaySettings.LandingPreset.CUSTOM, customLandingX, customLandingY);
        }
    }

    private void openModal() {
        if (modalRequested || modalVisible) return;
        if (backgroundBlurEnabled) preparePopupBlurCache();
        else releasePopupScene();
        modalRequested = true;
        modalVisible = true;
        modalScroll = 0f;
        animateModalTo(1f);
    }

    private void closeModal() {
        if (!modalRequested && !modalVisible) return;
        modalRequested = false;
        animateModalTo(0f);
    }

    private void preparePopupBlurCache() {
        releasePopupScene();
        if (getWidth() <= 0 || getHeight() <= 0) return;
        int width = Math.max(1, getWidth() / 4);
        int height = Math.max(1, getHeight() / 4);
        try {
            popupSceneBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas cacheCanvas = new Canvas(popupSceneBitmap);
            cacheCanvas.scale(width / (float) getWidth(), height / (float) getHeight());
            int save = cacheCanvas.save();
            cacheCanvas.clipPath(windowPath);
            drawBase(cacheCanvas);
            drawSidebar(cacheCanvas);
            drawTopBar(cacheCanvas);
            drawPage(cacheCanvas);
            cacheCanvas.restoreToCount(save);
            cacheCanvas.setBitmap(null);
            float curvedStrength = backgroundBlurStrength * backgroundBlurStrength;
            popupBlurBitmap = popupBlurEngine.blur(popupSceneBitmap,
                    curvedStrength <= 0.001f ? 0f : 2f + 42f * curvedStrength, 1, false);
        } catch (Throwable ignored) {
            releasePopupScene();
            popupBlurBitmap = null;
        }
    }

    private void releasePopupScene() {
        if (popupSceneBitmap != null && !popupSceneBitmap.isRecycled()) {
            popupSceneBitmap.recycle();
        }
        popupSceneBitmap = null;
        popupBlurBitmap = null;
    }

    private void animateModalTo(float target) {
        updateModalAnimation();
        modalAnimationFrom = modalProgress;
        modalAnimationTo = clamp(target, 0f, 1f);
        modalAnimationStart = SystemClock.uptimeMillis();
        if (modalAnimationTo > 0f) modalVisible = true;
        postInvalidateOnAnimation();
    }

    private void updatePageTransition() {
        if (pageTransition >= 1f) return;
        float elapsed = (SystemClock.uptimeMillis() - pageTransitionStart) / 260f;
        pageTransition = clamp(elapsed, 0f, 1f);
        if (pageTransition < 1f) postInvalidateOnAnimation();
    }

    private void updateModalAnimation() {
        if (modalProgress == modalAnimationTo) {
            if (modalProgress <= 0f && !modalRequested) modalVisible = false;
            return;
        }
        float elapsed = (SystemClock.uptimeMillis() - modalAnimationStart) /
                (modalAnimationTo > modalAnimationFrom ? 280f : 220f);
        float t = IOSMotion.smootherstep(clamp(elapsed, 0f, 1f));
        modalProgress = modalAnimationFrom + (modalAnimationTo - modalAnimationFrom) * t;
        if (elapsed >= 1f) {
            modalProgress = modalAnimationTo;
            if (modalProgress <= 0f && !modalRequested) modalVisible = false;
        }
    }

    private boolean isModalActive() {
        return modalVisible || modalProgress > 0.01f;
    }

    private OverlaySettings.AnimationMode serviceAnimationMode() {
        OverlayService service = OverlayService.instance;
        return service != null ? service.getAnimationMode() : overlaySettings.getAnimationMode();
    }

    private void saveAllSettings() {
        saveGlassState();
    }

    private void saveGlassState() {
    }

    private void syncMaterialTheme() {
        iosTheme.setMaterialMode(false, false, false);
        iosTheme.setAccentColor(0xFF34C759);
        if (pillControls != null) pillControls.setAccentColor(iosTheme.getAccentColor());
    }

    private void beginHits() {
        hitCount = 0;
        modalHitStart = 0;
    }

    private void addHit(String id, int type, int value,
                        float left, float top, float right, float bottom) {
        if (right < 0f || bottom < 0f || left > getWidth() || top > getHeight()) return;
        if (isDrawingScrollableControl(type)) {
            float clipTop = isModalActive() ? modalRect.top + dp(58f) : contentTop;
            float clipBottom = isModalActive() ? modalRect.bottom - dp(12f) : contentBottom;
            if (bottom <= clipTop || top >= clipBottom) return;
            top = Math.max(top, clipTop);
            bottom = Math.min(bottom, clipBottom);
        }
        Hit hit;
        if (hitCount < hits.size()) hit = hits.get(hitCount);
        else {
            hit = new Hit();
            hits.add(hit);
        }
        hit.set(id, type, value, left, top, right, bottom);
        hitCount++;
    }

    private boolean isDrawingScrollableControl(int type) {
        return type == HIT_TOGGLE || type == HIT_SLIDER || type == HIT_ACTION
                || type == HIT_RADIO || type == HIT_CUSTOM_LANDING;
    }

    private Hit findHit(float x, float y) {
        int minimum = isModalActive() ? modalHitStart : 0;
        for (int i = hitCount - 1; i >= minimum; i--) {
            Hit hit = hits.get(i);
            if (hit.bounds.contains(x, y)) return hit;
        }
        return null;
    }

    private boolean isCaptured(String id) {
        return capturedHit != null && id != null && id.equals(capturedHit.id)
                && gesture == GESTURE_PENDING;
    }

    private void flushWindowMove() {
        if (windowMovePosted) {
            removeCallbacks(applyWindowMove);
            windowMovePosted = false;
            applyWindowMove.run();
        }
    }

    private void cancelGesture() {
        if (gesture == GESTURE_WINDOW) flushWindowMove();
        if (gesture == GESTURE_RESIZE) {
            resizeInProgress = false;
            backgroundBlurDirty = true;
            releasePopupScene();
        }
        clearTouchState();
        invalidate();
    }

    private void clearTouchState() {
        activePointerId = INVALID_POINTER;
        gesture = GESTURE_NONE;
        capturedHit = null;
    }

    private void rebuildWindowPath() {
        windowPath.reset();
        windowPath.addRoundRect(windowRect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW);
        if (android.os.Build.VERSION.SDK_INT >= 21) invalidateOutline();
    }

    private void clampScrolls() {
        contentScroll = clamp(contentScroll, 0f, Math.max(0f, maxContentScroll));
        modalScroll = clamp(modalScroll, 0f, Math.max(0f, modalMaxScroll));
    }

    private void wrapDeclaration(String value, float width) {
        declarationLines.clear();
        if (value == null || value.length() == 0) {
            declarationLines.add("");
            return;
        }
        String[] paragraphs = value.split("\\\\n", -1);
        for (int p = 0; p < paragraphs.length; p++) {
            String paragraph = paragraphs[p];
            if (paragraph.length() == 0) {
                declarationLines.add("");
                continue;
            }
            int start = 0;
            while (start < paragraph.length()) {
                int count = textPaint.breakText(paragraph, start, paragraph.length(), true,
                        width, null);
                if (count <= 0) count = 1;
                int end = Math.min(paragraph.length(), start + count);
                if (end < paragraph.length() && end > start
                        && Character.isHighSurrogate(paragraph.charAt(end - 1))) end--;
                if (end <= start) end = Math.min(paragraph.length(), start + count);
                declarationLines.add(paragraph.substring(start, end));
                start = end;
            }
        }
    }

    private void setText(int color, float size, boolean bold, Paint.Align align) {
        textPaint.setColor(color);
        textPaint.setTextSize(size);
        textPaint.setFakeBoldText(bold);
        textPaint.setTextAlign(align);
    }

    private void drawCenteredText(Canvas canvas, String text, float x, float top, float bottom) {
        textPaint.getFontMetrics(fontMetrics);
        float baseline = (top + bottom - fontMetrics.ascent - fontMetrics.descent) * 0.5f;
        canvas.drawText(text, x, baseline, textPaint);
    }

    private static String formatValue(float value) {
        if (Math.abs(value - Math.round(value)) < 0.05f) return String.valueOf(Math.round(value));
        return String.valueOf(Math.round(value * 10f) / 10f);
    }

    private float dp(float value) { return value * Math.max(0.25f, uiScale); }
    private int dpInt(float value) { return Math.max(1, Math.round(dp(value))); }
    private float sp(float value) { return value * Math.max(0.25f, uiScale); }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * clamp(t, 0f, 1f);
    }

    private static float clamp(float value, float min, float max) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static int withAlpha(int color, int alpha) {
        int safe = alpha < 0 ? 0 : (alpha > 255 ? 255 : alpha);
        return (color & 0x00FFFFFF) | (safe << 24);
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        cardKeyPage.cancel();
        removeCallbacks(refreshBackgroundBlur);
        backgroundBlurRefreshPosted = false;
        clearTouchState();
        saveAllSettings();
        if (!released) {
            released = true;
            pillControls.clearAnimations();
            releasePopupScene();
            popupBlurEngine.release();
            backgroundBlurEngine.release();
        }
        avatarBitmap = null;
        backgroundBitmap = null;
        super.onDetachedFromWindow();
    }
}
