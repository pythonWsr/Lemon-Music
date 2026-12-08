package com.vkbivp;

import android.content.Context;

import com.sun.jna.Library;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;

/**
 * MDX-Net（UVR）人声分离。只使用一个模型：UVR_MDXNET_9482.onnx。
 *
 * <p>这里不直接写 ONNX/STFT 代码，而是调用随 APK 打包的 sherpa-onnx C API：
 * sherpa 已经实现了 UVR 的 STFT、分块和 overlap-add，并由 JNA 做轻量绑定。
 * 输出 stem 0 为人声，stem 1 为伴奏（已用官方命令行比对验证）。</p>
 *
 * <p>播放器只需要人声能量包络来校准逐字歌词，因此不把整首人声 WAV 写盘，
 * 只按 20ms 计算 RMS，降低存储占用。</p>
 */
public final class MdxVocalSeparator {

    private static final String TAG = "MdxVocalSeparator";
    private static final String ASSET_MODEL = "models/UVR_MDXNET_9482.onnx";
    private static final long MODEL_SIZE = 29_704_738L;
    private static final int ENVELOPE_HOP_MS = 20;
    private static final int CHUNK_SECONDS = 24;

    /** 首轮排查用：JNA 自身 jnidispatch 的加载错误。 */
    private static volatile Throwable sJnaPreloadError;
    static {
        try {
            // 先把 jniLibs 里的 jnidispatch 明确加载，避免 JNA 在 Android 上
            // 先按 java.library.path 搜不到、再走 System.loadLibrary 的兼容路径。
            System.loadLibrary("jnidispatch");
        } catch (Throwable t) {
            sJnaPreloadError = t;
        }
    }

    public interface ProgressListener {
        void onProgress(int percent, String message);
    }

    private MdxVocalSeparator() {}

    /**
     * 对本地音频做人声分离，返回人声 RMS 包络（每 20ms 一个值）。
     * 该方法阻塞，必须放后台线程。
     */
    public static float[] buildVocalEnvelope(Context context, File audioFile,
                                             ProgressListener listener) throws IOException {
        if (context == null || audioFile == null || !audioFile.isFile()) {
            throw new IOException("音频文件不存在");
        }
        Context app = context.getApplicationContext();
        notify(listener, 2, "准备 MDX-Net 模型");
        File model = ensureModel(app);

        File pcm = new File(app.getCacheDir(), "mdx_pcm_" + Integer.toHexString(
                (audioFile.getAbsolutePath() + ":" + audioFile.length() + ":" + audioFile.lastModified()).hashCode()) + ".pcm");
        AudioPcmDecoder.PcmInfo info = null;
        RandomAccessFile raf = null;
        SherpaApi api = null;
        Pointer engine = null;
        try {
            notify(listener, 6, "解码音频");
            info = AudioPcmDecoder.decode(audioFile, pcm);
            long durationMs = info.frames * 1000L / Math.max(1, info.sampleRate);
            int envSize = (int) Math.ceil(durationMs / (double) ENVELOPE_HOP_MS) + 3;
            float[] envelope = new float[envSize];

            notify(listener, 12, "加载人声分离引擎");
            api = getApi(app);
            if (Native.POINTER_SIZE != 8) {
                throw new IOException("MDX-Net 仅支持 arm64-v8a");
            }
            engine = createEngine(api, model.getAbsolutePath());
            if (engine == null) throw new IOException("MDX-Net 引擎初始化失败");

            int chunkFrames = Math.max(1, info.sampleRate * CHUNK_SECONDS);
            raf = new RandomAccessFile(pcm, "r");
            long processed = 0;
            int chunkIndex = 0;
            int totalChunks = (int) Math.ceil(info.frames / (double) chunkFrames);

            while (processed < info.frames) {
                int frames = (int) Math.min(chunkFrames, info.frames - processed);
                float[][] samples = readChunk(raf, info, processed, frames);
                if (samples == null || samples.length == 0) break;

                Pointer output = process(api, engine, samples, frames, info.sampleRate);
                if (output == null) throw new IOException("MDX-Net 推理失败");
                try {
                    int numStems = output.getInt(8);
                    int outRate = output.getInt(12);
                    if (numStems <= 0 || outRate <= 0) throw new IOException("MDX-Net 输出为空");
                    Pointer stems = output.getPointer(0);
                    if (stems == null) throw new IOException("没有拿到 stem 数组");
                    long vocalPeer = stems.getLong(0);
                    if (vocalPeer == 0) throw new IOException("没有拿到人声 stem");
                    Pointer vocalStem = new Pointer(vocalPeer);
                    int channels = vocalStem.getInt(8);
                    int n = vocalStem.getInt(12);
                    if (channels <= 0 || n <= 0) throw new IOException("人声 stem 为空");
                    Pointer channelPtrs = vocalStem.getPointer(0);
                    if (channelPtrs == null) throw new IOException("人声通道为空");
                    Pointer channel0 = channelPtrs.getPointer(0);
                    if (channel0 == null) throw new IOException("人声采样为空");
                    float[] vocal = channel0.getFloatArray(0, n);

                    // 以输入分块的实际起始时间对齐包络，避免 48kHz 重采样后错位。
                    long startMs = processed * 1000L / Math.max(1, info.sampleRate);
                    int base = (int) (startMs / ENVELOPE_HOP_MS);
                    int hop = Math.max(1, outRate * ENVELOPE_HOP_MS / 1000);
                    for (int pos = 0, e = 0; pos < n; pos += hop, e++) {
                        int end = Math.min(n, pos + hop);
                        double sum = 0.0;
                        for (int i = pos; i < end; i++) {
                            double v = vocal[i];
                            sum += v * v;
                        }
                        float rms = (float) Math.sqrt(sum / Math.max(1, end - pos));
                        int idx = base + e;
                        if (idx >= 0 && idx < envelope.length) {
                            if (rms > envelope[idx]) envelope[idx] = rms;
                        }
                    }
                } finally {
                    api.SherpaOnnxDestroySourceSeparationOutput(output);
                }

                processed += frames;
                chunkIndex++;
                int pct = 12 + (int) (80 * processed / Math.max(1, info.frames));
                notify(listener, Math.min(94, pct),
                        "人声分离 " + Math.min(chunkIndex, totalChunks) + "/" + totalChunks);
            }
            notify(listener, 96, "清除 PCM 缓存");
            return envelope;
        } finally {
            try { if (raf != null) raf.close(); } catch (Exception ignored) {}
            if (engine != null && api != null) {
                try { api.SherpaOnnxDestroyOfflineSourceSeparation(engine); } catch (Exception ignored) {}
            }
            if (pcm.exists()) pcm.delete();
        }
    }

