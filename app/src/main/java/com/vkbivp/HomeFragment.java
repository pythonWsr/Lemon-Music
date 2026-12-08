package com.vkbivp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.widget.PopupWindow;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;

import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class HomeFragment extends Fragment {

    private RecyclerView recyclerView;
    private HomeSongAdapter adapter;
    private List<Song> allSongs = new ArrayList<>();
    private List<Song> displayedSongs = new ArrayList<>();

    private Set<String> likedSongs = new HashSet<>();
    private BroadcastReceiver likeChangedReceiver;
    private int sortMode = 0;
    private FloatingActionButton fabSort;
    private String filterKeyword = "";

    // ★ 分类：0 全部 / 1 收藏 / 2 未收藏 / 3 最近听过
    private int categoryMode = 0;
    private TextView btnCatAll, btnCatLiked, btnCatUnliked, btnCatRecent;

    private static final String SORT_PREFS = "sort_prefs";
    private static final String KEY_SORT_MODE = "sort_mode";
    private SharedPreferences sortPrefs;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        FrameLayout rootWrapper = new FrameLayout(requireContext());

        View view = inflater.inflate(R.layout.fragment_ignore, container, false);
        rootWrapper.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        recyclerView = view.findViewById(R.id.recycler_home);

        if (recyclerView != null) {
            recyclerView.setClipToPadding(false);
        }

        sortPrefs = requireContext().getSharedPreferences(SORT_PREFS, Context.MODE_PRIVATE);
        sortMode = sortPrefs.getInt(KEY_SORT_MODE, 0);

        setupCategoryRow(view);

        reloadLikedSongs();
        loadAllSongs();

        adapter = new HomeSongAdapter(displayedSongs, song -> {
            if (getActivity() == null || song == null) return;
            Intent intent = new Intent(getActivity(), Player2Activity.class);
            intent.putExtra("song_key", song.getUniqueKey());
            startActivity(intent);
        });
        adapter.setLikedSongs(likedSongs);
        adapter.setOnLongDeleteListener(this::confirmDeleteSong);

        if (recyclerView != null) {
            recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
            recyclerView.setAdapter(adapter);
        }

        likeChangedReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (PlaylistMode.ACTION_CHANGED.equals(intent.getAction())) {
                    loadAllSongs();
                    return;
                }
                if ("ACTION_LIKE_CHANGED".equals(intent.getAction())) {
                    String songKey = intent.getStringExtra("song_key");
                    boolean isLiked = intent.getBooleanExtra("is_liked", false);

                    if (isLiked) likedSongs.add(songKey);
                    else likedSongs.remove(songKey);

                    if (categoryMode == 1 || categoryMode == 2 || sortMode == 1) {
                        applyFilterAndSort();
                    } else {
                        if (adapter != null) {
                            int pos = adapter.findPositionByKey(songKey);
                            if (pos >= 0) {
                                adapter.setLikedSongs(likedSongs);
                                adapter.notifyItemChanged(pos);
                            }
                        }
                    }
                }
            }
        };

        IntentFilter filter = new IntentFilter("ACTION_LIKE_CHANGED");
        filter.addAction(PlaylistMode.ACTION_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requireContext().registerReceiver(likeChangedReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            requireContext().registerReceiver(likeChangedReceiver, filter);
        }

        fabSort = new FloatingActionButton(requireContext());
        fabSort.setImageResource(android.R.drawable.ic_menu_sort_by_size);
        fabSort.setContentDescription("排序与搜索");
        fabSort.setSize(FloatingActionButton.SIZE_MINI);
        try {
            fabSort.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    ThemeUtils.color(requireContext(), R.color.colorPrimary)));
            fabSort.setImageTintList(android.content.res.ColorStateList.valueOf(
                    ThemeUtils.color(requireContext(), R.color.colorOnPrimary)));
        } catch (Exception ignored) {}
        fabSort.setOnClickListener(this::showSortMenu);
        
        // ★ 新增：长按进入批量收藏
        fabSort.setOnLongClickListener(v -> {
            showBatchLikeDialog();
            return true;
        });

        int fabSize = dpToPx(36);
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(fabSize, fabSize);
        fabLp.gravity = Gravity.TOP | Gravity.END;
        fabLp.rightMargin = dpToPx(8);
        fabLp.topMargin = dpToPx(4);
        fabSort.setLayoutParams(fabLp);
        fabSort.setCustomSize(fabSize);
        rootWrapper.addView(fabSort);

        return rootWrapper;
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    // ★ 分类按钮：全部 / 收藏 / 未收藏 / 最近听过
    private void setupCategoryRow(View view) {
        btnCatAll = view.findViewById(R.id.btn_cat_all);
        btnCatLiked = view.findViewById(R.id.btn_cat_liked);
        btnCatUnliked = view.findViewById(R.id.btn_cat_unliked);
        btnCatRecent = view.findViewById(R.id.btn_cat_recent);

        View.OnClickListener listener = v -> {
            if (v == btnCatAll) categoryMode = 0;
            else if (v == btnCatLiked) categoryMode = 1;
            else if (v == btnCatUnliked) categoryMode = 2;
            else categoryMode = 3;
            refreshCategoryButtons();
            applyFilterAndSort();
        };
        if (btnCatAll != null) btnCatAll.setOnClickListener(listener);
        if (btnCatLiked != null) btnCatLiked.setOnClickListener(listener);
        if (btnCatUnliked != null) btnCatUnliked.setOnClickListener(listener);
        if (btnCatRecent != null) btnCatRecent.setOnClickListener(listener);

        refreshCategoryButtons();
    }

    private void refreshCategoryButtons() {
        applyCatStyle(btnCatAll, categoryMode == 0);
        applyCatStyle(btnCatLiked, categoryMode == 1);
        applyCatStyle(btnCatUnliked, categoryMode == 2);
        applyCatStyle(btnCatRecent, categoryMode == 3);
    }

    private void applyCatStyle(TextView btn, boolean selected) {
        if (btn == null) return;
        Context ctx = btn.getContext();
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dpToPx(16));
        bg.setColor(ThemeUtils.color(ctx, selected ? R.color.colorPrimary : R.color.surface_variant));
        btn.setBackground(bg);
        btn.setTextColor(ThemeUtils.color(ctx, selected ? R.color.colorOnPrimary : R.color.on_surface));
        btn.setTypeface(btn.getTypeface(), selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    // ★ 批量收藏弹窗
    private void showBatchLikeDialog() {
        String[] items = {"全选（当前显示的歌曲）", "取消全选", "仅收藏当前筛选出的歌曲", "取消收藏当前筛选出的歌曲"};
        androidx.appcompat.app.AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("批量操作")
                .setItems(items, (dialog, which) -> {
                    if (which == 0 || which == 2) {
                        for (Song s : displayedSongs) {
                            likedSongs.add(s.getUniqueKey());
                        }
                        saveLikedSongs();
                        applyFilterAndSort();
                        showToast("已批量收藏");
                    } else if (which == 1 || which == 3) {
                        for (Song s : displayedSongs) {
                            likedSongs.remove(s.getUniqueKey());
                        }
                        saveLikedSongs();
                        applyFilterAndSort();
                        showToast("已批量取消收藏");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
        FontUtils.applyDialog(d);
    }

    private void saveLikedSongs() {
        SharedPreferences likedPrefs = requireContext().getSharedPreferences("liked_songs", Context.MODE_PRIVATE);
        likedPrefs.edit().putStringSet("liked", likedSongs).apply();
        Intent intent = new Intent("ACTION_LIKE_CHANGED");
        intent.setPackage(requireContext().getPackageName());
        requireContext().sendBroadcast(intent);
    }

    private void showSortMenu(View anchor) {
        final Context ctx = requireContext();
        final int textColor = ThemeUtils.color(ctx, R.color.on_surface);
        final float d = getResources().getDisplayMetrics().density;

        // 保留下拉菜单的形态（不是对话框）：圆角面板 + 行式菜单
        LinearLayout panel = new LinearLayout(ctx);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ThemeUtils.color(ctx, R.color.surface));
        bg.setCornerRadius(18 * d);
        bg.setStroke(Math.round(d), ThemeUtils.color(ctx, R.color.divider));
        panel.setBackground(bg);

        final PopupWindow popup = new PopupWindow(panel,
                Math.round(216 * d), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(Math.round(10 * d));

        // ① 搜索 / 清除（和原来一致）
        TextView rowSearch = makeMenuItem(ctx, "搜索已有歌曲", textColor);
        rowSearch.setOnClickListener(v -> { popup.dismiss(); showSearchLocalDialog(); });
        panel.addView(rowSearch);

        TextView rowClear = makeMenuItem(ctx, "清除搜索过滤", textColor);
        rowClear.setOnClickListener(v -> {
            popup.dismiss();
            filterKeyword = "";
            applyFilterAndSort();
            showToast("已清除搜索过滤");
        });
        panel.addView(rowClear);

        View divider = new View(ctx);
        divider.setBackgroundColor(ThemeUtils.color(ctx, R.color.divider));
        panel.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));

        // ③ 排序项
        final String[] items = {"正常排列", "收藏优先", "中文优先", "英文优先", "按歌手名 A-Z"};
        for (int i = 0; i < items.length; i++) {
            final int mode = i;
            TextView row = makeMenuItem(ctx, items[i], textColor);
            row.setOnClickListener(v -> {
                popup.dismiss();
                sortMode = mode;
                if (sortPrefs != null) {
                    sortPrefs.edit().putInt(KEY_SORT_MODE, sortMode).apply();
                }
                String tip;
                switch (sortMode) {
                    case 0: tip = "已切换为：正常排列"; break;
                    case 1: tip = "已切换为：收藏优先"; break;
                    case 2: tip = "已切换为：中文优先"; break;
                    case 3: tip = "已切换为：英文优先"; break;
                    case 4: tip = "已切换为：按歌手名 A-Z"; break;
                    default: tip = "排序已切换"; break;
                }
                showToast(tip);
                applyFilterAndSort();
            });
            panel.addView(row);
        }

        FontUtils.applyToViewTree(panel);
        popup.showAsDropDown(anchor, 0, 0, Gravity.END);
    }

    /** 下拉菜单里的一行文字。 */
    private TextView makeMenuItem(Context ctx, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(16);
        tv.setTextColor(color);
        tv.setSingleLine(true);
        tv.setPadding(dpToPx(16), dpToPx(12), dpToPx(16), dpToPx(12));
        return tv;
    }

    private void showSearchLocalDialog() {
        final EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("输入歌名关键词");
        input.setText(filterKeyword);
        input.setSelection(input.getText().length());

        AlertDialog d = new AlertDialog.Builder(requireContext())
                .setTitle("搜索已有歌曲")
                .setView(input)
                .setPositiveButton("搜索", (dialog, which) -> {
                    filterKeyword = input.getText().toString().trim();
                    applyFilterAndSort();
                    if (displayedSongs.isEmpty()) showToast("未找到匹配的歌曲");
                    else showToast("找到 " + displayedSongs.size() + " 首");
                })
                .setNeutralButton("清除", (dialog, which) -> {
                    filterKeyword = "";
                    applyFilterAndSort();
                    showToast("已清除搜索过滤");
                })
                .setNegativeButton("取消", null)
                .show();
        FontUtils.applyDialog(d);
    }

    private void applyFilterAndSort() {
        String kw = filterKeyword == null ? "" : filterKeyword.toLowerCase(Locale.getDefault());
        List<String> recentKeys = RecentHistory.getKeys(getContext());

        List<Song> candidates = new ArrayList<>();
        for (Song s : allSongs) {
            if (s == null) continue;

            String name = s.getName();
            boolean nameMatch = kw.isEmpty() || (name != null && name.toLowerCase(Locale.getDefault()).contains(kw));
            if (!nameMatch) continue;

            boolean liked = likedSongs.contains(s.getUniqueKey());
            if (categoryMode == 1 && !liked) continue;        // 收藏
            if (categoryMode == 2 && liked) continue;        // 未收藏
            if (categoryMode == 3 && !recentKeys.contains(s.getUniqueKey())) continue; // 最近听过

            candidates.add(s);
        }

        List<Song> result;
        if (categoryMode == 3) {
            // 最近听过：按历史顺序，最近播放的排最前
            Map<String, Song> byKey = new HashMap<>();
            for (Song s : candidates) byKey.put(s.getUniqueKey(), s);
            result = new ArrayList<>();
            for (String k : recentKeys) {
                Song s = byKey.get(k);
                if (s != null) result.add(s);
            }
        } else {
            result = candidates;
            final Set<String> liked = likedSongs;
            switch (sortMode) {
                case 0: break;
                case 1:
                    Collections.sort(result, (a, b) -> {
                        boolean la = liked.contains(a.getUniqueKey());
                        boolean lb = liked.contains(b.getUniqueKey());
                        if (la && !lb) return -1;
                        if (!la && lb) return 1;
                        return 0;
                    });
                    break;
                case 2:
                    Collections.sort(result, (a, b) -> {
                        boolean ca = isChinese(a.getName());
                        boolean cb = isChinese(b.getName());
                        if (ca && !cb) return -1;
                        if (!ca && cb) return 1;
                        return 0;
                    });
                    break;
                case 3:
                    Collections.sort(result, (a, b) -> {
                        boolean ca = isChinese(a.getName());
                        boolean cb = isChinese(b.getName());
                        if (!ca && cb) return -1;
                        if (ca && !cb) return 1;
                        return 0;
                    });
                    break;
                case 4:
                    Collections.sort(result, new Comparator<Song>() {
                        @Override
                        public int compare(Song a, Song b) {
                            return safeArtist(a).compareToIgnoreCase(safeArtist(b));
                        }
                    });
                    break;
            }
        }

        displayedSongs = result;
        if (adapter != null) {
            adapter.setLikedSongs(likedSongs);
            adapter.updateData(displayedSongs);
        }
    }

    private boolean isChinese(String s) {
        if (s == null || s.isEmpty()) return false;
        return Pattern.compile("[\\u4e00-\\u9fa5]").matcher(s).find();
    }

    private String safeArtist(Song s) {
        if (s == null) return "";
        try {
            return String.valueOf(s.getClass().getMethod("getArtist").invoke(s));
        } catch (Exception ignored) {
            String name = s.getName();
            if (name == null) return "";
            int idx = name.indexOf(" - ");
            if (idx > 0) return name.substring(idx + 3).trim();
            return name;
        }
    }

    private void reloadLikedSongs() {
        SharedPreferences likedPrefs = requireContext().getSharedPreferences("liked_songs", Context.MODE_PRIVATE);
        likedSongs = new HashSet<>(likedPrefs.getStringSet("liked", new HashSet<>()));
    }

    private void loadAllSongs() {
        allSongs = new ArrayList<>();
        List<Song> builtIn = MainActivity.getAllSongs();
        if (builtIn != null) allSongs.addAll(builtIn);

        SharedPreferences customPrefs = requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE);
        Set<String> customSet = customPrefs.getStringSet("custom_songs", new HashSet<>());
        for (String entry : customSet) {
            String[] parts = entry.split("::", 2);
            if (parts.length == 2) {
                Song song = new Song(parts[0], parts[1], true);
                boolean exists = false;
                for (Song s : allSongs) {
                    if (s.getCustomFilePath() != null && s.getCustomFilePath().equals(parts[1])) {
                        exists = true; break;
                    }
                }
                if (!exists) allSongs.add(song);
            }
        }

        if (PlaylistMode.isNetease(requireContext())) {
            // 网易云账号模式：歌曲列表使用登录账号后选择的歌单
            for (Song song : PlaylistMode.getNeteaseSongs(requireContext())) {
                boolean exists = false;
                for (Song s : allSongs) {
                    if (s.getOnlineSongId() != null && s.getOnlineSongId().equals(song.getOnlineSongId())) {
                        exists = true; break;
                    }
                }
                if (!exists) allSongs.add(song);
            }
        } else {
            SharedPreferences onlinePrefs = requireContext().getSharedPreferences("online_songs", Context.MODE_PRIVATE);
            int count = onlinePrefs.getInt("online_count", 0);
            for (int i = 0; i < count; i++) {
                String val = onlinePrefs.getString("online_" + i, null);
                if (val != null) {
                    String[] parts = val.split("::", 2);
                    if (parts.length == 2) {
                        Song song = new Song(parts[0], parts[1], true, true);
                        boolean exists = false;
                        for (Song s : allSongs) {
                            if (s.getOnlineSongId() != null && s.getOnlineSongId().equals(parts[1])) {
                                exists = true; break;
                            }
                        }
                        if (!exists) allSongs.add(song);
                    }
                }
            }
        }

        displayedSongs = new ArrayList<>(allSongs);
        applyFilterAndSort();
        fetchOnlineCovers();
    }

    /** 批量为网易云在线歌曲拉取专辑封面并回填到首页列表。 */
    private void fetchOnlineCovers() {
        final List<Song> netease = new ArrayList<>();
        for (Song s : allSongs) {
            String oid = s.getOnlineSongId();
            // 已经有封面的歌曲不再重复请求，减少每次刷新列表的网络与解析开销
            if (oid != null && oid.matches("\\d+")
                    && (s.getCoverUrl() == null || s.getCoverUrl().isEmpty())) {
                netease.add(s);
            }
        }
        if (netease.isEmpty()) return;

        new Thread(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                int batch = 20;
                for (int start = 0; start < netease.size(); start += batch) {
                    int end = Math.min(start + batch, netease.size());
                    List<Song> chunk = netease.subList(start, end);
                    StringBuilder ids = new StringBuilder("[");
                    for (int i = 0; i < chunk.size(); i++) {
                        if (i > 0) ids.append(",");
                        ids.append(chunk.get(i).getOnlineSongId());
                    }
                    ids.append("]");
                    URL url = new URL("https://music.163.com/api/song/detail?ids="
                            + ids.toString().replace("[", "%5B").replace("]", "%5D"));
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                    conn.setRequestProperty("Referer", "https://music.163.com/");
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(8000);
                    if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) continue;
                    reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    JSONArray songs = new JSONObject(sb.toString()).optJSONArray("songs");
                    if (songs != null) {
                        for (int i = 0; i < songs.length(); i++) {
                            JSONObject so = songs.getJSONObject(i);
                            String sid = String.valueOf(so.optLong("id", 0));
                            String pic = "";
                            JSONObject al = so.optJSONObject("al");
                            if (al == null) al = so.optJSONObject("album");
                            if (al != null) pic = al.optString("picUrl", "");
                            for (Song s : chunk) {
                                if (sid.equals(s.getOnlineSongId())) s.setCoverUrl(pic);
                            }
                        }
                    }
                }
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isAdded()) applyFilterAndSort();
                });
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        }).start();
        fetchKugouHomeCovers();
    }

    /** 为酷狗在线歌曲逐个拉取专辑封面并回填到首页列表。 */
    private void fetchKugouHomeCovers() {
        final List<Song> kugou = new ArrayList<>();
        for (Song s : allSongs) {
            String oid = s.getOnlineSongId();
            if (oid != null && oid.startsWith("-KUGOU_")
                    && (s.getCoverUrl() == null || s.getCoverUrl().isEmpty())) {
                kugou.add(s);
            }
        }
        if (kugou.isEmpty()) return;

        new Thread(() -> {
            for (Song s : kugou) {
                HttpURLConnection conn = null;
                BufferedReader reader = null;
                try {
                    String hash = s.getOnlineSongId().replace("-KUGOU_", "");
                    URL url = new URL("http://m.kugou.com/app/i/getSongInfo.php?cmd=playInfo&hash=" + hash);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(8000);
                    if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) continue;
                    reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    JSONObject root = new JSONObject(sb.toString());
                    String pic = "";
                    JSONObject trans = root.optJSONObject("trans_param");
                    if (trans != null) pic = trans.optString("union_cover", "");
                    if (pic.isEmpty()) pic = root.optString("album_img", "");
                    if (pic.contains("{size}")) pic = pic.replace("{size}", "400");
                    if (!pic.isEmpty()) s.setCoverUrl(pic);
                } catch (Exception ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                    try { if (reader != null) reader.close(); } catch (Exception ignored) {}
                }
            }
            new Handler(Looper.getMainLooper()).post(() -> {
                if (isAdded()) applyFilterAndSort();
            });
        }).start();
    }

    // 长按歌曲卡片：先弹确认对话框，确认后再删除
    private void confirmDeleteSong(Song song) {
        if (song == null || getContext() == null) return;
        String name = song.getName() != null ? song.getName() : "未知歌曲";
        LiquidDialogs.confirm(requireActivity(), "删除歌曲",
                "确定删除《" + name + "》吗？", "取消", "删除",
                () -> deleteSong(song));
    }

    private void deleteSong(Song song) {
        if (song == null || getContext() == null) return;

        SharedPreferences customPrefs = requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE);
        SharedPreferences onlinePrefs = requireContext().getSharedPreferences("online_songs", Context.MODE_PRIVATE);
        SharedPreferences likedPrefs = requireContext().getSharedPreferences("liked_songs", Context.MODE_PRIVATE);

        String customPath = song.getCustomFilePath();
        String onlineId = song.getOnlineSongId();

        if (customPath != null) {
            String entry = song.getName() + "::" + customPath;
            Set<String> set = new HashSet<>(customPrefs.getStringSet("custom_songs", new HashSet<>()));
            set.remove(entry);
            customPrefs.edit().putStringSet("custom_songs", set).apply();
        } else if (onlineId != null) {
            String entry = song.getName() + "::" + onlineId;
            Set<String> all = new HashSet<>();
            int count = onlinePrefs.getInt("online_count", 0);
            for (int i = 0; i < count; i++) {
                String val = onlinePrefs.getString("online_" + i, null);
                if (val != null) all.add(val);
            }
            all.remove(entry);
            SharedPreferences.Editor editor = onlinePrefs.edit().clear();
            int newCount = 0;
            for (String en : all) {
                editor.putString("online_" + newCount, en);
                newCount++;
            }
            editor.putInt("online_count", newCount);
            editor.apply();
        } else {
            showToast("内置歌曲不可删除");
            return;
        }

        // 同步移除该歌曲的收藏记录
        Set<String> liked = new HashSet<>(likedPrefs.getStringSet("liked", new HashSet<>()));
        liked.remove(song.getUniqueKey());
        likedPrefs.edit().putStringSet("liked", liked).apply();

        loadAllSongs();
        showToast("已删除：" + song.getName());
    }

    private void addSongToOnline(OnlineSong song) {
        if (song == null || getContext() == null) return;

        String displayName = song.name + " - " + song.artist;
        String songId = song.songId;
        String entry = displayName + "::" + songId;

        SharedPreferences onlinePrefs = requireContext().getSharedPreferences("online_songs", Context.MODE_PRIVATE);
        int count = onlinePrefs.getInt("online_count", 0);

        for (int i = 0; i < count; i++) {
            if (entry.equals(onlinePrefs.getString("online_" + i, ""))) {
                showToast("歌曲已存在");
                return;
            }
        }

        onlinePrefs.edit().putString("online_" + count, entry).putInt("online_count", count + 1).apply();
        loadAllSongs();
        showToast("已添加：" + song.name);
    }

    private void searchSongOnline(String query) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                String encoded = URLEncoder.encode(query, "UTF-8");
                String urlStr = "http://music.163.com/api/search/get?s=" + encoded
                        + "&type=1&offset=0&total=true&limit=30";
                URL url = new URL(urlStr);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);

                int code = conn.getResponseCode();
                if (code != 200) { showToast("服务器错误:" + code); return; }

                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);

                List<OnlineSong> songs = parseSearchResult(sb.toString());
                if (songs.isEmpty()) { showToast("未找到相关歌曲"); return; }
                new Handler(Looper.getMainLooper()).post(() -> showSearchResultDialog(songs));
            } catch (Exception e) {
                e.printStackTrace();
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (getActivity() == null) return;
                    LiquidDialogs.alert(requireActivity(), "网络异常",
                            "无法连接网络，请检查网络连接后重试。", "打开网络设置",
                            () -> startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS)));
                });
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (IOException e) {}
            }
        }).start();
    }

    public static class OnlineSong {
        public String name;
        public String artist;
        public String songId;
        public OnlineSong(String name, String artist, String songId) {
            this.name = name;
            this.artist = artist;
            this.songId = songId;
        }
    }

    private List<OnlineSong> parseSearchResult(String json) {
        List<OnlineSong> list = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(json);
            JSONObject result = root.optJSONObject("result");
            if (result == null) return list;
            JSONArray songs = result.optJSONArray("songs");
            if (songs == null) return list;
            for (int i = 0; i < songs.length(); i++) {
                JSONObject song = songs.getJSONObject(i);
                String name = song.optString("name");
                JSONArray artists = song.optJSONArray("artists");
                String artist = "";
                if (artists != null && artists.length() > 0) {
                    artist = artists.getJSONObject(0).optString("name");
                }
                long id = song.optLong("id");
                list.add(new OnlineSong(name, artist, String.valueOf(id)));
            }
        } catch (Exception e) { e.printStackTrace(); }
        return list;
    }

    private void showSearchResultDialog(List<OnlineSong> songs) {
        if (songs == null || songs.isEmpty()) { showToast("未找到相关歌曲"); return; }
        String[] items = new String[songs.size()];
        for (int i = 0; i < songs.size(); i++) {
            OnlineSong s = songs.get(i);
            items[i] = s.name + " - " + s.artist;
        }
        androidx.appcompat.app.AlertDialog d = new MaterialAlertDialogBuilder(getContext())
                .setTitle("网易云搜索结果")
                .setItems(items, (dialog, which) -> addSongToOnline(songs.get(which)))
                .setNegativeButton("取消", null)
                .show();
        FontUtils.applyDialog(d);
    }

    private void searchKugouIndependent(String keyword) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                String urlStr = "http://mobilecdn.kugou.com/api/v3/search/song?format=json&keyword="
                        + URLEncoder.encode(keyword, "UTF-8") + "&page=1&pagesize=20";
                URL url = new URL(urlStr);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);

                int code = conn.getResponseCode();
                if (code != 200) { showToast("酷狗搜索失败，错误码：" + code); return; }

                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);

                List<OnlineSong> songs = parseKugouSearchResult(sb.toString());
                if (songs.isEmpty()) { showToast("未找到相关歌曲"); return; }

                requireActivity().runOnUiThread(() -> {
                    String[] items = new String[songs.size()];
                    for (int i = 0; i < songs.size(); i++) {
                        OnlineSong s = songs.get(i);
                        items[i] = s.name + " - " + s.artist;
                    }
                    androidx.appcompat.app.AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                            .setTitle("酷狗搜索结果（点击直接添加）")
                            .setItems(items, (dialog, which) -> {
                                OnlineSong selected = songs.get(which);
                                addSongToOnline(selected);
                            })
                            .setNegativeButton("取消", null)
                            .show();
                    FontUtils.applyDialog(d);
                });
            } catch (Exception e) {
                e.printStackTrace();
                showToast("网络异常");
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (IOException e) {}
            }
        }).start();
    }

    private List<OnlineSong> parseKugouSearchResult(String json) {
        List<OnlineSong> list = new ArrayList<>();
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
                    list.add(new OnlineSong(songname, singername, "-KUGOU_" + hash));
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return list;
    }

    private void showToast(String msg) {
        if (getActivity() != null) {
            getActivity().runOnUiThread(() ->
                    Toast.makeText(getActivity(), msg, Toast.LENGTH_SHORT).show());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (likeChangedReceiver != null) {
            try { requireContext().unregisterReceiver(likeChangedReceiver); } catch (Exception ignored) {}
            likeChangedReceiver = null;
        }
    }

    private static class HomeSongAdapter extends RecyclerView.Adapter<HomeSongAdapter.VH> {
        private List<Song> songs;
        private OnSongPlayListener listener;
        private OnSongLongClickListener longListener;
        private Set<String> likedSongs = new HashSet<>();

        interface OnSongPlayListener { void onPlay(Song song); }
        interface OnSongLongClickListener { void onLongDelete(Song song); }

        HomeSongAdapter(List<Song> songs, OnSongPlayListener listener) {
            this.songs = (songs != null) ? new ArrayList<>(songs) : new ArrayList<>();
            this.listener = listener;
        }

        void setOnLongDeleteListener(OnSongLongClickListener l) { this.longListener = l; }

        public void setLikedSongs(Set<String> liked) {
            this.likedSongs = (liked != null) ? liked : new HashSet<>();
        }

        public int findPositionByKey(String songKey) {
            if (songs == null || songKey == null) return -1;
            for (int i = 0; i < songs.size(); i++) {
                Song s = songs.get(i);
                if (s != null && songKey.equals(s.getUniqueKey())) {
                    return i;
                }
            }
            return -1;
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_home_song, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            if (songs == null || position < 0 || position >= songs.size()) return;
            Song song = songs.get(position);
            if (song == null) return;

            String fullName = song.getName();
            String artist = "";
            String displayName = fullName;
            if (fullName != null) {
                int idx = fullName.indexOf(" - ");
                if (idx > 0) {
                    displayName = fullName.substring(0, idx).trim();
                    artist = fullName.substring(idx + 3).trim();
                }
            }

            if (holder.tvName != null) {
                holder.tvName.setText(displayName != null ? displayName : "未知歌曲");
            }
            if (holder.tvArtist != null) {
                holder.tvArtist.setText(artist);
                holder.tvArtist.setVisibility(artist.isEmpty() ? View.GONE : View.VISIBLE);
            }
            if (holder.cover != null) {
                NetworkCoverLoader.load(holder.cover, song.getCoverUrl());
            }

            if (holder.itemView != null) {
                boolean liked = likedSongs.contains(song.getUniqueKey());
                Context itemCtx = holder.itemView.getContext();
                int primary = ThemeUtils.color(itemCtx, R.color.colorPrimary);
                int surface = ThemeUtils.color(itemCtx, R.color.surface);
                // 保持原始卡片外观（圆角/阴影/卡片背景），仅把卡片底色换成收藏色
                if (holder.itemView instanceof com.google.android.material.card.MaterialCardView) {
                    com.google.android.material.card.MaterialCardView card =
                            (com.google.android.material.card.MaterialCardView) holder.itemView;
                    card.setCardBackgroundColor(liked
                            ? com.liquidglass.java.miba.ColorUtils.withAlpha(primary, 0.20f)
                            : surface);
                } else {
                    holder.itemView.setBackgroundColor(liked
                            ? com.liquidglass.java.miba.ColorUtils.withAlpha(primary, 0.20f)
                            : Color.TRANSPARENT);
                }
            }

            if (holder.btnPlay != null) {
                holder.btnPlay.setOnClickListener(v -> {
                    if (listener != null) listener.onPlay(song);
                });
            }

            holder.itemView.setOnLongClickListener(v -> {
                if (longListener != null) {
                    longListener.onLongDelete(song);
                    return true;
                }
                return false;
            });

            FontUtils.applyToViewTree(holder.itemView);
        }

        @Override
        public int getItemCount() {
            return (songs != null) ? songs.size() : 0;
        }

        public void updateData(List<Song> newSongs) {
            this.songs = (newSongs != null) ? new ArrayList<>(newSongs) : new ArrayList<>();
            notifyDataSetChanged();
        }

        static class VH extends RecyclerView.ViewHolder {
            ImageView cover;
            TextView tvName;
            TextView tvArtist;
            TextView btnPlay;
            VH(View v) {
                super(v);
                cover = v.findViewById(R.id.cover_home);
                tvName = v.findViewById(R.id.tv_song_name);
                tvArtist = v.findViewById(R.id.tv_song_artist);
                btnPlay = v.findViewById(R.id.btn_play);
            }
        }
    }
}