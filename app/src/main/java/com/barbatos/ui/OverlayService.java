/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PixelFormat;
import android.graphics.PointF;
import android.os.Build;
import android.os.IBinder;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import com.barbatos.ui.donghua.AnimationConfig;
import com.barbatos.ui.donghua.GenieController;
import com.barbatos.ui.donghua.GlobalCall;
import com.barbatos.ui.donghua.NormalBlurAnimator;

import java.io.File;
import java.io.FileOutputStream;

public class OverlayService extends Service implements ModToggleView.Listener {

    public static OverlayService instance;

    private static final int EDGE_MARGIN_DP = 16;
    private static final int MOD_SIZE_DP = 56;
    private static final int NOTIFICATION_ID = 23026;
    private static final String CHANNEL_ID = "barbatos_overlay";
    private static final String AVATAR_DIR = "avatar";
    private static final String AVATAR_FILE = "profile.png";
    private static final String BACKGROUND_DIR = "background";
    private static final String BACKGROUND_FILE = "background.png";

    private WindowManager windowManager;
    private WindowManager.LayoutParams mainParams;
    private WindowManager.LayoutParams modParams;
    private BarbatosView mainView;
    private ModToggleView modToggleView;
    private EditText cardKeyInputView;
    private WindowManager.LayoutParams cardKeyInputParams;
    private boolean syncingCardKeyInput;
    private int cardKeyKeyboardGeneration;
    private GenieController genieController;
    private NormalBlurAnimator blurAnimator;
    private OverlaySettings overlaySettings;

    private int screenWidth;
    private int screenHeight;
    private float density;
    private boolean mainAdded;
    private boolean modAdded;
    private boolean mainOpen;
    private boolean animationBusy;
    private Bitmap ownedBackgroundBitmap;
    private Bitmap ownedAvatarBitmap;

    private Choreographer choreographer;
    private boolean mainMoveFramePosted;
    private boolean mainResizeFramePosted;
    private boolean modMoveFramePosted;
    private int pendingMainX;
    private int pendingMainY;
    private int pendingMainWidth;
    private int pendingMainHeight;
    private int lastAppliedMainWidth;
    private int lastAppliedMainHeight;
    private int pendingModX;
    private int pendingModY;

