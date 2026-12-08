package com.vkbivp;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * 网易云账号登录与歌单/播放地址访问。
 *
 * <p>只使用网易云公开的 web api（/api/login、/api/user/playlist、
 * /api/v6/playlist/detail、/api/song/enhance/player/url）。登录成功后保存
 * Cookie，后续请求都会带上它，从而拿到账号权限范围内的播放地址。</p>
 */
public final class NeteaseAccountManager {

    public static final String PREFS = "netease_account";
    public static final String ACTION_ACCOUNT_CHANGED = "ACTION_NETEASE_ACCOUNT_CHANGED";
    private static final String KEY_COOKIE = "cookie";
    private static final String KEY_NICKNAME = "nickname";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_LOGIN_TIME = "login_time";

    private static final String UA =
            "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0 Mobile Safari/537.36";
    private static final String REFERER = "https://music.163.com/";

    public static final class LoginResult {
        public boolean success;
        public String message;
        public String nickname;
        public long userId;
    }

    public static final class Playlist {
        public long id;
        public String name;
        public int trackCount;
        public String coverUrl;

        Playlist(long id, String name, int trackCount, String coverUrl) {
            this.id = id;
            this.name = name;
            this.trackCount = trackCount;
            this.coverUrl = coverUrl;
        }
    }

    public static final class Track {
        public long id;
        public String name;
        public String artist;
        public String coverUrl;

        Track(long id, String name, String artist, String coverUrl) {
            this.id = id;
            this.name = name;
            this.artist = artist;
            this.coverUrl = coverUrl == null ? "" : coverUrl;
        }

        public String displayName() {
            return artist == null || artist.isEmpty() ? name : name + " - " + artist;
        }
    }

    private NeteaseAccountManager() {}

    // ==================== 本地账号状态 ====================

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String getCookie(Context context) {
        return prefs(context).getString(KEY_COOKIE, "");
    }

    public static boolean isLoggedIn(Context context) {
        String cookie = getCookie(context);
        return cookie != null && !cookie.trim().isEmpty();
    }

    public static String getNickname(Context context) {
        return prefs(context).getString(KEY_NICKNAME, "");
    }

    public static long getUserId(Context context) {
        return prefs(context).getLong(KEY_USER_ID, 0L);
    }

    public static void logout(Context context) {
        prefs(context).edit().clear().apply();
        notifyAccountChanged(context);
    }

    private static void save(Context context, String cookie, String nickname, long userId) {
        prefs(context).edit()
                .putString(KEY_COOKIE, cookie)
                .putString(KEY_NICKNAME, nickname)
                .putLong(KEY_USER_ID, userId)
                .putLong(KEY_LOGIN_TIME, System.currentTimeMillis())
                .apply();
        notifyAccountChanged(context);
    }

    private static void notifyAccountChanged(Context context) {
        try {
            Intent intent = new Intent(ACTION_ACCOUNT_CHANGED);
            intent.setPackage(context.getPackageName());
            context.sendBroadcast(intent);
        } catch (Exception ignored) {
        }
    }

    // ==================== 登录 ====================

