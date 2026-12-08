package com.vkbivp;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/**
 * 最近播放历史：按 uniqueKey 记录，最近听过的排在最前，上限 50 条。
 */
public final class RecentHistory {

    private static final String PREFS = "recent_songs";
    private static final String KEY = "recent_keys";
    private static final int MAX = 50;

    private RecentHistory() {}

    public static void add(Context context, String uniqueKey) {
        if (context == null || uniqueKey == null || uniqueKey.isEmpty()) return;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        List<String> keys = getKeys(context);
        keys.remove(uniqueKey);
        keys.add(0, uniqueKey);
        while (keys.size() > MAX) keys.remove(keys.size() - 1);

        JSONArray arr = new JSONArray();
        for (String k : keys) arr.put(k);
        p.edit().putString(KEY, arr.toString()).apply();
    }

    public static List<String> getKeys(Context context) {
        List<String> keys = new ArrayList<>();
        if (context == null) return keys;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = p.getString(KEY, "");
        if (raw == null || raw.isEmpty()) return keys;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String k = arr.optString(i, "");
                if (!k.isEmpty() && !keys.contains(k)) keys.add(k);
            }
        } catch (Exception ignored) {}
        return keys;
    }

    public static void clear(Context context) {
        if (context == null) return;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply();
    }
}