    private final Choreographer.FrameCallback applyMainMoveFrame =
            new Choreographer.FrameCallback() {
        @Override public void doFrame(long frameTimeNanos) {
            mainMoveFramePosted = false;
            applyMainMoveNow(pendingMainX, pendingMainY);
        }
    };
    private final Choreographer.FrameCallback applyMainResizeFrame =
            new Choreographer.FrameCallback() {
        @Override public void doFrame(long frameTimeNanos) {
            mainResizeFramePosted = false;
            applyMainResizeNow(pendingMainWidth, pendingMainHeight);
        }
    };
    private final Choreographer.FrameCallback applyModMoveFrame =
            new Choreographer.FrameCallback() {
        @Override public void doFrame(long frameTimeNanos) {
            modMoveFramePosted = false;
            applyModMoveNow(pendingModX, pendingModY);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        if (hasForegroundServicePermission()) startAsForegroundService();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (windowManager == null) {
            stopSelf();
            return;
        }
        overlaySettings = new OverlaySettings(this);
        choreographer = Choreographer.getInstance();
        blurAnimator = new NormalBlurAnimator(this);
        updateDisplayMetrics();

        AnimationConfig animationConfig = AnimationConfig.createDefault();
        animationConfig.setDurationCloseMs(620)
                .setDurationOpenMs(700)
                .setBounceEnabled(false)
                .setMotionBlurEnabled(false)
                .setPerspectiveEnabled(false)
                .setTwistAmplitude(0.055f)
                .setStripCount(56);
        genieController = GlobalCall.init(this, animationConfig);
        genieController.setInitiallyHidden(true);

        createMainOverlay();
        if (!mainAdded) {
            stopSelf();
            return;
        }
        createModOverlay();
        if (!modAdded) {
            removeMainOverlayAfterFailedInitialization();
            stopSelf();
            return;
        }
        loadSavedAvatar();
        loadSavedBackground();
    }

    private void createMainOverlay() {
        int[] bounds = calculateMainBounds();
        mainView = new BarbatosView(this);
        mainView.setModBounds(bounds[0], bounds[1], bounds[2], bounds[3]);
        mainView.setVisibility(View.INVISIBLE);
        mainParams = createParams(bounds[0], bounds[1], bounds[2], bounds[3], false);
        try {
            windowManager.addView(mainView, mainParams);
            mainAdded = true;
            mainOpen = false;
        } catch (Throwable ignored) {
            mainAdded = false;
            mainOpen = false;
            mainView = null;
            mainParams = null;
        }
    }

    private void createModOverlay() {
        int size = dp(MOD_SIZE_DP);
        int[] position = resolveSavedModTopLeft(size, size);
        modToggleView = new ModToggleView(this);
        modToggleView.setListener(this);
        modToggleView.setModOpen(false);
        modParams = createParams(size, size, position[0], position[1], true);
        try {
            windowManager.addView(modToggleView, modParams);
            modAdded = true;
        } catch (Throwable ignored) {
            modAdded = false;
            modToggleView.setListener(null);
            modToggleView = null;
            modParams = null;
        }
    }

    private WindowManager.LayoutParams createParams(int width, int height, int x, int y,
                                                     boolean ignoredCompactControl) {
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        int flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                width, height, type, flags, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = x;
        params.y = y;
        return params;
    }

    @Override
    public void onModToggleRequested() {
        if (animationBusy || !mainAdded || mainView == null) return;
        if (mainOpen) {
            if (mainView.isCardKeyVerificationRequired()) return;
            collapseMainWindow();
        } else {
            expandMainWindow();
        }
    }

    public void onModMoved(float deltaX, float deltaY, boolean finished) {
        if (!modAdded || modParams == null || modToggleView == null || windowManager == null) return;
        if (!Float.isNaN(deltaX) && !Float.isInfinite(deltaX)
                && !Float.isNaN(deltaY) && !Float.isInfinite(deltaY)) {
            int baseX = modMoveFramePosted ? pendingModX : modParams.x;
            int baseY = modMoveFramePosted ? pendingModY : modParams.y;
            int[] safeX = calculateSafeAxis(screenWidth, modParams.width);
            int[] safeY = calculateSafeAxis(screenHeight, modParams.height);
            pendingModX = clamp(Math.round(baseX + deltaX), safeX[0], safeX[1]);
            pendingModY = clamp(Math.round(baseY + deltaY), safeY[0], safeY[1]);
        }
        if (finished) {
            if (choreographer != null) choreographer.removeFrameCallback(applyModMoveFrame);
            modMoveFramePosted = false;
            applyModMoveNow(pendingModX, pendingModY);
            persistModCenterPosition();
        } else if (!modMoveFramePosted) {
            modMoveFramePosted = true;
            if (choreographer != null) choreographer.postFrameCallback(applyModMoveFrame);
            else applyModMoveFrame.doFrame(System.nanoTime());
        }
    }

    private void applyModMoveNow(int x, int y) {
        if (!modAdded || modParams == null || modToggleView == null || windowManager == null) return;
        if (modParams.x == x && modParams.y == y) return;
        modParams.x = x;
        modParams.y = y;
        try { windowManager.updateViewLayout(modToggleView, modParams); } catch (Throwable ignored) {}
    }

    public void onModMoved(int deltaX, int deltaY, boolean finished) {
        onModMoved((float) deltaX, (float) deltaY, finished);
    }

    public void collapseMainWindow() {
        if (animationBusy || !mainOpen || mainView == null) return;
        if (mainView.isCardKeyVerificationRequired()) return;
        animationBusy = true;
        PointF target = resolveInvisibleTarget();
        if (overlaySettings.getAnimationMode() == OverlaySettings.AnimationMode.BLUR) {
            blurAnimator.animate(mainView, target.x, target.y, false, 480,
                    new NormalBlurAnimator.Listener() {
                        @Override
                        public void onCompleted(boolean success) {
                            finishWindowAnimation(false, success);
                        }
                    });
        } else {
            genieController.setInitiallyHidden(false);
            boolean started = genieController.collapse(mainView, target.x, target.y);
            if (!started) {
                mainView.setVisibility(View.INVISIBLE);
                finishWindowAnimation(false, false);
            } else {
                installGenieCompletion(false);
            }
        }
    }

    public void expandMainWindow() {
        if (animationBusy || mainOpen || mainView == null) return;
        mainView.requireCardKeyVerification();
        animationBusy = true;
        PointF target = resolveInvisibleTarget();
        if (overlaySettings.getAnimationMode() == OverlaySettings.AnimationMode.BLUR) {
            blurAnimator.animate(mainView, target.x, target.y, true, 540,
                    new NormalBlurAnimator.Listener() {
                        @Override
                        public void onCompleted(boolean success) {
                            finishWindowAnimation(true, success);
                        }
                    });
        } else {
            genieController.setInitiallyHidden(true);
            boolean started = genieController.expand(mainView, target.x, target.y);
            if (!started) {
                mainView.setVisibility(View.VISIBLE);
                finishWindowAnimation(true, false);
            } else {
                installGenieCompletion(true);
            }
        }
    }

    public void collapseMod() { collapseMainWindow(); }
    public void expandMod() { expandMainWindow(); }

    private void installGenieCompletion(final boolean finalOpen) {
        genieController.setStateListener(new GenieController.StateListener() {
            @Override
            public void onStateChanged(GenieController.State oldState,
                                       GenieController.State newState) {
            }

            @Override
            public void onAnimationFinished(GenieController.State finalState, boolean rendered) {
                genieController.setStateListener(null);
                finishWindowAnimation(finalOpen, rendered);
            }
        });
    }

    private void finishWindowAnimation(boolean open, boolean success) {
        mainOpen = open;
        animationBusy = false;
        if (mainView != null) {
            mainView.setVisibility(open ? View.VISIBLE : View.INVISIBLE);
            setMainWindowFocusable(false);
            mainView.clearFocus();
        }
        if (!open) hideCardKeyKeyboard();
        if (modToggleView != null) modToggleView.setModOpen(open);
    }

    private void setMainWindowFocusable(boolean focusable) {
        if (!mainAdded || mainParams == null || mainView == null || windowManager == null) return;
        int nextFlags = focusable
                ? (mainParams.flags & ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        & ~WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
                : (mainParams.flags | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        if (focusable) {
            mainParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
        }
        if (nextFlags == mainParams.flags) return;
        mainParams.flags = nextFlags;
        try { windowManager.updateViewLayout(mainView, mainParams); } catch (Throwable ignored) {}
    }

    public void prepareMainWindowForIme() {
        if (!mainAdded || !mainOpen || mainParams == null || mainView == null
                || windowManager == null) return;
        mainParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        mainParams.flags &= ~WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        mainParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
        try { windowManager.updateViewLayout(mainView, mainParams); } catch (Throwable ignored) {}
        mainView.post(new Runnable() {
            @Override public void run() {
                if (mainView != null) requestMainViewFocusForIme();
            }
        });
    }

    private void requestMainViewFocusForIme() {
        if (mainView == null) return;
        mainView.setFocusable(true);
        mainView.setFocusableInTouchMode(true);
        mainView.requestFocus();
    }

    public void showCardKeyKeyboard(String currentText) {
        if (windowManager == null || mainView == null || !mainAdded || !mainOpen) return;
        prepareMainWindowForIme();
        ensureCardKeyInputView();
        if (cardKeyInputView == null) return;
        String safe = currentText == null ? "" : currentText;
        syncingCardKeyInput = true;
        if (!safe.equals(cardKeyInputView.getText().toString())) {
            cardKeyInputView.setText(safe);
        }
        cardKeyInputView.setSelection(cardKeyInputView.length());
        syncingCardKeyInput = false;
        cardKeyInputView.setVisibility(View.VISIBLE);
        cardKeyInputView.requestFocus();
        final int generation = ++cardKeyKeyboardGeneration;
        cardKeyInputView.postDelayed(new Runnable() {
            @Override public void run() {
                if (cardKeyInputView == null || generation != cardKeyKeyboardGeneration) return;
                cardKeyInputView.requestFocus();
                Object value = getSystemService(INPUT_METHOD_SERVICE);
                if (value instanceof InputMethodManager) {
                    InputMethodManager manager = (InputMethodManager) value;
                    manager.restartInput(cardKeyInputView);
                    if (!manager.showSoftInput(cardKeyInputView,
                            InputMethodManager.SHOW_IMPLICIT)) {
                        cardKeyInputView.postDelayed(new Runnable() {
                            @Override public void run() {
                                if (cardKeyInputView == null || generation != cardKeyKeyboardGeneration
                                        || !cardKeyInputView.hasFocus()) return;
                                Object retry = getSystemService(INPUT_METHOD_SERVICE);
                                if (retry instanceof InputMethodManager) {
                                    ((InputMethodManager) retry).showSoftInput(
                                            cardKeyInputView, InputMethodManager.SHOW_FORCED);
                                }
                            }
                        }, 180L);
                    }
                }
            }
        }, 100L);
    }

    private void ensureCardKeyInputView() {
        if (cardKeyInputView != null) return;
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(128)});
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setBackgroundColor(0x00000000);
        input.setTextColor(0x00000000);
        input.setCursorVisible(false);
        input.setAlpha(0.01f);
        input.setVisibility(View.INVISIBLE);
        input.setPadding(0, 0, 0, 0);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!syncingCardKeyInput && mainView != null) {
                    mainView.onNativeCardKeyChanged(s);
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        input.setOnEditorActionListener(new android.widget.TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(android.widget.TextView v, int actionId,
                                                     KeyEvent event) {
                boolean done = actionId == EditorInfo.IME_ACTION_DONE
                        || actionId == EditorInfo.IME_ACTION_GO
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER);
                if (done && mainView != null) {
                    mainView.onNativeCardKeyDone();
                    return true;
                }
                return false;
            }
        });
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        cardKeyInputParams = new WindowManager.LayoutParams(
                1, 1, type,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        cardKeyInputParams.gravity = Gravity.TOP | Gravity.LEFT;
        cardKeyInputParams.x = Math.max(0, mainParams.x + mainParams.width / 2);
        cardKeyInputParams.y = Math.max(0, mainParams.y + mainParams.height / 2);
        cardKeyInputParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
        try {
            windowManager.addView(input, cardKeyInputParams);
            cardKeyInputView = input;
        } catch (Throwable ignored) {
            cardKeyInputView = null;
            cardKeyInputParams = null;
        }
    }

