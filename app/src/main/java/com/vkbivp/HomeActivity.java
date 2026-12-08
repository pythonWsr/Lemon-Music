package com.vkbivp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.liquidglass.java.miba.LiquidBottomTabs;
import com.liquidglass.java.miba.Shadow;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class HomeActivity extends AppCompatActivity {

    private static final String ANNOUNCE_PREFS = "announce_prefs";
    private static final String KEY_ANNOUNCE_VERSION = "announce_version";
    private static final int CURRENT_ANNOUNCE_VERSION = 1;

    private static final String ANNOUNCE_TITLE = "公告";
    private static final String ANNOUNCE_CONTENT =
            "感谢使用本应用！\n\n" +
            "感谢你们的一路走来,谢谢你们的支持\n" +
            "在这里庆祝祖国母亲77周年建国,国庆快乐\n" +
            "我们永远都不能忘记那些革命先烈们和一些科学家们,谢谢他们，让我们换来今天的美好生活\n" +
            "不要点走，慢慢看行不,可以不？在这里祝袁隆平的杂交水稻养育了大量中国人和一些外国人的帮助,感谢袁隆平\n" +
            "追星只追共产党，再见了，同志们，我这个软件有可能会停更，谢谢你们的支持,我觉得遵循以上这些都是我们做软件的应该做的\n" +
            "你们好，同志,看到这则公告时，你们要快乐哟，不要为了我们这个软件而悲伤而感到悲,我承认我们要发布1.3版本了，但是也就是最后一个版本，但是确实没有什么东西可以改了\n\n" +
            "如有问题请反馈给开发者，感谢你的支持！";

    private static final String LIQUID_PREFS = "liquid_glass_prefs";
    public static final String KEY_LIQUID_ENABLED = "enabled";
    public static final String KEY_LIQUID_THEME = "theme";
    public static final String KEY_LIQUID_ACCENT = "accent_color";
    public static final String KEY_LIQUID_HIGHLIGHT = "highlight_strength";
    public static final String KEY_LIQUID_GLOW = "glow_strength";
    public static final String ACTION_UPDATE_LIQUID_GLASS = "ACTION_UPDATE_LIQUID_GLASS";

    private LiquidBottomTabs liquidTabs;
    private BottomNavigationView oldBottomNav;
    private int currentTabIndex = 0;
    private View fragmentContainer;
    private BroadcastReceiver liquidReceiver;

    private boolean isSwitchingFragment = false;
    private Fragment currentFragment;
    // ★ 详情页是否由播放器进入：为 true 时返回回到播放页，否则回探索页
    private boolean cameFromPlayer = false;
    /** 从播放页跳来时的歌曲 key / 播放进度，返回播放页时原样带回，避免回到另一首歌曲。 */
    private String fromPlayerSongKey = "";
    private int fromPlayerPositionMs = 0;
    // ★ 当前是否在展示 SettingsFragment（隐藏页）
    private boolean isShowingSettings = false;

    // 分类推荐用的映射
    private static final Map<String, String[]> CATEGORIES_MAP = new LinkedHashMap<>();
    static {
        CATEGORIES_MAP.put("风格", new String[]{"流行","摇滚","民谣","电子","舞曲","说唱","轻音乐","爵士","乡村","R&B/Soul","古典","民族","英伦","金属","朋克","蓝调","雷鬼","世界音乐","拉丁","New Age","古风","后摇","Bossa Nova"});
        CATEGORIES_MAP.put("场景", new String[]{"清晨","夜晚","学习","工作","午休","下午茶","地铁","驾车","运动","旅行","散步","酒吧"});
        CATEGORIES_MAP.put("情感", new String[]{"怀旧","清新","浪漫","伤感","治愈","放松","孤独","感动","兴奋","快乐","安静","思念"});
        CATEGORIES_MAP.put("主题", new String[]{"综艺","影视原声","ACG","儿童","校园","游戏","70后","80后","90后","网络歌曲","KTV","经典","翻唱","吉他","钢琴","器乐","榜单","00后"});
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        oldBottomNav = findViewById(R.id.bottom_navigation);
        if (oldBottomNav != null) {
            oldBottomNav.setVisibility(View.GONE);
            oldBottomNav.setOnItemSelectedListener(this::onOldNavItemSelected);
        }

        FrameLayout rootContent = findViewById(android.R.id.content);

        View backdropView = new View(this);
        FrameLayout.LayoutParams bgLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        backdropView.setLayoutParams(bgLp);
        rootContent.addView(backdropView, 0);

        View originalContent = rootContent.getChildAt(1);
        if (originalContent != null) {
            originalContent.bringToFront();
        }

        fragmentContainer = findViewById(R.id.fragment_container);
        if (fragmentContainer != null) {
            fragmentContainer.setBackgroundColor(ThemeUtils.color(this, R.color.window_background));
        }

        try {
            liquidTabs = new LiquidBottomTabs(this);
            // 撑满宽度（左右各 12dp）：固定 320dp 在小屏/分屏上两侧会留出大片空白
            FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.round(dp(64)));
            navLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            int navSideMargin = Math.round(dp(6));
            navLp.setMargins(navSideMargin, 0, navSideMargin, Math.round(dp(8)));
            liquidTabs.setLayoutParams(navLp);


            addSysTab(liquidTabs, "首页",   R.drawable.ic_home);
            addSysTab(liquidTabs, "搜索",   R.drawable.ic_search);
            addSysTab(liquidTabs, "探索",   R.drawable.ic_daily);
            addSysTab(liquidTabs, "我的",   R.drawable.ic_person);

            liquidTabs.setOnTabSelectedListener(new LiquidBottomTabs.OnTabSelectedListener() {
                @Override
                public void onTabSelected(LiquidBottomTabs tabs, int index) {
                    if (index == currentTabIndex && !isShowingSettings) return;
                    isShowingSettings = false; // 点击导航栏任何 Tab 时都退出设置页
                    currentTabIndex = index;

                    if (oldBottomNav != null) {
                        oldBottomNav.setOnItemSelectedListener(null);
                        oldBottomNav.setSelectedItemId(indexToNavId(index));
                        oldBottomNav.setOnItemSelectedListener(HomeActivity.this::onOldNavItemSelected);
                    }

                    new Handler(Looper.getMainLooper()).postDelayed(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            navigateToTab(index);
                        }
                    }, 60);
                }
            });

            rootContent.addView(liquidTabs);
        } catch (Throwable t) {
            // 液态导航初始化失败时降级到原有底部导航，避免启动闪退
            liquidTabs = null;
            if (oldBottomNav != null) oldBottomNav.setVisibility(View.VISIBLE);
        }

        applyLiquidGlassSettings();

        currentTabIndex = 0;
        if (savedInstanceState == null) {
            switchFragment(new HomeFragment());
        }

        liquidReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (ACTION_UPDATE_LIQUID_GLASS.equals(intent.getAction())) {
                    applyLiquidGlassSettings();
                }
            }
        };
        IntentFilter filter = new IntentFilter(ACTION_UPDATE_LIQUID_GLASS);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(liquidReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(liquidReceiver, filter);
        }

        dispatchOpenIntent(getIntent());

        showAnnouncementIfNeeded();
    }

    // ==================== 液态玻璃设置 ====================
    private void applyLiquidGlassSettings() {
        SharedPreferences prefs = getSharedPreferences(LIQUID_PREFS, MODE_PRIVATE);
        boolean enabled = prefs.getBoolean(KEY_LIQUID_ENABLED, true);

        if (liquidTabs != null) {
            liquidTabs.setVisibility(enabled ? View.VISIBLE : View.GONE);
        }
        if (oldBottomNav != null) {
            oldBottomNav.setVisibility(enabled ? View.GONE : View.VISIBLE);
            oldBottomNav.setSelectedItemId(indexToNavId(currentTabIndex));
        }

        // ================= 核心修复：动态调整下方空间 =================
        if (fragmentContainer != null) {
            // 不给容器加底部 padding：让列表内容一直铺到悬浮导航栏下面，
            // 滚动时能透过玻璃看到内容，折射效果才明显。
            // 改为给内部的 RecyclerView/ScrollView 加底部 padding。
            fragmentContainer.setPadding(
                    fragmentContainer.getPaddingLeft(),
                    fragmentContainer.getPaddingTop(),
                    fragmentContainer.getPaddingRight(),
                    0
            );
            applyGlassBottomInset(fragmentContainer, glassBottomInsetPx());
        }
        // ============================================================

        if (!enabled || liquidTabs == null) return;

        boolean dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;

        // 新版液态玻璃用 containerColor + contentColor 表达主题，
        // 不再提供 setLightTheme()/clearThemeOverride()。
        int theme = prefs.getInt(KEY_LIQUID_THEME, 0);
        if (theme == 1) {
            liquidTabs.setContainerColor(0x66FAFAFA);
            liquidTabs.setContentColor(Color.BLACK);
        } else if (theme == 2) {
            liquidTabs.setContainerColor(0x66121212);
            liquidTabs.setContentColor(Color.WHITE);
        } else {
            liquidTabs.setContainerColor(dark ? 0x66121212 : 0x66FAFAFA);
            liquidTabs.setAdaptiveContentColorEnabled(true);
            liquidTabs.refreshAdaptiveContentColor();
        }

        // 强调色：0 = 跟随明暗的默认蓝色（没有 clearAccentColorOverride）。
        int accent = prefs.getInt(KEY_LIQUID_ACCENT, 0);
        liquidTabs.setAccentColor(accent != 0 ? accent
                : (dark ? Color.rgb(0x00, 0x91, 0xFF) : Color.rgb(0x00, 0x88, 0xFF)));

        // 高光强度 -> 按压高光强度（0 视为默认 1）。
        float highlight = prefs.getFloat(KEY_LIQUID_HIGHLIGHT, 0.0f);
        liquidTabs.setPressHighlightIntensity(highlight > 0f ? highlight : 1f);

        // 发光强度 -> 玻璃面板外阴影强度（旧 API 的 glow 已不存在）。
        float glow = prefs.getFloat(KEY_LIQUID_GLOW, 1.0f);
        float shadowAlpha = Math.max(0f, Math.min(1f, glow * 0.5f));
        liquidTabs.getPanelView().setShadow(
                new Shadow(10f, 0f, 4f, Color.BLACK, shadowAlpha));

        liquidTabs.invalidate();

        // 页面里的玻璃按钮/开关/滑块也统一跟随这套配置。
        if (fragmentContainer != null) {
            LiquidUi.applyAll(fragmentContainer);
        }
    }

    // ==================== 原 XML 导航栏点击 ====================
    private boolean onOldNavItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        int idx = -1;
        if (id == R.id.nav_home) idx = 0;
        else if (id == R.id.nav_daily) idx = 1;
        else if (id == R.id.nav_search) idx = 2;
        else if (id == R.id.nav_settings) idx = 3;

        if (idx >= 0) {
            final int targetIdx = idx;
            isShowingSettings = false;
            currentTabIndex = targetIdx;

            if (liquidTabs != null) {
                liquidTabs.setSelectedIndex(targetIdx, true);
            }

            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    navigateToTab(targetIdx);
                }
            }, 60);
        }
        return true;
    }

    // ==================== 切换 ====================
    private void navigateToTab(int index) {
        if (isSwitchingFragment) return;
        isSwitchingFragment = true;

        Fragment fragment = null;
        switch (index) {
            case 0: fragment = new HomeFragment(); break;
            case 1: fragment = new SearchFragment(); break;
            case 2: fragment = new DailySongsFragment(); break;
            case 3: fragment = new MineFragment(); break;     // 我的
        }
        if (fragment != null) {
            switchFragment(fragment);
        }
        currentTabIndex = index;

        new Handler(Looper.getMainLooper()).postDelayed(
                () -> isSwitchingFragment = false, 300);
    }

    /** 从探索页入口直接打开指定榜单，进入页面后才联网加载该榜歌曲。 */
    public void openToplist(long playlistId) {
        openToplist(playlistId, "");
    }

    /** 从探索页入口直接打开指定榜单，携带头部标题。 */
    public void openToplist(long playlistId, String title) {
        if (isSwitchingFragment) return;
        isSwitchingFragment = true;

        TopListFragment fragment = new TopListFragment();
        Bundle args = new Bundle();
        args.putLong(TopListFragment.ARG_PLAYLIST_ID, playlistId);
        args.putString(TopListFragment.ARG_TITLE, title == null ? "" : title);
        fragment.setArguments(args);
        switchFragment(fragment);

        currentTabIndex = 1;
        if (oldBottomNav != null) oldBottomNav.setSelectedItemId(R.id.nav_daily);

        new Handler(Looper.getMainLooper()).postDelayed(
                () -> isSwitchingFragment = false, 300);
    }

    /** 返回探索页。 */
    public void openExplore() {
        navigateToTab(1);
    }

    /** 打开歌手详情页（Cirro 风格头部 + 歌手网格）。 */
    public void openSingerDetail() {
        if (isSwitchingFragment) return;
        isSwitchingFragment = true;

        switchFragment(new SingerDetailFragment());
        currentTabIndex = 1;
        if (oldBottomNav != null) oldBottomNav.setSelectedItemId(R.id.nav_daily);

        new Handler(Looper.getMainLooper()).postDelayed(
                () -> isSwitchingFragment = false, 300);
    }

    /** 打开专辑详情页（复用 Cirro 大封面头部 + 曲目列表）。 */
    public void openAlbumDetail(long albumId, String title, String cover) {
        if (isSwitchingFragment) return;
        isSwitchingFragment = true;

        TopListFragment fragment = new TopListFragment();
        Bundle args = new Bundle();
        args.putLong(TopListFragment.ARG_PLAYLIST_ID, albumId);
        args.putString(TopListFragment.ARG_TITLE, title == null ? "" : title);
        args.putString(TopListFragment.ARG_KIND, TopListFragment.KIND_ALBUM);
        fragment.setArguments(args);
        switchFragment(fragment);

        currentTabIndex = 1;
        if (oldBottomNav != null) oldBottomNav.setSelectedItemId(R.id.nav_daily);

        new Handler(Looper.getMainLooper()).postDelayed(
                () -> isSwitchingFragment = false, 300);
    }

    /** 打开艺人详情页（Cirro 大背景头部 + 热门歌曲列表）。 */
    public void openArtistDetail(long artistId, String title, String cover) {
        if (isSwitchingFragment) return;
        isSwitchingFragment = true;

        ArtistDetailFragment fragment = new ArtistDetailFragment();
        Bundle args = new Bundle();
        args.putLong(ArtistDetailFragment.ARG_ARTIST_ID, artistId);
        args.putString(ArtistDetailFragment.ARG_TITLE, title == null ? "" : title);
        args.putString(ArtistDetailFragment.ARG_COVER, cover == null ? "" : cover);
        fragment.setArguments(args);
        switchFragment(fragment);

        currentTabIndex = 1;
        if (oldBottomNav != null) oldBottomNav.setSelectedItemId(R.id.nav_daily);

        new Handler(Looper.getMainLooper()).postDelayed(
                () -> isSwitchingFragment = false, 300);
    }

    /** 播放器回跳：根据 extra 打开对应专辑 / 艺人详情页。 */
    private void dispatchOpenIntent(Intent intent) {
        if (intent == null) return;
        cameFromPlayer = intent.getBooleanExtra("open_from_player", false);
        String playKey = intent.getStringExtra("play_song_key");
        if (playKey != null) fromPlayerSongKey = playKey;
        int playPos = intent.getIntExtra("play_position_ms", 0);
        if (playPos > 0) fromPlayerPositionMs = playPos;
        String kind = intent.getStringExtra("open_kind");
        if (kind == null) return;
        long id = intent.getLongExtra("open_id", -1);
        if (id < 0) return;
        String title = intent.getStringExtra("open_title");
        String cover = intent.getStringExtra("open_cover");
        if ("album".equals(kind)) {
            openAlbumDetail(id, title, cover);
        } else if ("artist".equals(kind)) {
            openArtistDetail(id, title, cover);
        }
    }

    /** 详情页统一返回：来自播放器则回播放页，否则回探索页。 */
    public void backFromDetail() {
        if (cameFromPlayer) {
            Intent intent = new Intent(this, Player2Activity.class);
            // 带上离开播放页时的歌曲与进度，保证从专辑返回后还是同一首歌、同一进度
            if (fromPlayerSongKey != null && !fromPlayerSongKey.isEmpty()) {
                intent.putExtra("song_key", fromPlayerSongKey);
            }
            if (fromPlayerPositionMs > 0) {
                intent.putExtra("play_position_ms", fromPlayerPositionMs);
            }
            intent.putExtra("restore_from_detail", true);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        } else {
            openExplore();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        dispatchOpenIntent(intent);
    }

    private int indexToNavId(int index) {
        switch (index) {
            case 0: return R.id.nav_home;
            case 1: return R.id.nav_daily;
            case 2: return R.id.nav_search;
            case 3: return R.id.nav_settings;
            default: return R.id.nav_home;
        }
    }

    // ==================== Fragment 事务 ====================
    private void switchFragment(@NonNull Fragment fragment) {
        currentFragment = fragment;
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commitAllowingStateLoss();

        if (fragmentContainer != null) {
            fragmentContainer.postDelayed(() -> {
                if (isFinishing() || isDestroyed()) return;
                fragmentContainer.setBackgroundColor(ThemeUtils.color(this, R.color.window_background));
                // 新 fragment 里的列表也要留出导航栏高度，这里重新应用一次
                applyGlassBottomInset(fragmentContainer, glassBottomInsetPx());
                LiquidUi.upgradeButtons(fragmentContainer);

                if (liquidTabs != null && liquidTabs.getVisibility() == View.VISIBLE) {
                    liquidTabs.postInvalidateDelayed(50);
                }
            }, 100);
        }
    }

    // ==================== 供 MineFragment 调用 ====================
    /** 供 MineFragment 调用：打开设置页（隐藏页，不改变导航栏选中态） */
    public void openSettingsFragment() {
        if (isSwitchingFragment) return;
        isSwitchingFragment = true;
        isShowingSettings = true;

        switchFragment(new SettingsFragment());

        new Handler(Looper.getMainLooper()).postDelayed(
                () -> isSwitchingFragment = false, 300);
    }

    /** 分类歌曲推荐 */
    public void showCategoryRecommend() {
        String[] mainCategories = CATEGORIES_MAP.keySet().toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("选择分类")
                .setItems(mainCategories, (dialog, which) -> {
                    String selectedMain = mainCategories[which];
                    String[] subCategories = CATEGORIES_MAP.get(selectedMain);
                    showSubCategoryDialogInternal(selectedMain, subCategories);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showSubCategoryDialogInternal(String mainCategory, String[] subCategories) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(mainCategory)
                .setItems(subCategories, (dialog, which) -> {
                    String selectedCategory = subCategories[which];
                    fetchPlaylistByCategory(selectedCategory);
                })
                .setNegativeButton("返回", null)
                .show();
    }

    private void fetchPlaylistByCategory(String category) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                String encoded = URLEncoder.encode(category, "UTF-8");
                String urlStr = "https://music.163.com/api/playlist/list?cat=" + encoded
                        + "&order=hot&offset=0&total=true&limit=30";
                URL url = new URL(urlStr);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);

                int code = conn.getResponseCode();
                if (code != 200) {
                    runOnUiThread(() -> Toast.makeText(HomeActivity.this,
                            "错误码：" + code, Toast.LENGTH_LONG).show());
                    return;
                }

                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                String json = sb.toString();

                JSONObject root = new JSONObject(json);
                JSONArray playlists = root.getJSONArray("playlists");
                final List<PlaylistInfo> list = new ArrayList<>();
                for (int i = 0; i < playlists.length(); i++) {
                    JSONObject pl = playlists.getJSONObject(i);
                    long id = pl.getLong("id");
                    String name = pl.getString("name");
                    list.add(new PlaylistInfo(id, name));
                }
                runOnUiThread(() -> {
                    if (list.isEmpty()) {
                        Toast.makeText(this, "该分类暂无歌单", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    showPlaylistDialogInternal(list);
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "网络异常", Toast.LENGTH_SHORT).show());
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    private static class PlaylistInfo {
        long id;
        String name;
        PlaylistInfo(long id, String name) { this.id = id; this.name = name; }
    }

    private void showPlaylistDialogInternal(List<PlaylistInfo> playlists) {
        String[] items = new String[playlists.size()];
        for (int i = 0; i < playlists.size(); i++) {
            items[i] = playlists.get(i).name;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("分类歌曲")
                .setItems(items, (dialog, which) -> {
                    long playlistId = playlists.get(which).id;
                    fetchNeteasePlaylistDetail(playlistId);
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void fetchNeteasePlaylistDetail(long playlistId) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                URL url = new URL("https://music.163.com/api/playlist/detail?id=" + playlistId);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);

                int code = conn.getResponseCode();
                if (code != 200) {
                    runOnUiThread(() -> Toast.makeText(this, "错误码：" + code, Toast.LENGTH_LONG).show());
                    return;
                }

                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                String json = sb.toString();

                JSONObject root = new JSONObject(json);
                JSONObject result = root.getJSONObject("result");
                JSONArray tracks = result.getJSONArray("tracks");
                final List<OnlineSong> songs = new ArrayList<>();
                for (int i = 0; i < tracks.length(); i++) {
                    JSONObject track = tracks.getJSONObject(i);
                    String name = track.getString("name");
                    JSONArray artists = track.getJSONArray("artists");
                    String artist = artists.getJSONObject(0).getString("name");
                    long id = track.getLong("id");
                    songs.add(new OnlineSong(name, artist, id));
                }
                runOnUiThread(() -> {
                    if (songs.isEmpty()) {
                        Toast.makeText(this, "歌单为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    showSongListDialogInternal(songs);
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "网络异常", Toast.LENGTH_SHORT).show());
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    private static class OnlineSong {
        String name;
        String artist;
        long songId;
        OnlineSong(String name, String artist, long songId) {
            this.name = name;
            this.artist = artist;
            this.songId = songId;
        }
    }

    private void showSongListDialogInternal(List<OnlineSong> songs) {
        String[] items = new String[songs.size()];
        for (int i = 0; i < songs.size(); i++) {
            OnlineSong s = songs.get(i);
            items[i] = (i + 1) + ". " + s.name + " - " + s.artist;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("歌曲列表")
                .setItems(items, (dialog, which) -> {
                    OnlineSong selected = songs.get(which);
                    addOnlineSongInternal(selected);
                    Toast.makeText(this, "已添加：" + selected.name, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void addOnlineSongInternal(OnlineSong song) {
        String displayName = song.name + " - " + song.artist;
        String songId = String.valueOf(song.songId);
        String entry = displayName + "::" + songId;

        SharedPreferences onlinePrefs = getSharedPreferences("online_songs", MODE_PRIVATE);
        int count = onlinePrefs.getInt("online_count", 0);
        for (int i = 0; i < count; i++) {
            if (entry.equals(onlinePrefs.getString("online_" + i, ""))) {
                Toast.makeText(this, "歌曲已存在", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        onlinePrefs.edit()
                .putString("online_" + count, entry)
                .putInt("online_count", count + 1)
                .apply();
    }

    /** 删除歌曲对话框 */
    public void showDeleteSongs() {
        final SharedPreferences prefs = getSharedPreferences("app_settings", MODE_PRIVATE);
        final SharedPreferences onlinePrefs = getSharedPreferences("online_songs", MODE_PRIVATE);

        final List<SongItem> allItems = new ArrayList<>();

        Set<String> customSet = prefs.getStringSet("custom_songs", new HashSet<>());
        for (String entry : customSet) {
            String[] parts = entry.split("::", 2);
            if (parts.length == 2) {
                allItems.add(new SongItem(parts[0], "自定义", parts[1], null));
            }
        }

        final int onlineCount = onlinePrefs.getInt("online_count", 0);
        for (int i = 0; i < onlineCount; i++) {
            String value = onlinePrefs.getString("online_" + i, null);
            if (value != null) {
                String[] parts = value.split("::", 2);
                if (parts.length == 2) {
                    allItems.add(new SongItem(parts[0], "在线", null, parts[1]));
                }
            }
        }

        if (allItems.isEmpty()) {
            Toast.makeText(this, "没有可删除的歌曲", Toast.LENGTH_SHORT).show();
            return;
        }

        SharedPreferences likedPrefs = getSharedPreferences("liked_songs", MODE_PRIVATE);
        final Set<String> likedKeys = new HashSet<>(
                likedPrefs.getStringSet("liked", new HashSet<>()));

        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setPadding(16, 12, 16, 12);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        final EditText etSearch = new EditText(this);
        etSearch.setHint("搜索歌名");
        etSearch.setSingleLine(true);
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etSearch.setLayoutParams(etLp);
        topBar.addView(etSearch);

        final Spinner spinnerSort = new Spinner(this);
        String[] sorts = {"正常排列", "收藏优先", "中文优先", "英文优先", "歌手名A-Z"};
        ArrayAdapter<String> sortAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, sorts);
        sortAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerSort.setAdapter(sortAdapter);
        LinearLayout.LayoutParams spinLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spinLp.leftMargin = 8;
        spinnerSort.setLayoutParams(spinLp);
        topBar.addView(spinnerSort);

        rootLayout.addView(topBar);

        final CheckBox cbSelectAll = new CheckBox(this);
        cbSelectAll.setText("全选");
        rootLayout.addView(cbSelectAll);

        final LinearLayout listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        rootLayout.addView(listContainer);

        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(rootLayout);

        final List<CheckBox> checkBoxes = new ArrayList<>();

        final Runnable refreshList = new Runnable() {
            @Override
            public void run() {
                listContainer.removeAllViews();
                checkBoxes.clear();
                cbSelectAll.setChecked(false);

                String kw = etSearch.getText().toString().trim().toLowerCase(Locale.getDefault());
                int sortMode = spinnerSort.getSelectedItemPosition();

                List<SongItem> filtered = new ArrayList<>();
                for (SongItem item : allItems) {
                    if (kw.isEmpty() || item.name.toLowerCase(Locale.getDefault()).contains(kw)) {
                        filtered.add(item);
                    }
                }

                Collections.sort(filtered, (a, b) -> {
                    boolean la = likedKeys.contains(a.name + "::" + (a.customPath != null ? a.customPath : a.onlineId));
                    boolean lb = likedKeys.contains(b.name + "::" + (b.customPath != null ? b.customPath : b.onlineId));
                    switch (sortMode) {
                        case 1:
                            if (la && !lb) return -1;
                            if (!la && lb) return 1;
                            return 0;
                        case 2: {
                            boolean ca = containsChinese(a.name);
                            boolean cb = containsChinese(b.name);
                            if (ca && !cb) return -1;
                            if (!ca && cb) return 1;
                            return 0;
                        }
                        case 3: {
                            boolean ca = containsChinese(a.name);
                            boolean cb = containsChinese(b.name);
                            if (!ca && cb) return -1;
                            if (ca && !cb) return 1;
                            return 0;
                        }
                        case 4:
                            return extractArtist(a.name).compareToIgnoreCase(extractArtist(b.name));
                        default:
                            return 0;
                    }
                });

                if (filtered.isEmpty()) {
                    TextView tv = new TextView(HomeActivity.this);
                    tv.setText("没有匹配的歌曲");
                    tv.setPadding(8, 16, 8, 16);
                    listContainer.addView(tv);
                    return;
                }

                for (SongItem item : filtered) {
                    CheckBox cb = new CheckBox(HomeActivity.this);
                    String key = item.name + "::" + (item.customPath != null ? item.customPath : item.onlineId);
                    boolean liked = likedKeys.contains(key);
                    cb.setText((liked ? "★ " : "") + item.name + " (" + item.type + ")");
                    cb.setTag(item);
                    listContainer.addView(cb);
                    checkBoxes.add(cb);
                }
            }
        };

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshList.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        spinnerSort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                refreshList.run();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        cbSelectAll.setOnCheckedChangeListener((buttonView, isChecked) -> {
            for (CheckBox cb : checkBoxes) cb.setChecked(isChecked);
        });

        refreshList.run();

        new MaterialAlertDialogBuilder(this)
                .setTitle("选择要删除的歌曲")
                .setView(scrollView)
                .setPositiveButton("删除选中", (dialog, which) -> {
                    Set<String> selectedCustom = new HashSet<>();
                    Set<String> selectedOnline = new HashSet<>();
                    for (CheckBox cb : checkBoxes) {
                        if (cb.isChecked()) {
                            SongItem item = (SongItem) cb.getTag();
                            if ("自定义".equals(item.type)) {
                                selectedCustom.add(item.name + "::" + item.customPath);
                            } else if ("在线".equals(item.type)) {
                                selectedOnline.add(item.name + "::" + item.onlineId);
                            }
                        }
                    }

                    if (!selectedCustom.isEmpty()) {
                        Set<String> currentCustom = prefs.getStringSet("custom_songs", new HashSet<>());
                        Set<String> copy = new HashSet<>(currentCustom);
                        copy.removeAll(selectedCustom);
                        prefs.edit().putStringSet("custom_songs", copy).apply();
                    }

                    if (!selectedOnline.isEmpty()) {
                        Set<String> allOnlineSet = new HashSet<>();
                        for (int i = 0; i < onlineCount; i++) {
                            String val = onlinePrefs.getString("online_" + i, null);
                            if (val != null) allOnlineSet.add(val);
                        }
                        allOnlineSet.removeAll(selectedOnline);
                        SharedPreferences.Editor editor = onlinePrefs.edit().clear();
                        int newCount = 0;
                        for (String entry : allOnlineSet) {
                            editor.putString("online_" + newCount, entry);
                            newCount++;
                        }
                        editor.putInt("online_count", newCount);
                        editor.apply();
                    }

                    Toast.makeText(HomeActivity.this, "已删除选中歌曲", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private boolean containsChinese(String s) {
        if (s == null || s.isEmpty()) return false;
        return Pattern.compile("[\\u4e00-\\u9fa5]").matcher(s).find();
    }

    private String extractArtist(String name) {
        if (name == null) return "";
        int idx = name.indexOf(" - ");
        if (idx > 0) return name.substring(idx + 3).trim();
        return name;
    }

    private static class SongItem {
        String name;
        String type;
        String customPath;
        String onlineId;
        SongItem(String name, String type, String customPath, String onlineId) {
            this.name = name;
            this.type = type;
            this.customPath = customPath;
            this.onlineId = onlineId;
        }
    }

    // ==================== 返回键 ====================
    // 如果当前在 SettingsFragment（隐藏页），按返回键回到 MineFragment
    @Override
    public void onBackPressed() {
        if (isShowingSettings) {
            isShowingSettings = false;
            switchFragment(new MineFragment());
            // 同步导航栏选中态到"我的"
            currentTabIndex = 3;
            if (liquidTabs != null) {
                liquidTabs.setSelectedIndex(3, false);
            }
            return;
        }
        // 榜单 / 专辑 / 艺人详情页：系统返回回播放页（来自播放器）或探索页
        if (currentFragment instanceof TopListFragment
                || currentFragment instanceof SingerDetailFragment
                || currentFragment instanceof ArtistDetailFragment) {
            backFromDetail();
            return;
        }
        super.onBackPressed();
    }

    // ==================== 公告 ====================
    private void showAnnouncementIfNeeded() {
        // ★ 核心修改：删掉了判断版本号，使其每次打开都会弹出
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            LiquidDialogs.showFull(HomeActivity.this, ANNOUNCE_TITLE, ANNOUNCE_CONTENT,
                    null, "同志,我知道了",
                    () -> getSharedPreferences(ANNOUNCE_PREFS, Context.MODE_PRIVATE)
                            .edit().putInt(KEY_ANNOUNCE_VERSION, CURRENT_ANNOUNCE_VERSION).apply(),
                    null, false);
        }, 300);
    }

    // ==================== 辅助 ====================
    private float dp(float v) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    /** 是否开启液态玻璃导航栏（决定列表底部留多少空间）。 */
    private int glassBottomInsetPx() {
        boolean enabled = getSharedPreferences("liquid_glass_prefs", MODE_PRIVATE)
                .getBoolean("enabled", false);
        return enabled ? Math.round(dp(76)) : 0;
    }

    /** 给内部的列表/滚动容器加底部 padding，让内容能滚到玻璃导航栏下面。 */
    private void applyGlassBottomInset(View root, int px) {
        if (root == null) return;
        if (root instanceof androidx.recyclerview.widget.RecyclerView) {
            ((ViewGroup) root).setClipToPadding(false);
            root.setPadding(root.getPaddingLeft(), root.getPaddingTop(),
                    root.getPaddingRight(), px);
            return;
        }
        if (root instanceof ScrollView) {
            ScrollView sv = (ScrollView) root;
            sv.setClipToPadding(false);
            sv.setPadding(sv.getPaddingLeft(), sv.getPaddingTop(),
                    sv.getPaddingRight(), px);
            return;
        }
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                applyGlassBottomInset(g.getChildAt(i), px);
            }
        }
    }

    private void addSysTab(LiquidBottomTabs tabs, String title, int iconRes) {
        if (tabs == null) return;
        // 新组件直接支持资源 id（vector / png 均可），无需手动转 Bitmap。
        tabs.addTabResource(iconRes, title);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (liquidReceiver != null) {
            try { unregisterReceiver(liquidReceiver); } catch (Exception ignored) {}
            liquidReceiver = null;
        }
    }
}