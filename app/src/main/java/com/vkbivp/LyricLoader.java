package com.vkbivp;

import android.content.Context;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

public class LyricLoader {

    private static final String TAG = "LyricLoader";
    private static List<LyricItem> localLyrics = new ArrayList<>();
    private static boolean isLoaded = false;

    // 作词/作曲/编曲/制作人等元数据行，不应作为歌词显示与高亮
    private static final Pattern META_LINE = Pattern.compile(
            "^\\s*(作词|作詞|作曲|编曲|編曲|制作人|製作人|监制|監製|混音|混音师|混音師|母带|母帶|"
                    + "译词|譯詞|演唱|歌手|主唱|专辑|專輯|出品|发行|發行|OP|SP|词|曲|编曲人|作曲人|作词人|"
                    + "录音|錄音|吉他|贝斯|貝斯|鼓|键盘|鍵盤|弦乐|弦樂|和声|和聲|Rap|饶舌|旁白)\\s*[:：]",
            Pattern.CASE_INSENSITIVE);

    // 判断是否为应忽略的元数据行（空行或制作人员署名行）
    public static boolean isMetaText(String text) {
        if (text == null) return true;
        String t = text.trim();
        if (t.isEmpty()) return true;
        if (META_LINE.matcher(t).find()) return true;
        // 纯 LRC 标签残留，如 [ti:xxx] [ar:xxx]
        if (t.matches("\\[[a-zA-Z]+:.*\\]")) return true;
        return false;
    }

    /** 逐字歌词中的一个词 / 字，时间是绝对毫秒。 */
    public static class LyricWord {
        public long start;
        public long end;
        public String text;

        public LyricWord(long start, long end, String text) {
            this.start = start;
            this.end = end;
            this.text = text == null ? "" : text;
        }
    }

    // 带时间戳的歌词行
    public static class LyricLine {
        public long time;   // 毫秒
        public long endTime; // 毫秒，0 表示未知
        public String text;
        /** TTML / YRC 逐字时间轴；为空时回退为整行均匀扫过。 */
        public List<LyricWord> words;

        public LyricLine(long time, String text) {
            this.time = time;
            this.text = text;
        }
    }

    // 本地歌词数据模型
    public static class LyricItem {
        public String name;
        public String singer;
        public List<String> lines;       // 原始文本行（可能带时间戳或无）
    }

