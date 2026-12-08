package com.vkbivp;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 在线封面图下载 + LRU 内存缓存。
 *
 * <p>相比旧实现：1) 缓存有上限，避免长列表把 Bitmap 全部留在内存；2) 固定 4 个线程，
 * 不再为每张图 new Thread；3) 解码按目标尺寸采样，小列表项不会解码整张大图。</p>
 */
public final class NetworkCoverLoader {

    private static final int TARGET_PX = 360;
    private static final int MAX_CACHE_KB = (int) Math.min(32 * 1024L,
            Runtime.getRuntime().maxMemory() / 1024L / 8L);

    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>(MAX_CACHE_KB) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return Math.max(1, value.getByteCount() / 1024);
                }
            };

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private NetworkCoverLoader() {}

    public static void load(ImageView imageView, String url) {
        if (imageView == null) return;
        if (url == null || url.isEmpty()) {
            imageView.setTag(null);
            imageView.setImageDrawable(null);
            return;
        }

        Bitmap cached = CACHE.get(url);
        if (cached != null && !cached.isRecycled()) {
            imageView.setTag(url);
            imageView.setImageBitmap(cached);
            return;
        }

        imageView.setTag(url);
        imageView.setImageDrawable(null);

        POOL.execute(() -> {
            Bitmap bitmap = download(url, TARGET_PX);
            if (bitmap != null) CACHE.put(url, bitmap);
            final Bitmap result = bitmap;
            MAIN.post(() -> {
                if (imageView != null && url.equals(imageView.getTag()) && result != null) {
                    imageView.setImageBitmap(result);
                }
            });
        });
    }

    private static Bitmap download(String urlStr, int targetPx) {
        try {
            // 只下载一次，读进小字节数组后解码两遍（尺寸 + 采样图），避免重复请求
            byte[] data = readBytes(urlStr, 8 * 1024 * 1024);
            if (data == null || data.length == 0) return null;

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int sample = 1;
            while (bounds.outWidth / sample > targetPx * 2
                    && bounds.outHeight / sample > targetPx * 2) {
                sample *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565; // 封面不需要透明通道，省一半内存
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static byte[] readBytes(String urlStr, int maxBytes) {
        HttpURLConnection conn = null;
        InputStream is = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setInstanceFollowRedirects(true);
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            is = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream(16 * 1024);
            byte[] buffer = new byte[16 * 1024];
            int len;
            while ((len = is.read(buffer)) != -1) {
                out.write(buffer, 0, len);
                if (out.size() > maxBytes) return null;
            }
            return out.toByteArray();
        } catch (Exception ignored) {
            return null;
        } finally {
            try { if (is != null) is.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }
}
