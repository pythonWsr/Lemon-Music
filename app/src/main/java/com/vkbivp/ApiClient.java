package com.vkbivp;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 本地后端 API 客户端。
 * 模拟器访问宿主机用 10.0.2.2；真机走 USB 时可用 adb reverse 后改成 127.0.0.1。
 */
public class ApiClient {

    // 线上后端（服务器 154.202.118.27，域名 ningmengyinyue.furrynaling.com）
    public static final String BASE_URL = "http://ningmengyinyue.furrynaling.com/api/index.php";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onSuccess(JSONObject data);
        void onError(String msg);
    }

    public static void postAsync(final String path, final JSONObject body, final Callback cb) {
        new Thread(() -> {
            try {
                JSONObject res = request("POST", path, body == null ? new JSONObject() : body);
                dispatch(res, cb);
            } catch (Exception e) {
                final String msg = e.getMessage() == null ? "网络异常" : e.getMessage();
                MAIN.post(() -> cb.onError(msg));
            }
        }).start();
    }

    public static void getAsync(final String path, final Callback cb) {
        new Thread(() -> {
            try {
                JSONObject res = request("GET", path, null);
                dispatch(res, cb);
            } catch (Exception e) {
                final String msg = e.getMessage() == null ? "网络异常" : e.getMessage();
                MAIN.post(() -> cb.onError(msg));
            }
        }).start();
    }

    private static void dispatch(JSONObject res, Callback cb) {
        final int code = res.optInt("code", -1);
        final String msg = res.optString("msg", "");
        final JSONObject data = res.optJSONObject("data");
        MAIN.post(() -> {
            if (code == 0) cb.onSuccess(data);
            else cb.onError(msg.isEmpty() ? "请求失败" : msg);
        });
    }

    private static JSONObject request(String method, String path, JSONObject body) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(BASE_URL + path);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("Accept", "application/json");

            if ("POST".equals(method)) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] payload = body.toString().getBytes("UTF-8");
                conn.setFixedLengthStreamingMode(payload.length);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload);
                }
            }

            int httpCode = conn.getResponseCode();
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    httpCode >= 400 ? conn.getErrorStream() : conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();

            if (sb.length() == 0) {
                throw new Exception("服务器无响应(HTTP " + httpCode + ")");
            }
            return new JSONObject(sb.toString());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
