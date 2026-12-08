package com.vkbivp;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class TopListFragment extends Fragment {

    public static final String ARG_PLAYLIST_ID = "playlist_id";
    public static final String ARG_TITLE = "title";
    public static final String ARG_KIND = "kind";
    public static final String KIND_PLAYLIST = "playlist";
    public static final String KIND_ALBUM = "album";

    private RecyclerView recyclerCharts;
    private RecyclerView recyclerTop;
    private TextView btnBack;
    private ImageView headerCover;
    private TextView headerTitle;
    private TextView headerSubtitle;
    private TextView btnPlayAll;

    private boolean entryMode = false;
    private String entryTitle = "";
    private String entryKind = KIND_PLAYLIST;
    private long currentId = -1;
    private String currentKind = KIND_PLAYLIST;
    private String currentTitle = "";

    private List<ChartEntry> chartEntries = new ArrayList<>();
    private List<OnlineSong> currentSongs = new ArrayList<>();

    // 统一的榜单配置：ID、已知名称（null表示未知）
    private static final Object[][] CHART_CONFIG = {
            {3778678L, "网易云热歌榜"},
            {19723756L, "网易云飙升榜"},
            {3779629L, "网易云新歌榜"},
            {2884035L, "网易云原创榜"},
            {71384707L, "网易云古典榜"},
            {2809577409L, "网易云欧美新歌榜"},
            {2809513713L, "网易云欧美热歌榜"},
            {6732014811L, "越南语榜"},
            {6732051320L, "俄语榜"},
            {5059644681L, "网易云日语榜"},
            {1978921795L, "网易云电音榜"},
            {991319590L, "网易云中文说唱榜"},
            {14028249541L, "网易云全球说唱榜"},
            {13372522766L, "潮流风向榜"},
            {18176153161L, "实时分享榜"},
            {180106L, "UK排行榜周榜"},
            {3812895L, "Beatport全球电子舞曲榜"},
            {60131L, "日本Oricon榜"},
            {60198L, "美国Billboard周榜"},
            {27135204L, "法国 NRJ Vos Hits 周榜"}
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_toplist, container, false);
        recyclerCharts = view.findViewById(R.id.recycler_charts);
        recyclerTop = view.findViewById(R.id.recycler_toplist);
        btnBack = view.findViewById(R.id.btn_back_charts);
        headerCover = view.findViewById(R.id.header_cover);
        headerTitle = view.findViewById(R.id.header_title);
        headerSubtitle = view.findViewById(R.id.header_subtitle);
        btnPlayAll = view.findViewById(R.id.btn_play_all);
        TextView btnShare = view.findViewById(R.id.btn_share);

        recyclerCharts.setLayoutManager(new GridLayoutManager(getContext(), 2));
        recyclerTop.setLayoutManager(new LinearLayoutManager(getContext()));

        long entryId = -1;
        Bundle args = getArguments();
        if (args != null) {
            entryId = args.getLong(ARG_PLAYLIST_ID, -1);
            entryTitle = args.getString(ARG_TITLE, "");
            entryKind = args.getString(ARG_KIND, KIND_PLAYLIST);
        }
        entryMode = entryId >= 0;
        if (entryMode) {
            headerTitle.setText(entryTitle);
            currentId = entryId;
            currentKind = entryKind;
            currentTitle = entryTitle;
        }
        if (btnShare != null) btnShare.setOnClickListener(v -> shareCurrent());

        // 榜卡网格始终绑定，保证从榜单详情返回时网格可正常展示
        buildChartEntries();
        recyclerCharts.setAdapter(new ChartAdapter(chartEntries, entry -> {
            if (entry.name == null || entry.name.isEmpty()) {
                fetchAndUpdatePlaylistName(entry.id);
            }
            currentId = entry.id;
            currentKind = KIND_PLAYLIST;
            currentTitle = entry.name;
            fetchNeteaseToplist(entry.id);
        }));
        loadChartEntryCovers();

        if (entryMode) {
            // 从探索页入口进入：隐藏榜卡网格，进入页面后才联网加载该榜
            recyclerCharts.setVisibility(View.GONE);
            fetchNeteaseToplist(entryId);
        } else {
            recyclerCharts.setVisibility(View.VISIBLE);
        }

        btnBack.setOnClickListener(v -> {
            if (entryMode && isAdded()) {
                // 入口详情页：返回播放页（来自播放器）或探索页
                ((HomeActivity) requireActivity()).backFromDetail();
            } else {
                showCharts();
            }
        });
        btnPlayAll.setOnClickListener(v -> playAll());
        return view;
    }

    private void buildChartEntries() {
        chartEntries.clear();
        for (Object[] cfg : CHART_CONFIG) {
            long id = (Long) cfg[0];
            String name = (String) cfg[1];
            if (name == null || name.isEmpty()) name = "榜单 " + id;
            chartEntries.add(new ChartEntry(id, name));
        }
    }

    private String fetchPlaylistCover(long playlistId) {
        HttpURLConnection conn = null;
        BufferedReader reader = null;
        try {
            URL url = new URL("https://music.163.com/api/playlist/detail?id=" + playlistId);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) return "";
            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            JSONObject result = new JSONObject(sb.toString()).optJSONObject("result");
            if (result != null) return result.optString("coverImgUrl", "");
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
            try { if (reader != null) reader.close(); } catch (Exception ignored) {}
        }
        return "";
    }

    private void loadChartEntryCovers() {
        new Thread(() -> {
            for (ChartEntry e : chartEntries) e.coverUrl = fetchPlaylistCover(e.id);
            new Handler(Looper.getMainLooper()).post(() -> {
                if (isAdded() && recyclerCharts != null && recyclerCharts.getAdapter() != null) {
                    recyclerCharts.getAdapter().notifyDataSetChanged();
                }
            });
        }).start();
    }

    private void showCharts() {
        if (recyclerCharts != null) recyclerCharts.setVisibility(View.VISIBLE);
        if (recyclerTop != null) recyclerTop.setVisibility(View.GONE);
        if (btnBack != null) btnBack.setVisibility(View.GONE);
    }

    /** 分享当前榜单 / 专辑的网易云链接。 */
    private void shareCurrent() {
        if (currentId < 0) {
            showToast("暂无可分享的榜单");
            return;
        }
        String link = KIND_ALBUM.equals(currentKind)
                ? "https://music.163.com/album?id=" + currentId
                : "https://music.163.com/playlist?id=" + currentId;
        String title = currentTitle == null || currentTitle.isEmpty() ? "分享榜单" : currentTitle;
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, title);
        intent.putExtra(Intent.EXTRA_TEXT, title + "\n" + link);
        startActivity(Intent.createChooser(intent, "分享榜单"));
    }

    private void showSongList() {
        if (recyclerCharts != null) recyclerCharts.setVisibility(View.GONE);
        if (recyclerTop != null) recyclerTop.setVisibility(View.VISIBLE);
        if (btnBack != null) btnBack.setVisibility(View.VISIBLE);
    }

    private void fetchAndUpdatePlaylistName(long playlistId) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL("https://music.163.com/api/playlist/detail?id=" + playlistId);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                conn.setConnectTimeout(8000);

                if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    reader.close();

                    JSONObject root = new JSONObject(sb.toString());
                    String name = root.getJSONObject("result").optString("name");
                    if (name != null && !name.isEmpty()) {
                        new Handler(Looper.getMainLooper()).post(() -> {
                            if (isAdded() && getContext() != null) {
                                showToast("当前榜单: " + name);
                            }
                        });
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void fetchNeteaseToplist(long playlistId) {
        showToast("正在加载歌曲...");
        new Thread(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                String urlStr = KIND_ALBUM.equals(entryKind)
                        ? "https://music.163.com/api/v1/album/" + playlistId
                        : "https://music.163.com/api/playlist/detail?id=" + playlistId;
                URL url = new URL(urlStr);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                if (conn.getResponseCode() != 200) {
                    showToast("请求失败");
                    return;
                }
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);

                List<OnlineSong> songs = parseSongs(sb.toString());
                String[] header = parseHeader(sb.toString());
                showSongs(songs, header[0], header[1]);
            } catch (Exception e) {
                showToast("网络异常");
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    /** 解析曲目，兼容 playlist(tracks/artists/album) 与 album(songs/ar/al) 两套字段。 */
    private List<OnlineSong> parseSongs(String json) {
        List<OnlineSong> list = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(json);
            JSONArray tracks = root.optJSONArray("tracks");
            if (tracks == null) tracks = root.optJSONArray("songs");
            if (tracks == null) {
                JSONObject result = root.optJSONObject("result");
                if (result != null) tracks = result.optJSONArray("tracks");
            }
            if (tracks == null) return list;
            for (int i = 0; i < tracks.length(); i++) {
                JSONObject track = tracks.getJSONObject(i);
                String name = track.optString("name", "未知歌曲");

                String artist = "";
                JSONArray artists = track.optJSONArray("artists");
                if (artists == null) artists = track.optJSONArray("ar");
                if (artists != null && artists.length() > 0) {
                    artist = artists.getJSONObject(0).optString("name", "");
                }

                String picUrl = "";
                JSONObject album = track.optJSONObject("album");
                if (album == null) album = track.optJSONObject("al");
                if (album != null) picUrl = album.optString("picUrl", "");

                long id = track.optLong("id", 0);
                list.add(new OnlineSong(name, artist, picUrl, id));
            }
        } catch (Exception ignored) {}
        return list;
    }

    /** 头部：兼容 playlist(result.name/coverImgUrl) 与 album(album.name/picUrl)。 */
    private String[] parseHeader(String json) {
        String name = entryTitle;
        String cover = "";
        try {
            JSONObject root = new JSONObject(json);
            JSONObject result = root.optJSONObject("result");
            JSONObject album = root.optJSONObject("album");
            if (result != null) {
                if (name == null || name.isEmpty()) name = result.optString("name", "专辑");
                cover = result.optString("coverImgUrl", "");
                if (cover.isEmpty()) cover = result.optString("picUrl", "");
            } else if (album != null) {
                if (name == null || name.isEmpty()) name = album.optString("name", "专辑");
                cover = album.optString("picUrl", "");
            }
        } catch (Exception ignored) {
            if (name == null || name.isEmpty()) name = "专辑";
        }
        return new String[]{name, cover};
    }

    private void showSongs(List<OnlineSong> songs, String headerName, String coverUrl) {
        currentSongs = songs;
        new Handler(Looper.getMainLooper()).post(() -> {
            if (isAdded() && getContext() != null) {
                showSongList();
                if (headerName != null && !headerName.isEmpty()) {
                    headerTitle.setText(headerName);
                    currentTitle = headerName;
                }
                headerSubtitle.setText("共 " + songs.size() + " 首");
                if (coverUrl != null && !coverUrl.isEmpty()) {
                    NetworkCoverLoader.load(headerCover, coverUrl);
                } else {
                    SectionCoverLoader.load(getContext(), headerCover, "panorama/1.jpg");
                }
                recyclerTop.setAdapter(new TopListAdapter(songs, this::addOnlineSong));
            }
        });
    }

    private void addOnlineSong(OnlineSong song) {
        if (!isAdded()) return;
        String displayName = song.name + " - " + song.artist;
        String songId = String.valueOf(song.songId);
        String entry = displayName + "::" + songId;

        SharedPreferences onlinePrefs = requireContext().getSharedPreferences("online_songs", Context.MODE_PRIVATE);
        int count = onlinePrefs.getInt("online_count", 0);
        for (int i = 0; i < count; i++) {
            if (entry.equals(onlinePrefs.getString("online_" + i, ""))) {
                showToast("歌曲已存在");
                return;
            }
        }
        onlinePrefs.edit().putString("online_" + count, entry)
                .putInt("online_count", count + 1).apply();
        showToast("已添加：" + song.name);
    }

    private void playAll() {
        if (currentSongs == null || currentSongs.isEmpty()) {
            showToast("列表为空");
            return;
        }
        SharedPreferences onlinePrefs = requireContext().getSharedPreferences("online_songs", Context.MODE_PRIVATE);
        int count = onlinePrefs.getInt("online_count", 0);
        SharedPreferences.Editor ed = onlinePrefs.edit();
        int added = 0;
        for (OnlineSong song : currentSongs) {
            String entry = song.name + " - " + song.artist + "::" + song.songId;
            boolean exists = false;
            for (int i = 0; i < count + added; i++) {
                if (entry.equals(onlinePrefs.getString("online_" + i, ""))) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                ed.putString("online_" + (count + added), entry);
                added++;
            }
        }
        ed.putInt("online_count", count + added).apply();
        showToast("已加入 " + added + " 首歌曲");
    }

    private void showToast(String msg) {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (isAdded() && getContext() != null) {
                Toast.makeText(getContext(), msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static class ChartEntry {
        long id;
        String name;
        String coverUrl = "";
        ChartEntry(long id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private static class OnlineSong {
        String name;
        String artist;
        String picUrl;
        long songId;
        OnlineSong(String name, String artist, String picUrl, long songId) {
            this.name = name;
            this.artist = artist;
            this.picUrl = picUrl;
            this.songId = songId;
        }
    }

    private static class ChartAdapter extends RecyclerView.Adapter<ChartAdapter.VH> {
        private final List<ChartEntry> list;
        private final OnPick listener;
        interface OnPick { void onClick(ChartEntry entry); }

        ChartAdapter(List<ChartEntry> list, OnPick listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_section_card, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ChartEntry entry = list.get(position);
            holder.title.setText(entry.name);
            holder.subtitle.setText("查看榜单");
            NetworkCoverLoader.load(holder.cover, entry.coverUrl);
            holder.itemView.setOnClickListener(v -> listener.onClick(entry));
            FontUtils.applyToViewTree(holder.itemView);
        }

        @Override
        public int getItemCount() { return list.size(); }

        class VH extends RecyclerView.ViewHolder {
            ImageView cover;
            TextView title;
            TextView subtitle;
            VH(View v) {
                super(v);
                cover = v.findViewById(R.id.section_cover);
                title = v.findViewById(R.id.section_title);
                subtitle = v.findViewById(R.id.section_subtitle);
            }
        }
    }

    private static class TopListAdapter extends RecyclerView.Adapter<TopListAdapter.VH> {
        private List<OnlineSong> songs;
        private OnSongClickListener listener;
        interface OnSongClickListener { void onClick(OnlineSong song); }
        TopListAdapter(List<OnlineSong> songs, OnSongClickListener l) {
            this.songs = songs;
            this.listener = l;
        }
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_song_row, parent, false);
            return new VH(v);
        }
        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            OnlineSong song = songs.get(position);
            holder.name.setText(song.name);
            holder.artist.setText(song.artist);
            NetworkCoverLoader.load(holder.cover, song.picUrl);
            holder.play.setOnClickListener(v -> listener.onClick(song));
            holder.itemView.setOnClickListener(v -> listener.onClick(song));
            FontUtils.applyToViewTree(holder.itemView);
        }
        @Override public int getItemCount() { return songs.size(); }
        class VH extends RecyclerView.ViewHolder {
            ImageView cover;
            TextView name;
            TextView artist;
            TextView play;
            VH(View v) {
                super(v);
                cover = v.findViewById(R.id.cover_row);
                name = v.findViewById(R.id.tv_row_name);
                artist = v.findViewById(R.id.tv_row_artist);
                play = v.findViewById(R.id.btn_row_play);
            }
        }
    }
}