    private static void notify(ProgressListener listener, int percent, String msg) {
        if (listener != null) {
            try { listener.onProgress(percent, msg); } catch (Exception ignored) {}
        }
    }

    /** 把 assets 里的 29MB 模型复制到 filesDir，C API 只能按真实路径加载。 */
    private static File ensureModel(Context context) throws IOException {
        File dir = new File(context.getFilesDir(), "models");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("无法创建模型目录");
        File target = new File(dir, "UVR_MDXNET_9482.onnx");
        if (target.isFile() && target.length() == MODEL_SIZE) return target;

        File tmp = new File(dir, "UVR_MDXNET_9482.onnx.tmp");
        if (tmp.exists()) tmp.delete();
        try (InputStream is = context.getAssets().open(ASSET_MODEL);
             FileOutputStream fos = new FileOutputStream(tmp)) {
            byte[] buf = new byte[64 * 1024];
            int len;
            while ((len = is.read(buf)) != -1) fos.write(buf, 0, len);
            fos.flush();
        }
        if (target.exists()) target.delete();
        if (!tmp.renameTo(target)) throw new IOException("模型复制失败");
        return target;
    }

    private static float[][] readChunk(RandomAccessFile raf, AudioPcmDecoder.PcmInfo info,
                                      long startFrame, int frames) throws IOException {
        int channels = info.channels;
        int bytes = frames * channels * 2;
        byte[] raw = new byte[bytes];
        raf.seek(startFrame * channels * 2L);
        raf.readFully(raw);
        float[][] out = new float[2][frames];
        int p = 0;
        for (int i = 0; i < frames; i++) {
            float left;
            float right;
            if (channels == 1) {
                left = ((short) ((raw[p] & 0xff) | (raw[p + 1] << 8))) / 32768f;
                p += 2;
                right = left;
            } else {
                left = ((short) ((raw[p] & 0xff) | (raw[p + 1] << 8))) / 32768f;
                p += 2;
                if (channels >= 2) {
                    right = ((short) ((raw[p] & 0xff) | (raw[p + 1] << 8))) / 32768f;
                    p += 2;
                    // 多声道只取前两声道，其余声道丢弃
                    p += (channels - 2) * 2;
                } else {
                    right = left;
                }
            }
            out[0][i] = clamp(left);
            out[1][i] = clamp(right);
        }
        return out;
    }