    /**
     * 账号 / 手机号 + 密码登录。
     *
     * @param cellphone true 使用手机号登录接口，false 使用邮箱/用户名接口
     */
    public static LoginResult loginByPassword(Context context, String account, String password,
                                              boolean cellphone) {
        LoginResult result = new LoginResult();
        if (account == null || account.trim().isEmpty() || password == null || password.isEmpty()) {
            result.message = "请输入网易云账号和密码";
            return result;
        }
        try {
            String api = cellphone
                    ? "https://music.163.com/api/login/cellphone"
                    : "https://music.163.com/api/login";
            StringBuilder body = new StringBuilder();
            if (cellphone) {
                body.append("phone=").append(URLEncoder.encode(account.trim(), "UTF-8"));
                body.append("&countrycode=86");
            } else {
                body.append("username=").append(URLEncoder.encode(account.trim(), "UTF-8"));
            }
            body.append("&password=").append(md5(password));
            body.append("&rememberLogin=true");

            HttpURLConnection conn = open(api, "POST", null);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            String json = read(conn);
            String cookie = collectCookies(conn);
            conn.disconnect();

            JSONObject root = new JSONObject(json);
            int code = root.optInt("code", -1);
            if (code != 200) {
                result.message = loginErrorMessage(code, root.optString("message"));
                return result;
            }
            JSONObject profile = root.optJSONObject("profile");
            JSONObject accountObj = root.optJSONObject("account");
            String nickname = profile != null ? profile.optString("nickname", "网易云用户") : "网易云用户";
            long uid = accountObj != null ? accountObj.optLong("id", 0)
                    : (profile != null ? profile.optLong("userId", 0) : 0);
            if (cookie == null || cookie.isEmpty() || !cookie.contains("MUSIC_U")) {
                result.message = "登录成功但未获取到登录凭证，请改用 Cookie 登录";
                return result;
            }
            save(context, cookie, nickname, uid);
            PlaylistMode.clearNeteasePlaylist(context);
            result.success = true;
            result.nickname = nickname;
            result.userId = uid;
            result.message = "登录成功";
            return result;
        } catch (Exception e) {
            result.message = "登录失败：" + e.getMessage();
            return result;
        }
    }

    /** 直接粘贴浏览器 / App 抓到的 Cookie 登录（MUSIC_U=...; __csrf=...）。 */
    public static LoginResult loginByCookie(Context context, String cookie) {
        LoginResult result = new LoginResult();
        String cleaned = cookie == null ? "" : cookie.trim();
        if (cleaned.isEmpty()) {
            result.message = "请粘贴网易云 Cookie";
            return result;
        }
        if (cleaned.startsWith("Cookie:")) {
            cleaned = cleaned.substring("Cookie:".length()).trim();
        }
        if (!cleaned.contains("MUSIC_U")) {
            result.message = "Cookie 中缺少 MUSIC_U，请重新复制";
            return result;
        }
        try {
            HttpURLConnection conn = open("https://music.163.com/api/nuser/account/get", "GET", cleaned);
            String json = read(conn);
            int code = conn.getResponseCode();
            conn.disconnect();
            if (code != 200) {
                result.message = "Cookie 校验失败（HTTP " + code + "）";
                return result;
            }
            JSONObject root = new JSONObject(json);
            JSONObject profile = root.optJSONObject("profile");
            JSONObject accountObj = root.optJSONObject("account");
            if (profile == null && accountObj == null) {
                result.message = "Cookie 已失效，请重新登录网易云后复制";
                return result;
            }
            String nickname = profile != null ? profile.optString("nickname", "网易云用户") : "网易云用户";
            long uid = accountObj != null ? accountObj.optLong("id", 0)
                    : (profile != null ? profile.optLong("userId", 0) : 0);
            save(context, cleaned, nickname, uid);
            PlaylistMode.clearNeteasePlaylist(context);
            result.success = true;
            result.nickname = nickname;
            result.userId = uid;
            result.message = "登录成功";
            return result;
        } catch (Exception e) {
            result.message = "Cookie 登录失败：" + e.getMessage();
            return result;
        }
    }

    private static String loginErrorMessage(int code, String fallback) {
        switch (code) {
            case 501:
                return "账号不存在";
            case 502:
                return "密码错误";
            case 503:
                return "操作过于频繁，请稍后再试";
            case 400:
                return "请求参数有误";
            default:
                return "登录失败" + (fallback == null || fallback.isEmpty() ? "（错误码 " + code + "）" : "：" + fallback);
        }
    }

    // ==================== 歌单 ====================