    public void hideCardKeyKeyboard() {
        ++cardKeyKeyboardGeneration;
        if (cardKeyInputView == null) return;
        Object value = getSystemService(INPUT_METHOD_SERVICE);
        if (value instanceof InputMethodManager) {
            ((InputMethodManager) value).hideSoftInputFromWindow(cardKeyInputView.getWindowToken(), 0);
        }
        cardKeyInputView.clearFocus();
        cardKeyInputView.setVisibility(View.INVISIBLE);
        setMainWindowFocusable(false);
        if (mainView != null) mainView.clearFocus();
    }

    private void removeCardKeyInputView() {
        if (cardKeyInputView == null) return;
        Object value = getSystemService(INPUT_METHOD_SERVICE);
        if (value instanceof InputMethodManager) {
            ((InputMethodManager) value).hideSoftInputFromWindow(cardKeyInputView.getWindowToken(), 0);
        }
        try { windowManager.removeViewImmediate(cardKeyInputView); } catch (Throwable ignored) {}
        cardKeyInputView = null;
        cardKeyInputParams = null;
        syncingCardKeyInput = false;
        ++cardKeyKeyboardGeneration;
    }

    public void resizeMainWindow(int requestedWidth, int requestedHeight, boolean finished) {
        if (!mainAdded || mainParams == null || mainView == null || animationBusy) return;
        pendingMainWidth = requestedWidth;
        pendingMainHeight = requestedHeight;
        if (finished) {
            if (choreographer != null) choreographer.removeFrameCallback(applyMainResizeFrame);
            mainResizeFramePosted = false;
            applyMainResizeNow(pendingMainWidth, pendingMainHeight);
            persistMainSize();
        } else if (!mainResizeFramePosted) {
            mainResizeFramePosted = true;
            if (choreographer != null) choreographer.postFrameCallback(applyMainResizeFrame);
            else applyMainResizeFrame.doFrame(System.nanoTime());
        }
    }