    private static float clamp(float v) {
        return v > 1f ? 1f : (v < -1f ? -1f : v);
    }

    private static Pointer process(SherpaApi api, Pointer engine, float[][] samples,
                                  int frames, int inputRate) {
        Memory left = new Memory((long) frames * 4L);
        Memory right = new Memory((long) frames * 4L);
        for (int i = 0; i < frames; i++) {
            left.setFloat((long) i * 4L, samples[0][i]);
            right.setFloat((long) i * 4L, samples[1][i]);
        }
        Memory ptrs = new Memory(2L * Native.POINTER_SIZE);
        ptrs.setPointer(0, left);
        ptrs.setPointer(Native.POINTER_SIZE, right);
        return api.SherpaOnnxOfflineSourceSeparationProcess(engine, ptrs, 2, frames, inputRate);
    }

    private static Pointer createEngine(SherpaApi api, String modelPath) {
        Memory path = new Memory(modelPath.length() + 1);
        path.setString(0, modelPath);
        // 64 位结构布局：
        // spleeter{char* vocals; char* accompaniment;} 0..15
        // uvr{char* model;} 16..23
        // int num_threads; int debug; const char* provider; 24..39
        Memory cfg = new Memory(40);
        // JNA 的 malloc 不保证清零，显式写入 40 字节 0
        cfg.write(0, new byte[40], 0, 40);
        cfg.setPointer(16, path);
        int threads = Math.min(4, Math.max(1, Runtime.getRuntime().availableProcessors() / 2));
        cfg.setInt(24, threads);
        cfg.setInt(28, 0);
        cfg.setPointer(32, null);
        Pointer p = api.SherpaOnnxCreateOfflineSourceSeparation(cfg);
        // cfg/path 在 native 创建时会被读取并复制；返回后即可释放 Java 侧内存
        return p;
    }

    private static volatile SherpaApi sApi;
    private static volatile boolean sApiFailed;
    private static volatile String sApiError = "未知错误";

    private static SherpaApi getApi(Context context) throws IOException {
        if (sApi != null) return sApi;
        if (sApiFailed) throw new IOException("JNA / sherpa 运行库加载失败：" + sApiError);
        synchronized (MdxVocalSeparator.class) {
            if (sApi != null) return sApi;
            try {
                String nativeDir = context.getApplicationInfo().nativeLibraryDir;
                if (nativeDir == null || nativeDir.isEmpty()) {
                    throw new IOException("nativeLibraryDir 为空");
                }
                // 显式按绝对路径预加载：c-api 依赖 onnxruntime，Android 的 dlopen
                // 需要先把这个依赖加载进来；同时可拿到真实的 UnsatisfiedLinkError。
                System.load(nativeDir + "/libonnxruntime.so");
                System.load(nativeDir + "/libsherpa-onnx-c-api.so");

                // 关键：传绝对路径，绕开 JNA 在 Android 上按库名找不到 nativeLibraryDir
                // 后只尝试 System.loadLibrary 的路径。
                sApi = Native.load(nativeDir + "/libsherpa-onnx-c-api.so", SherpaApi.class);
                return sApi;
            } catch (Throwable t) {
                sApiFailed = true;
                sApiError = describeThrowable(t);
                if (sJnaPreloadError != null) {
                    sApiError += "；jnidispatch: " + describeThrowable(sJnaPreloadError);
                }
                throw new IOException("JNA / sherpa 运行库加载失败：" + sApiError, t);
            }
        }
    }

    private static String describeThrowable(Throwable t) {
        if (t == null) return "unknown";
        StringBuilder sb = new StringBuilder();
        Throwable cur = t;
        int depth = 0;
        while (cur != null && depth < 4) {
            if (depth > 0) sb.append(" <- ");
            sb.append(cur.getClass().getSimpleName());
            String m = cur.getMessage();
            if (m != null && !m.isEmpty()) sb.append(": ").append(m);
            cur = cur.getCause();
            depth++;
        }
        return sb.toString();
    }

    public interface SherpaApi extends Library {
        Pointer SherpaOnnxCreateOfflineSourceSeparation(Pointer config);

        void SherpaOnnxDestroyOfflineSourceSeparation(Pointer ss);

        Pointer SherpaOnnxOfflineSourceSeparationProcess(Pointer ss, Pointer samples,
                                                         int numChannels, int numSamples,
                                                         int sampleRate);

        void SherpaOnnxDestroySourceSeparationOutput(Pointer output);
    }
}
