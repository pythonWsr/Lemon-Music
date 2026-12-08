package com.vkbivp;

import java.util.ArrayList;
import java.util.List;

/**
 * 用 MDX-Net 分离出的人声能量包络校准歌词。
 *
 * <p>只处理“没有逐字时间轴”的 LRC 行：在这些行里找到真正的开口/收声区间，
 * 再按人声能量占比把每个字分配到该区间。TTML/YRC 已有的逐字时间不覆盖，
 * 避免把本来准确的时间改坏。</p>
 */
public final class VocalLyricRefiner {

    private VocalLyricRefiner() {}

    public static List<LyricLoader.LyricLine> refine(List<LyricLoader.LyricLine> source,
                                                     float[] envelope, int hopMs) {
        if (source == null || source.isEmpty() || envelope == null || envelope.length < 4) {
            return source;
        }
        if (hopMs <= 0) hopMs = 20;

        float max = 0f;
        double sum = 0;
        int nonZero = 0;
        for (float v : envelope) {
            if (v > max) max = v;
            if (v > 0.0001f) {
                sum += v;
                nonZero++;
            }
        }
        if (max <= 0.0001f) return source;
        // 低于最大人声能量的 6% 视为静音；再用均值兜底，避免整首很轻时误判。
        float mean = nonZero == 0 ? 0f : (float) (sum / nonZero);
        float threshold = Math.max(max * 0.06f, mean * 0.35f);

        List<LyricLoader.LyricLine> out = new ArrayList<>(source.size());
        for (LyricLoader.LyricLine src : source) {
            if (src == null) continue;
            LyricLoader.LyricLine line = new LyricLoader.LyricLine(src.time, src.text);
            line.endTime = src.endTime;
            if (src.words != null && !src.words.isEmpty()) {
                line.words = new ArrayList<>(src.words);
                out.add(line);
                continue;
            }
            if (line.text == null || line.text.isEmpty()) {
                out.add(line);
                continue;
            }

            long fallbackEnd = line.endTime > line.time ? line.endTime : line.time + 4000L;
            long searchStart = Math.max(0, line.time - 250L);
            long searchEnd = Math.min(fallbackEnd, line.time + 900L);
            long voiceStart = findForward(envelope, hopMs, threshold, searchStart, searchEnd);
            if (voiceStart < 0) {
                voiceStart = findForward(envelope, hopMs, threshold, line.time, fallbackEnd);
            }
            if (voiceStart < 0) {
                // 该行确实没检测到人声：保留原时间，用均匀扫过，不要强行改早/改晚。
                out.add(line);
                continue;
            }
            long voiceEnd = findBackward(envelope, hopMs, threshold, voiceStart + 200L, fallbackEnd);
            if (voiceEnd <= voiceStart + 200L) {
                voiceEnd = Math.min(fallbackEnd, voiceStart + 4000L);
            }
            if (voiceEnd <= voiceStart) voiceEnd = voiceStart + 4000L;

            line.words = buildWords(line.text, voiceStart, voiceEnd, envelope, hopMs, threshold);
            out.add(line);
        }
        return out;
    }

    private static long findForward(float[] env, int hopMs, float threshold, long fromMs, long toMs) {
        int start = (int) Math.max(0, fromMs / hopMs);
        int end = (int) Math.min(env.length - 1, toMs / hopMs);
        for (int i = start; i <= end; i++) {
            if (env[i] >= threshold) return (long) i * hopMs;
        }
        return -1;
    }

    private static long findBackward(float[] env, int hopMs, float threshold, long fromMs, long toMs) {
        int start = (int) Math.max(0, fromMs / hopMs);
        int end = (int) Math.min(env.length - 1, toMs / hopMs);
        for (int i = end; i >= start; i--) {
            if (env[i] >= threshold) return (long) (i + 1) * hopMs;
        }
        return -1;
    }

    /** 按人声能量累计位置切分每个字符，保证 words 文本拼起来与原行完全一致。 */
    private static List<LyricLoader.LyricWord> buildWords(String text, long start, long end,
                                                          float[] env, int hopMs, float threshold) {
        int n = text.length();
        if (n <= 0 || end <= start) return null;

        double total = 0;
        int a = (int) Math.max(0, start / hopMs);
        int b = (int) Math.min(env.length - 1, end / hopMs);
        for (int i = a; i <= b; i++) {
            total += Math.max(0f, env[i] - threshold);
        }
        if (total <= 0) total = 1;

        long[] bounds = new long[n + 1];
        bounds[0] = start;
        bounds[n] = end;
        int frame = a;
        double acc = 0;
        for (int k = 1; k < n; k++) {
            double target = total * k / n;
            while (frame <= b && acc < target) {
                acc += Math.max(0f, env[frame] - threshold);
                frame++;
            }
            // 给每个字至少 24ms，同时给后面的字留出空间，避免时间倒挂。
            long min = start + (long) k * 24L;
            long max = end - (long) (n - k) * 24L;
            long t = (long) frame * hopMs;
            if (t < min) t = min;
            if (t > max) t = max;
            if (t <= bounds[k - 1]) t = bounds[k - 1] + 1;
            bounds[k] = Math.min(t, end);
        }
        for (int k = 1; k <= n; k++) {
            if (bounds[k] <= bounds[k - 1]) bounds[k] = bounds[k - 1] + 1;
            if (bounds[k] > end) bounds[k] = end;
        }

        List<LyricLoader.LyricWord> words = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            long s = bounds[i];
            long e = bounds[i + 1];
            if (e <= s) e = s + 1;
            words.add(new LyricLoader.LyricWord(s, e, text.substring(i, i + 1)));
        }
        return words;
    }
}