    public static void preloadLyrics(Context context) {
        if (isLoaded) return;
        new Thread(() -> {
            try {
                for (int i = 1; i <= 5; i++) {
                    String fileName = "lyrics" + i + ".json";
                    InputStream is = context.getAssets().open(fileName);
                    BufferedReader reader = new BufferedReader(new InputStreamReader(is, "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    reader.close();
                    is.close();
                    JSONArray array = new JSONArray(sb.toString());
                    for (int j = 0; j < array.length(); j++) {
                        JSONObject obj = array.getJSONObject(j);
                        LyricItem item = new LyricItem();
                        item.name = obj.optString("name");
                        item.singer = obj.optString("singer");
                        JSONArray lyricArr = obj.optJSONArray("lyric");
                        item.lines = new ArrayList<>();
                        if (lyricArr != null) {
                            for (int k = 0; k < lyricArr.length(); k++) {
                                item.lines.add(lyricArr.optString(k));
                            }
                        }
                        localLyrics.add(item);
                    }
                }
                isLoaded = true;
                Log.d(TAG, "本地歌词加载完成，共 " + localLyrics.size() + " 首");
            } catch (Exception e) {
                Log.e(TAG, "加载本地歌词失败", e);
            }
        }).start();
    }

    // 尝试将文本列表转换为 LyricLine 列表（如果是 LRC 格式）
    public static List<LyricLine> parseToTimedLyric(List<String> lines) {
        if (lines == null || lines.isEmpty()) return null;
        // 文本本身就是完整的 TTML 文件时优先按 TTML 解析
        String joinedAll = joinLines(lines);
        if (joinedAll.contains("<tt") || joinedAll.contains("<?xml")) {
            List<LyricLine> ttml = parseTtml(joinedAll);
            if (ttml != null && !ttml.isEmpty()) return ttml;
        }
        // 检测第一行是否包含时间戳，例如 [00:12.34]
        Pattern pattern = Pattern.compile("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})\\]");
        boolean hasTimestamp = false;
        for (String l : lines) {
            if (pattern.matcher(l).find()) {
                hasTimestamp = true;
                break;
            }
        }
        if (!hasTimestamp) {
            // 无时间戳，返回 null，外面会使用简单模式
            return null;
        }
        List<LyricLine> list = new ArrayList<>();
        for (String l : lines) {
            Matcher matcher = pattern.matcher(l);
            if (matcher.find()) {
                int min = Integer.parseInt(matcher.group(1));
                int sec = Integer.parseInt(matcher.group(2));
                String msStr = matcher.group(3);
                if (msStr.length() == 2) msStr += "0"; // 如果只有两位，补0到三位
                int ms = Integer.parseInt(msStr);
                long time = (min * 60 + sec) * 1000 + ms;
                String text = l.substring(matcher.end()).trim();
                if (!isMetaText(text)) {
                    list.add(new LyricLine(time, text));
                }
            }
        }
        Collections.sort(list, (a, b) -> Long.compare(a.time, b.time));
        normalizeEndTimes(list);
        return list;
    }

    /** 补齐每行的结束时间：优先用下一行开始时间，最后一行默认 4 秒。 */
    public static void normalizeEndTimes(List<LyricLine> lines) {
        if (lines == null || lines.isEmpty()) return;
        for (int i = 0; i < lines.size(); i++) {
            LyricLine line = lines.get(i);
            if (line == null) continue;
            if (line.endTime > line.time) continue;
            long next = (i + 1 < lines.size()) ? lines.get(i + 1).time : 0;
            line.endTime = next > line.time ? next : line.time + 4000L;
        }
    }

    // ==================== TTML / 逐字歌词 ====================

    /**
     * 解析 TTML 歌词（Apple Music / 网易云等使用的逐字格式）。
     * 支持 &lt;p begin end&gt; 行和 &lt;span begin end&gt; 词/字，时间支持
     * hh:mm:ss.mmm、hh:mm:ss:ff、1.5s、150ms 等写法。
     */
    public static List<LyricLine> parseTtml(String xml) {
        if (xml == null || xml.trim().isEmpty()) return null;
        if (xml.charAt(0) == '\ufeff') xml = xml.substring(1);
        try {
            XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
            factory.setNamespaceAware(false);
            XmlPullParser parser = factory.newPullParser();
            parser.setInput(new StringReader(xml));

            List<LyricLine> out = new ArrayList<>();
            LyricLine current = null;
            StringBuilder lineText = null;
            StringBuilder wordText = null;
            long wordStart = 0;
            long wordEnd = 0;

            int event = parser.getEventType();
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    String name = parser.getName();
                    if ("p".equals(name)) {
                        long begin = parseTtmlTime(attr(parser, "begin"), 0L);
                        long end = parseTtmlTime(attr(parser, "end"), 0L);
                        current = new LyricLine(begin, "");
                        current.endTime = end;
                        current.words = new ArrayList<>();
                        lineText = new StringBuilder();
                        wordText = null;
                    } else if ("span".equals(name) && current != null) {
                        wordStart = parseTtmlTime(attr(parser, "begin"), current.time);
                        wordEnd = parseTtmlTime(attr(parser, "end"), 0L);
                        if (wordText == null) wordText = new StringBuilder();
                    }
                } else if (event == XmlPullParser.TEXT && current != null) {
                    String text = parser.getText();
                    if (text != null) {
                        if (wordText != null) wordText.append(text);
                        else lineText.append(text);
                    }
                } else if (event == XmlPullParser.END_TAG) {
                    String name = parser.getName();
                    if ("span".equals(name) && current != null && wordText != null) {
                        String wordStr = wordText.toString();
                        if (!wordStr.isEmpty()) {
                            long realEnd = wordEnd > wordStart ? wordEnd : 0L;
                            current.words.add(new LyricWord(wordStart, realEnd, wordStr));
                        }
                        wordText = null;
                    } else if ("p".equals(name) && current != null) {
                        if (current.words != null && !current.words.isEmpty()) {
                            normalizeTtmlWords(current);
                        } else {
                            current.text = lineText == null ? "" : lineText.toString().trim();
                            current.words = null;
                        }
                        if (current.text != null && !current.text.isEmpty()
                                && !isMetaText(current.text)) {
                            out.add(current);
                        }
                        current = null;
                        lineText = null;
                        wordText = null;
                    }
                }
                event = parser.next();
            }

            Collections.sort(out, (a, b) -> Long.compare(a.time, b.time));
            normalizeEndTimes(out);
            return out.isEmpty() ? null : out;
        } catch (Exception e) {
            Log.e(TAG, "TTML 解析失败", e);
            return null;
        }
    }

    private static String attr(XmlPullParser parser, String name) {
        return parser.getAttributeValue(null, name);
    }

