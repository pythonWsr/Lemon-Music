package com.vkbivp;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MineFragment extends Fragment {

    private static final int REQUEST_CODE_OVERLAY = 200;
    private static final int REQUEST_CODE_PICK_SONG = 300;
    private static final int REQUEST_WRITE_STORAGE = 401;
    private static final int REQUEST_CODE_PICK_THEME = 402;

    private MaterialSwitch switchFloating;
    private MaterialCardView cardLogin;
    private TextView tvCardInfo;
    private TextView tvCardSub;
    private SharedPreferences prefs;
    private BroadcastReceiver themeReceiver;
    private BroadcastReceiver accountReceiver;
    private boolean isDarkMode = false;
    
    // 全景背景相关
    private PanoramaBackgroundView panoramaBg;

    // 听歌统计页面相关
    private boolean isShowingStatsPage = false;
    private View statsPageView = null;
    private TextView statsTvTime; 
    private TextView statsTvCount; 
    private BroadcastReceiver statsReceiver;
    private LinearLayout statsScrollContent;
    private ScrollView statsScrollView;
    private File statsFile;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_mine, container, false);

        prefs = requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE);
        // 初始化统计文件
        statsFile = new File(requireContext().getFilesDir(), "music_stats.json");
        
        int nightModeFlags = getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        isDarkMode = nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES;

        panoramaBg = view.findViewById(R.id.panorama_bg);
        switchFloating = view.findViewById(R.id.switch_floating);
        cardLogin = view.findViewById(R.id.card_login);
        tvCardInfo = view.findViewById(R.id.tv_card_info);
        tvCardSub = view.findViewById(R.id.tv_card_sub);
        MaterialCardView cardRecommend = view.findViewById(R.id.card_recommend);
        MaterialCardView cardCustomSong = view.findViewById(R.id.card_custom_song);
        MaterialCardView cardSettings = view.findViewById(R.id.card_settings);
        MaterialCardView cardTheme = view.findViewById(R.id.card_theme); 
        MaterialCardView cardListenStats = view.findViewById(R.id.card_listen_stats);
        loadPanoramaBackground();

        refreshAccountCard();
        cardLogin.setOnClickListener(v -> {
            if (NeteaseAccountManager.isLoggedIn(requireContext())) {
                NeteaseLoginDialog.showAccountMenu(requireActivity(), this::refreshAccountCard);
            } else {
                // 直接复用登录卡片作为网易云账号入口
                NeteaseLoginDialog.showLogin(requireActivity(), false, this::refreshAccountCard);
            }
        });
        cardLogin.setOnLongClickListener(v -> {
            openAppAccount();
            return true;
        });

        boolean floatingEnabled = prefs.getBoolean("floating_window", false);
        switchFloating.setChecked(floatingEnabled);
        switchFloating.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        && !Settings.canDrawOverlays(requireContext())) {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + requireContext().getPackageName()));
                    startActivityForResult(intent, REQUEST_CODE_OVERLAY);
                } else {
                    enableFloatingWindow(true);
                }
            } else {
                enableFloatingWindow(false);
            }
        });

        cardTheme.setOnClickListener(v -> showThemeSelectionDialog());
        cardListenStats.setOnClickListener(v -> showListeningStatsPage());

        cardRecommend.setOnClickListener(v -> {
            if (getActivity() instanceof HomeActivity) {
                ((HomeActivity) getActivity()).showCategoryRecommend();
            }
        });

        cardCustomSong.setOnClickListener(v -> {
            if (hasStoragePermission()) openFilePicker();
            else requestStoragePermission(REQUEST_WRITE_STORAGE);
        });

        cardSettings.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));

        themeReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                // 主题变化时的逻辑保留
            }
        };
        IntentFilter themeFilter = new IntentFilter("ACTION_UPDATE_THEME");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requireContext().registerReceiver(themeReceiver, themeFilter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            requireContext().registerReceiver(themeReceiver, themeFilter);
        }

        accountReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                refreshAccountCard();
            }
        };
        IntentFilter accountFilter = new IntentFilter(NeteaseAccountManager.ACTION_ACCOUNT_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requireContext().registerReceiver(accountReceiver, accountFilter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            requireContext().registerReceiver(accountReceiver, accountFilter);
        }

        // 只注册一次返回回调，避免每次 onResume 重复叠加
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (isShowingStatsPage) {
                            hideStatsPage();
                        } else {
                            setEnabled(false);
                            requireActivity().getOnBackPressedDispatcher().onBackPressed();
                        }
                    }
                });

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        // 登录状态可能在设置页 / 其他页面变化，回到本页时刷新卡片
        refreshAccountCard();
    }

    /** 刷新“我的”页面登录卡片：主标题显示网易云账号，副标题显示应用账号 / 操作提示。 */
    private void refreshAccountCard() {
        if (tvCardInfo == null || tvCardSub == null || getContext() == null) return;
        boolean netease = NeteaseAccountManager.isLoggedIn(requireContext());
        String nickname = NeteaseAccountManager.getNickname(requireContext());
        if (netease) {
            tvCardInfo.setText("网易云：" + (nickname.isEmpty() ? "已登录" : nickname));
            tvCardSub.setText("点击管理网易云账号 · 长按管理应用账号");
        } else {
            tvCardInfo.setText("网易云：未登录");
            SharedPreferences loginPrefs = requireContext()
                    .getSharedPreferences("login_data", Context.MODE_PRIVATE);
            String appUser = loginPrefs.getString("username", null);
            if (appUser != null && !appUser.isEmpty()) {
                tvCardSub.setText("应用账号：" + appUser + " · 点击登录网易云");
            } else {
                tvCardSub.setText("点击登录网易云 · 长按管理应用账号");
            }
        }
    }

    /** 保留原来的应用账号入口（卡片长按 / 网易云账号菜单里都能进入）。 */
    private void openAppAccount() {
        SharedPreferences loginPrefs = requireContext()
                .getSharedPreferences("login_data", Context.MODE_PRIVATE);
        String username = loginPrefs.getString("username", null);
        Intent intent = new Intent(requireContext(),
                username != null && !username.isEmpty()
                        ? ModifyAccountActivity.class : LoginRegisterActivity.class);
        startActivity(intent);
    }

    // ==================== 全景背景逻辑 ====================
    private void loadPanoramaBackground() {
        String customPath = prefs.getString("theme_bg_path", null);
        
        if (customPath != null) {
            File file = new File(customPath);
            if (file.exists()) {
                Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
                if (bmp != null) {
                    panoramaBg.setBitmap(bmp);
                    return;
                }
            }
        }

        new Thread(() -> {
            try {
                List<Bitmap> bitmaps = new ArrayList<>();
                String[] defaultImages = {
                        "panorama/1.jpg", "panorama/2.jpg", "panorama/3.jpg", 
                        "panorama/4.jpg", "panorama/5.jpg", "panorama/6.jpg"
                };
                for (String path : defaultImages) {
                    try {
                        InputStream is = requireContext().getAssets().open(path);
                        Bitmap bmp = BitmapFactory.decodeStream(is);
                        if (bmp != null) bitmaps.add(bmp);
                        is.close();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                if (bitmaps.isEmpty()) {
                    try {
                        InputStream is = requireContext().getAssets().open("default_bg.jpg");
                        bitmaps.add(BitmapFactory.decodeStream(is));
                        is.close();
                    } catch (Exception ignored) {}
                }

                if (!bitmaps.isEmpty() && getActivity() != null) {
                    requireActivity().runOnUiThread(() -> panoramaBg.setBitmaps(bitmaps));
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void showThemeSelectionDialog() {
        String[] options = {"从相册选择图片", "恢复默认全景图"};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("选择背景主题")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (hasStoragePermission()) {
                            openThemePicker();
                        } else {
                            requestStoragePermission(REQUEST_CODE_PICK_THEME);
                        }
                    } else {
                        prefs.edit().remove("theme_bg_path").apply();
                        loadPanoramaBackground();
                        Toast.makeText(requireContext(), "已恢复默认背景", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openThemePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_CODE_PICK_THEME);
    }

    // ==================== 听歌足迹页面 ====================
    private void showListeningStatsPage() {
        if (isShowingStatsPage) return;
        
        FrameLayout pageContainer = new FrameLayout(requireContext());
        pageContainer.setBackgroundColor(isDarkMode ? 0xFF121212 : 0xFFF5F5F5);
        pageContainer.setClickable(true); 

        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dpToPx(20), dpToPx(20), dpToPx(20), dpToPx(20));
        pageContainer.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 顶部导航栏
        LinearLayout topBar = new LinearLayout(requireContext());
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        
        TextView btnBack = new TextView(requireContext());
        btnBack.setText("< 返回");
        btnBack.setTextSize(16);
        btnBack.setTextColor(isDarkMode ? 0xFFD0BCFF : 0xFF6200EE);
        btnBack.setPadding(0, dpToPx(10), dpToPx(20), dpToPx(10));
        btnBack.setOnClickListener(v -> hideStatsPage());
        
        TextView tvTitle = new TextView(requireContext());
        tvTitle.setText("听歌足迹");
        tvTitle.setTextSize(20);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitle.setTextColor(isDarkMode ? 0xFFFFFFFF : 0xFF000000);
        
        topBar.addView(btnBack);
        topBar.addView(tvTitle);
        root.addView(topBar);

        View divider = new View(requireContext());
        divider.setBackgroundColor(isDarkMode ? 0x33FFFFFF : 0x33000000);
        root.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1)));

        // 滚动视图
        statsScrollView = new ScrollView(requireContext());
        statsScrollContent = new LinearLayout(requireContext());
        statsScrollContent.setOrientation(LinearLayout.VERTICAL);
        statsScrollContent.setPadding(0, dpToPx(24), 0, dpToPx(24));
        statsScrollView.addView(statsScrollContent);
        
        root.addView(statsScrollView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 初次从文件中读取并渲染
        reloadStatsFromFile();

        // 原生手势下拉刷新逻辑
        final float[] startY = {0};
        statsScrollView.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    startY[0] = event.getY();
                    break;
                case MotionEvent.ACTION_MOVE:
                    float deltaY = event.getY() - startY[0];
                    if (statsScrollView.getScrollY() == 0 && deltaY > 0) {
                        if (deltaY > dpToPx(200)) {
                            requireContext().sendBroadcast(new Intent("ACTION_FLUSH_STATS"));
                            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                                reloadStatsFromFile();
                                Toast.makeText(requireContext(), "数据已同步刷新", Toast.LENGTH_SHORT).show();
                            }, 300);
                            startY[0] = event.getY();
                        }
                    }
                    break;
            }
            return false;
        });

        ViewGroup decorView = (ViewGroup) requireActivity().getWindow().getDecorView();
        decorView.addView(pageContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        
        statsPageView = pageContainer;
        isShowingStatsPage = true;
        
        // 注册广播，接收实时更新
        if (statsReceiver == null) {
            statsReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if ("ACTION_UPDATE_STATS_JSON".equals(intent.getAction()) && isShowingStatsPage) {
                        String jsonStr = intent.getStringExtra("stats_json");
                        if (jsonStr != null) {
                            try {
                                renderStatsFromJson(new JSONObject(jsonStr));
                            } catch (Exception e) { e.printStackTrace(); }
                        }
                    }
                }
            };
            IntentFilter filter = new IntentFilter("ACTION_UPDATE_STATS_JSON");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requireContext().registerReceiver(statsReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                requireContext().registerReceiver(statsReceiver, filter);
            }
        }
    }

    private void hideStatsPage() {
        if (!isShowingStatsPage || statsPageView == null) return;
        ViewGroup decorView = (ViewGroup) requireActivity().getWindow().getDecorView();
        decorView.removeView(statsPageView);
        statsPageView = null;
        isShowingStatsPage = false;
        statsScrollView = null;
        statsScrollContent = null;
        statsTvTime = null;
        statsTvCount = null;
        
        if (statsReceiver != null) {
            try { requireContext().unregisterReceiver(statsReceiver); } catch (Exception ignored) {}
            statsReceiver = null;
        }
    }

    private void reloadStatsFromFile() {
        if (!statsFile.exists()) return;
        try (FileInputStream fis = new FileInputStream(statsFile);
             InputStreamReader isr = new InputStreamReader(fis, "UTF-8");
             BufferedReader reader = new BufferedReader(isr)) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            renderStatsFromJson(new JSONObject(sb.toString()));
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void renderStatsFromJson(JSONObject json) {
        if (statsScrollContent == null) return;

        long totalMs = json.optLong("totalDuration", 0);
        int totalCount = json.optInt("totalCount", 0);
        
        // ★ 实时刷新优化：如果界面已经创建过，只更新文字，不重建 UI，消除闪烁
        if (statsTvTime != null && statsTvCount != null) {
            statsTvTime.setText(formatStatsTime(totalMs));
            statsTvCount.setText("共播放 " + totalCount + " 次");
            return; 
        }

        JSONObject sourceObj = json.optJSONObject("source");
        int neteaseCount = sourceObj != null ? sourceObj.optInt("netease", 0) : 0;
        int kugouCount = sourceObj != null ? sourceObj.optInt("kugou", 0) : 0;
        int localCount = sourceObj != null ? sourceObj.optInt("local", 0) : 0;

        java.util.Map<String, Long> songDurationMap = new java.util.HashMap<>();
        java.util.Map<String, Integer> songCountMap = new java.util.HashMap<>();
        
        JSONObject songsObj = json.optJSONObject("songs");
        if (songsObj != null) {
            java.util.Iterator<String> keys = songsObj.keys();
            while (keys.hasNext()) {
                String name = keys.next();
                JSONObject sObj = songsObj.optJSONObject(name);
                if (sObj != null) {
                    songDurationMap.put(name, sObj.optLong("duration", 0));
                    songCountMap.put(name, sObj.optInt("count", 0));
                }
            }
        }

        List<String> allSongNames = new ArrayList<>(songDurationMap.keySet());
        allSongNames.sort((name1, name2) -> {
            long d1 = songDurationMap.getOrDefault(name1, 0L);
            long d2 = songDurationMap.getOrDefault(name2, 0L);
            return Long.compare(d2, d1); // 按时长降序
        });

        statsScrollContent.removeAllViews();

        // 5.1 核心数据大卡片
        MaterialCardView mainCard = new MaterialCardView(requireContext());
        mainCard.setRadius(dpToPx(16));
        mainCard.setCardBackgroundColor(isDarkMode ? 0xFF1E1E1E : 0xFFFFFFFF);
        mainCard.setCardElevation(dpToPx(4));
        
        LinearLayout mainCardContent = new LinearLayout(requireContext());
        mainCardContent.setOrientation(LinearLayout.VERTICAL);
        mainCardContent.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));
        mainCardContent.setGravity(Gravity.CENTER);
        
        statsTvTime = new TextView(requireContext());
        statsTvTime.setText(formatStatsTime(totalMs));
        statsTvTime.setTextSize(32);
        statsTvTime.setTypeface(null, android.graphics.Typeface.BOLD);
        statsTvTime.setTextColor(0xFF8B5CF6);
        
        TextView tvSub = new TextView(requireContext());
        tvSub.setText("累计听歌时长");
        tvSub.setTextSize(14);
        tvSub.setTextColor(isDarkMode ? 0xFFAAAAAA : 0xFF888888);
        tvSub.setPadding(0, dpToPx(8), 0, dpToPx(16));

        statsTvCount = new TextView(requireContext());
        statsTvCount.setText("共播放 " + totalCount + " 次");
        statsTvCount.setTextSize(14);
        statsTvCount.setTextColor(isDarkMode ? 0xFFFFFFFF : 0xFF333333);

        mainCardContent.addView(statsTvTime);
        mainCardContent.addView(tvSub);
        mainCardContent.addView(statsTvCount);
        mainCard.addView(mainCardContent);
        statsScrollContent.addView(mainCard);

        // 5.2 平台占比
        TextView tvPlatformTitle = new TextView(requireContext());
        tvPlatformTitle.setText("听歌来源占比");
        tvPlatformTitle.setTextSize(16);
        tvPlatformTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvPlatformTitle.setPadding(0, dpToPx(24), 0, dpToPx(12));
        tvPlatformTitle.setTextColor(isDarkMode ? 0xFFFFFFFF : 0xFF000000);
        statsScrollContent.addView(tvPlatformTitle);

        LinearLayout platformRow = new LinearLayout(requireContext());
        platformRow.setOrientation(LinearLayout.HORIZONTAL);
        platformRow.setWeightSum(3f);

        platformRow.addView(createPlatformCard("网易云", neteaseCount, 0xFFFF5252, isDarkMode));
        platformRow.addView(createPlatformCard("酷狗", kugouCount, 0xFF448AFF, isDarkMode));
        platformRow.addView(createPlatformCard("本地", localCount, 0xFF4CAF50, isDarkMode));
        statsScrollContent.addView(platformRow);

        // 5.3 最爱单曲 Top 3
        if (!allSongNames.isEmpty()) {
            TextView tvTopSongsTitle = new TextView(requireContext());
            tvTopSongsTitle.setText("最常听的歌曲");
            tvTopSongsTitle.setTextSize(16);
            tvTopSongsTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTopSongsTitle.setPadding(0, dpToPx(32), 0, dpToPx(12));
            tvTopSongsTitle.setTextColor(isDarkMode ? 0xFFFFFFFF : 0xFF000000);
            statsScrollContent.addView(tvTopSongsTitle);

            MaterialCardView topCard = new MaterialCardView(requireContext());
            topCard.setRadius(dpToPx(16));
            topCard.setCardBackgroundColor(isDarkMode ? 0xFF1E1E1E : 0xFFFFFFFF);
            LinearLayout topCardContent = new LinearLayout(requireContext());
            topCardContent.setOrientation(LinearLayout.VERTICAL);
            topCardContent.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16));

            int loopCount = Math.min(3, allSongNames.size());
            for (int i = 0; i < loopCount; i++) {
                String songName = allSongNames.get(i);
                int playCount = songCountMap.getOrDefault(songName, 0);
                long durationMs = songDurationMap.getOrDefault(songName, 0L);
                String songTimeStr = formatStatsTime(durationMs);
                
                LinearLayout itemRow = new LinearLayout(requireContext());
                itemRow.setOrientation(LinearLayout.HORIZONTAL);
                itemRow.setPadding(0, dpToPx(8), 0, dpToPx(8));
                itemRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView tvRank = new TextView(requireContext());
                tvRank.setText(String.valueOf(i + 1));
                tvRank.setTextSize(16);
                tvRank.setTypeface(null, android.graphics.Typeface.BOLD);
                if (i == 0) tvRank.setTextColor(0xFFFFD700); // 金
                else if (i == 1) tvRank.setTextColor(0xFFC0C0C0); // 银
                else tvRank.setTextColor(0xFFCD7F32); // 铜
                tvRank.setPadding(dpToPx(8), 0, dpToPx(16), 0);

                LinearLayout songInfoCol = new LinearLayout(requireContext());
                songInfoCol.setOrientation(LinearLayout.VERTICAL);
                songInfoCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView tvSongName = new TextView(requireContext());
                tvSongName.setText(songName);
                tvSongName.setTextSize(14);
                tvSongName.setTextColor(isDarkMode ? 0xFFFFFFFF : 0xFF333333);
                tvSongName.setSingleLine(true);
                tvSongName.setEllipsize(android.text.TextUtils.TruncateAt.END);
                
                TextView tvPlayCount = new TextView(requireContext());
                tvPlayCount.setText("听了 " + songTimeStr + " · " + playCount + " 次");
                tvPlayCount.setTextSize(12);
                tvPlayCount.setTextColor(isDarkMode ? 0xFFAAAAAA : 0xFF888888);
                tvPlayCount.setPadding(0, dpToPx(4), 0, 0);

                songInfoCol.addView(tvSongName);
                songInfoCol.addView(tvPlayCount);

                itemRow.addView(tvRank);
                itemRow.addView(songInfoCol);
                topCardContent.addView(itemRow);

                if (i < loopCount - 1) {
                    View itemDivider = new View(requireContext());
                    itemDivider.setBackgroundColor(isDarkMode ? 0x1AFFFFFF : 0x1A000000);
                    topCardContent.addView(itemDivider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1)));
                }
            }
            topCard.addView(topCardContent);
            statsScrollContent.addView(topCard);
        }

        // 5.4 折线图
        TextView tvChartTitle = new TextView(requireContext());
        tvChartTitle.setText("最近 7 天听歌趋势 (分钟)");
        tvChartTitle.setTextSize(16);
        tvChartTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvChartTitle.setPadding(0, dpToPx(32), 0, dpToPx(12));
        tvChartTitle.setTextColor(isDarkMode ? 0xFFFFFFFF : 0xFF000000);
        statsScrollContent.addView(tvChartTitle);

        LineChartView chartView = new LineChartView(requireContext(), json);
        LinearLayout.LayoutParams chartLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(220));
        statsScrollContent.addView(chartView, chartLp);
    }

    private View createPlatformCard(String name, int count, int color, boolean dark) {
        MaterialCardView card = new MaterialCardView(requireContext());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dpToPx(4), 0, dpToPx(4), 0);
        card.setLayoutParams(lp);
        card.setRadius(dpToPx(12));
        card.setCardBackgroundColor(dark ? 0xFF1E1E1E : 0xFFFFFFFF);

        LinearLayout content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(12), dpToPx(16), dpToPx(12), dpToPx(16));
        content.setGravity(Gravity.CENTER);

        View dot = new View(requireContext());
        android.graphics.drawable.GradientDrawable dotBg = new android.graphics.drawable.GradientDrawable();
        dotBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dotBg.setColor(color);
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dpToPx(8), dpToPx(8));
        dotLp.bottomMargin = dpToPx(8);
        content.addView(dot, dotLp);

        TextView tvName = new TextView(requireContext());
        tvName.setText(name);
        tvName.setTextSize(12);
        tvName.setTextColor(dark ? 0xFFAAAAAA : 0xFF666666);
        
        TextView tvCount = new TextView(requireContext());
        tvCount.setText(count + " 次");
        tvCount.setTextSize(16);
        tvCount.setTypeface(null, android.graphics.Typeface.BOLD);
        tvCount.setTextColor(dark ? 0xFFFFFFFF : 0xFF333333);
        tvCount.setPadding(0, dpToPx(4), 0, 0);

        content.addView(tvName);
        content.addView(tvCount);
        card.addView(content);
        return card;
    }

    private String formatStatsTime(long ms) {
        if (ms <= 0) return "0 秒";
        long totalSeconds = ms / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        if (hours > 0) {
            return hours + " 小时 " + minutes + " 分 " + seconds + " 秒";
        } else if (minutes > 0) {
            return minutes + " 分 " + seconds + " 秒";
        } else {
            return seconds + " 秒";
        }
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }

    // ==================== 自定义折线图 ====================
    private class LineChartView extends View {
        private Paint linePaint, pointPaint, textPaint, axisPaint, fillPaint;
        private List<Float> values = new ArrayList<>();
        private List<String> labels = new ArrayList<>();
        private float maxValue = 1f;

        public LineChartView(Context context, JSONObject json) {
            super(context);
            initPaints();
            loadData(json);
        }

        private void initPaints() {
            int textColor = isDarkMode ? 0xFFAAAAAA : 0xFF888888;
            int mainColor = 0xFF8B5CF6;

            linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            linePaint.setColor(mainColor);
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(dpToPx(3));

            pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            pointPaint.setColor(mainColor);
            pointPaint.setStyle(Paint.Style.FILL);

            fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            fillPaint.setColor(mainColor);
            fillPaint.setAlpha(50); 

            textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setColor(textColor);
            textPaint.setTextSize(dpToPx(10));
            textPaint.setTextAlign(Paint.Align.CENTER);

            axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            axisPaint.setColor(isDarkMode ? 0x33FFFFFF : 0x22000000);
            axisPaint.setStrokeWidth(dpToPx(1));
        }

        private void loadData(JSONObject json) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            SimpleDateFormat labelSdf = new SimpleDateFormat("MM/dd", Locale.getDefault());
            Calendar cal = Calendar.getInstance();
            
            maxValue = 1f;
            JSONObject dailyObj = json.optJSONObject("daily");

            for (int i = 6; i >= 0; i--) {
                cal.setTime(new java.util.Date());
                cal.add(Calendar.DAY_OF_YEAR, -i);
                String date = sdf.format(cal.getTime());
                long ms = (dailyObj != null) ? dailyObj.optLong(date, 0) : 0;
                float minutes = ms / 1000f / 60f;
                values.add(minutes);
                labels.add(labelSdf.format(cal.getTime()));
                if (minutes > maxValue) maxValue = minutes;
            }
            if (maxValue < 10f) maxValue = 10f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (values.isEmpty()) return;

            int width = getWidth();
            int height = getHeight();
            int paddingLeft = (int) dpToPx(30);
            int paddingBottom = (int) dpToPx(30);
            int paddingTop = (int) dpToPx(20);

            float drawWidth = width - paddingLeft - dpToPx(10);
            float drawHeight = height - paddingTop - paddingBottom;

            float stepY = drawHeight / 3;
            for (int i = 0; i <= 3; i++) {
                float y = paddingTop + stepY * i;
                canvas.drawLine(paddingLeft, y, width - dpToPx(10), y, axisPaint);
                String valStr = String.valueOf((int)(maxValue * (3 - i) / 3));
                canvas.drawText(valStr, paddingLeft - dpToPx(10), y + dpToPx(4), textPaint);
            }

            Path path = new Path();
            Path fillPath = new Path();
            float stepX = drawWidth / (values.size() - 1);

            for (int i = 0; i < values.size(); i++) {
                float x = paddingLeft + i * stepX;
                float y = paddingTop + drawHeight - (values.get(i) / maxValue * drawHeight);

                if (i == 0) {
                    path.moveTo(x, y);
                    fillPath.moveTo(x, paddingTop + drawHeight);
                    fillPath.lineTo(x, y);
                } else {
                    path.lineTo(x, y);
                    fillPath.lineTo(x, y);
                }

                canvas.drawCircle(x, y, dpToPx(4), pointPaint);
                canvas.drawText(labels.get(i), x, height - dpToPx(5), textPaint);
            }
            fillPath.lineTo(paddingLeft + drawWidth, paddingTop + drawHeight);
            fillPath.close();

            canvas.drawPath(fillPath, fillPaint);
            canvas.drawPath(path, linePaint);
        }
    }

    // ==================== 存储与权限 ====================
    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(requireContext(),
                    Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED;
        } else {
            return ContextCompat.checkSelfPermission(requireContext(),
                    Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void requestStoragePermission(int requestCode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_AUDIO}, requestCode);
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, requestCode);
        }
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        startActivityForResult(intent, REQUEST_CODE_PICK_SONG);
    }

    private void enableFloatingWindow(boolean enable) {
        prefs.edit().putBoolean("floating_window", enable).apply();
        if (enable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    && !Settings.canDrawOverlays(requireContext())) {
                Toast.makeText(requireContext(), "需要悬浮窗权限才能开启", Toast.LENGTH_SHORT).show();
                switchFloating.setChecked(false);
                return;
            }
            try {
                Intent serviceIntent = new Intent(requireContext(), FloatingMusicService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    requireContext().startForegroundService(serviceIntent);
                } else {
                    requireContext().startService(serviceIntent);
                }
                Toast.makeText(requireContext(), "悬浮窗已开启", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                e.printStackTrace();
                Toast.makeText(requireContext(), "悬浮窗启动失败", Toast.LENGTH_SHORT).show();
                switchFloating.setChecked(false);
            }
        } else {
            try {
                requireContext().stopService(new Intent(requireContext(), FloatingMusicService.class));
            } catch (Exception ignored) {}
            Toast.makeText(requireContext(), "悬浮窗已关闭", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CODE_OVERLAY) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    && Settings.canDrawOverlays(requireContext())) {
                enableFloatingWindow(true);
                switchFloating.setChecked(true);
            } else {
                switchFloating.setChecked(false);
                Toast.makeText(requireContext(), "需要悬浮窗权限才能开启", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQUEST_CODE_PICK_SONG
                && resultCode == android.app.Activity.RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                String displayName = getFileNameFromUri(uri);
                if (displayName == null) displayName = "custom_" + System.currentTimeMillis() + ".mp3";
                File destDir = new File(Environment.getExternalStorageDirectory(), "自定义歌曲");
                if (!destDir.exists()) destDir.mkdirs();
                File destFile = new File(destDir, displayName);
                if (copyFileFromUri(uri, destFile)) {
                    saveCustomSongRecord(displayName, destFile.getAbsolutePath());
                    Toast.makeText(requireContext(), "已添加: " + displayName, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(), "复制文件失败", Toast.LENGTH_SHORT).show();
                }
            }
        } else if (requestCode == REQUEST_CODE_PICK_THEME 
                && resultCode == android.app.Activity.RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                File destFile = new File(requireContext().getFilesDir(), "custom_theme_bg.jpg");
                if (copyFileFromUri(uri, destFile)) {
                    prefs.edit().putString("theme_bg_path", destFile.getAbsolutePath()).apply();
                    loadPanoramaBackground();
                    Toast.makeText(requireContext(), "背景已更新", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(), "图片保存失败", Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (requestCode == REQUEST_WRITE_STORAGE) {
                openFilePicker();
            } else if (requestCode == REQUEST_CODE_PICK_THEME) {
                openThemePicker();
            }
        } else {
            Toast.makeText(requireContext(), "需要权限才能执行操作", Toast.LENGTH_SHORT).show();
        }
    }

    private String getFileNameFromUri(Uri uri) {
        String name = null;
        Cursor cursor = requireContext().getContentResolver().query(uri, null, null, null, null);
        if (cursor != null && cursor.moveToFirst()) {
            int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
            if (nameIndex >= 0) name = cursor.getString(nameIndex);
            cursor.close();
        }
        return name;
    }

    private boolean copyFileFromUri(Uri uri, File destFile) {
        try (InputStream in = requireContext().getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(destFile)) {
            byte[] buffer = new byte[1024];
            int len;
            while ((len = in.read(buffer)) > 0) out.write(buffer, 0, len);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private void saveCustomSongRecord(String displayName, String filePath) {
        Set<String> customSet = prefs.getStringSet("custom_songs", new HashSet<>());
        Set<String> updated = new HashSet<>(customSet);
        updated.add(displayName + "::" + filePath);
        prefs.edit().putStringSet("custom_songs", updated).apply();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (themeReceiver != null) {
            try { requireContext().unregisterReceiver(themeReceiver); } catch (Exception ignored) {}
            themeReceiver = null;
        }
        if (accountReceiver != null) {
            try { requireContext().unregisterReceiver(accountReceiver); } catch (Exception ignored) {}
            accountReceiver = null;
        }
        if (panoramaBg != null) {
            panoramaBg.stopScroll();
        }
        hideStatsPage();
    }
}