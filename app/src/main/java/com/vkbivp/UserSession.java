package com.vkbivp;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/** 登录用户会话，持久化到 SharedPreferences("login_data")。 */
public class UserSession {

    public static final String PREFS = "login_data";

    public static void save(Context ctx, JSONObject user) {
        if (user == null) return;
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        p.edit()
                .putInt("user_id", user.optInt("id", 0))
                .putString("username", user.optString("username", ""))
                .putString("email", user.optString("email", ""))
                .putString("nickname", user.optString("nickname", ""))
                .putString("avatar", user.optString("avatar", ""))
                .putString("cover", user.optString("cover", ""))
                .putString("background", user.optString("background", ""))
                .putString("bg_color", user.optString("bg_color", ""))
                .putString("signature", user.optString("signature", ""))
                .putLong("listen_seconds", user.optLong("listen_seconds", 0))
                .putBoolean("logged_in", true)
                .apply();
    }

    public static void updateField(Context ctx, String key, String value) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(key, value).apply();
    }

    public static void updateListenSeconds(Context ctx, long seconds) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong("listen_seconds", seconds).apply();
    }

    public static boolean isLoggedIn(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return p.getBoolean("logged_in", false) && p.getInt("user_id", 0) > 0;
    }

    public static int getUserId(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("user_id", 0);
    }

    public static String get(Context ctx, String key, String def) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, def);
    }

    public static long getListenSeconds(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("listen_seconds", 0);
    }

    public static void logout(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    /** 把秒数格式化成“X小时Y分钟” */
    public static String formatDuration(long seconds) {
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        if (h > 0) return h + "小时" + m + "分钟";
        if (m > 0) return m + "分钟";
        return seconds + "秒";
    }
}