    /** TTML 的 span 常带首尾空格；裁掉整行空白后同步修正词文本，保证逐字下标对齐。 */
    private static void normalizeTtmlWords(LyricLine line) {
        // 部分 TTML 只给每个词的 begin 不给 end，用下一个词的开始时间补齐
        for (int i = 0; i < line.words.size(); i++) {
            LyricWord word = line.words.get(i);
            if (word.end <= word.start) {
                long next = (i + 1 < line.words.size()) ? line.words.get(i + 1).start : 0;
                word.end = next > word.start ? next : word.start + 150L;
            }
        }
        StringBuilder rawBuilder = new StringBuilder();
        for (LyricWord w : line.words) rawBuilder.append(w.text);
        String raw = rawBuilder.toString();
        int start = 0;
        int end = raw.length();
        while (start < end && raw.charAt(start) <= ' ') start++;
        while (end > start && raw.charAt(end - 1) <= ' ') end--;
        String trimmed = raw.substring(start, end);
        if (trimmed.isEmpty()) {
            line.text = "";
            line.words = null;
            return;
        }
        line.text = trimmed;

        int remove = start;
        for (LyricWord w : line.words) {
            if (remove <= 0) break;
            int len = w.text.length();
            if (remove >= len) {
                remove -= len;
                w.text = "";
            } else {
                w.text = w.text.substring(remove);
                remove = 0;
            }
        }
        int removeTail = raw.length() - end;
        for (int i = line.words.size() - 1; i >= 0 && removeTail > 0; i--) {
            LyricWord w = line.words.get(i);
            int len = w.text.length();
            if (removeTail >= len) {
                removeTail -= len;
                w.text = "";
            } else {
                w.text = w.text.substring(0, len - removeTail);
                removeTail = 0;
            }
        }

        List<LyricWord> cleaned = new ArrayList<>();
        StringBuilder join = new StringBuilder();
        for (LyricWord w : line.words) {
            if (w.text == null || w.text.isEmpty()) continue;
            cleaned.add(w);
            join.append(w.text);
        }
        line.words = cleaned.isEmpty() ? null : cleaned;
        // 词文本和整行文本必须完全一致，否则放弃逐字，避免高亮错位
        if (line.words == null || !line.text.contentEquals(join)) line.words = null;
    }

    /** 解析网易云 YRC 逐字歌词：[行开始,行时长](词偏移,词时长)词 … */
    public static List<LyricLine> parseYrc(String yrc) {
        if (yrc == null || yrc.trim().isEmpty()) return null;
        Pattern linePattern = Pattern.compile("^\\[(\\d+),(\\d+)\\](.*)$");
        Pattern wordPattern = Pattern.compile("\\((\\d+),(\\d+)(?:,\\d+)?\\)([^()]*)");
        List<LyricLine> list = new ArrayList<>();
        for (String rawLine : yrc.split("\n")) {
            String clean = rawLine.trim();
            if (clean.startsWith("\ufeff")) clean = clean.substring(1);
            Matcher lm = linePattern.matcher(clean);
            if (!lm.find()) continue;
            long start = Long.parseLong(lm.group(1));
            long duration = Long.parseLong(lm.group(2));
            String rest = lm.group(3);
            List<LyricWord> words = new ArrayList<>();
            StringBuilder text = new StringBuilder();
            Matcher wm = wordPattern.matcher(rest);
            while (wm.find()) {
                long offset = Long.parseLong(wm.group(1));
                long dur = Long.parseLong(wm.group(2));
                String word = wm.group(3);
                if (word == null || word.isEmpty()) continue;
                // 网易云 YRC 的词时间戳是绝对毫秒（与行首时间同量级）；
                // 少数变体用相对偏移（首个词为 0），这里按是否小于行首时间自动识别。
                long wordStart = offset >= start ? offset : start + offset;
                words.add(new LyricWord(wordStart, wordStart + Math.max(1, dur), word));
                text.append(word);
            }
            LyricLine line = new LyricLine(start, text.toString());
            line.endTime = start + Math.max(1, duration);
            if (!words.isEmpty()) {
                line.words = words;
                // 复用 TTML 的裁剪逻辑，保证词文本拼接结果与整行文本严格对齐
                normalizeTtmlWords(line);
                if (line.text == null || line.text.isEmpty()) continue;
            } else {
                line.text = line.text.trim();
                if (line.text.isEmpty()) continue;
            }
            if (isMetaText(line.text)) continue;
            list.add(line);
        }
        Collections.sort(list, (a, b) -> Long.compare(a.time, b.time));
        normalizeEndTimes(list);
        return list.isEmpty() ? null : list;
    }

