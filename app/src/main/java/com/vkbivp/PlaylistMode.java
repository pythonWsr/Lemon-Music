package com.vkbivp;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 歌单模式：决定首页 / 播放器里的在线歌曲列表来自哪里。
 *
 * <ul>
 *   <li>{@link #MODE_API}：默认模式，歌曲列表 = 内置 + 本地 + 手动添加的在线歌曲（API 听歌）。</li>
 *   <li>{@link #MODE_NETEASE}：网易云账号模式，歌曲列表 = 登录账号后选择的网易云歌单。</li>
 * </ul>
 */
public final class PlaylistMode {

    public static final String PREFS = "app_settings";
    public static final String KEY_MODE = "playlist_mode";
    public static final String KEY_PLAYLIST_ID = "netease_playlist_id";
    public static final String KEY_PLAYLIST_NAME = "netease_playlist_name";
    public static final String KEY_PLAYLIST_SONGS = "netease_playlist_songs";

    public static final String MODE_API = "api";
    public static final String MODE_NETEASE = "netease";

    public static final String ACTION_CHANGED = "ACTION_PLAYLIST_MODE_CHANGED";

    private PlaylistMode() {}

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String getMode(Context context) {
        String mode = prefs(context).getString(KEY_MODE, MODE_API);
        return MODE_NETEASE.equals(mode) ? MODE_NETEASE : MODE_API;
    }

    public static void setMode(Context context, String mode) {
        prefs(context).edit().putString(KEY_MODE,
                MODE_NETEASE.equals(mode) ? MODE_NETEASE : MODE_API).apply();
    }

    public static boolean isNetease(Context context) {
        return MODE_NETEASE.equals(getMode(context));
    }

    public static String getPlaylistName(Context context) {
        return prefs(context).getString(KEY_PLAYLIST_NAME, "");
    }

    public static long getPlaylistId(Context context) {
        return prefs(context).getLong(KEY_PLAYLIST_ID, 0L);
    }

    /** 缓存网易云歌单歌曲，保证断网时播放器仍能展示歌单、按顺序播放。 */
    public static void saveNeteasePlaylist(Context context, long playlistId, String playlistName,
                                           List<NeteaseAccountManager.Track> tracks) {
        JSONArray arr = new JSONArray();
        Set<String> seen = new HashSet<>();
        if (tracks != null) {
            for (NeteaseAccountManager.Track t : tracks) {
                if (t == null || t.id <= 0) continue;
                String id = String.valueOf(t.id);
                if (!seen.add(id)) continue;
                try {
                    JSONObject o = new JSONObject();
                    o.put("n", t.displayName());
                    o.put("i", id);
                    if (t.coverUrl != null && !t.coverUrl.isEmpty()) o.put("p", t.coverUrl);
                    arr.put(o);
                } catch (Exception ignored) {
                }
            }
        }
        prefs(context).edit()
                .putLong(KEY_PLAYLIST_ID, playlistId)
                .putString(KEY_PLAYLIST_NAME, playlistName == null ? "" : playlistName)
                .putString(KEY_PLAYLIST_SONGS, arr.toString())
                .apply();
    }

    public static List<Song> getNeteaseSongs(Context context) {
        List<Song> songs = new ArrayList<>();
        String json = prefs(context).getString(KEY_PLAYLIST_SONGS, "");
        if (json == null || json.isEmpty()) return songs;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("n", "");
                String id = o.optString("i", "");
                if (name.isEmpty() || !id.matches("\\d+")) continue;
                Song song = new Song(name, id, true, true);
                String cover = o.optString("p", "");
                if (!cover.isEmpty()) song.setCoverUrl(cover);
                songs.add(song);
            }
        } catch (Exception ignored) {
        }
        return songs;
    }

    /** 退出 / 切换账号时清空歌单缓存，避免资料库显示上一个账号的歌曲。 */
    public static void clearNeteasePlaylist(Context context) {
        prefs(context).edit()
                .remove(KEY_PLAYLIST_ID)
                .remove(KEY_PLAYLIST_NAME)
                .remove(KEY_PLAYLIST_SONGS)
                .apply();
    }

    public static void notifyChanged(Context context) {
        try {
            Intent intent = new Intent(ACTION_CHANGED);
            intent.setPackage(context.getPackageName());
            context.sendBroadcast(intent);
        } catch (Exception ignored) {
        }
    }
}
