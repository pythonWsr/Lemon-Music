package com.vkbivp;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class LyricsRenderer implements GLSurfaceView.Renderer {

    // 文字顶点着色器：加入低频抖动和整体脉动缩放
    private static final String TEXT_VERTEX_SHADER =
            "uniform mat4 uMvpMatrix;" +
            "uniform float uBass;" + 
            "uniform float uTime;" + 
            "attribute vec4 aPosition;" +
            "attribute vec2 aTexCoord;" +
            "varying vec2 vTexCoord;" +
            "void main() {" +
            "  float shakeStrength = uBass > 0.4 ? (uBass - 0.4) * 0.08 : 0.0;" +
            "  float shakeX = sin(uTime * 80.0) * shakeStrength;" +
            "  float shakeY = cos(uTime * 70.0) * shakeStrength;" +
            "  vec4 pos = aPosition;" +
            "  pos.x += shakeX;" +
            "  pos.y += shakeY;" +
            "  pos.x *= (1.0 + uBass * 0.08);" +
            "  pos.y *= (1.0 + uBass * 0.08);" +
            "  gl_Position = uMvpMatrix * pos;" +
            "  vTexCoord = aTexCoord;" +
            "}";

    // 文字片元着色器：水波纹扭曲 + 故障分离 + 泛光
    private static final String TEXT_FRAGMENT_SHADER =
            "precision mediump float;" +
            "uniform sampler2D uTexture;" +
            "uniform float uAlpha;" +
            "uniform float uGlowIntensity;" +
            "uniform float uTreble;" + 
            "uniform float uBass;" +   
            "uniform float uTime;" +
            "varying vec2 vTexCoord;" +
            "void main() {" +
            "  vec2 distortedUV = vTexCoord;" +
            "  distortedUV.x += sin(vTexCoord.y * 30.0 + uTime * 10.0) * uTreble * 0.015;" +
            "  distortedUV.y += cos(vTexCoord.x * 30.0 + uTime * 10.0) * uTreble * 0.015;" +
            "  float textAlpha = texture2D(uTexture, distortedUV).a;" +
            "  float blur = 0.0;" +
            "  float dist1 = 0.008;" + 
            "  float dist2 = 0.025;" + 
            "  for(int i=-1; i<=1; i++) {" +
            "    for(int j=-1; j<=1; j++) {" +
            "      blur += texture2D(uTexture, distortedUV + vec2(float(i)*dist1, float(j)*dist1)).a;" +
            "      blur += texture2D(uTexture, distortedUV + vec2(float(i)*dist2, float(j)*dist2)).a * 0.4;" +
            "    }" +
            "  }" +
            "  blur /= 12.6;" +
            "  float rgbOffset = uBass * 0.015;" +
            "  float r = texture2D(uTexture, distortedUV + vec2(rgbOffset, 0.0)).a;" +
            "  float g = texture2D(uTexture, distortedUV).a;" +
            "  float b = texture2D(uTexture, distortedUV - vec2(rgbOffset, 0.0)).a;" +
            "  vec3 coreColor = vec3(1.0, 1.0, 1.0);" +
            "  coreColor.r += r * uBass * 0.8;" +
            "  coreColor.b += b * uBass * 0.8;" +
            "  vec3 glowColor = mix(vec3(0.2, 0.6, 1.0), vec3(0.7, 0.3, 1.0), vTexCoord.x);" + 
            "  float finalGlow = uGlowIntensity + uTreble * 2.5;" +
            "  vec3 finalColor = coreColor * textAlpha + glowColor * blur * finalGlow * 2.0;" +
            "  float finalAlpha = min(1.0, textAlpha * uAlpha + blur * finalGlow);" +
            "  gl_FragColor = vec4(finalColor, finalAlpha);" +
            "}";

    // ★ 核心升级：碑石粒子顶点着色器，加入 3D 上下波浪跳动
    private static final String PARTICLE_VERTEX_SHADER =
            "uniform mat4 uMvpMatrix;" +
            "uniform float uPointSize;" +
            "uniform float uTime;" +
            "uniform float uBass;" +
            "attribute vec4 aPosition;" +
            "varying float vY;" +
            "void main() {" +
            "  vec4 pos = aPosition;" +
            // 原本的小幅度呼吸
            "  float breathe = sin(pos.x * 2.5 + uTime * 2.0) * cos(pos.z * 2.5 + uTime * 1.5) * 0.25;" +
            // ★ 新增：强烈的上下跳跃波浪 (声波起伏)
            "  float wave1 = sin(pos.x * 1.5 + uTime * 5.0) * 0.6;" +
            "  float wave2 = cos(pos.z * 1.5 + uTime * 4.0) * 0.6;" +
            // 结合低频能量，音乐越嗨跳得越猛烈
            "  float jump = (wave1 + wave2) * (0.3 + uBass * 2.0);" +
            "  pos.y += breathe + jump;" +
            // 低频整体膨胀
            "  pos.xyz *= (1.0 + uBass * 0.25);" +
            "  gl_Position = uMvpMatrix * pos;" +
            // 粒子大小随节拍跳动
            "  gl_PointSize = uPointSize * (1.0 + sin(uTime * 6.0 + pos.y) * 0.2 + uBass * 1.8);" +
            "  vY = pos.y;" +
            "}";

    private static final String PARTICLE_FRAGMENT_SHADER =
            "precision mediump float;" +
            "uniform float uAlpha;" +
            "varying float vY;" +
            "void main() {" +
            "  vec2 coord = gl_PointCoord - vec2(0.5);" +
            "  float dist = length(coord);" +
            "  if(dist > 0.5) discard;" +
            "  float alpha = smoothstep(0.5, 0.1, dist) * uAlpha;" +
            // 颜色随高度变化，跳得高的粒子呈亮青色
            "  vec3 color = mix(vec3(0.3, 0.5, 1.0), vec3(0.7, 1.0, 1.0), abs(vY) / 8.0);" +
            "  gl_FragColor = vec4(color, alpha);" +
            "}";

    // 星火粒子顶点着色器：随低音爆发
    private static final String SPARK_VERTEX_SHADER =
            "uniform mat4 uMvpMatrix;" +
            "uniform float uPointSize;" +
            "uniform float uTime;" +
            "uniform float uBass;" +
            "attribute vec4 aPosition;" +
            "attribute float aSpeed;" +
            "varying float vAlpha;" +
            "void main() {" +
            "  float life = mod(uTime * aSpeed, 1.0);" + 
            "  vec4 pos = aPosition;" +
            "  float explosion = 1.0 + life * 4.0 + uBass * 4.0;" +
            "  pos.x *= explosion;" +
            "  pos.y *= explosion + sin(uTime * 10.0) * 0.5;" + // 星火也加点上下扰动
            "  pos.z *= explosion;" +
            "  gl_Position = uMvpMatrix * pos;" +
            "  gl_PointSize = uPointSize * (1.0 - life) * (1.0 + uBass * 2.0);" +
            "  vAlpha = 1.0 - life;" +
            "}";

    private static final String SPARK_FRAGMENT_SHADER =
            "precision mediump float;" +
            "uniform float uAlpha;" +
            "varying float vAlpha;" +
            "void main() {" +
            "  vec2 coord = gl_PointCoord - vec2(0.5);" +
            "  if(length(coord) > 0.5) discard;" +
            "  gl_FragColor = vec4(0.6, 0.8, 1.0, vAlpha * uAlpha);" +
            "}";

    private static final int VISIBLE_LINES = 5;
    private static final int HALF = VISIBLE_LINES / 2;
    private static final float LINE_SPACING = 1.1f; 
    private static final float FOV = 45f;

    private int textProgram;
    private int tuMvpMatrix, tuTexture, tuAlpha, tuGlowIntensity, tuBass, tuTreble, tuTime;
    private int taPosition, taTexCoord;
    private FloatBuffer textVertexBuffer;
    private FloatBuffer texCoordBuffer;

    private int particleProgram;
    private int puMvpMatrix, puPointSize, puAlpha, puTime, puBass;
    private int paPosition;
    private FloatBuffer particleBuffer;
    private int particleCount = 20000; 

    private int sparkProgram;
    private int suMvpMatrix, suPointSize, suAlpha, suTime, suBass;
    private int saPosition, saSpeed;
    private FloatBuffer sparkBuffer;
    private FloatBuffer sparkSpeedBuffer;
    private int sparkCount = 4000;

    private final float[] projection = new float[16];
    private final float[] view = new float[16];
    private final float[] model = new float[16];
    private final float[] vp = new float[16];
    private final float[] mvp = new float[16];

    private volatile List<LyricLoader.LyricLine> lyrics;
    private final AtomicInteger pendingTimeMs = new AtomicInteger(0);
    private int currentLine = -1;

    private final Map<String, Integer> textureCache = new HashMap<>();
    
    private float visualLineOffset = 0f;
    private float targetLineOffset = 0f;
    private volatile float cameraAngleY = 0f; 
    private long startTime = System.currentTimeMillis();

    private volatile float currentBass = 0f;
    private volatile float currentTreble = 0f;

    public LyricsRenderer() {}

    public void updateAudioData(float bass, float treble) {
        this.currentBass = bass;
        this.currentTreble = treble;
    }

    public void setLyrics(List<LyricLoader.LyricLine> lines) {
        this.lyrics = lines;
        this.currentLine = -1;
        this.visualLineOffset = 0f;
        this.targetLineOffset = 0f;
        clearTextureCache();
    }

    public void updateTime(int timeMs) {
        pendingTimeMs.set(timeMs);
    }

    public void setCameraAngleY(float angle) {
        this.cameraAngleY = angle;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0.01f, 0.01f, 0.03f, 1f); 
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

        textProgram = createProgram(TEXT_VERTEX_SHADER, TEXT_FRAGMENT_SHADER);
        tuMvpMatrix = GLES20.glGetUniformLocation(textProgram, "uMvpMatrix");
        tuTexture = GLES20.glGetUniformLocation(textProgram, "uTexture");
        tuAlpha = GLES20.glGetUniformLocation(textProgram, "uAlpha");
        tuGlowIntensity = GLES20.glGetUniformLocation(textProgram, "uGlowIntensity");
        tuBass = GLES20.glGetUniformLocation(textProgram, "uBass");
        tuTreble = GLES20.glGetUniformLocation(textProgram, "uTreble");
        tuTime = GLES20.glGetUniformLocation(textProgram, "uTime");
        taPosition = GLES20.glGetAttribLocation(textProgram, "aPosition");
        taTexCoord = GLES20.glGetAttribLocation(textProgram, "aTexCoord");
        setupTextQuad();

        particleProgram = createProgram(PARTICLE_VERTEX_SHADER, PARTICLE_FRAGMENT_SHADER);
        puMvpMatrix = GLES20.glGetUniformLocation(particleProgram, "uMvpMatrix");
        puPointSize = GLES20.glGetUniformLocation(particleProgram, "uPointSize");
        puAlpha = GLES20.glGetUniformLocation(particleProgram, "uAlpha");
        puTime = GLES20.glGetUniformLocation(particleProgram, "uTime");
        puBass = GLES20.glGetUniformLocation(particleProgram, "uBass");
        paPosition = GLES20.glGetAttribLocation(particleProgram, "aPosition");
        setupParticleCloud();

        sparkProgram = createProgram(SPARK_VERTEX_SHADER, SPARK_FRAGMENT_SHADER);
        suMvpMatrix = GLES20.glGetUniformLocation(sparkProgram, "uMvpMatrix");
        suPointSize = GLES20.glGetUniformLocation(sparkProgram, "uPointSize");
        suAlpha = GLES20.glGetUniformLocation(sparkProgram, "uAlpha");
        suTime = GLES20.glGetUniformLocation(sparkProgram, "uTime");
        suBass = GLES20.glGetUniformLocation(sparkProgram, "uBass");
        saPosition = GLES20.glGetAttribLocation(sparkProgram, "aPosition");
        saSpeed = GLES20.glGetAttribLocation(sparkProgram, "aSpeed");
        setupSparkCloud();

        textureCache.clear();
    }

    private void setupTextQuad() {
        float[] vertices = {
                -0.5f,  0.5f, 0f,   -0.5f, -0.5f, 0f,
                 0.5f,  0.5f, 0f,    0.5f, -0.5f, 0f
        };
        float[] texCoords = {
                0f, 0f,  0f, 1f,  1f, 0f,  1f, 1f
        };
        textVertexBuffer = createFloatBuffer(vertices);
        texCoordBuffer = createFloatBuffer(texCoords);
    }

    private void setupParticleCloud() {
        float[] points = new float[particleCount * 3];
        Random r = new Random();
        for (int i = 0; i < particleCount; i++) {
            float y = (r.nextFloat() * 2f - 1f) * 5f; 
            float baseRadius = (float) (Math.cos(y / 5f * (Math.PI / 2)) * 2.8);
            float noise = (float) (Math.sin(y * 3.0) * 0.5 + Math.cos(y * 7.0) * 0.2);
            float finalRadius = baseRadius + noise;
            float rFactor = (float) Math.pow(r.nextFloat(), 0.4); 
            float radius = finalRadius * rFactor;
            float angle = r.nextFloat() * (float)(Math.PI * 2);
            float x = (float) (Math.cos(angle) * radius);
            float z = (float) (Math.sin(angle) * radius);
            if (r.nextFloat() > 0.95f) {
                x += (r.nextFloat() - 0.5f) * 3.0f;
                z += (r.nextFloat() - 0.5f) * 3.0f;
                y += (r.nextFloat() - 0.5f) * 2.0f;
            }
            points[i * 3] = x;
            points[i * 3 + 1] = y;
            points[i * 3 + 2] = z;
        }
        particleBuffer = createFloatBuffer(points);
    }

    private void setupSparkCloud() {
        float[] points = new float[sparkCount * 3];
        float[] speeds = new float[sparkCount];
        Random r = new Random();
        for (int i = 0; i < sparkCount; i++) {
            float theta = r.nextFloat() * (float)(Math.PI * 2);
            float phi = (float) Math.acos(2 * r.nextFloat() - 1);
            float radius = 1.0f + r.nextFloat() * 3.0f; 

            float x = (float) (radius * Math.sin(phi) * Math.cos(theta));
            float y = (float) (radius * Math.cos(phi));
            float z = (float) (radius * Math.sin(phi) * Math.sin(theta));

            points[i * 3] = x;
            points[i * 3 + 1] = y;
            points[i * 3 + 2] = z;
            speeds[i] = 0.2f + r.nextFloat() * 0.8f; 
        }
        sparkBuffer = createFloatBuffer(points);
        sparkSpeedBuffer = createFloatBuffer(speeds);
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        float aspect = (float) width / Math.max(1, height);
        Matrix.perspectiveM(projection, 0, FOV, aspect, 0.1f, 100f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);

        float displayBass = currentBass;
        float displayTreble = currentTreble;
        float timeSec = (System.currentTimeMillis() - startTime) / 1000f;
        
        float shakeX = (float) Math.sin(timeSec * 50) * displayBass * 0.05f;
        float shakeY = (float) Math.cos(timeSec * 60) * displayBass * 0.05f;

        float autoRotY = (float) Math.sin(timeSec * 0.2) * 0.1f; 
        float autoY = (float) Math.sin(timeSec * 0.4) * 0.2f;
        
        float eyeX = (float) (Math.sin(cameraAngleY + autoRotY) * 9.0) + shakeX;
        float eyeZ = (float) (Math.cos(cameraAngleY + autoRotY) * 9.0);
        float eyeY = autoY + shakeY; 

        Matrix.setLookAtM(view, 0, eyeX, eyeY, eyeZ, 0f, 0f, 0f, 0f, 1f, 0f);
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0);

        // 1. 无论有没有歌词，都先绘制 3D 背景粒子和星空爆破粒子
        drawBackgroundParticles(timeSec, displayBass);
        drawSparks(timeSec, displayBass);

        // 2. 判断是否有歌词，有歌词才绘制歌词
        List<LyricLoader.LyricLine> list = lyrics;
        if (list == null || list.isEmpty()) {
            return; // 如果没歌词，画完粒子就结束这一帧
        }

        int time = pendingTimeMs.get();
        int idx = findLineIndex(list, time);
        if (idx != currentLine) {
            currentLine = idx;
            targetLineOffset = idx;
        }

        visualLineOffset += (targetLineOffset - visualLineOffset) * 0.15f;
        if (Math.abs(targetLineOffset - visualLineOffset) < 0.001f) {
            visualLineOffset = targetLineOffset;
        }

        List<Integer> drawOrder = new ArrayList<>();
        for (int d = -HALF; d <= HALF; d++) {
            int lineIdx = Math.round(visualLineOffset) + d;
            if (lineIdx >= 0 && lineIdx < list.size()) {
                drawOrder.add(lineIdx);
            }
        }
        drawOrder.sort((a, b) -> Integer.compare(Math.abs(b - currentLine), Math.abs(a - currentLine)));

        for (int lineIdx : drawOrder) {
            drawLyricLine(list.get(lineIdx), lineIdx, displayBass, displayTreble, timeSec);
        }
    }

    private void drawBackgroundParticles(float timeSec, float bass) {
        GLES20.glUseProgram(particleProgram);
        float timeRot = timeSec / 15f; 
        Matrix.setIdentityM(model, 0);
        Matrix.rotateM(model, 0, timeRot * 360f, 0f, 1f, 0f); 
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);

        GLES20.glUniformMatrix4fv(puMvpMatrix, 1, false, mvp, 0);
        GLES20.glUniform1f(puPointSize, 6.0f); 
        GLES20.glUniform1f(puAlpha, 0.7f);
        GLES20.glUniform1f(puTime, timeSec);
        GLES20.glUniform1f(puBass, bass);

        GLES20.glEnableVertexAttribArray(paPosition);
        GLES20.glVertexAttribPointer(paPosition, 3, GLES20.GL_FLOAT, false, 0, particleBuffer);
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particleCount);
        GLES20.glDisableVertexAttribArray(paPosition);
    }

    private void drawSparks(float timeSec, float bass) {
        GLES20.glUseProgram(sparkProgram);
        Matrix.setIdentityM(model, 0);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);

        GLES20.glUniformMatrix4fv(suMvpMatrix, 1, false, mvp, 0);
        GLES20.glUniform1f(suPointSize, 8.0f);
        GLES20.glUniform1f(suAlpha, 0.8f);
        GLES20.glUniform1f(suTime, timeSec);
        GLES20.glUniform1f(suBass, bass);

        GLES20.glEnableVertexAttribArray(saPosition);
        GLES20.glVertexAttribPointer(saPosition, 3, GLES20.GL_FLOAT, false, 0, sparkBuffer);
        GLES20.glEnableVertexAttribArray(saSpeed);
        GLES20.glVertexAttribPointer(saSpeed, 1, GLES20.GL_FLOAT, false, 0, sparkSpeedBuffer);

        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, sparkCount);
        GLES20.glDisableVertexAttribArray(saPosition);
        GLES20.glDisableVertexAttribArray(saSpeed);
    }

    private void drawLyricLine(LyricLoader.LyricLine line, int lineIdx, float bass, float treble, float timeSec) {
        if (line == null || line.text == null) return;
        String text = line.text.trim();
        if (text.isEmpty()) return;

        int tex = getOrCreateTexture(text);
        if (tex == 0) return;

        float rel = lineIdx - visualLineOffset;
        float absRel = Math.abs(rel);

        if (absRel > HALF + 1.5f) return;

        float distanceFactor = 1f - Math.min(absRel / (HALF + 1f), 1f);
        float scale = 0.75f + 0.25f * distanceFactor;
        
        float alpha = (lineIdx == currentLine) ? 1.0f : 0.05f + 0.1f * distanceFactor;
        float glowIntensity = (lineIdx == currentLine) ? 1.8f : 0.0f; 
        
        float y = -rel * LINE_SPACING;
        float z = -absRel * 1.5f;

        if (lineIdx == currentLine) {
            y += (float) Math.sin(System.currentTimeMillis() / 600.0) * 0.05f;
            scale *= (1.0f + bass * 0.15f);
        }

        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, 0f, y, z);
        Matrix.scaleM(model, 0, 3.2f * scale, 1.0f * scale, 1f);

        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);

        GLES20.glUseProgram(textProgram);
        GLES20.glUniformMatrix4fv(tuMvpMatrix, 1, false, mvp, 0);
        GLES20.glUniform1f(tuAlpha, alpha);
        GLES20.glUniform1f(tuGlowIntensity, glowIntensity);
        GLES20.glUniform1f(tuBass, lineIdx == currentLine ? bass : 0f); 
        GLES20.glUniform1f(tuTreble, lineIdx == currentLine ? treble : 0f); 
        GLES20.glUniform1f(tuTime, timeSec);

        GLES20.glEnableVertexAttribArray(taPosition);
        GLES20.glVertexAttribPointer(taPosition, 3, GLES20.GL_FLOAT, false, 0, textVertexBuffer);
        GLES20.glEnableVertexAttribArray(taTexCoord);
        GLES20.glVertexAttribPointer(taTexCoord, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer);

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex);
        GLES20.glUniform1i(tuTexture, 0);

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        
        GLES20.glDisableVertexAttribArray(taPosition);
        GLES20.glDisableVertexAttribArray(taTexCoord);
    }

    private int findLineIndex(List<LyricLoader.LyricLine> list, int timeMs) {
        int idx = -1;
        for (int i = 0; i < list.size(); i++) {
            if (timeMs >= list.get(i).time) idx = i;
            else break;
        }
        return idx;
    }

    private int getOrCreateTexture(String text) {
        Integer cached = textureCache.get(text);
        if (cached != null && cached != 0) return cached;

        int texW = 1024;
        int texH = 256;
        Bitmap bitmap = Bitmap.createBitmap(texW, texH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.TRANSPARENT);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE); 
        paint.setTextSize(120f);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        
        float maxWidth = texW * 0.8f; 
        float textWidth = paint.measureText(text);
        if (textWidth > maxWidth) {
            paint.setTextSize(paint.getTextSize() * maxWidth / textWidth);
        }

        Paint.FontMetrics fm = paint.getFontMetrics();
        float baseline = texH / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(text, texW / 2f, baseline, paint);

        int[] tex = new int[1];
        GLES20.glGenTextures(1, tex, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
        bitmap.recycle();

        textureCache.put(text, tex[0]);
        return tex[0];
    }

    private void clearTextureCache() {
        if (textureCache.isEmpty()) return;
        int[] ids = new int[textureCache.size()];
        int i = 0;
        for (Integer id : textureCache.values()) {
            if (id != null && id != 0) ids[i++] = id;
        }
        if (i > 0) GLES20.glDeleteTextures(i, ids, 0);
        textureCache.clear();
    }

    private int createProgram(String vs, String fs) {
        int v = loadShader(GLES20.GL_VERTEX_SHADER, vs);
        int f = loadShader(GLES20.GL_FRAGMENT_SHADER, fs);
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, v);
        GLES20.glAttachShader(p, f);
        GLES20.glLinkProgram(p);
        return p;
    }

    private int loadShader(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        return s;
    }

    private FloatBuffer createFloatBuffer(float[] data) {
        ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4);
        bb.order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        fb.put(data);
        fb.position(0);
        return fb;
    }
}