    private void applyMainResizeNow(int requestedWidth, int requestedHeight) {
        if (!mainAdded || mainParams == null || mainView == null || animationBusy) return;
        int[] minimumBounds = calculateMinimumMainBounds();
        int minWidth = minimumBounds[0];
        int minHeight = minimumBounds[1];
        int maxWidth = Math.max(minWidth, screenWidth - dp(12));
        int maxHeight = Math.max(minHeight, screenHeight - dp(12));
        float requestedScale = Math.max(requestedWidth / (float) minWidth,
                requestedHeight / (float) minHeight);
        float maxScale = Math.min(maxWidth / (float) minWidth, maxHeight / (float) minHeight);
        float scale = Math.max(1.0f, Math.min(requestedScale, maxScale));
        int width = Math.round(minWidth * scale);
        int height = Math.round(minHeight * scale);
        if (Math.abs(width - mainParams.width) < 2
                && Math.abs(height - mainParams.height) < 2) return;
        if (width == lastAppliedMainWidth && height == lastAppliedMainHeight) return;
        lastAppliedMainWidth = width;
        lastAppliedMainHeight = height;
        mainParams.width = width;
        mainParams.height = height;
        int maxX = Math.max(0, screenWidth - width);
        int maxY = Math.max(0, screenHeight - height);
        mainParams.x = clamp(mainParams.x, 0, maxX);
        mainParams.y = clamp(mainParams.y, 0, maxY);
        mainView.setModBounds(width, height, mainParams.x, mainParams.y);
        mainView.setModPosition(mainParams.x, mainParams.y);
        try { windowManager.updateViewLayout(mainView, mainParams); } catch (Throwable ignored) {}
    }

