package com.vkbivp;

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

public class SingerDetailFragment extends Fragment {

    private RecyclerView recyclerSingers;
    private ImageView headerCover;
    private ImageView avatar;
    private final List<SingerItem> singerList = new ArrayList<>();
    private SingerAdapter adapter;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_singer_detail, container, false);

        recyclerSingers = view.findViewById(R.id.recycler_singers);
        recyclerSingers.setLayoutManager(new GridLayoutManager(getContext(), 2));
        adapter = new SingerAdapter(singerList);
        recyclerSingers.setAdapter(adapter);

        headerCover = view.findViewById(R.id.header_cover);
        avatar = view.findViewById(R.id.avatar_singer);

        TextView btnBack = view.findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> {
            if (isAdded()) ((HomeActivity) requireActivity()).backFromDetail();
        });

        loadSingers();
        return view;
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
                    adapter.notifyDataSetChanged();
                    if (!singers.isEmpty()) {
                        String firstImg = singers.get(0).picUrl;
                        NetworkCoverLoader.load(headerCover, firstImg);
                        NetworkCoverLoader.load(avatar, firstImg);
                    }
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
        showToast(text);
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

    private static class SingerItem {
        final String name;
        final String picUrl;

        SingerItem(String name, String picUrl) {
            this.name = name;
            this.picUrl = picUrl;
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
