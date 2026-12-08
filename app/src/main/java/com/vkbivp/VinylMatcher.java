package com.vkbivp;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 黑胶唱片纹理匹配（对齐 Cirro 思路）：
 * 从封面位图提取代表色板（量化聚类 + 占比），再与唱片目录中每张纹理的色板做
 * 双向加权颜色距离匹配；黑白灰为主的中性封面优先匹配单色纹理。
 * 解码后的纹理按文件名缓存，避免反复解码占用内存。
 */
public final class VinylMatcher {

    private static final String TAG = "VinylMatcher";
    private static final String CATALOG = "vinyl/catalog.json";
    private static final String DIR = "vinyl/";

    private static List<Record> records;
    private static final HashMap<String, Bitmap> textureCache = new HashMap<>();

    private VinylMatcher() {}

    /** 一张代表色：argb 与出现频次。 */
    private static final class VinylColor {
        final int argb;
        final int population;
        VinylColor(int argb, int population) {
            this.argb = argb;
            this.population = population;
        }
    }

    private static final class Record {
        String file;
        List<VinylColor> colors;
        boolean monochrome;
    }

    /** 解析目录（幂等，重复调用直接返回缓存结果）。 */
    private static synchronized void ensureLoaded(Context context) {
        if (records != null || context == null) return;
        records = new ArrayList<>();
        try {
            String json = readAsset(context, CATALOG);
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.getJSONArray("records");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                Record rec = new Record();
                rec.file = obj.getString("file");
                rec.colors = new ArrayList<>();
                JSONArray colors = obj.optJSONArray("colors");
                if (colors != null) {
                    for (int c = 0; c < colors.length(); c++) {
                        JSONObject col = colors.getJSONObject(c);
                        int argb = col.getInt("argb");
                        int pop = col.optInt("population", 1);
                        rec.colors.add(new VinylColor(argb, Math.max(1, pop)));
                    }
                }
                rec.monochrome = isRecordMonochrome(obj, rec.colors);
                records.add(rec);
            }
            Log.d(TAG, "loaded " + records.size() + " vinyl records");
        } catch (Throwable t) {
            Log.w(TAG, "catalog load failed: " + t.getMessage());
        }
    }

    /** 目录标注的 originalColors 全部接近灰，或色板饱和度都很低时视为单色纹理。 */
    private static boolean isRecordMonochrome(JSONObject obj, List<VinylColor> colors) {
        JSONArray original = obj.optJSONArray("originalColors");
        if (original != null && original.length() > 0) {
            for (int i = 0; i < original.length(); i++) {
                try {
                    String hex = original.getString(i);
                    if (!isGrayHex(hex)) return false;
                } catch (Exception ignored) {}
            }
            return true;
        }
        for (VinylColor c : colors) {
            if (saturation(c.argb) >= 24f) return false;
        }
        return true;
    }

    private static boolean isGrayHex(String hex) {
        try {
            String h = hex.replace("#", "");
            if (h.length() == 3) h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
            int r = Integer.parseInt(h.substring(0, 2), 16);
            int g = Integer.parseInt(h.substring(2, 4), 16);
            int b = Integer.parseInt(h.substring(4, 6), 16);
            return Math.max(Math.max(r, g), b) - Math.min(Math.min(r, g), b) < 24;
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * 根据封面位图挑选颜色最接近的纹理文件名；无封面 / 无目录时回退第一张。
     */
    public static String matchFile(Context context, Bitmap cover) {
        ensureLoaded(context);
        if (records == null || records.isEmpty()) return null;
        if (cover == null || cover.isRecycled()) return records.get(0).file;

        List<VinylColor> coverColors = extractPalette(cover);
        if (coverColors.isEmpty()) return records.get(0).file;

        boolean neutral = isNeutralCover(coverColors);
        List<Record> candidates = new ArrayList<>();
        if (neutral) {
            for (Record r : records) if (r.monochrome) candidates.add(r);
        }
        if (candidates.isEmpty()) candidates.addAll(records);

        Record best = null;
        double bestDist = Double.POSITIVE_INFINITY;
        for (Record rec : candidates) {
            double d = distributionDistance(coverColors, rec.colors);
            if (d < bestDist || (d == bestDist && (best == null || rec.file.compareTo(best.file) < 0))) {
                bestDist = d;
                best = rec;
            }
        }
        return best != null ? best.file : records.get(0).file;
    }

    /** 兼容旧调用：仅传入单个种子色，按单色最近距离匹配。 */
    public static String matchFile(Context context, int seedArgb) {
        ensureLoaded(context);
        if (records == null || records.isEmpty()) return null;
        VinylColor seed = new VinylColor(seedArgb, 1);
        List<VinylColor> cover = Collections.singletonList(seed);
        Record best = null;
        double bestDist = Double.POSITIVE_INFINITY;
        for (Record rec : records) {
            double d = distributionDistance(cover, rec.colors);
            if (d < bestDist) { bestDist = d; best = rec; }
        }
        return best != null ? best.file : records.get(0).file;
    }

    /** 采样缩放位图，量化到颜色桶，取频次最高的前 4 个代表色。 */
    private static List<VinylColor> extractPalette(Bitmap cover) {
        HashMap<Integer, Integer> counts = new HashMap<>();
        Bitmap scaled = null;
        try {
            scaled = Bitmap.createScaledBitmap(cover, 32, 32, true);
            int w = scaled.getWidth();
            int h = scaled.getHeight();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int c = scaled.getPixel(x, y);
                    int r = ((c >> 16) & 0xFF) & 0xE0;
                    int g = ((c >> 8) & 0xFF) & 0xE0;
                    int b = (c & 0xFF) & 0xE0;
                    int key = 0xFF000000 | (r << 16) | (g << 8) | b;
                    Integer prev = counts.get(key);
                    counts.put(key, prev == null ? 1 : prev + 1);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (scaled != null && scaled != cover) scaled.recycle();
        }

        List<Map.Entry<Integer, Integer>> entries = new ArrayList<>(counts.entrySet());
        Collections.sort(entries, (a, b) -> b.getValue() - a.getValue());
        List<VinylColor> result = new ArrayList<>();
        for (int i = 0; i < Math.min(4, entries.size()); i++) {
            result.add(new VinylColor(entries.get(i).getKey(), entries.get(i).getValue()));
        }
        return result;
    }

    /** 中性封面：代表色整体饱和度低（黑白灰为主）。 */
    private static boolean isNeutralCover(List<VinylColor> colors) {
        if (colors.isEmpty()) return true;
        double total = 0;
        double neutralArea = 0;
        for (VinylColor c : colors) {
            total += c.population;
            if (saturation(c.argb) < 24f) neutralArea += c.population;
        }
        return neutralArea / total >= 0.7;
    }

    /** 双向加权颜色距离：双方色板互找最近色，按占比加权求和。 */
    private static double distributionDistance(List<VinylColor> from, List<VinylColor> to) {
        if (from == null || from.isEmpty() || to == null || to.isEmpty()) return Double.POSITIVE_INFINITY;
        double fromTotal = 0, toTotal = 0;
        for (VinylColor c : from) fromTotal += c.population;
        for (VinylColor c : to) toTotal += c.population;

        double forward = 0;
        for (VinylColor a : from) {
            double min = Double.POSITIVE_INFINITY;
            for (VinylColor b : to) min = Math.min(min, colorDistanceSquared(a.argb, b.argb));
            forward += (a.population / fromTotal) * min;
        }
        double backward = 0;
        for (VinylColor b : to) {
            double min = Double.POSITIVE_INFINITY;
            for (VinylColor a : from) min = Math.min(min, colorDistanceSquared(a.argb, b.argb));
            backward += (b.population / toTotal) * min;
        }
        return 0.5 * forward + 0.5 * backward;
    }

    private static double colorDistanceSquared(int a, int b) {
        int dr = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF);
        int dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF);
        int db = (a & 0xFF) - (b & 0xFF);
        return dr * dr + dg * dg + db * db;
    }

    private static float saturation(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return Math.max(Math.max(r, g), b) - Math.min(Math.min(r, g), b);
    }

    /**
     * 按文件名解码纹理，缩放到目标边长并缓存；失败返回 null。
     */
    public static Bitmap getTexture(Context context, String file, int targetSize) {
        if (context == null || file == null) return null;
        synchronized (textureCache) {
            Bitmap cached = textureCache.get(file);
            if (cached != null) return cached;
        }
        Bitmap bitmap = null;
        try {
            AssetManager am = context.getAssets();
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            InputStream in = am.open(DIR + file);
            BitmapFactory.decodeStream(in, null, opts);
            in.close();

            opts.inSampleSize = computeSample(opts.outWidth, opts.outHeight, targetSize);
            opts.inJustDecodeBounds = false;
            in = am.open(DIR + file);
            bitmap = BitmapFactory.decodeStream(in, null, opts);
            in.close();

            if (bitmap != null) {
                synchronized (textureCache) {
                    textureCache.put(file, bitmap);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "texture decode failed: " + file + " : " + t.getMessage());
        }
        return bitmap;
    }

    private static int computeSample(int w, int h, int target) {
        int sample = 1;
        if (w <= 0 || h <= 0) return 1;
        while (w / sample > target || h / sample > target) sample *= 2;
        return sample;
    }

    private static String readAsset(Context context, String path) throws Exception {
        InputStream in = context.getAssets().open(path);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }
}
