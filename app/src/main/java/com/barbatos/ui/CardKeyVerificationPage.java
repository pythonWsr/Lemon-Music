/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.Selection;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.text.InputType;

public final class CardKeyVerificationPage {

    public interface Host {
        Context getContext();
        void invalidate();
        void showKeyboard();
        void hideKeyboard();
        void onVerificationSucceeded();
    }

    public interface Callback {
        void onResult(boolean accepted, String message);
    }

    private static final Object SESSION_LOCK = new Object();
    private static boolean processVerified;

    private static final int MAX_KEY_LENGTH = 128;
    private static final int TARGET_NONE = 0;
    private static final int TARGET_INPUT = 1;
    private static final int TARGET_PASTE = 2;
    private static final int TARGET_VERIFY = 3;

    private static final int STATE_INPUT = 0;
    private static final int STATE_VERIFYING = 1;
    private static final int STATE_ERROR = 2;

    private final CardKeyVerifier verifier = new CardKeyVerifier();
    private final SpannableStringBuilder editable = new SpannableStringBuilder();
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pageRect = new RectF();
    private final RectF cardRect = new RectF();
    private final RectF inputRect = new RectF();
    private final RectF pasteRect = new RectF();
    private final RectF verifyRect = new RectF();
    private final float density;

    private Host host;
    private View inputTarget;
    private PageInputConnection inputConnection;
    private int pressedTarget = TARGET_NONE;
    private int state = STATE_INPUT;
    private int requestGeneration;
    private boolean inputFocused;
    private String statusMessage = "";
    private Callback pendingCompatibilityCallback;

    public CardKeyVerificationPage() {
        this(null);
    }

    public CardKeyVerificationPage(Host host) {
        this.host = host;
        density = android.content.res.Resources.getSystem().getDisplayMetrics().density;
        Selection.setSelection(editable, 0);
    }

    public void setHost(Host host) {
        this.host = host;
    }

    public boolean requireVerification() {
        boolean required = !isProcessVerified();
        if (required) {
            invalidateHost();
        } else {
            inputFocused = false;
            hideKeyboard();
        }
        return required;
    }

    public boolean isVerificationRequired() {
        return !isProcessVerified();
    }

    public boolean isProcessVerified() {
        synchronized (SESSION_LOCK) {
            return processVerified;
        }
    }

    public boolean onCheckIsTextEditor() {
        return isVerificationRequired();
    }

