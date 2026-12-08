package com.vkbivp;

import android.content.Context;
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

/**
 * 艺人详情页（Cirro 风格）：大背景封面头部 + 歌手名 + 热门歌曲列表。
 * 数据源：网易云 /api/artist/{id} 的 hotSongs。
 */
public class ArtistDetailFragment extends Fragment {

    public static final String ARG_ARTIST_ID = "artist_id";
    public static final String ARG_TITLE = "title";
    public static final String ARG_COVER = "cover";

    private RecyclerView recyclerSongs;
    private ImageView headerCover;
    private TextView headerTitle;
    private TextView headerSubtitle;
    private TextView btnPlayAll;

    private String entryTitle = "";
    private String entryCover = "";
    private long artistId = -1;

    private final List<OnlineSong> currentSongs = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_artist_detail, container, false);

        recyclerSongs = view.findViewById(R.id.recycler_artist_songs);
        headerCover = view.findViewById(R.id.header_cover);
        headerTitle = view.findViewById(R.id.header_title);
        headerSubtitle = view.findViewById(R.id.header_subtitle);
        btnPlayAll = view.findViewById(R.id.btn_play_all);

        recyclerSongs.setLayoutManager(new LinearLayoutManager(getContext()));

        Bundle args = getArguments();
        if (args != null) {
            artistId = args.getLong(ARG_ARTIST_ID, -1);
            entryTitle = args.getString(ARG_TITLE, "");
            entryCover = args.getString(ARG_COVER, "");
        }
        if (!entryTitle.isEmpty()) headerTitle.setText(entryTitle);
        if (!entryCover.isEmpty()) NetworkCoverLoader.load(headerCover, entryCover);

        TextView btnBack = view.findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> {
            if (isAdded()) ((HomeActivity) requireActivity()).backFromDetail();
        });
        btnPlayAll.setOnClickListener(v -> playAll());

        if (artistId >= 0) fetchArtist(artistId);
        return view;
    }

    private void fetchArtist(long id) {
        showToast("正在加载艺人歌曲...");
        new Thread(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                URL url = new URL("https://music.163.com/api/artist/" + id);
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

                JSONObject root = new JSONObject(sb.toString());
                JSONObject artist = root.optJSONObject("artist");
                String name = entryTitle;
                String cover = entryCover;
                if (artist != null) {
                    if (name == null || name.isEmpty()) name = artist.optString("name", "歌手");
                    if (cover.isEmpty()) cover = artist.optString("picUrl", "");
                }
                JSONArray hot = root.optJSONArray("hotSongs");
                List<OnlineSong> songs = new ArrayList<>();
                if (hot != null) {
                    for (int i = 0; i < hot.length(); i++) {
                        JSONObject track = hot.getJSONObject(i);
                        String songName = track.optString("name", "未知歌曲");
                        String singer = "";
                        JSONArray artists = track.optJSONArray("artists");
                        if (artists != null && artists.length() > 0) {
                            singer = artists.getJSONObject(0).optString("name", "");
                        }
                        String picUrl = "";
                        JSONObject album = track.optJSONObject("album");
                        if (album != null) picUrl = album.optString("picUrl", "");
                        long songId = track.optLong("id", 0);
                        songs.add(new OnlineSong(songName, singer, picUrl, songId));
                    }
                }
                showSongs(songs, name, cover);
            } catch (Exception e) {
                showToast("网络异常");
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    private void showSongs(List<OnlineSong> songs, String artistName, String coverUrl) {
        currentSongs.clear();
        currentSongs.addAll(songs);
        new Handler(Looper.getMainLooper()).post(() -> {
            if (isAdded() && getContext() != null) {
                if (artistName != null && !artistName.isEmpty()) headerTitle.setText(artistName);
                headerSubtitle.setText("热门歌曲 · 共 " + songs.size() + " 首");
                if (coverUrl != null && !coverUrl.isEmpty()) {
                    NetworkCoverLoader.load(headerCover, coverUrl);
                } else {
                    SectionCoverLoader.load(getContext(), headerCover, "panorama/2.jpg");
                }
                recyclerSongs.setAdapter(new SongAdapter(currentSongs, this::addOnlineSong));
            }
        });
    }

    private void addOnlineSong(OnlineSong song) {
        if (!isAdded()) return;
        String entry = song.name + " - " + song.artist + "::" + song.songId;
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
        if (currentSongs.isEmpty()) {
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

    private static class SongAdapter extends RecyclerView.Adapter<SongAdapter.VH> {
        private final List<OnlineSong> songs;
        private final OnSongClickListener listener;

        interface OnSongClickListener { void onClick(OnlineSong song); }

        SongAdapter(List<OnlineSong> songs, OnSongClickListener listener) {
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
            OnlineSong song = songs.get(position);
            holder.name.setText(song.name);
            holder.artist.setText(song.artist);
            NetworkCoverLoader.load(holder.cover, song.picUrl);
            holder.play.setOnClickListener(v -> listener.onClick(song));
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
}
