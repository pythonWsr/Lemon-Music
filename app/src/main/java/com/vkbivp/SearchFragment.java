package com.vkbivp;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * 搜索页（Cirro 风格）：顶部分段音源切换（网易云 / 酷狗）+ 胶囊搜索框，
 * 下方带专辑封面的结果列表；空输入时展示搜索历史，可一键清除。
 */
public class SearchFragment extends Fragment {

    private static final int SRC_NETEASE = 0;
    private static final int SRC_KUGOU = 1;
    private static final int SRC_LIBRARY = 2;
    private static final int HISTORY_LIMIT = 20;
    private static final String HISTORY_PREFS = "search_history";
    private static final String HISTORY_KEY = "history";

    private TextView tabNetease;
    private TextView tabKugou;
    private TextView tabLibrary;
    private View tabIndicator;
    private EditText etSearch;
    private ImageView btnClearQuery;
    private RecyclerView recycler;
    private RecyclerView recyclerHistory;
    private TextView tvHint;
    private View historyHeader;
    private TextView btnClearHistory;

    private ResultAdapter adapter;
    private HistoryAdapter historyAdapter;
    private final List<ResultSong> results = new ArrayList<>();
    private final List<String> historyList = new ArrayList<>();
    private int source = SRC_NETEASE;
    /** 资料库歌曲只在进入标签时解析一次，输入关键词时只在内存里过滤。 */
    private List<Song> libraryCache;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_search, container, false);

        tabNetease = view.findViewById(R.id.tab_netease);
        tabKugou = view.findViewById(R.id.tab_kugou);
        tabLibrary = view.findViewById(R.id.tab_library);
        tabIndicator = view.findViewById(R.id.tab_indicator);
        etSearch = view.findViewById(R.id.et_search);
        btnClearQuery = view.findViewById(R.id.btn_clear_query);
        recycler = view.findViewById(R.id.recycler_search);
        recyclerHistory = view.findViewById(R.id.recycler_history);
        tvHint = view.findViewById(R.id.tv_search_hint);
        historyHeader = view.findViewById(R.id.history_header);
        btnClearHistory = view.findViewById(R.id.btn_clear_history);

        recycler.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new ResultAdapter(results, this::onResultClick);
        recycler.setAdapter(adapter);

        recyclerHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        historyAdapter = new HistoryAdapter(historyList, keyword -> {
            etSearch.setText(keyword);
            etSearch.setSelection(keyword.length());
            doSearch();
        });
        recyclerHistory.setAdapter(historyAdapter);

        tabNetease.setOnClickListener(v -> selectSource(SRC_NETEASE));
        tabKugou.setOnClickListener(v -> selectSource(SRC_KUGOU));
        tabLibrary.setOnClickListener(v -> selectSource(SRC_LIBRARY));
        selectSource(SRC_NETEASE);
        if (tabIndicator != null) {
            tabIndicator.post(() -> moveIndicator(source, false));
        }

        btnClearHistory.setOnClickListener(v -> {
            clearHistory();
            refreshHistoryView();
            showToast("已清除搜索历史");
        });

        btnClearQuery.setOnClickListener(v -> {
            etSearch.setText("");
            etSearch.requestFocus();
            updateClearQueryVisibility();
            refreshHistoryView();
        });

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                doSearch();
                return true;
            }
            return false;
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                updateClearQueryVisibility();
                if (source == SRC_LIBRARY) {
                    showLibrary(s == null ? "" : s.toString());
                } else {
                    refreshHistoryView();
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        loadHistory();
        refreshHistoryView();
        updateClearQueryVisibility();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (tabLibrary == null) return;
        boolean logged = NeteaseAccountManager.isLoggedIn(requireContext());
        tabLibrary.setAlpha(logged ? 1f : 0.55f);
        if (source == SRC_LIBRARY) {
            libraryCache = null;
            if (logged) showLibrary(etSearch.getText() == null ? "" : etSearch.getText().toString());
            else selectSource(SRC_NETEASE);
        }
    }

    /** 输入非空时才显示右侧清除钮。 */
    private void updateClearQueryVisibility() {
        if (btnClearQuery == null || etSearch == null) return;
        boolean hasText = etSearch.getText() != null && etSearch.getText().length() > 0;
        btnClearQuery.setVisibility(hasText ? View.VISIBLE : View.GONE);
    }

    private void selectSource(int which) {
        // 资料库 = 当前登录网易云账号的歌单，未登录 / 未选歌单时先引导登录
        if (which == SRC_LIBRARY) {
            if (!NeteaseAccountManager.isLoggedIn(requireContext())) {
                showToast("登录网易云账号后才能使用资料库");
                NeteaseLoginDialog.showLogin(requireActivity(), false,
                        () -> { if (isAdded()) selectSource(SRC_LIBRARY); });
                return;
            }
            if (PlaylistMode.getNeteaseSongs(requireContext()).isEmpty()) {
                showToast("资料库为空，请先选择我的网易云歌单");
                NeteaseLoginDialog.showPlaylistPicker(requireActivity(), false,
                        () -> { if (isAdded()) selectSource(SRC_LIBRARY); });
                return;
            }
        }

        source = which;
        int onPrimary = ThemeUtils.color(requireContext(), R.color.colorOnPrimary);
        int onSurface = ThemeUtils.color(requireContext(), R.color.on_surface);
        TextView[] tabs = new TextView[]{tabNetease, tabKugou, tabLibrary};
        for (int i = 0; i < tabs.length; i++) {
            if (tabs[i] == null) continue;
            tabs[i].setTextColor(i == which ? onPrimary : onSurface);
            tabs[i].setTypeface(tabs[i].getTypeface(),
                    i == which ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        if (tabLibrary != null) {
            tabLibrary.setAlpha(NeteaseAccountManager.isLoggedIn(requireContext()) ? 1f : 0.55f);
        }
        moveIndicator(which, true);
        if (which == SRC_LIBRARY) {
            libraryCache = null; // 每次进入资料库重新读取一次，保证与设置页同步后的歌单一致
            showLibrary(etSearch.getText() == null ? "" : etSearch.getText().toString());
        } else {
            refreshHistoryView();
        }
    }

    /** 指示胶囊在两个分段之间平滑平移（Cirro 风格 300ms 减速弹簧感）。 */
    private void moveIndicator(int which, boolean animated) {
        if (tabIndicator == null) return;
        android.view.View parent = (android.view.View) tabIndicator.getParent();
        int containerWidth = parent.getWidth();
        if (containerWidth <= 0) {
            tabIndicator.setTranslationX(0f);
            return;
        }
        int tabWidth = containerWidth / 3;
        ViewGroup.LayoutParams lp = tabIndicator.getLayoutParams();
        if (lp.width != tabWidth) {
            lp.width = tabWidth;
            tabIndicator.setLayoutParams(lp);
        }
        float targetX = which * tabWidth;
        if (animated) {
            tabIndicator.animate().cancel();
            tabIndicator.animate()
                    .translationX(targetX)
                    .setDuration(300)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        } else {
            tabIndicator.animate().cancel();
            tabIndicator.setTranslationX(targetX);
        }
    }

    private void doSearch() {
        String query = etSearch.getText() == null ? "" : etSearch.getText().toString().trim();
        if (query.isEmpty()) {
            showToast("请输入搜索关键词");
            return;
        }
        saveHistory(query);
        refreshHistoryView();
        if (source == SRC_LIBRARY) {
            showLibrary(query);
            return;
        }
        if (source == SRC_NETEASE) searchNetease(query);
        else searchKugou(query);
    }

    private void onResultClick(ResultSong song) {
        if (song == null || getContext() == null) return;
        // 资料库歌曲来自网易云歌单：网易云模式下已在播放列表里，无需再写 online_songs
        if (source != SRC_LIBRARY || !PlaylistMode.isNetease(requireContext())) {
            addSongToOnline(song);
        }
        String displayName = song.name + " - " + song.artist;
        Song target = new Song(displayName, song.songId, true, true);
        Intent intent = new Intent(getActivity(), Player2Activity.class);
        intent.putExtra("song_key", target.getUniqueKey());
        intent.putExtra("song_name", displayName);
        startActivity(intent);
    }

    private void addSongToOnline(ResultSong song) {
        String displayName = song.name + " - " + song.artist;
        String entry = displayName + "::" + song.songId;
        SharedPreferences onlinePrefs = requireContext().getSharedPreferences("online_songs", Context.MODE_PRIVATE);
        int count = onlinePrefs.getInt("online_count", 0);
        for (int i = 0; i < count; i++) {
            if (entry.equals(onlinePrefs.getString("online_" + i, ""))) {
                showToast("歌曲已存在");
                return;
            }
        }
        onlinePrefs.edit()
                .putString("online_" + count, entry)
                .putInt("online_count", count + 1)
                .apply();
        showToast("已添加：" + song.name);
    }

    // ==================== 搜索历史 ====================
    private void loadHistory() {
        historyList.clear();
        SharedPreferences p = requireContext().getSharedPreferences(HISTORY_PREFS, Context.MODE_PRIVATE);
        try {
            JSONArray a = new JSONArray(p.getString(HISTORY_KEY, "[]"));
            for (int i = 0; i < a.length(); i++) historyList.add(a.getString(i));
        } catch (Exception ignored) {}
    }

    private void saveHistory(String keyword) {
        List<String> list = new ArrayList<>(historyList);
        list.remove(keyword);
        list.add(0, keyword);
        while (list.size() > HISTORY_LIMIT) list.remove(list.size() - 1);
        historyList.clear();
        historyList.addAll(list);
        JSONArray a = new JSONArray(list);
        requireContext().getSharedPreferences(HISTORY_PREFS, Context.MODE_PRIVATE)
                .edit().putString(HISTORY_KEY, a.toString()).apply();
    }

    private void clearHistory() {
        historyList.clear();
        requireContext().getSharedPreferences(HISTORY_PREFS, Context.MODE_PRIVATE)
                .edit().remove(HISTORY_KEY).apply();
    }

    private void refreshHistoryView() {
        // 资料库模式的结果由 showLibrary 负责，不要在这里清空成搜索历史
        if (source == SRC_LIBRARY) {
            if (historyHeader != null) historyHeader.setVisibility(View.GONE);
            if (recyclerHistory != null) recyclerHistory.setVisibility(View.GONE);
            return;
        }
        boolean emptyQuery = etSearch == null || etSearch.getText().toString().trim().isEmpty();
        boolean showHistory = emptyQuery && !historyList.isEmpty();
        if (historyHeader != null) historyHeader.setVisibility(showHistory ? View.VISIBLE : View.GONE);
        if (recyclerHistory != null) {
            recyclerHistory.setVisibility(showHistory ? View.VISIBLE : View.GONE);
            historyAdapter.notifyDataSetChanged();
        }
        if (emptyQuery) {
            results.clear();
            adapter.notifyDataSetChanged();
            if (tvHint != null) {
                tvHint.setVisibility(historyList.isEmpty() ? View.VISIBLE : View.GONE);
                tvHint.setText("输入关键词，选择音源后搜索");
            }
        }
    }

    // ==================== 资料库（登录账号的歌单） ====================
    private void showLibrary(String query) {
        if (!isAdded() || source != SRC_LIBRARY) return;
        if (libraryCache == null) {
            libraryCache = PlaylistMode.getNeteaseSongs(requireContext());
        }
        List<Song> library = libraryCache;
        String kw = query == null ? "" : query.trim().toLowerCase(java.util.Locale.getDefault());

        List<ResultSong> out = new ArrayList<>();
        for (Song s : library) {
            if (s == null || s.getOnlineSongId() == null) continue;
            String display = s.getName() == null ? "" : s.getName();
            String name = display;
            String artist = "";
            int sep = display.lastIndexOf(" - ");
            if (sep > 0) {
                name = display.substring(0, sep);
                artist = display.substring(sep + 3);
            }
            if (!kw.isEmpty()) {
                String haystack = (display + " " + name + " " + artist)
                        .toLowerCase(java.util.Locale.getDefault());
                if (!haystack.contains(kw)) continue;
            }
            out.add(new ResultSong(name, artist, s.getOnlineSongId(), s.getCoverUrl()));
        }

        String playlistName = PlaylistMode.getPlaylistName(requireContext());
        if (out.isEmpty()) {
            results.clear();
            adapter.notifyDataSetChanged();
            if (tvHint != null) {
                tvHint.setVisibility(View.VISIBLE);
                tvHint.setText(library.isEmpty()
                        ? "资料库为空，请先在“我的”页面登录并选择网易云歌单"
                        : "资料库里没有匹配的歌曲");
            }
            return;
        }
        publishResults(out, "资料库" + (playlistName.isEmpty() ? "" : "（" + playlistName + "）"));
    }

    // ==================== 网易云 ====================
    private void searchNetease(String query) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                URL url = new URL("https://music.163.com/api/search/get?s=" + URLEncoder.encode(query, "UTF-8")
                        + "&type=1&offset=0&total=true&limit=30");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    postToast("服务器错误"); return;
                }
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                List<ResultSong> songs = parseNetease(sb.toString());
                fillNeteaseCovers(songs);
                publishResults(songs, "网易云");
            } catch (Exception e) {
                postToast("网络异常");
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    private List<ResultSong> parseNetease(String json) {
        List<ResultSong> list = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(json);
            JSONObject result = root.optJSONObject("result");
            if (result == null) return list;
            JSONArray songs = result.optJSONArray("songs");
            if (songs == null) return list;
            for (int i = 0; i < songs.length(); i++) {
                JSONObject song = songs.getJSONObject(i);
                String name = song.optString("name", "未知歌曲");
                String artist = "";
                JSONArray artists = song.optJSONArray("artists");
                if (artists != null && artists.length() > 0) {
                    artist = artists.getJSONObject(0).optString("name", "");
                }
                String pic = "";
                JSONObject album = song.optJSONObject("album");
                if (album != null) pic = album.optString("picUrl", "");
                long id = song.optLong("id", 0);
                list.add(new ResultSong(name, artist, String.valueOf(id), pic));
            }
        } catch (Exception ignored) {}
        return list;
    }

    /** 搜索接口不返回专辑封面，按歌曲 id 批量调详情接口补齐封面。 */
    private void fillNeteaseCovers(List<ResultSong> list) {
        List<String> ids = new ArrayList<>();
        for (ResultSong s : list) {
            if (s.picUrl.isEmpty() && !s.songId.isEmpty() && !s.songId.startsWith("-KUGOU")) {
                ids.add(s.songId);
            }
        }
        if (ids.isEmpty()) return;

        StringBuilder idList = new StringBuilder("[");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) idList.append(",");
            idList.append(ids.get(i));
        }
        idList.append("]");

        HttpURLConnection conn = null;
        BufferedReader reader = null;
        try {
            URL url = new URL("https://music.163.com/api/song/detail?ids="
                    + URLEncoder.encode(idList.toString(), "UTF-8"));
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) return;
            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);

            JSONObject root = new JSONObject(sb.toString());
            JSONArray detail = root.optJSONArray("songs");
            if (detail == null) return;
            java.util.HashMap<String, String> coverMap = new java.util.HashMap<>();
            for (int i = 0; i < detail.length(); i++) {
                JSONObject d = detail.getJSONObject(i);
                long id = d.optLong("id", 0);
                JSONObject album = d.optJSONObject("album");
                String pic = album == null ? "" : album.optString("picUrl", "");
                if (id > 0 && !pic.isEmpty()) coverMap.put(String.valueOf(id), pic);
            }
            for (ResultSong s : list) {
                if (s.picUrl.isEmpty()) {
                    String cover = coverMap.get(s.songId);
                    if (cover != null) s.picUrl = cover;
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
            try { if (reader != null) reader.close(); } catch (Exception ignored) {}
        }
    }

    // ==================== 酷狗 ====================
    private void searchKugou(String keyword) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                URL url = new URL("http://mobilecdn.kugou.com/api/v3/search/song?format=json&keyword="
                        + URLEncoder.encode(keyword, "UTF-8") + "&page=1&pagesize=20");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    postToast("酷狗搜索失败"); return;
                }
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                publishResults(parseKugou(sb.toString()), "酷狗");
            } catch (Exception e) {
                postToast("网络异常");
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    private List<ResultSong> parseKugou(String json) {
        List<ResultSong> list = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(json);
            if (root.optInt("status", -1) != 1) return list;
            JSONObject data = root.optJSONObject("data");
            if (data == null) return list;
            JSONArray info = data.optJSONArray("info");
            if (info == null) info = data.optJSONArray("list");
            if (info == null) return list;
            for (int i = 0; i < info.length(); i++) {
                JSONObject song = info.getJSONObject(i);
                String songname = song.optString("songname", "");
                String singername = song.optString("singername", "未知歌手");
                String hash = song.optString("hash", "");
                if (hash.isEmpty()) hash = song.optString("320hash", "");
                String pic = pickKugouCover(song);
                if (songname.isEmpty()) {
                    String filename = song.optString("filename", "");
                    if (filename.contains(" - ")) {
                        String[] parts = filename.split(" - ", 2);
                        if (parts.length == 2) {
                            singername = parts[0].trim();
                            songname = parts[1].trim();
                        }
                    }
                }
                if (!songname.isEmpty() && !hash.isEmpty()) {
                    list.add(new ResultSong(songname, singername, "-KUGOU_" + hash, pic));
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    /** 取酷狗专辑封面：trans_param.union_cover 优先，其次 album_img；{size} 替换为 400。 */
    private String pickKugouCover(JSONObject song) {
        String pic = "";
        JSONObject trans = song.optJSONObject("trans_param");
        if (trans != null) pic = trans.optString("union_cover", "");
        if (pic.isEmpty()) pic = song.optString("album_img", "");
        if (pic.isEmpty()) pic = song.optString("pic_album", "");
        return pic.replace("{size}", "400");
    }

    private void publishResults(List<ResultSong> songs, String sourceLabel) {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (!isAdded()) return;
            results.clear();
            results.addAll(songs);
            adapter.notifyDataSetChanged();
            if (tvHint != null) {
                if (songs.isEmpty()) {
                    tvHint.setText("未找到相关歌曲");
                    tvHint.setVisibility(View.VISIBLE);
                } else {
                    tvHint.setText(sourceLabel + " · 共 " + songs.size() + " 首，点击即可播放");
                    tvHint.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void postToast(String msg) {
        new Handler(Looper.getMainLooper()).post(() -> showToast(msg));
    }

    private void showToast(String msg) {
        if (getActivity() != null) {
            getActivity().runOnUiThread(() ->
                    Toast.makeText(getActivity(), msg, Toast.LENGTH_SHORT).show());
        }
    }

    private static class ResultSong {
        final String name;
        final String artist;
        final String songId;
        String picUrl;

        ResultSong(String name, String artist, String songId, String picUrl) {
            this.name = name;
            this.artist = artist;
            this.songId = songId;
            this.picUrl = picUrl == null ? "" : picUrl;
        }
    }

    private static class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.VH> {
        private final List<ResultSong> songs;
        private final OnClick listener;

        interface OnClick { void onClick(ResultSong song); }

        ResultAdapter(List<ResultSong> songs, OnClick listener) {
            this.songs = songs;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_search_result, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ResultSong song = songs.get(position);
            holder.name.setText(song.name);
            holder.artist.setText(song.artist.isEmpty() ? "歌曲" : "歌曲 · " + song.artist);
            NetworkCoverLoader.load(holder.cover, song.picUrl);
            holder.itemView.setOnClickListener(v -> listener.onClick(song));
            holder.more.setOnClickListener(v -> showItemMenu(holder.itemView.getContext(), song));
            FontUtils.applyToViewTree(holder.itemView);
        }

        private void showItemMenu(android.content.Context context, ResultSong song) {
            String[] actions = {"播放", "复制歌曲名称"};
            new android.app.AlertDialog.Builder(context)
                    .setTitle(song.name)
                    .setItems(actions, (dialog, which) -> {
                        if (which == 0) {
                            listener.onClick(song);
                        } else {
                            copyText(context, song.name + " - " + song.artist);
                        }
                    })
                    .show();
        }

        private void copyText(android.content.Context context, String text) {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) context.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("song", text));
                android.widget.Toast.makeText(context, "已复制：" + text, android.widget.Toast.LENGTH_SHORT).show();
            }
        }

        @Override
        public int getItemCount() { return songs.size(); }

        class VH extends RecyclerView.ViewHolder {
            ImageView cover;
            TextView name;
            TextView artist;
            ImageView more;

            VH(View v) {
                super(v);
                cover = v.findViewById(R.id.cover_row);
                name = v.findViewById(R.id.tv_row_name);
                artist = v.findViewById(R.id.tv_row_artist);
                more = v.findViewById(R.id.btn_row_more);
            }
        }
    }

    private static class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.VH> {
        private final List<String> keywords;
        private final OnPick listener;

        interface OnPick { void onClick(String keyword); }

        HistoryAdapter(List<String> keywords, OnPick listener) {
            this.keywords = keywords;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_search_history, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            String kw = keywords.get(position);
            holder.keyword.setText(kw);
            holder.itemView.setOnClickListener(v -> listener.onClick(kw));
        }

        @Override
        public int getItemCount() { return keywords.size(); }

        class VH extends RecyclerView.ViewHolder {
            TextView keyword;
            VH(View v) {
                super(v);
                keyword = v.findViewById(R.id.tv_history_keyword);
            }
        }
    }
}