    public InputConnection onCreateInputConnection(View targetView, EditorInfo outAttrs) {
        inputTarget = targetView;
        configureEditorInfo(outAttrs);
        inputConnection = new PageInputConnection(targetView);
        return inputConnection;
    }

    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        configureEditorInfo(outAttrs);
        if (inputTarget == null) return null;
        inputConnection = new PageInputConnection(inputTarget);
        return inputConnection;
    }

    public void setInputTarget(View targetView) {
        inputTarget = targetView;
    }

    public String getInputText() {
        return editable.toString();
    }

    public void setInputTextFromNative(CharSequence value) {
        if (state == STATE_VERIFYING) return;
        String safe = sanitize(value);
        if (safe.length() > MAX_KEY_LENGTH) safe = safe.substring(0, MAX_KEY_LENGTH);
        if (TextUtils.equals(editable, safe)) return;
        replaceAll(safe);
        inputFocused = true;
        invalidateHost();
    }

    public void submitFromNativeIme() {
        submitCurrentKey(null);
    }

    private void configureEditorInfo(EditorInfo outAttrs) {
        if (outAttrs == null) return;
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        outAttrs.imeOptions = EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI;
        outAttrs.initialSelStart = selectionStart();
        outAttrs.initialSelEnd = selectionEnd();
        outAttrs.fieldName = "card_key";
        if (inputTarget != null) {
            outAttrs.packageName = inputTarget.getContext().getPackageName();
            outAttrs.fieldId = inputTarget.getId();
        }
    }

    public void draw(Canvas canvas, Rect bounds) {
        if (canvas == null || bounds == null || !isVerificationRequired()) {
            clearHitRects();
            return;
        }

        pageRect.set(bounds.left, bounds.top, bounds.right, bounds.bottom);
        layout(bounds);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(246, 247, 249));
        canvas.drawRect(pageRect, paint);

        paint.setShadowLayer(dp(22), 0, dp(7), 0x1F000000);
        paint.setColor(Color.WHITE);
        canvas.drawRoundRect(cardRect, dp(22), dp(22), paint);
        paint.clearShadowLayer();

        float centerX = cardRect.centerX();
        float iconY = cardRect.top + dp(48);
        paint.setColor(Color.rgb(0, 122, 255));
        canvas.drawCircle(centerX, iconY, dp(20), paint);
        drawCenteredText(canvas, "✓", centerX, iconY + dp(1), dp(23), Color.WHITE, true);

        drawCenteredText(canvas, "卡密验证", centerX, cardRect.top + dp(91),
                dp(22), Color.rgb(28, 28, 30), true);
        drawCenteredText(canvas, "输入有效卡密以继续", centerX, cardRect.top + dp(119),
                dp(14), Color.rgb(116, 116, 122), false);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(246, 246, 248));
        canvas.drawRoundRect(inputRect, dp(12), dp(12), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(inputFocused ? dp(1.5f) : dp(1));
        paint.setColor(inputFocused ? Color.rgb(0, 122, 255) : Color.rgb(224, 224, 228));
        canvas.drawRoundRect(inputRect, dp(12), dp(12), paint);
        paint.setStyle(Paint.Style.FILL);

        drawInputText(canvas);
        drawCenteredText(canvas, "粘贴", pasteRect.centerX(), pasteRect.centerY(),
                dp(14), state == STATE_VERIFYING
                        ? Color.rgb(174, 174, 178) : Color.rgb(0, 122, 255), true);

        if (!TextUtils.isEmpty(statusMessage)) {
            int statusColor = state == STATE_ERROR
                    ? Color.rgb(215, 55, 55) : Color.rgb(99, 99, 105);
            drawCenteredText(canvas, statusMessage, centerX, inputRect.bottom + dp(25),
                    dp(13), statusColor, false);
        }

        boolean canVerify = editable.length() > 0 && state != STATE_VERIFYING;
        paint.setColor(canVerify ? Color.rgb(0, 122, 255) : Color.rgb(205, 220, 238));
        float verifyRadius = verifyRect.height() * 0.5f;
        canvas.drawRoundRect(verifyRect, verifyRadius, verifyRadius, paint);
        drawCenteredText(canvas, state == STATE_VERIFYING ? "正在验证..." : "验证卡密",
                verifyRect.centerX(), verifyRect.centerY(), dp(16), Color.WHITE, true);

        drawCenteredText(canvas, "验证仅在本次运行中有效", centerX, cardRect.bottom - dp(23),
                dp(12), Color.rgb(142, 142, 147), false);
    }

    private void layout(Rect bounds) {
        float outer = dp(16);
        float availableWidth = Math.max(dp(240), bounds.width() - outer * 2);
        float availableHeight = Math.max(dp(300), bounds.height() - outer * 2);
        float cardWidth = Math.min(dp(400), availableWidth);
        float cardHeight = Math.min(dp(370), availableHeight);
        float left = bounds.exactCenterX() - cardWidth / 2f;
        float top = bounds.exactCenterY() - cardHeight / 2f;
        cardRect.set(left, top, left + cardWidth, top + cardHeight);

        float horizontalPadding = Math.min(dp(24), cardWidth * 0.07f);
        inputRect.set(cardRect.left + horizontalPadding, cardRect.top + dp(143),
                cardRect.right - horizontalPadding, cardRect.top + dp(197));
        float pasteWidth = dp(62);
        pasteRect.set(inputRect.right - pasteWidth, inputRect.top,
                inputRect.right, inputRect.bottom);
        verifyRect.set(cardRect.left + horizontalPadding, cardRect.bottom - dp(91),
                cardRect.right - horizontalPadding, cardRect.bottom - dp(41));
    }

    private void drawInputText(Canvas canvas) {
        float textLeft = inputRect.left + dp(15);
        float textRight = pasteRect.left - dp(8);
        String value = editable.toString();
        if (value.length() == 0) {
            drawBaselineText(canvas, "请输入卡密", textLeft, inputRect.centerY(),
                    dp(15), Color.rgb(174, 174, 178), false);
            return;
        }

        setTextPaint(dp(15), Color.rgb(35, 35, 38), false);
        float maxWidth = Math.max(1, textRight - textLeft);
        String visible = value;
        if (paint.measureText(value) > maxWidth) {
            if (inputFocused) {
                int count = paint.breakText(value, true, maxWidth, null);
                visible = value.substring(Math.max(0, value.length() - count));
            } else {
                visible = TextUtils.ellipsize(value, paint, maxWidth,
                        TextUtils.TruncateAt.END).toString();
            }
        }
        float baseline = verticallyCenteredBaseline(inputRect.centerY(), paint);
        canvas.save();
        canvas.clipRect(textLeft, inputRect.top, textRight, inputRect.bottom);
        canvas.drawText(visible, textLeft, baseline, paint);
        if (inputFocused && state != STATE_VERIFYING) {
            float cursorX = Math.min(textRight, textLeft + paint.measureText(visible) + dp(1));
            paint.setColor(Color.rgb(0, 122, 255));
            paint.setStrokeWidth(dp(1.5f));
            canvas.drawLine(cursorX, inputRect.top + dp(16), cursorX,
                    inputRect.bottom - dp(16), paint);
        }
        canvas.restore();
    }

    public boolean onTouchEvent(MotionEvent event) {
        if (event == null || !isVerificationRequired()) return false;
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressedTarget = findTarget(x, y);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (pressedTarget != TARGET_NONE && findTarget(x, y) != pressedTarget) {
                    pressedTarget = TARGET_NONE;
                }
                return true;
            case MotionEvent.ACTION_UP:
                int releasedTarget = findTarget(x, y);
                int actionTarget = releasedTarget == pressedTarget ? releasedTarget : TARGET_NONE;
                pressedTarget = TARGET_NONE;
                performTarget(actionTarget);
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressedTarget = TARGET_NONE;
                return true;
            default:
                return true;
        }
    }

    private int findTarget(float x, float y) {
        if (state != STATE_VERIFYING && pasteRect.contains(x, y)) return TARGET_PASTE;
        if (state != STATE_VERIFYING && inputRect.contains(x, y)) return TARGET_INPUT;
        if (verifyRect.contains(x, y)) return TARGET_VERIFY;
        return TARGET_NONE;
    }

    private void performTarget(int target) {
        if (target == TARGET_INPUT) {
            inputFocused = true;
            Selection.setSelection(editable, editable.length());
            clearErrorOnEdit();
            invalidateHost();
            showKeyboard();
        } else if (target == TARGET_PASTE) {
            pasteFromClipboard();
        } else if (target == TARGET_VERIFY) {
            submitCurrentKey(null);
        }
    }

    public boolean pasteFromClipboard() {
        if (state == STATE_VERIFYING) return false;
        Context context = host != null ? host.getContext()
                : (inputTarget != null ? inputTarget.getContext() : null);
        if (context == null) {
            showInputMessage("无法访问剪贴板", true);
            return false;
        }
        ClipboardManager manager = (ClipboardManager)
                context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager == null || !manager.hasPrimaryClip()) {
            showInputMessage("剪贴板中没有内容", true);
            return false;
        }
        ClipData clip = manager.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            showInputMessage("剪贴板中没有内容", true);
            return false;
        }
        CharSequence text = clip.getItemAt(0).coerceToText(context);
        String value = text == null ? "" : text.toString().trim();
        if (value.length() == 0) {
            showInputMessage("剪贴板中没有卡密", true);
            return false;
        }
        replaceAll(value);
        inputFocused = true;
        statusMessage = "已从剪贴板粘贴";
        state = STATE_INPUT;
        restartInput();
        invalidateHost();
        return true;
    }

    public void verify(String cardKey, Callback callback) {
        if (isProcessVerified()) {
            if (callback != null) callback.onResult(true, "本次运行已经验证");
            return;
        }
        replaceAll(cardKey == null ? "" : cardKey);
        submitCurrentKey(callback);
    }

    private void submitCurrentKey(Callback callback) {
        if (state == STATE_VERIFYING) return;
        if (isProcessVerified()) {
            if (callback != null) callback.onResult(true, "本次运行已经验证");
            notifyVerificationSucceeded();
            return;
        }
        final String cardKey = editable.toString().trim();
        if (cardKey.length() == 0) {
            showInputMessage("请输入卡密", true);
            inputFocused = true;
            showKeyboard();
            return;
        }

        state = STATE_VERIFYING;
        inputFocused = false;
        statusMessage = "请稍候,不要关闭页面";
        pendingCompatibilityCallback = callback;
        final int generation = ++requestGeneration;
        hideKeyboard();
        invalidateHost();
        verifier.verify(cardKey, new CardKeyVerifier.Callback() {
            @Override
            public void onResult(boolean accepted, String message) {
                if (generation != requestGeneration) return;
                boolean sessionAccepted = accepted || isProcessVerified();
                if (accepted) {
                    synchronized (SESSION_LOCK) {
                        processVerified = true;
                    }
                    sessionAccepted = true;
                }
                Callback compatibilityCallback = pendingCompatibilityCallback;
                pendingCompatibilityCallback = null;
                if (sessionAccepted) {
                    editable.clear();
                    Selection.setSelection(editable, 0);
                    state = STATE_INPUT;
                    statusMessage = "";
                    invalidateHost();
                    notifyVerificationSucceeded();
                } else {
                    state = STATE_ERROR;
                    statusMessage = TextUtils.isEmpty(message)
                            ? "验证失败,请重试" : message;
                    inputFocused = true;
                    invalidateHost();
                }
                if (compatibilityCallback != null) {
                    compatibilityCallback.onResult(sessionAccepted, message);
                }
            }
        });
    }

    public void cancel() {
        ++requestGeneration;
        verifier.cancel();
        pendingCompatibilityCallback = null;
        state = STATE_INPUT;
        statusMessage = "";
        inputFocused = false;
        editable.clear();
        Selection.setSelection(editable, 0);
        pressedTarget = TARGET_NONE;
        hideKeyboard();
        restartInput();
        invalidateHost();
    }

    private void replaceAll(String text) {
        String safe = sanitize(text);
        if (safe.length() > MAX_KEY_LENGTH) safe = safe.substring(0, MAX_KEY_LENGTH);
        BaseInputConnection.removeComposingSpans(editable);
        editable.replace(0, editable.length(), safe);
        Selection.setSelection(editable, editable.length());
        clearErrorOnEdit();
    }

    private String sanitize(CharSequence source) {
        if (source == null) return "";
        String value = source.toString();
        return value.replace("\r", "").replace("\n", "");
    }

    private void afterImeEdit() {
        if (editable.length() > MAX_KEY_LENGTH) {
            editable.delete(MAX_KEY_LENGTH, editable.length());
        }
        int start = Selection.getSelectionStart(editable);
        int end = Selection.getSelectionEnd(editable);
        if (start < 0 || end < 0) Selection.setSelection(editable, editable.length());
        clearErrorOnEdit();
        invalidateHost();
    }

    private void clearErrorOnEdit() {
        if (state != STATE_VERIFYING) {
            state = STATE_INPUT;
            statusMessage = "";
        }
    }

    private void showInputMessage(String message, boolean error) {
        statusMessage = message == null ? "" : message;
        state = error ? STATE_ERROR : STATE_INPUT;
        invalidateHost();
    }

    private void notifyVerificationSucceeded() {
        inputFocused = false;
        hideKeyboard();
        if (host != null) host.onVerificationSucceeded();
    }

    private void showKeyboard() {
        if (host != null) host.showKeyboard();
    }

    private void hideKeyboard() {
        if (host != null) host.hideKeyboard();
    }

    private void invalidateHost() {
        if (host != null) host.invalidate();
        else if (inputTarget != null) inputTarget.invalidate();
    }

    private void restartInput() {
        if (inputTarget == null) return;
        Object service = inputTarget.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (service instanceof android.view.inputmethod.InputMethodManager) {
            ((android.view.inputmethod.InputMethodManager) service).restartInput(inputTarget);
        }
    }

    private int selectionStart() {
        int value = Selection.getSelectionStart(editable);
        return value < 0 ? editable.length() : value;
    }

    private int selectionEnd() {
        int value = Selection.getSelectionEnd(editable);
        return value < 0 ? editable.length() : value;
    }

    private void clearHitRects() {
        pageRect.setEmpty();
        cardRect.setEmpty();
        inputRect.setEmpty();
        pasteRect.setEmpty();
        verifyRect.setEmpty();
    }

    private float dp(float value) {
        return value * density;
    }

    private void setTextPaint(float size, int color, boolean medium) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(size);
        paint.setColor(color);
        paint.setTypeface(Typeface.create("sans-serif" + (medium ? "-medium" : ""),
                Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawCenteredText(Canvas canvas, String text, float centerX, float centerY,
                                  float size, int color, boolean medium) {
        setTextPaint(size, color, medium);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(text, centerX, verticallyCenteredBaseline(centerY, paint), paint);
    }

    private void drawBaselineText(Canvas canvas, String text, float x, float centerY,
                                  float size, int color, boolean medium) {
        setTextPaint(size, color, medium);
        canvas.drawText(text, x, verticallyCenteredBaseline(centerY, paint), paint);
    }

    private float verticallyCenteredBaseline(float centerY, Paint textPaint) {
        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        return centerY - (metrics.ascent + metrics.descent) / 2f;
    }

    private final class PageInputConnection extends BaseInputConnection {
        PageInputConnection(View targetView) {
            super(targetView, true);
        }

        @Override
        public Editable getEditable() {
            return editable;
        }

        @Override
        public boolean commitText(CharSequence text, int newCursorPosition) {
            boolean result = super.commitText(limitIncomingText(text), newCursorPosition);
            afterImeEdit();
            return result;
        }

        @Override
        public boolean setComposingText(CharSequence text, int newCursorPosition) {
            boolean result = super.setComposingText(limitIncomingText(text), newCursorPosition);
            afterImeEdit();
            return result;
        }

        @Override
        public boolean finishComposingText() {
            boolean result = super.finishComposingText();
            afterImeEdit();
            return result;
        }

        @Override
        public boolean deleteSurroundingText(int beforeLength, int afterLength) {
            boolean result = super.deleteSurroundingText(beforeLength, afterLength);
            afterImeEdit();
            return result;
        }

        @Override
        public boolean setSelection(int start, int end) {
            int safeStart = Math.max(0, Math.min(start, editable.length()));
            int safeEnd = Math.max(0, Math.min(end, editable.length()));
            Selection.setSelection(editable, safeStart, safeEnd);
            invalidateHost();
            return true;
        }

        @Override
        public boolean sendKeyEvent(KeyEvent event) {
            if (event != null && event.getAction() == KeyEvent.ACTION_DOWN) {
                if (event.getKeyCode() == KeyEvent.KEYCODE_DEL) {
                    deleteOneCharacter();
                    return true;
                }
                if (event.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                    submitCurrentKey(null);
                    return true;
                }
                int unicode = event.getUnicodeChar();
                if (unicode > 0 && !Character.isISOControl(unicode)) {
                    commitText(String.valueOf((char) unicode), 1);
                    return true;
                }
            }
            return true;
        }

        @Override
        public boolean performEditorAction(int actionCode) {
            if (actionCode == EditorInfo.IME_ACTION_DONE
                    || actionCode == EditorInfo.IME_ACTION_GO
                    || actionCode == EditorInfo.IME_NULL) {
                submitCurrentKey(null);
                return true;
            }
            return super.performEditorAction(actionCode);
        }

        @Override
        public boolean performContextMenuAction(int id) {
            if (id == android.R.id.paste) return pasteFromClipboard();
            if (id == android.R.id.selectAll) {
                Selection.setSelection(editable, 0, editable.length());
                invalidateHost();
                return true;
            }
            return super.performContextMenuAction(id);
        }

        private CharSequence limitIncomingText(CharSequence source) {
            String safe = sanitize(source);
            int selectionLength = Math.abs(selectionEnd() - selectionStart());
            int room = MAX_KEY_LENGTH - (editable.length() - selectionLength);
            if (room <= 0) return "";
            return safe.length() <= room ? safe : safe.substring(0, room);
        }

        private void deleteOneCharacter() {
            int start = selectionStart();
            int end = selectionEnd();
            if (start != end) {
                editable.delete(Math.min(start, end), Math.max(start, end));
                Selection.setSelection(editable, Math.min(start, end));
            } else if (start > 0) {
                int deleteFrom = Character.offsetByCodePoints(editable, start, -1);
                editable.delete(deleteFrom, start);
                Selection.setSelection(editable, deleteFrom);
            }
            afterImeEdit();
        }
    }
}
