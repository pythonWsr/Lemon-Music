package com.vkbivp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.opengl.GLSurfaceView;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.List;

public class LyricsGLView extends FrameLayout {

    private GLSurfaceView glView;
    private LyricsRenderer renderer;
    private JoystickView joystick;

    public LyricsGLView(Context context) {
        super(context);
        init(context);
    }

    public LyricsGLView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        glView = new GLSurfaceView(context);
        glView.setEGLContextClientVersion(2);
        renderer = new LyricsRenderer();
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        addView(glView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        joystick = new JoystickView(context);
        FrameLayout.LayoutParams jp = new FrameLayout.LayoutParams(dp(140), dp(140));
        jp.leftMargin = dp(24);
        jp.bottomMargin = dp(24);
        jp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.START;
        addView(joystick, jp);

        joystick.setOnMoveListener((dx, dy) -> {
            // 摇杆改为控制相机的水平环绕旋转 (dx: -1 ~ 1)
            float angleY = dx * (float) Math.PI;
            renderer.setCameraAngleY(angleY);
        });
    }

    public void setLyrics(List<LyricLoader.LyricLine> lyrics) {
        renderer.setLyrics(lyrics);
    }

    public void updateTime(int timeMs) {
        renderer.updateTime(timeMs);
    }

    // ★ 接收 Activity 的音频频谱数据并透传给渲染器
    public void updateAudioData(float bass, float treble) {
        if (renderer != null) {
            renderer.updateAudioData(bass, treble);
        }
    }

    public void onResumeGL() {
        glView.onResume();
    }

    public void onPauseGL() {
        glView.onPause();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    /** 简易虚拟摇杆：拖动圆点，回调归一化 dx/dy。 */
    public static class JoystickView extends View {
        public interface OnMoveListener { void onMove(float dx, float dy); }

        private Paint bgPaint, knobPaint;
        private float cx, cy, radius;
        private float knobX, knobY;
        private OnMoveListener listener;
        private boolean dragging;

        public JoystickView(Context context) {
            super(context);
            init();
        }

        public JoystickView(Context context, AttributeSet attrs) {
            super(context, attrs);
            init();
        }

        private void init() {
            bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bgPaint.setColor(0x40FFFFFF);
            bgPaint.setStyle(Paint.Style.STROKE);
            bgPaint.setStrokeWidth(dp(3));

            knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            knobPaint.setColor(0xCC8B5CF6);
            knobPaint.setStyle(Paint.Style.FILL);
        }

        public void setOnMoveListener(OnMoveListener l) {
            this.listener = l;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            cx = w / 2f;
            cy = h / 2f;
            radius = Math.min(w, h) / 2f - dp(10);
            knobX = cx;
            knobY = cy;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawCircle(cx, cy, radius, bgPaint);
            canvas.drawCircle(knobX, knobY, radius * 0.38f, knobPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_MOVE:
                    dragging = true;
                    float dx = event.getX() - cx;
                    float dy = event.getY() - cy;
                    float dist = (float) Math.sqrt(dx * dx + dy * dy);
                    if (dist > radius) {
                        dx = dx / dist * radius;
                        dy = dy / dist * radius;
                    }
                    knobX = cx + dx;
                    knobY = cy + dy;
                    invalidate();
                    if (listener != null) {
                        listener.onMove(dx / radius, dy / radius);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    knobX = cx;
                    knobY = cy;
                    invalidate();
                    if (listener != null) listener.onMove(0f, 0f);
                    return true;
            }
            return super.onTouchEvent(event);
        }

        private int dp(int v) {
            return (int) (v * getResources().getDisplayMetrics().density);
        }
    }
}