    public static List<Playlist> fetchPlaylists(Context context) throws Exception {
        long uid = getUserId(context);
        if (uid <= 0) throw new Exception("账号信息缺失，请重新登录");
        String url = "https://music.163.com/api/user/playlist?uid=" + uid
                + "&limit=100&offset=0&includeVideo=false";
        HttpURLConnection conn = open(url, "GET", getCookie(context));
        String json = read(conn);
        conn.disconnect();

        List<Playlist> list = new ArrayList<>();
        JSONObject root = new JSONObject(json);
        JSONArray arr = root.optJSONArray("playlist");
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            list.add(new Playlist(o.optLong("id"), o.optString("name", "未命名歌单"),
                    o.optInt("trackCount", 0), o.optString("coverImgUrl", "")));
        }
        return list;
    }

    public static List<Track> fetchPlaylistTracks(Context context, long playlistId) throws Exception {
        String url = "https://music.163.com/api/v6/playlist/detail?id=" + playlistId + "&n=1000&s=0";
        HttpURLConnection conn = open(url, "GET", getCookie(context));
        String json = read(conn);
        conn.disconnect();

        List<Track> tracks = new ArrayList<>();
        JSONObject root = new JSONObject(json);
        JSONObject playlist = root.optJSONObject("playlist");
        if (playlist == null) return tracks;
        JSONArray arr = playlist.optJSONArray("tracks");
        if (arr == null) return tracks;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String name = o.optString("name", "");
            if (name.isEmpty()) continue;
            String artist = "";
            JSONArray ar = o.optJSONArray("ar");
            if (ar == null) ar = o.optJSONArray("artists");
            if (ar != null && ar.length() > 0) {
                JSONObject a = ar.optJSONObject(0);
                if (a != null) artist = a.optString("name", "");
            }
            String cover = "";
            JSONObject al = o.optJSONObject("al");
            if (al == null) al = o.optJSONObject("album");
            if (al != null) cover = al.optString("picUrl", "");
            tracks.add(new Track(o.optLong("id"), name, artist, cover));
        }
        return tracks;
    }

    // ==================== 播放地址 ====================

    /**
     * 带登录 Cookie 获取播放地址。拿不到账号权限时返回空字符串，调用方回退到
     * 公开的 /song/media/outer/url。
     */
    public static String resolvePlayUrl(Context context, String songId) {
        if (songId == null || !songId.matches("\\d+")) return "";
        String cookie = getCookie(context);
        if (cookie.isEmpty()) return "";
        int[] brs = new int[]{320000, 192000, 128000};
        for (int br : brs) {
            try {
                // 方括号在部分 HttpURLConnection 实现里属于非法字符，这里做百分号编码
                String url = "https://music.163.com/api/song/enhance/player/url?ids=%5B"
                        + songId + "%5D&br=" + br;
                HttpURLConnection conn = open(url, "GET", cookie);
                String json = read(conn);
                conn.disconnect();
                JSONObject root = new JSONObject(json);
                JSONArray data = root.optJSONArray("data");
                if (data != null && data.length() > 0) {
                    JSONObject first = data.optJSONObject(0);
                    if (first != null) {
                        String u = first.optString("url", "");
                        if (u != null && !u.isEmpty()) return u;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    // ==================== 网络与工具 ====================

    private static HttpURLConnection open(String url, String method, String cookie) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(12000);
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Referer", REFERER);
        conn.setRequestProperty("Accept", "application/json, text/plain, */*");
        conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9");
        if (cookie != null && !cookie.isEmpty()) {
            conn.setRequestProperty("Cookie", cookie);
        }
        return conn;
    }

    private static String read(HttpURLConnection conn) throws Exception {
        InputStream is = conn.getResponseCode() >= 400 ? conn.getErrorStream() : conn.getInputStream();
        if (is == null) return "";
        BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();
        return sb.toString();
    }

    private static String collectCookies(HttpURLConnection conn) {
        StringBuilder out = new StringBuilder();
        try {
            for (java.util.Map.Entry<String, List<String>> e : conn.getHeaderFields().entrySet()) {
                if (e.getKey() == null || !"Set-Cookie".equalsIgnoreCase(e.getKey())) continue;
                for (String raw : e.getValue()) {
                    if (raw == null) continue;
                    String pair = raw.split(";", 2)[0].trim();
                    if (pair.isEmpty() || pair.startsWith("Max-Age") || pair.startsWith("Expires")) continue;
                    if (out.indexOf(pair) >= 0) continue;
                    if (out.length() > 0) out.append("; ");
                    out.append(pair);
                }
            }
        } catch (Exception ignored) {
        }
        return out.toString();
    }

    public static String md5(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] bytes = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                String hex = Integer.toHexString(b & 0xFF);
                if (hex.length() == 1) sb.append('0');
                sb.append(hex);
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
