package com.vkbivp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;

/**
 * 从 assets 目录解码板块封面图，使用有上限的 LRU 缓存，避免长页面把大图一直留在堆里。
 */
public final class SectionCoverLoader {

    private static final int MAX_CACHE_KB = 12 * 1024;
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>(MAX_CACHE_KB) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return Math.max(1, value.getByteCount() / 1024);
                }
            };

    private SectionCoverLoader() {}

    public static void load(Context context, ImageView cover, String assetPath) {
        if (context == null || cover == null || assetPath == null) return;

        Bitmap bitmap = CACHE.get(assetPath);
        if (bitmap == null || bitmap.isRecycled()) {
            InputStream is = null;
            try {
                is = context.getAssets().open(assetPath);
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 2;
                options.inPreferredConfig = Bitmap.Config.RGB_565;
                bitmap = BitmapFactory.decodeStream(is, null, options);
                if (bitmap != null) CACHE.put(assetPath, bitmap);
            } catch (Exception ignored) {
                bitmap = null;
            } finally {
                try { if (is != null) is.close(); } catch (Exception ignored) {}
            }
        }

        if (bitmap != null) {
            cover.setImageBitmap(bitmap);
        } else {
            cover.setImageDrawable(null);
        }
    }
}