    private void persistMainSize() {
        if (overlaySettings == null || mainParams == null || density <= 0f) return;
        int[] minimum = calculateMinimumMainBounds();
        float scale = Math.max(mainParams.width / (float) minimum[0],
                mainParams.height / (float) minimum[1]);
        overlaySettings.setMainScale(scale);
    }

    public void moveModTo(int x, int y) {
        if (!mainAdded || mainParams == null || mainView == null || animationBusy) return;
        pendingMainX = x;
        pendingMainY = y;
        if (!mainMoveFramePosted) {
            mainMoveFramePosted = true;
            if (choreographer != null) choreographer.postFrameCallback(applyMainMoveFrame);
            else applyMainMoveFrame.doFrame(System.nanoTime());
        }
    }

    public void moveMainWindowBy(float deltaX, float deltaY) {
        if (!mainAdded || mainParams == null || mainView == null || animationBusy) return;
        if (Float.isNaN(deltaX) || Float.isInfinite(deltaX)
                || Float.isNaN(deltaY) || Float.isInfinite(deltaY)) return;
        int baseX = mainMoveFramePosted ? pendingMainX : mainParams.x;
        int baseY = mainMoveFramePosted ? pendingMainY : mainParams.y;
        int maxX = Math.max(0, screenWidth - mainParams.width);
        int maxY = Math.max(0, screenHeight - mainParams.height);
        pendingMainX = clamp(Math.round(baseX + deltaX), -mainParams.width / 3,
                maxX + mainParams.width / 3);
        pendingMainY = clamp(Math.round(baseY + deltaY), 0, maxY);
        if (!mainMoveFramePosted) {
            mainMoveFramePosted = true;
            if (choreographer != null) choreographer.postFrameCallback(applyMainMoveFrame);
            else applyMainMoveFrame.doFrame(System.nanoTime());
        }
    }

    private void applyMainMoveNow(int x, int y) {
        if (!mainAdded || mainParams == null || mainView == null || animationBusy) return;
        int maxX = Math.max(0, screenWidth - mainParams.width);
        int maxY = Math.max(0, screenHeight - mainParams.height);
        int clampedX = clamp(x, -mainParams.width / 3, maxX + mainParams.width / 3);
        int clampedY = clamp(y, 0, maxY);
        if (mainParams.x == clampedX && mainParams.y == clampedY) return;
        mainParams.x = clampedX;
        mainParams.y = clampedY;
        mainView.setModPosition(clampedX, clampedY);
        try { windowManager.updateViewLayout(mainView, mainParams); } catch (Throwable ignored) {}
    }

    public void setAnimationMode(OverlaySettings.AnimationMode mode) {
        overlaySettings.setAnimationMode(mode);
    }

    public OverlaySettings.AnimationMode getAnimationMode() {
        return overlaySettings.getAnimationMode();
    }

    public OverlaySettings.LandingPreset getLandingPreset() {
        return overlaySettings.getLandingPreset();
    }

    public float getCustomLandingX() { return overlaySettings.getCustomNormalizedX(); }
    public float getCustomLandingY() { return overlaySettings.getCustomNormalizedY(); }

    public void applyLandingSettings(OverlaySettings.LandingPreset preset,
                                     float normalizedX, float normalizedY) {
        overlaySettings.setCustomNormalizedPosition(normalizedX, normalizedY);
        overlaySettings.setLandingPreset(preset);
    }

    private PointF resolveInvisibleTarget() {
        return overlaySettings.resolveTargetPoint(screenWidth, screenHeight, dp(22));
    }

