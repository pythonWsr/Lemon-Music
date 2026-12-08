package com.vkbivp;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DailySongsFragment extends Fragment {

    private static final long RECOMMEND_ID = 3778678L;
    private static final long NEW_ID = 3779629L;
    private static final int SHOW_LIMIT = 6;

    private RecyclerView recyclerFeature;
    private RecyclerView recyclerRecommend;
    private RecyclerView recyclerNew;
    private RecyclerView recyclerCharts;
    private RecyclerView recyclerSingers;
    private View cardSingerEntry;
    private ImageView singerEntryCover;

    private final List<SongItem> recommendList = new ArrayList<>();
    private final List<SongItem> newList = new ArrayList<>();
    private final List<ChartEntry> chartEntries = new ArrayList<>();
    private final List<FeatureEntry> featureList = new ArrayList<>();
    private final List<SingerItem> singerList = new ArrayList<>();

    private SongRowAdapter recommendAdapter;
    private SongRowAdapter newAdapter;
    private SingerAdapter singerAdapter;
    private FeatureAdapter featureAdapter;
    private ChartAdapter chartAdapter;

    private final ExecutorService executor = Executors.newFixedThreadPool(3);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_daily_songs, container, false);

        recyclerFeature = view.findViewById(R.id.recycler_feature);
        recyclerRecommend = view.findViewById(R.id.recycler_recommend);
        recyclerNew = view.findViewById(R.id.recycler_new);
        recyclerCharts = view.findViewById(R.id.recycler_charts);
        recyclerSingers = view.findViewById(R.id.recycler_singers);
        cardSingerEntry = view.findViewById(R.id.card_singer_entry);
        singerEntryCover = view.findViewById(R.id.singer_entry_cover);

        SongRowAdapter.OnSongClickListener songClick = song ->
                new AlertDialog.Builder(getContext())
                        .setTitle("复制歌曲名称")
                        .setMessage("将要 \"" + song.name + "\" 通过SZ的原因来获取歌曲名称？")
                        .setPositiveButton("确定", (dialog, which) -> copyToClipboard(song.name + " - " + song.artist))
                        .setNegativeButton("取消", null)
                        .show();

        recommendAdapter = new SongRowAdapter(recommendList, songClick);
        newAdapter = new SongRowAdapter(newList, songClick);

        recyclerRecommend.setLayoutManager(new WrapContentLinearLayoutManager(getContext()));
        recyclerRecommend.setAdapter(recommendAdapter);

        recyclerNew.setLayoutManager(new WrapContentLinearLayoutManager(getContext()));
        recyclerNew.setAdapter(newAdapter);

        // 顶部大封面卡：横滑入口，点击进入对应榜单独立页
        recyclerFeature.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        buildFeatureEntries();
        featureAdapter = new FeatureAdapter(featureList, entry -> {
            if (isAdded()) ((HomeActivity) requireActivity()).openToplist(entry.playlistId, entry.title);
        });
        recyclerFeature.setAdapter(featureAdapter);
        loadFeatureCovers();

        // 排行榜：横向滑动，首屏露出前两个，其余滑动查看
        recyclerCharts.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        buildChartEntries();
        chartAdapter = new ChartAdapter(chartEntries, entry -> {
            if (isAdded()) ((HomeActivity) requireActivity()).openToplist(entry.id, entry.name);
        });
        recyclerCharts.setAdapter(chartAdapter);
        loadChartCovers();

        // 歌手：入口卡点击跳转独立歌手详情页
        recyclerSingers.setLayoutManager(new WrapContentGridLayoutManager(getContext(), 2));
        singerAdapter = new SingerAdapter(singerList);
        recyclerSingers.setAdapter(singerAdapter);
        loadSingerEntryCover();
        cardSingerEntry.setOnClickListener(v -> {
            if (isAdded()) ((HomeActivity) requireActivity()).openSingerDetail();
        });

        // 标题箭头：查看完整推荐 / 新歌
        View arrowRecommend = view.findViewById(R.id.tv_arrow_recommend);
        View arrowNew = view.findViewById(R.id.tv_arrow_new);
        arrowRecommend.setOnClickListener(v -> {
            if (isAdded()) ((HomeActivity) requireActivity()).openToplist(RECOMMEND_ID, "推荐歌曲");
        });
        arrowNew.setOnClickListener(v -> {
            if (isAdded()) ((HomeActivity) requireActivity()).openToplist(NEW_ID, "新歌精选");
        });

        // 进入探索页即加载推荐 / 新歌各 6 首（带专辑封面）
        fetchPlaylist(RECOMMEND_ID, recommendList, recommendAdapter);
        fetchPlaylist(NEW_ID, newList, newAdapter);

        return view;
    }

    private void buildFeatureEntries() {
        featureList.clear();
        featureList.add(new FeatureEntry("每日推荐", "潮流热门单曲", 3778678L));
        featureList.add(new FeatureEntry("新歌速递", "最新上线歌曲", 3779629L));
        featureList.add(new FeatureEntry("飙升榜", "上升最快新歌", 19723756L));
        featureList.add(new FeatureEntry("原创佳作", "独立原创音乐", 2884035L));
    }

    private void buildChartEntries() {
        chartEntries.clear();
        chartEntries.add(new ChartEntry(3778678L, "热歌榜", "潮流热门单曲"));
        chartEntries.add(new ChartEntry(14028249541L, "全球说唱榜", "网易云全球说唱榜"));
        chartEntries.add(new ChartEntry(19723756L, "飙升榜", "上升最快新歌"));
        chartEntries.add(new ChartEntry(3779629L, "新歌榜", "最新上线歌曲"));
        chartEntries.add(new ChartEntry(2884035L, "原创榜", "独立原创佳作"));
        chartEntries.add(new ChartEntry(2809513713L, "欧美热歌", "欧美热门排行"));
        chartEntries.add(new ChartEntry(991319590L, "中文说唱", "说唱精选曲目"));
    }

    /** 同步拉取歌单封面（在线），失败返回空串由加载器留占位背景。 */
    private String fetchCoverSync(long playlistId) {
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

    private void loadFeatureCovers() {
        executor.execute(() -> {
            for (FeatureEntry e : featureList) e.coverUrl = fetchCoverSync(e.playlistId);
            runOnUiThread(() -> { if (isAdded() && featureAdapter != null) featureAdapter.notifyDataSetChanged(); });
        });
    }

    private void loadChartCovers() {
        executor.execute(() -> {
            for (ChartEntry e : chartEntries) e.coverUrl = fetchCoverSync(e.id);
            runOnUiThread(() -> { if (isAdded() && chartAdapter != null) chartAdapter.notifyDataSetChanged(); });
        });
    }

    /** 歌手入口卡：取首位热门歌手头像作为在线封面。 */
    private void loadSingerEntryCover() {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            String img = "";
            try {
                URL url = new URL("http://mobilecdn.kugou.com/api/v3/singer/list?page=1&pagesize=1&format=json");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                    reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    JSONArray info = new JSONObject(sb.toString())
                            .getJSONObject("data").optJSONArray("info");
                    if (info != null && info.length() > 0) {
                        img = info.getJSONObject(0).optString("imgurl", "").replace("{size}", "400");
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
            final String fImg = img;
            runOnUiThread(() -> {
                if (isAdded() && singerEntryCover != null) NetworkCoverLoader.load(singerEntryCover, fImg);
            });
        });
    }

    private void fetchPlaylist(long playlistId, List<SongItem> target, SongRowAdapter adapter) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                URL url = new URL("https://music.163.com/api/playlist/detail?id=" + playlistId);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);

                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    runOnUiThread(() -> showToast("在线歌曲加载失败"));
                    return;
                }
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);

                List<SongItem> songs = parseTracks(sb.toString());
                runOnUiThread(() -> {
                    if (!isAdded()) return;
                    target.clear();
                    target.addAll(songs.subList(0, Math.min(SHOW_LIMIT, songs.size())));
                    adapter.notifyDataSetChanged();
                });
            } catch (Exception e) {
                runOnUiThread(() -> showToast("在线歌曲加载失败: " + e.getMessage()));
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        });
    }

    private List<SongItem> parseTracks(String json) {
        List<SongItem> list = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(json);
            JSONArray tracks = root.getJSONObject("result").getJSONArray("tracks");
            for (int i = 0; i < tracks.length(); i++) {
                JSONObject track = tracks.getJSONObject(i);
                String name = track.optString("name", "未知歌曲");
                String artist = "";
                JSONArray artists = track.optJSONArray("artists");
                if (artists != null && artists.length() > 0) {
                    artist = artists.getJSONObject(0).optString("name", "");
                }
                String picUrl = "";
                JSONObject album = track.optJSONObject("album");
                if (album != null) picUrl = album.optString("picUrl", "");
                long id = track.optLong("id", 0);
                list.add(new SongItem(name, artist, picUrl, id));
            }
        } catch (Exception ignored) {}
        return list;
    }

    private void loadSingers() {
        showToast("正在加载歌手...");
        executor.execute(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                URL url = new URL("http://mobilecdn.kugou.com/api/v3/singer/list?page=1&pagesize=100&format=json");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    runOnUiThread(() -> showToast("歌手加载失败"));
                    return;
                }
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);

                JSONObject root = new JSONObject(sb.toString());
                JSONArray info = root.getJSONObject("data").getJSONArray("info");
                List<SingerItem> singers = new ArrayList<>();
                for (int i = 0; i < info.length(); i++) {
                    JSONObject s = info.getJSONObject(i);
                    String name = s.optString("singername", "未知歌手");
                    String img = s.optString("imgurl", "").replace("{size}", "400");
                    singers.add(new SingerItem(name, img));
                }
                runOnUiThread(() -> {
                    if (!isAdded()) return;
                    singerList.clear();
                    singerList.addAll(singers);
                    singerAdapter.notifyDataSetChanged();
                    cardSingerEntry.setVisibility(View.GONE);
                    recyclerSingers.setVisibility(View.VISIBLE);
                });
            } catch (Exception e) {
                runOnUiThread(() -> showToast("网络异常"));
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        });
    }

    private void copyToClipboard(String text) {
        ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("song_name", text);
        clipboard.setPrimaryClip(clip);
        showToast("已复制: " + text);
    }

    private void runOnUiThread(Runnable action) {
        if (isAdded() && getActivity() != null) {
            getActivity().runOnUiThread(action);
        }
    }

    private void showToast(String msg) {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (isAdded() && getContext() != null) {
                Toast.makeText(getContext(), msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private int dp(float value) {
        if (getContext() == null) return (int) value;
        return (int) (value * getContext().getResources().getDisplayMetrics().density + 0.5f);
    }

    private static class SongItem {
        final String name;
        final String artist;
        final String picUrl;
        final long songId;

        SongItem(String name, String artist, String picUrl, long songId) {
            this.name = name;
            this.artist = artist;
            this.picUrl = picUrl;
            this.songId = songId;
        }
    }

    private static class SingerItem {
        final String name;
        final String picUrl;

        SingerItem(String name, String picUrl) {
            this.name = name;
            this.picUrl = picUrl;
        }
    }

    private static class FeatureEntry {
        final String title;
        final String subtitle;
        final long playlistId;
        String coverUrl = "";

        FeatureEntry(String title, String subtitle, long playlistId) {
            this.title = title;
            this.subtitle = subtitle;
            this.playlistId = playlistId;
        }
    }

    private static class FeatureAdapter extends RecyclerView.Adapter<FeatureAdapter.VH> {
        private final List<FeatureEntry> list;
        private final OnPick listener;

        interface OnPick { void onClick(FeatureEntry entry); }

        FeatureAdapter(List<FeatureEntry> list, OnPick listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_feature_card, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            FeatureEntry entry = list.get(position);
            holder.title.setText(entry.title);
            holder.subtitle.setText(entry.subtitle);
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
                cover = v.findViewById(R.id.feature_cover);
                title = v.findViewById(R.id.feature_title);
                subtitle = v.findViewById(R.id.feature_subtitle);
            }
        }
    }

    private static class ChartEntry {
        final long id;
        final String name;
        final String subtitle;
        String coverUrl = "";

        ChartEntry(long id, String name, String subtitle) {
            this.id = id;
            this.name = name;
            this.subtitle = subtitle;
        }
    }

    private static class SongRowAdapter extends RecyclerView.Adapter<SongRowAdapter.VH> {
        private final List<SongItem> songs;
        private final OnSongClickListener listener;

        interface OnSongClickListener { void onClick(SongItem song); }

        SongRowAdapter(List<SongItem> songs, OnSongClickListener listener) {
            this.songs = songs;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_song_row, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            SongItem song = songs.get(position);
            holder.name.setText(song.name);
            holder.artist.setText(song.artist);
            NetworkCoverLoader.load(holder.cover, song.picUrl);
            holder.itemView.setOnClickListener(v -> listener.onClick(song));
            FontUtils.applyToViewTree(holder.itemView);
        }

        @Override
        public int getItemCount() { return songs.size(); }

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
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            lp.width = (int) (150 * parent.getResources().getDisplayMetrics().density + 0.5f);
            v.setLayoutParams(lp);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ChartEntry entry = list.get(position);
            holder.title.setText(entry.name);
            holder.subtitle.setText(entry.subtitle);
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

    private static class SingerAdapter extends RecyclerView.Adapter<SingerAdapter.VH> {
        private final List<SingerItem> singers;

        SingerAdapter(List<SingerItem> singers) { this.singers = singers; }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_section_card, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            SingerItem singer = singers.get(position);
            holder.title.setText(singer.name);
            holder.subtitle.setText("歌手");
            NetworkCoverLoader.load(holder.cover, singer.picUrl);
            FontUtils.applyToViewTree(holder.itemView);
        }

        @Override
        public int getItemCount() { return singers.size(); }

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
}