    private static long parseTtmlTime(String value, long fallback) {
        if (value == null) return fallback;
        String v = value.trim();
        if (v.isEmpty()) return fallback;
        try {
            if (v.endsWith("ms")) return (long) Double.parseDouble(v.substring(0, v.length() - 2).trim());
            if (v.endsWith("s")) return (long) (Double.parseDouble(v.substring(0, v.length() - 1).trim()) * 1000);
            if (v.endsWith("m")) return (long) (Double.parseDouble(v.substring(0, v.length() - 1).trim()) * 60000);
            if (v.endsWith("h")) return (long) (Double.parseDouble(v.substring(0, v.length() - 1).trim()) * 3600000);

            String[] parts = v.split(":");
            if (parts.length == 4) {
                long h = Long.parseLong(parts[0].trim());
                long m = Long.parseLong(parts[1].trim());
                double s = Double.parseDouble(parts[2].trim());
                double frames = Double.parseDouble(parts[3].trim());
                return (long) ((h * 3600 + m * 60 + s) * 1000 + frames * 40); // 25fps
            }
            if (parts.length == 3) {
                long h = Long.parseLong(parts[0].trim());
                long m = Long.parseLong(parts[1].trim());
                double s = Double.parseDouble(parts[2].trim());
                return (long) ((h * 3600 + m * 60 + s) * 1000);
            }
            if (parts.length == 2) {
                long m = Long.parseLong(parts[0].trim());
                double s = Double.parseDouble(parts[1].trim());
                return (long) ((m * 60 + s) * 1000);
            }
            return (long) (Double.parseDouble(v) * 1000);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static String joinLines(List<String> lines) {
        if (lines == null || lines.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(lines.get(i) == null ? "" : lines.get(i));
        }
        return sb.toString();
    }

    // 搜索本地歌词（返回带时间戳的行，若无法解析则返回简单文本列表）
    public static List<LyricLine> searchLocalTimedLyric(String name, String singer) {
        if (!isLoaded) return null;
        for (LyricItem item : localLyrics) {
            if (item.name.contains(name) || (singer != null && item.singer.contains(singer))) {
                // 本地歌词也可能是完整的 TTML 文件
                String joined = joinLines(item.lines);
                if (joined.contains("<tt") || joined.contains("<?xml")) {
                    List<LyricLine> ttml = parseTtml(joined);
                    if (ttml != null && !ttml.isEmpty()) return ttml;
                }
                List<LyricLine> timed = parseToTimedLyric(item.lines);
                if (timed != null) return timed;
                // 无法解析为时间戳，转换为无时间的行（时间设为0）
                List<LyricLine> simple = new ArrayList<>();
                for (String line : item.lines) {
                    simple.add(new LyricLine(0, line));
                }
                return simple;
            }
        }
        return null;
    }

    // 在线获取歌词，返回带时间戳的行
    public static List<LyricLine> fetchOnlineTimedLyric(String name, String artist) {
        return fetchOnlineTimedLyric(name, artist, null);
    }

    /**
     * 在线获取歌词（按来源分流）。
     * @param onlineId 在线歌曲 ID：-KUGOU_&lt;hash&gt; 走酷狗，纯数字走网易云直取，其余/为空按歌名搜网易云。
     */
    public static List<LyricLine> fetchOnlineTimedLyric(String name, String artist, String onlineId) {
        if (onlineId != null && onlineId.startsWith("-KUGOU_")) {
            String hash = onlineId.replace("-KUGOU_", "");
            List<LyricLine> kugou = fetchKugouLyric(hash);
            if (kugou != null && !kugou.isEmpty()) return kugou;
            // 酷狗未取到，回退按歌名匹配网易云
        }
        long songId = searchSongId(name, artist);
        if (songId == -1) return null;
        return fetchLyricById(songId);
    }

    /** 酷狗歌词：getdata 接口取 LRC 文本，解析为带时间戳的行。 */
    public static List<LyricLine> fetchKugouLyric(String hash) {
        if (hash == null || hash.isEmpty()) return null;
        HttpURLConnection conn = null;
        BufferedReader reader = null;
        try {
            String urlStr = "https://www.kugou.com/yy/index.php?r=play/getdata&hash="
                    + hash + "&appid=1005&platid=4&mid=1597594238";
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");
            conn.setRequestProperty("Referer", "https://www.kugou.com/");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            if (conn.getResponseCode() != 200) return null;
            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();
            conn.disconnect();

            JSONObject root = new JSONObject(sb.toString());
            JSONObject data = root.optJSONObject("data");
            if (data == null) return null;
            String lrcText = data.optString("lyrics", "");
            if (lrcText.isEmpty()) lrcText = data.optString("lyric", "");
            if (lrcText.isEmpty()) return null;
            if (lrcText.contains("<tt") || lrcText.contains("<?xml")) {
                List<LyricLine> ttml = parseTtml(lrcText);
                if (ttml != null && !ttml.isEmpty()) return ttml;
            }
            return parseLrcText(lrcText);
        } catch (Exception e) {
            return null;
        }
    }

    /** 解析 LRC 文本为带时间戳的歌词行。 */
    public static List<LyricLine> parseLrcText(String lrcText) {
        if (lrcText == null || lrcText.isEmpty()) return null;
        Pattern pattern = Pattern.compile("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})\\]");
        List<LyricLine> list = new ArrayList<>();
        String[] lines = lrcText.split("\n");
        for (String l : lines) {
            Matcher matcher = pattern.matcher(l);
            while (matcher.find()) {
                int min = Integer.parseInt(matcher.group(1));
                int sec = Integer.parseInt(matcher.group(2));
                String msStr = matcher.group(3);
                if (msStr.length() == 2) msStr += "0";
                int ms = Integer.parseInt(msStr);
                long time = (min * 60 + sec) * 1000 + ms;
                String text = l.substring(matcher.end()).trim();
                if (!isMetaText(text)) {
                    list.add(new LyricLine(time, text));
                }
            }
        }
        Collections.sort(list, (a, b) -> Long.compare(a.time, b.time));
        normalizeEndTimes(list);
        return list.isEmpty() ? null : list;
    }

    private static long searchSongId(String name, String artist) {
    try {
        String query = name + (artist != null ? " " + artist : "");
        String urlStr = "http://music.163.com/api/search/get?s="
                + java.net.URLEncoder.encode(query, "UTF-8")
                + "&type=1&offset=0&total=true&limit=1";
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestProperty("User-Agent", "Mozilla/5.0");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
        if (conn.getResponseCode() != 200) return -1;
        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();
        conn.disconnect();
        JSONObject root = new JSONObject(sb.toString());
        JSONObject result = root.optJSONObject("result");
        if (result == null) return -1;
        JSONArray songs = result.optJSONArray("songs");
        if (songs == null || songs.length() == 0) return -1;
        return songs.getJSONObject(0).optLong("id");
    } catch (Exception e) {
        return -1;
    }
}

    private static List<LyricLine> fetchLyricById(long songId) {
        try {
            // yv/ytv/yrv 请求逐字歌词；部分歌曲会返回 ttml / yrc
            String urlStr = "http://music.163.com/api/song/lyric?id=" + songId
                    + "&lv=1&kv=1&tv=-1&yv=1&ytv=1&yrv=1&cp=false";
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            if (conn.getResponseCode() != 200) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();
            conn.disconnect();
            JSONObject root = new JSONObject(sb.toString());

            // 1. TTML（Apple Music 风格逐字）
            String ttml = optLyricText(root, "ttml");
            if (ttml.isEmpty()) ttml = optLyricText(root, "ttml2");
            if (!ttml.isEmpty()) {
                List<LyricLine> parsed = parseTtml(ttml);
                if (parsed != null && !parsed.isEmpty()) return parsed;
            }

            // 2. 网易云 YRC 逐字
            String yrc = optLyricText(root, "yrc");
            if (yrc.isEmpty()) yrc = optLyricText(root, "yrcl");
            if (!yrc.isEmpty()) {
                List<LyricLine> parsed = parseYrc(yrc);
                if (parsed != null && !parsed.isEmpty()) return parsed;
            }

            // 3. 普通 LRC 回退
            JSONObject lrcObj = root.optJSONObject("lrc");
            if (lrcObj == null) return null;
            String lrcText = lrcObj.optString("lyric");
            if (lrcText == null || lrcText.isEmpty()) return null;
            return parseLrcText(lrcText);
        } catch (Exception e) {
            return null;
        }
    }

    /** 从 json 中取歌词文本，兼容 "ttml":"..." 和 "ttml":{"lyric":"..."} 两种结构。 */
    private static String optLyricText(JSONObject root, String key) {
        if (root == null) return "";
        Object value = root.opt(key);
        if (value instanceof JSONObject) {
            return ((JSONObject) value).optString("lyric", "");
        }
        if (value instanceof String) return (String) value;
        return "";
    }
}