    public void requestBackgroundImagePicker() {
        launchPicker(MainActivity.PICK_TYPE_BACKGROUND);
    }

    public void requestAvatarImagePicker() {
        launchPicker(MainActivity.PICK_TYPE_AVATAR);
    }

    private void launchPicker(String type) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra(MainActivity.EXTRA_PICK_TYPE, type);
        try { startActivity(intent); } catch (Throwable ignored) {}
    }

    public void applyBackgroundBitmap(Bitmap bitmap, String id) {
        if (bitmap == null || bitmap.isRecycled()) return;
        Bitmap saved = saveSingleImage(bitmap, getBackgroundFile(), 2048);
        if (saved == null) return;
        Bitmap old = ownedBackgroundBitmap;
        ownedBackgroundBitmap = saved;
        if (mainView != null) mainView.applyBackgroundBitmap(saved, id);
        recycleIfOwned(old, saved);
    }

    public void clearBackgroundBitmap() {
        File background = getBackgroundFile();
        if (background.exists()) {
            try { background.delete(); } catch (Throwable ignored) {}
        }
        if (mainView != null) mainView.clearBackground();
        Bitmap old = ownedBackgroundBitmap;
        ownedBackgroundBitmap = null;
        recycleIfOwned(old, null);
    }

    public void applyAvatarBitmap(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) return;
        Bitmap saved = saveSingleAvatar(bitmap);
        if (saved == null) return;
        Bitmap old = ownedAvatarBitmap;
        ownedAvatarBitmap = saved;
        if (mainView != null) mainView.setAvatarBitmap(saved);
        recycleIfOwned(old, saved);
    }

    public void resetAvatar() {
        File avatar = getAvatarFile();
        if (avatar.exists()) {
            try { avatar.delete(); } catch (Throwable ignored) {}
        }
        Bitmap old = ownedAvatarBitmap;
        ownedAvatarBitmap = null;
        if (mainView != null) mainView.setAvatarBitmap(null);
        recycleIfOwned(old, null);
    }

    private void loadSavedAvatar() {
        File file = getAvatarFile();
        if (!file.exists()) return;
        try {
            Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
            if (bitmap != null) {
                ownedAvatarBitmap = bitmap;
                if (mainView != null) mainView.setAvatarBitmap(bitmap);
            }
        } catch (Throwable ignored) {}
    }

    private void loadSavedBackground() {
        File file = getBackgroundFile();
        if (!file.exists()) return;
        try {
            Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
            if (bitmap != null) {
                ownedBackgroundBitmap = bitmap;
                if (mainView != null) mainView.applyBackgroundBitmap(bitmap, file.getName());
            }
        } catch (Throwable ignored) {}
    }

    private Bitmap saveSingleAvatar(Bitmap source) {
        File directory = new File(getFilesDir(), AVATAR_DIR);
        if (!directory.exists() && !directory.mkdirs()) return null;
        File[] oldFiles = directory.listFiles();
        if (oldFiles != null) {
            int i;
            for (i = 0; i < oldFiles.length; i++) {
                if (!AVATAR_FILE.equals(oldFiles[i].getName())) {
                    try { oldFiles[i].delete(); } catch (Throwable ignored) {}
                }
            }
        }
        File output = new File(directory, AVATAR_FILE);
        FileOutputStream stream = null;
        Bitmap scaled = null;
        try {
            int size = 256;
            scaled = Bitmap.createScaledBitmap(source, size, size, true);
            stream = new FileOutputStream(output, false);
            if (!scaled.compress(Bitmap.CompressFormat.PNG, 100, stream)) return null;
            stream.flush();
            return BitmapFactory.decodeFile(output.getAbsolutePath());
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (stream != null) try { stream.close(); } catch (Throwable ignored) {}
            if (scaled != null && scaled != source && !scaled.isRecycled()) scaled.recycle();
        }
    }

    private Bitmap saveSingleImage(Bitmap source, File output, int maxDimension) {
        File directory = output.getParentFile();
        if (directory == null || (!directory.exists() && !directory.mkdirs())) return null;
        FileOutputStream stream = null;
        Bitmap scaled = null;
        try {
            int sourceWidth = source.getWidth();
            int sourceHeight = source.getHeight();
            float scale = Math.min(1.0f, maxDimension
                    / (float) Math.max(1, Math.max(sourceWidth, sourceHeight)));
            int width = Math.max(1, Math.round(sourceWidth * scale));
            int height = Math.max(1, Math.round(sourceHeight * scale));
            scaled = Bitmap.createScaledBitmap(source, width, height, true);
            stream = new FileOutputStream(output, false);
            if (!scaled.compress(Bitmap.CompressFormat.PNG, 100, stream)) return null;
            stream.flush();
            return BitmapFactory.decodeFile(output.getAbsolutePath());
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (stream != null) try { stream.close(); } catch (Throwable ignored) {}
            if (scaled != null && scaled != source && !scaled.isRecycled()) scaled.recycle();
        }
    }

    private File getAvatarFile() {
        return new File(new File(getFilesDir(), AVATAR_DIR), AVATAR_FILE);
    }

    private File getBackgroundFile() {
        return new File(new File(getFilesDir(), BACKGROUND_DIR), BACKGROUND_FILE);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        cancelAnimationsForRelayout();
        persistModCenterPosition();
        updateDisplayMetrics();
        relayoutForCurrentOrientation();
    }

    private void cancelAnimationsForRelayout() {
        boolean stableOpen = mainOpen;
        if (genieController != null) {
            genieController.setStateListener(null);
            genieController.cancel();
        }
        if (blurAnimator != null) blurAnimator.cancel();
        mainOpen = stableOpen;
        animationBusy = false;
        if (genieController != null) genieController.setInitiallyHidden(!stableOpen);
        if (mainView != null) mainView.setVisibility(stableOpen ? View.VISIBLE : View.INVISIBLE);
        setMainWindowFocusable(false);
        if (mainView != null) mainView.clearFocus();
        if (modToggleView != null) modToggleView.setModOpen(stableOpen);
    }

    private void relayoutForCurrentOrientation() {
        if (windowManager == null) return;
        if (mainAdded && mainParams != null && mainView != null) {
            int[] bounds = calculateMainBounds();
            mainParams.width = bounds[0];
            mainParams.height = bounds[1];
            mainParams.x = bounds[2];
            mainParams.y = bounds[3];
            mainView.setModBounds(bounds[0], bounds[1], bounds[2], bounds[3]);
            mainView.setModPosition(bounds[2], bounds[3]);
            try { windowManager.updateViewLayout(mainView, mainParams); } catch (Throwable ignored) {}
        }
        if (modAdded && modParams != null && modToggleView != null) {
            int size = dp(MOD_SIZE_DP);
            int[] position = resolveSavedModTopLeft(size, size);
            modParams.width = size;
            modParams.height = size;
            modParams.x = position[0];
            modParams.y = position[1];
            try { windowManager.updateViewLayout(modToggleView, modParams); } catch (Throwable ignored) {}
        }
    }

    private int[] calculateMinimumMainBounds() {
        int maxWidth = Math.max(1, screenWidth - Math.min(dp(12), screenWidth / 10));
        int maxHeight = Math.max(1, screenHeight - Math.min(dp(12), screenHeight / 10));
        float scale = Math.min(maxWidth / 533.0f, maxHeight / 417.0f);
        scale = Math.max(0.25f, Math.min(1.0f, scale));
        return new int[]{Math.max(1, Math.round(533.0f * scale)),
                Math.max(1, Math.round(417.0f * scale))};
    }

    private int[] calculateMainBounds() {
        int maxWidth = Math.max(1, screenWidth - Math.min(dp(12), screenWidth / 10));
        int maxHeight = Math.max(1, screenHeight - Math.min(dp(12), screenHeight / 10));
        float baseScale = Math.min(maxWidth / 533.0f, maxHeight / 417.0f);
        baseScale = Math.max(0.25f, Math.min(1.0f, baseScale));
        float requestedScale = baseScale * overlaySettings.getMainScale();
        float maxScale = Math.min(maxWidth / 533.0f, maxHeight / 417.0f);
        float finalScale = Math.max(baseScale, Math.min(requestedScale, maxScale));
        int width = Math.max(1, Math.round(533.0f * finalScale));
        int height = Math.max(1, Math.round(417.0f * finalScale));
        return new int[]{width, height, (screenWidth - width) / 2,
                Math.max(0, (screenHeight - height) / 2)};
    }

    private void updateDisplayMetrics() {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        screenWidth = metrics.widthPixels;
        screenHeight = metrics.heightPixels;
        density = metrics.density > 0f ? metrics.density : 1f;
    }

    private int[] resolveSavedModTopLeft(int width, int height) {
        int[] safeX = calculateSafeAxis(screenWidth, width);
        int[] safeY = calculateSafeAxis(screenHeight, height);
        int x = safeX[0] + Math.round((safeX[1] - safeX[0])
                * overlaySettings.getModNormalizedX());
        int y = safeY[0] + Math.round((safeY[1] - safeY[0])
                * overlaySettings.getModNormalizedY());
        return new int[]{clamp(x, safeX[0], safeX[1]), clamp(y, safeY[0], safeY[1])};
    }

    private int[] calculateSafeAxis(int screenSize, int viewSize) {
        int requestedMargin = dp(EDGE_MARGIN_DP);
        int margin = Math.min(requestedMargin, Math.max(0, (screenSize - viewSize) / 2));
        int min = margin;
        int max = Math.max(min, screenSize - margin - viewSize);
        return new int[]{min, max};
    }

    private void persistModCenterPosition() {
        if (overlaySettings == null || modParams == null) return;
        int[] safeX = calculateSafeAxis(screenWidth, modParams.width);
        int[] safeY = calculateSafeAxis(screenHeight, modParams.height);
        float normalizedX = safeX[1] == safeX[0] ? 0.5f
                : (modParams.x - safeX[0]) / (float) (safeX[1] - safeX[0]);
        float normalizedY = safeY[1] == safeY[0] ? 0.5f
                : (modParams.y - safeY[0]) / (float) (safeY[1] - safeY[0]);
        overlaySettings.setModNormalizedPosition(normalizedX, normalizedY);
    }

    private void removeMainOverlayAfterFailedInitialization() {
        if (windowManager != null && mainAdded && mainView != null) {
            try { windowManager.removeViewImmediate(mainView); } catch (Throwable ignored) {}
        }
        mainAdded = false;
        mainOpen = false;
        mainView = null;
        mainParams = null;
    }

    private int dp(float value) { return Math.max(1, Math.round(value * density)); }

    private boolean hasForegroundServicePermission() {
        if (Build.VERSION.SDK_INT < 28) return true;
        return getPackageManager().checkPermission(
                "android.permission.FOREGROUND_SERVICE", getPackageName())
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void startAsForegroundService() {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && manager != null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "窗影归舟悬浮窗", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("保持 Mod 开关稳定运行");
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
        }
        Intent launchIntent = new Intent(this, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, launchIntent, flags);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentTitle("窗影归舟")
                .setContentText("中文默檐 · Hush")
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build();
        startForeground(NOTIFICATION_ID, notification);
    }

    private static void recycleIfOwned(Bitmap old, Bitmap replacement) {
        if (old != null && old != replacement && !old.isRecycled()) {
            try { old.recycle(); } catch (Throwable ignored) {}
        }
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    @Override
    public void onDestroy() {
        instance = null;
        if (choreographer != null) {
            choreographer.removeFrameCallback(applyMainMoveFrame);
            choreographer.removeFrameCallback(applyMainResizeFrame);
            choreographer.removeFrameCallback(applyModMoveFrame);
        }
        mainMoveFramePosted = false;
        mainResizeFramePosted = false;
        modMoveFramePosted = false;
        persistModCenterPosition();
        animationBusy = false;
        if (genieController != null) {
            genieController.setStateListener(null);
            genieController.cancel();
        }
        if (blurAnimator != null) blurAnimator.release();
        GlobalCall.release();
        genieController = null;
        blurAnimator = null;
        if (modToggleView != null) modToggleView.setListener(null);
        removeCardKeyInputView();
        if (windowManager != null) {
            if (modAdded && modToggleView != null) {
                try { windowManager.removeViewImmediate(modToggleView); } catch (Throwable ignored) {}
            }
            if (mainAdded && mainView != null) {
                try { windowManager.removeViewImmediate(mainView); } catch (Throwable ignored) {}
            }
        }
        mainAdded = false;
        modAdded = false;
        recycleIfOwned(ownedBackgroundBitmap, null);
        recycleIfOwned(ownedAvatarBitmap, null);
        ownedBackgroundBitmap = null;
        ownedAvatarBitmap = null;
        modToggleView = null;
        mainView = null;
        modParams = null;
        mainParams = null;
        windowManager = null;
        choreographer = null;
        overlaySettings = null;
        try { stopForeground(true); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
