package com.vkbivp;

import android.Manifest;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.audiofx.Visualizer;
import android.media.session.MediaSession;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.RelativeLayout;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.palette.graphics.Palette;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import com.liquidglass.java.miba.LiquidSlider;
import com.liquidglass.java.miba.LiquidToggle;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Player2Activity extends AppCompatActivity {

    private static MediaPlayer mediaPlayer;
    private static MediaPlayer mvPlayer;
    /** 进程内真实正在播放/暂停的歌曲 key（Activity 重建后据此恢复同一首歌）。 */
    private static String sPlayingSongKey = null;
    /** 进程内真实在播歌曲对象。列表被重新加载 / 搜索结果不在库内时也能精确还原。 */
    private static Song sPlayingSong = null;
    private Dialog mvDialog;

    private List<Song> songList = new ArrayList<>();
    private List<String> customOrderList = new ArrayList<>(); 
    private int currentIndex = 0;
    private float currentSpeed = 1.0f;
    private LyricHighlightView tvLyricCurrent;
    private ImageView imgAlbumCover;
    private List<LyricLoader.LyricLine> timedLyrics = new ArrayList<>();
    // 删掉这行
// private SharedPreferences statsPrefs; 
    private int repeatMode = 1; 
    // ★ 新增：统计数据、翻译控件及数据
    private TextView tvStats;
    private TextView tvLyricTranslation;
    private TextView btnTranslateLyric;
    private Map<Long, String> translationMap = new HashMap<>();
    private boolean isTranslationEnabled = true;
    private boolean hasTranslation = false;

    private SharedPreferences playbackPrefs;
    private android.widget.SeekBar normalProgressBar; // ★ 新增：原生进度条
    private SharedPreferences customOrderPrefs; 
    private ImageView ivDownload;

    private TextView tvSongTitle, tvArtist, tvLyrics, tvComposer;
    private TextView tvDuration, tvCurrentTime, tvSpeed;
    private LiquidSlider slider;
    private float sliderRangeEnd = -1f;

    private ImageView btnPlayPause;
    // ★ 听歌统计（文件存储）
    private long memTotalDuration = 0;
    private int memTotalCount = 0;
    private int memNeteaseCount = 0;
    private int memKugouCount = 0;
    private int memLocalCount = 0;
    private java.util.Map<String, Long> memSongDurations = new java.util.HashMap<>();
    private java.util.Map<String, Integer> memSongCounts = new java.util.HashMap<>();
    private java.util.Map<String, Long> memDailyDurations = new java.util.HashMap<>();
    private java.io.File statsFile;
    private java.text.SimpleDateFormat statsDateFormat = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
    private long tickStartTime = 0;
    private long pendingDurationMs = 0;
    private ImageButton btnSearch;
    private ImageButton btnPrev; 
    private LyricsGLView lyricsGLView;
    private Dialog lyric3DDialog;
    private ImageButton btnNext; 
    private ImageView btnLike, btnShare, btnMore, btnComment;
    // ★ 双视图（封面 / 歌词）与迷你条
    private View coverPanel, lyricPanel;
    private ImageView imgMiniCover, ivLikeMini, ivMoreMini;
    private TextView tvMiniTitle, tvMiniArtist, tvLyricPrev, tvLyricNext;
    private ImageView btnToggleView, btnSettings, btnPlaceholder;
    private boolean showingLyric = false;

    // ★ 莫奈取色：从专辑封面动态提取配色（背景渐变 / 按钮底色 / 强调色）
    private View rootPlayer;
    private int dynDark = 0xFF4B3E38;   // 背景深色端 / 大播放键底色
    private int dynMid = 0xFF7E675C;    // 背景中段
    private int dynLight = 0xFFD9C5B9;  // 背景浅色端
    private int dynButton = 0xFFF3DDD4; // 裸色圆按钮底色
    private int dynOnButton = 0xFF5A443B; // 按钮图标 / 标题深色
    private int dynSheetBg = 0xFFF7EDE7;  // 底部弹窗底色（莫奈派生浅色）
    private Runnable sleepTimerRunnable;
    private Song currentSong;
    private ImageButton btnBack;
    private MediaSession mediaSession;
    private NotificationManager notificationManager;
    private static final String CHANNEL_ID = "player_channel";
    private static final int NOTIFICATION_ID = 1;

    private BroadcastReceiver floatingReceiver, selectSongReceiver, seekReceiver, floatingSearchReceiver;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable progressRunnable;
    private RecyclerView rvLyrics;
    private RecyclerView rvPlayerLyrics;
    private PlayerLyricAdapter playerLyricAdapter;
    private int currentLyricPos = -1;
    private int lastScrolledLyricIdx = -1;
    private int pendingSeekLyricIdx = -1;
    private long pendingSeekUntil = 0;
    private androidx.cardview.widget.CardView cardSongInfo;
    private Visualizer visualizer;
    private VisualizerView visualizerView;
    private Dialog visualizerDialog;
    private LyricAdapter lyricAdapter;

    // 黑胶唱片
    private com.vkbivp.VinylDiscView vinylDisc;
    private boolean vinylEnabled = true;
    private android.graphics.Bitmap currentCoverBitmap;
    private String vinylTextureFile;

    private static final int REQUEST_CODE_OVERLAY = 200;
    private static final int REQUEST_RECORD_AUDIO = 500;

    private Set<String> likedSongs = new HashSet<>();
    private SharedPreferences likedPrefs;

    private final List<TextView> fullLyricLineViews = new ArrayList<>();
    private Dialog fullLyricDialog;
    private ScrollView fullLyricScrollView;
    private int fullLyricCurrentHighlightIndex = -1;
    private ImageView btnMoreInCircle;
    private SharedPreferences appSettingsPrefs;
     // ★ 控制UI刷新广播的频率
    private long lastStatsBroadcastTime = 0;
    private int lastPositionForStats = 0; // ★ 新增：用于记录上一次的播放位置来计算时长
    private long lastProgressSaveTime = 0;

    private boolean isForeground = true;
    private boolean isBackToHome = false;

    // ★ 核心优化：使用线程池管理网络请求，防止线程爆炸导致 OOM
    private final ExecutorService executor = Executors.newFixedThreadPool(3);

    // MDX-Net 人声分离很吃 CPU，单独一条串行队列，避免堵塞歌词/封面请求
    private static final ExecutorService vocalExecutor = Executors.newSingleThreadExecutor();
    private static final Map<String, float[]> vocalEnvelopeCache = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile boolean vocalCalibrationRunning = false;
    private static volatile String vocalCalibrationSongKey = null;
    private static volatile String vocalCalibrationDoneKey = null;

    // ★ 3D歌词专用的频谱分析器
    private Visualizer glVisualizer;
    private float smoothedBass = 0f;
    private float smoothedTreble = 0f;

    // ★ 记录上一次有效的播放进度
    private int lastPlayedMs = 0; 

    private final BroadcastReceiver liquidSliderReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if ("ACTION_UPDATE_LIQUID_SLIDER".equals(intent.getAction())) {
                if (slider != null) {
                    applyLiquidSliderSettings();
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player2);

        // 暖棕渐变背景：状态栏透明并融入背景，使用白色状态栏图标
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(0xFF4B3E38);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            int flags = getWindow().getDecorView().getSystemUiVisibility();
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }

        appSettingsPrefs = getSharedPreferences("app_settings", MODE_PRIVATE);
        customOrderPrefs = getSharedPreferences("custom_order", MODE_PRIVATE);
        appSettingsPrefs = getSharedPreferences("app_settings", MODE_PRIVATE);
        vinylEnabled = appSettingsPrefs.getBoolean("enable_vinyl", true);
        // ★ 初始化听歌统计
        //statsPrefs = getSharedPreferences("music_stats", MODE_PRIVATE);
        statsFile = new java.io.File(getFilesDir(), "music_stats.json");
        loadStatsFromFile();

        View bottomNav = findViewById(R.id.bottom_navigation);
        if (bottomNav != null) bottomNav.setVisibility(View.GONE);

        rootPlayer = findViewById(R.id.root_player);

        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO);
        }

        createNotificationChannel();
        loadAllSongs();
        likedPrefs = getSharedPreferences("liked_songs", MODE_PRIVATE);
        likedSongs = new HashSet<>(likedPrefs.getStringSet("liked", new HashSet<>()));

        tvSongTitle = findViewById(R.id.tv_song_title);
        ivDownload = findViewById(R.id.iv_download);
        tvArtist = findViewById(R.id.tv_artist);
        tvDuration = findViewById(R.id.tv_duration);
        tvCurrentTime = findViewById(R.id.tv_current_time);
        tvSpeed = findViewById(R.id.tv_speed);
        tvLyricTranslation = findViewById(R.id.tv_lyric_translation);
        imgAlbumCover = findViewById(R.id.img_album_cover);
        lyricAdapter = new LyricAdapter(new ArrayList<>());

        // 主界面可滚动歌词列表
        rvPlayerLyrics = findViewById(R.id.rv_player_lyrics);
        playerLyricAdapter = new PlayerLyricAdapter(timedLyrics);
        if (rvPlayerLyrics != null) {
            rvPlayerLyrics.setLayoutManager(new LinearLayoutManager(this));
            rvPlayerLyrics.setAdapter(playerLyricAdapter);
        }
        vinylDisc = findViewById(R.id.vinyl_disc);
        if (vinylDisc != null) vinylDisc.setOnClickListener(v -> toggleCoverLyric());
        cardSongInfo = findViewById(R.id.card_song_info);
        applyVinylVisibility();
        tvComposer = findViewById(R.id.tv_composer);
        slider = findViewById(R.id.slider);
        btnPlayPause = findViewById(R.id.btn_play_pause);
        btnSearch = findViewById(R.id.btn_search);
        btnPrev = findViewById(R.id.btn_prev);
        btnNext = findViewById(R.id.btn_next);
        btnLike = findViewById(R.id.iv_like);
        btnShare = findViewById(R.id.iv_share);
        btnBack = findViewById(R.id.btn_back);
        btnMore = findViewById(R.id.iv_more);
        btnComment = findViewById(R.id.iv_comment);

        // ★ 双视图与迷你条控件
        coverPanel = findViewById(R.id.cover_panel);
        lyricPanel = findViewById(R.id.lyric_panel);
        imgMiniCover = findViewById(R.id.img_mini_cover);
        ivLikeMini = findViewById(R.id.iv_like_mini);
        ivMoreMini = findViewById(R.id.iv_more_mini);
        tvMiniTitle = findViewById(R.id.tv_mini_title);
        tvMiniArtist = findViewById(R.id.tv_mini_artist);
        btnToggleView = findViewById(R.id.btn_toggle_view);
        btnSettings = findViewById(R.id.btn_settings);
        btnPlaceholder = findViewById(R.id.btn_placeholder);

        applyAppFont();
        setupLiquidGlassUi();
        setupExtraUi();

        playbackPrefs = getSharedPreferences("playback_progress", MODE_PRIVATE);
        boolean saveProgress = appSettingsPrefs.getBoolean("save_progress", true);

        String songKey = getIntent().getStringExtra("song_key");
        int intentPosition = getIntent().getIntExtra("play_position_ms", -1);
        boolean restoreFromDetail = getIntent().getBooleanExtra("restore_from_detail", false);

        // 从专辑 / 艺人详情返回时，进程内真实在播的歌曲才是唯一可信来源。
        // 详情页停留期间可能通过通知栏、悬浮窗切过歌，Intent 里的 key 可能已经过期。
        if (restoreFromDetail && mediaPlayer != null && sPlayingSongKey != null) {
            songKey = sPlayingSongKey;
        } else if (songKey == null && mediaPlayer != null && sPlayingSongKey != null) {
            // 普通启动没有指定歌曲时，也优先接管当前真实在播歌曲
            songKey = sPlayingSongKey;
        }
        if (songKey == null && saveProgress) {
            songKey = playbackPrefs.getString("last_song_key", null);
        }

        int targetIdx = -1;
        if (songKey != null && !songList.isEmpty()) {
            for (int i = 0; i < songList.size(); i++) {
                if (songKey.equals(songList.get(i).getUniqueKey())) {
                    targetIdx = i;
                    break;
                }
            }
        }
        // 从详情页返回且 key 不在当前列表里（例如播放来自搜索结果）：直接把真实在播歌曲补进列表
        if (targetIdx < 0 && restoreFromDetail && mediaPlayer != null && sPlayingSong != null) {
            targetIdx = ensureSongInList(sPlayingSong);
        }
        // 点歌进入但歌曲不在当前资料库（网易云搜索 / 临时结果）：按 key 还原，避免兜底成列表最后一首
        if (targetIdx < 0 && songKey != null) {
            Song fromKey = buildSongFromKey(songKey, getIntent().getStringExtra("song_name"));
            if (fromKey != null) targetIdx = ensureSongInList(fromKey);
        }
        // key 找不到时用上一次的索引兜底，避免直接跳到列表第一首
        if (targetIdx < 0 && saveProgress && !songList.isEmpty()) {
            int savedIndex = playbackPrefs.getInt("last_index", 0);
            targetIdx = Math.max(0, Math.min(savedIndex, songList.size() - 1));
        }
        if (targetIdx < 0) targetIdx = 0;
        currentIndex = targetIdx;

        int lastPos = 0;
        if (saveProgress && !songList.isEmpty()) {
            Song targetSong = songList.get(currentIndex);
            // ★ 核心修复：无论是从哪里进入，只要开启了保存，就去读取这首歌独立保存的进度
            lastPos = getSharedPreferences("playback_prefs", MODE_PRIVATE).getInt("last_position_" + targetSong.getName(), 0);

            // 兼容全局的进度备份
            if (lastPos == 0 && songKey != null && songKey.equals(playbackPrefs.getString("last_song_key", ""))) {
                lastPos = playbackPrefs.getInt("last_position", 0);
            }
        }
        if (intentPosition > 0) lastPos = intentPosition;
        lastPlayedMs = lastPos;
        if (!songList.isEmpty()) currentSong = songList.get(currentIndex);
        
        
        // 接收下拉刷新的强制存盘指令
        IntentFilter statsFlushFilter = new IntentFilter("ACTION_FLUSH_STATS");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          registerReceiver(statsFlushReceiver, statsFlushFilter, Context.RECEIVER_NOT_EXPORTED);
        } else {
          registerReceiver(statsFlushReceiver, statsFlushFilter);
        }

        currentSpeed = appSettingsPrefs.getFloat("playback_speed", 1.0f);
        if (tvSpeed != null) tvSpeed.setText(String.format(Locale.getDefault(), "%.1fx", currentSpeed));

        if (btnPlayPause != null) {
            btnPlayPause.setOnClickListener(v -> {
                if (mediaPlayer == null || !mediaPlayer.isPlaying()) {
                    if (mediaPlayer == null) {
                        playSong(currentIndex, lastPlayedMs);
                    } else {
                        mediaPlayer.start();
                        startSeekBarUpdate();
                        syncVinylSpin();
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        sendFloatingUpdate();
                    }
                } else {
                    pausePlayback();
                }
            });
        }

        if (btnPrev != null) btnPrev.setOnClickListener(v -> prevSong());
        if (btnNext != null) btnNext.setOnClickListener(v -> nextSong());
        if (btnSearch != null) btnSearch.setOnClickListener(v -> showSearchDialog());
        if (btnBack != null) btnBack.setOnClickListener(v -> showVisualizerDialog());
        if (btnLike != null) btnLike.setOnClickListener(v -> toggleLike());
        if (btnShare != null) btnShare.setOnClickListener(v -> showShareDialog());
        if (btnMore != null) btnMore.setOnClickListener(v -> showMoreBottomSheet());
        if (ivDownload != null) ivDownload.setOnClickListener(v -> showDownloadDialog());
        if (btnComment != null) btnComment.setOnClickListener(v -> showToast("评论区暂未开放"));

        // ★ 迷你条收藏 / 更多
        if (ivLikeMini != null) ivLikeMini.setOnClickListener(v -> toggleLike());
        if (ivMoreMini != null) ivMoreMini.setOnClickListener(v -> showMoreBottomSheet());

        // ★ 点击大封面同样切换 封面/歌词 视图
        if (imgAlbumCover != null) imgAlbumCover.setOnClickListener(v -> toggleCoverLyric());

        // ★ 底部：切换封面/歌词、占位、播放器设置
        if (btnToggleView != null) btnToggleView.setOnClickListener(v -> toggleCoverLyric());
        if (btnSettings != null) btnSettings.setOnClickListener(v -> showPlayerMoreMenu());
        if (btnPlaceholder != null) { /* 第二个按钮暂不接逻辑 */ }

        if (slider != null) {
            slider.setOnValueChangeListener((s, value) -> seekToScaledSeconds(value));
        }

        progressRunnable = new Runnable() {
    @Override
    public void run() {
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            int cur = mediaPlayer.getCurrentPosition();
            int dur = mediaPlayer.getDuration();

            if (dur > 0 && cur >= 0 && cur <= dur) {
                lastPlayedMs = cur; 

                // ★ 播放过程中每 5 秒落盘一次进度，异常退出 / 被系统杀死也不会丢
                long saveNow = System.currentTimeMillis();
                if (saveNow - lastProgressSaveTime >= 5000L) {
                    lastProgressSaveTime = saveNow;
                    savePlaybackState();
                }

                // ★ 内存累加，精准每秒发广播，每 10 秒存盘
                long now = System.currentTimeMillis();
                if (tickStartTime > 0) {
                    long delta = now - tickStartTime;
                    if (delta > 0 && delta < 5000) {
                        pendingDurationMs += delta;
                        if (now - lastStatsBroadcastTime >= 1000) {
                            lastStatsBroadcastTime = now;
                            Intent statsIntent = new Intent("ACTION_UPDATE_STATS_JSON");
                            statsIntent.putExtra("stats_json", buildStatsJsonString());
                            sendBroadcast(statsIntent);
                        }
                        if (pendingDurationMs >= 10000) {
                            String currentSongName = currentSong != null ? currentSong.getName() : "未知歌曲";
                            commitDurationToMemory(pendingDurationMs, currentSongName);
                            pendingDurationMs = 0;
                            saveStatsToFile();
                        }
                    }
                }
                tickStartTime = now;

                if (isForeground) {
                    float curScaled = cur / currentSpeed / 1000f;
                    float durScaled = dur / currentSpeed / 1000f;
                    boolean dragging = slider != null && slider.getPressProgress() > 0.01f;

                    // 1. 更新进度条与时间
                    if (slider != null && !dragging) {
                        if (Math.abs(durScaled - sliderRangeEnd) > 0.25f) {
                            slider.setValueRange(0f, Math.max(0.001f, durScaled), 0.001f);
                            sliderRangeEnd = durScaled;
                        }
                        slider.setValue(Math.min(curScaled, slider.getRangeEnd()));
                    }
                    
                    // ★ 同步原生进度条
                    if (normalProgressBar != null) {
                        if (Math.abs(durScaled - sliderRangeEnd) > 0.25f) {
                            sliderRangeEnd = durScaled;
                        }
                        if (durScaled > 0) {
                            int progress = (int) ((curScaled / durScaled) * 100);
                            normalProgressBar.setProgress(Math.min(100, Math.max(0, progress)));
                        }
                    }

                    if (tvDuration != null) tvDuration.setText(formatTime((int) durScaled));
                    if (tvCurrentTime != null) {
                        float shown = dragging ? slider.getAnimatedValue() : curScaled;
                        tvCurrentTime.setText(formatTime((int) shown));
                    }
                    syncMiniInfo();

                    // 2. 更新歌词与翻译
                    if (timedLyrics != null && !timedLyrics.isEmpty()) {
                        int index = getCurrentLyricIndex(cur);
                        // 跳转后短时间内 seek 位置可能尚未同步，若读到偏旧句位，暂以目标句为准，避免列表回滚下坠
                        if (pendingSeekLyricIdx >= 0 && android.os.SystemClock.elapsedRealtime() < pendingSeekUntil) {
                            index = pendingSeekLyricIdx;
                        }
                        if (index >= 0 && index < timedLyrics.size()) updatePlayerLyricList(index, cur);
                        if (index >= 0 && index < timedLyrics.size() && tvLyricCurrent != null) {
                            String lineText = timedLyrics.get(index).text;
                            tvLyricCurrent.setText(lineText);

                            // 上下句淡化显示
                            if (tvLyricPrev != null) {
                                tvLyricPrev.setText(index > 0 ? timedLyrics.get(index - 1).text : "");
                            }
                            if (tvLyricNext != null) {
                                tvLyricNext.setText(index + 1 < timedLyrics.size() ? timedLyrics.get(index + 1).text : "");
                            }

                            if (isTranslationEnabled && translationMap.containsKey(timedLyrics.get(index).time)) {
                                if (tvLyricTranslation != null) {
                                    tvLyricTranslation.setText(translationMap.get(timedLyrics.get(index).time));
                                    tvLyricTranslation.setVisibility(View.VISIBLE);
                                }
                            } else {
                                if (tvLyricTranslation != null) {
                                    tvLyricTranslation.setVisibility(View.GONE);
                                }
                            }
                            
                            long start = timedLyrics.get(index).time;
                            long end;
                            if (index + 1 < timedLyrics.size()) {
                                end = timedLyrics.get(index + 1).time;
                            } else {
                                end = start + 4000L;
                            }
                            long duration = Math.max(1L, end - start);
                            float progress = (cur - start) / (float) duration;
                            tvLyricCurrent.setProgress(progress);
                        }
                        updateFullLyricHighlightIfOpen(index);
                    }

                    if (lyricsGLView != null) {
                        lyricsGLView.updateTime(cur);
                    }
                }

                Intent progressIntent = new Intent("ACTION_UPDATE_PROGRESS");
                progressIntent.putExtra("current_position", cur);
                progressIntent.putExtra("duration", dur);
                sendBroadcast(progressIntent);
            }
        } else {
            tickStartTime = 0;
        }
        
        if (isForeground) {
            // 逐字歌词需要更细的时间粒度；80ms 一次，配合 LyricProgressView 的帧间外推
            handler.postDelayed(this, 80);
        } else {
            handler.postDelayed(this, 2000);
        }
    }
};

        registerFloatingReceivers();
        initMediaSession();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(liquidSliderReceiver, new IntentFilter("ACTION_UPDATE_LIQUID_SLIDER"), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(liquidSliderReceiver, new IntentFilter("ACTION_UPDATE_LIQUID_SLIDER"));
        }

        updateSongInfo();

        // ★ 关键：只有进程内媒体实例确实在播当前这首歌时才“接管”，否则重新播放目标歌曲
        boolean canAdopt = mediaPlayer != null && currentSong != null
                && sPlayingSongKey != null
                && sPlayingSongKey.equals(currentSong.getUniqueKey());
        if (canAdopt) {
            bindExistingPlayer();
        } else {
            playSong(currentIndex, lastPos);
        }
    }

    /** 用唯一 key 还原一个临时 Song，覆盖“搜索结果不在当前资料库”的情况。 */
    private Song buildSongFromKey(String key, String name) {
        if (key == null) return null;
        try {
            if (key.startsWith("online_")) {
                String id = key.substring("online_".length());
                if (id.isEmpty()) return null;
                String n = (name == null || name.isEmpty()) ? "在线歌曲" : name;
                return new Song(n, id, true, true);
            }
            if (key.startsWith("builtin_")) {
                String file = key.substring("builtin_".length());
                if (file.isEmpty()) return null;
                return new Song((name == null || name.isEmpty()) ? file : name, file);
            }
            if (key.startsWith("custom_")) {
                String path = key.substring("custom_".length());
                if (path.isEmpty()) return null;
                String n = (name == null || name.isEmpty())
                        ? new File(path).getName() : name;
                return new Song(n, path, true);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private int ensureSongInList(Song song) {
        if (song == null) return -1;
        if (songList == null) songList = new ArrayList<>();
        int idx = songList.indexOf(song);
        if (idx < 0) {
            songList.add(song);
            idx = songList.size() - 1;
        }
        return idx;
    }

    private Song findSongByKey(String key) {
        if (key == null || key.isEmpty() || songList == null) return null;
        for (Song s : songList) {
            if (key.equals(s.getUniqueKey())) return s;
        }
        return null;
    }

    /** 把播放器的完成 / 错误回调重新绑到当前 Activity，防止旧 Activity 的回调继续切歌。 */
    private void rebindPlayerCallbacks(final MediaPlayer mp, final Song song) {
        if (mp == null || song == null) return;
        mp.setOnCompletionListener(completed -> {
            if (completed != mediaPlayer || currentSong == null
                    || !song.getUniqueKey().equals(currentSong.getUniqueKey())) return;
            if (appSettingsPrefs.getBoolean("save_progress", true)) {
                getSharedPreferences("playback_prefs", MODE_PRIVATE).edit()
                        .remove("last_position_" + song.getName()).apply();
            }
            handleCompletion();
        });
        mp.setOnErrorListener((errored, what, extra) -> {
            if (errored != mediaPlayer) return true;
            runOnUiThread(() -> Toast.makeText(this, "播放失败，已停止", Toast.LENGTH_SHORT).show());
            releaseMediaPlayer();
            return true;
        });
        // Activity 重建时播放器可能还在 prepare：把 prepared 回调也接过来，避免旧页面起播
        mp.setOnPreparedListener(prepared -> {
            if (prepared != mediaPlayer || currentSong == null
                    || !song.getUniqueKey().equals(currentSong.getUniqueKey())) return;
            try {
                if (currentSpeed != 1.0f) {
                    PlaybackParams params = prepared.getPlaybackParams();
                    params.setSpeed(currentSpeed);
                    prepared.setPlaybackParams(params);
                }
            } catch (Exception ignored) {}
            try {
                if (!prepared.isPlaying()) prepared.start();
                if (lastPlayedMs > 0 && lastPlayedMs < prepared.getDuration()) {
                    prepared.seekTo(lastPlayedMs);
                }
            } catch (Exception ignored) {}
            if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
            startSeekBarUpdate();
            syncVinylSpin();
            sendFloatingUpdate();
            updateNotification();
        });
    }

    /** 当前句 / 封面 / 歌词全部按目标歌曲重置，避免沿用上一首的界面残影。 */
    private void resetPlayerUiForSong(Song song) {
        if (song == null) return;
        if (tvSongTitle != null) {
            tvSongTitle.setText(song.getName());
            tvSongTitle.setSelected(true);
        }
        if (tvArtist != null) {
            String cached = getCachedArtist(song);
            tvArtist.setText(cached != null ? cached : "加载中...");
        }
        if (tvComposer != null) tvComposer.setText("作曲：未知");
        translationMap.clear();
        isTranslationEnabled = true;
        hasTranslation = false;
        if (tvStats != null) tvStats.setText("❤️ 加载中...  💬 加载中...");
        if (btnTranslateLyric != null) {
            btnTranslateLyric.setText("翻译歌词：关闭");
            btnTranslateLyric.setVisibility(View.GONE);
        }
        if (imgAlbumCover != null) imgAlbumCover.setImageDrawable(null);
        if (imgMiniCover != null) imgMiniCover.setImageDrawable(null);
        setCoverPlaceholder();
        timedLyrics = new ArrayList<>();
        fullLyricCurrentHighlightIndex = -1;
        if (lyricsGLView != null) lyricsGLView.setLyrics(new ArrayList<>());
        clearLyricNeighbors();
        refreshPlayerLyricList();
        updateLikeIcon();
        syncMiniInfo();
    }

    /** Activity 重建/返回时接管进程内仍在播放的 MediaPlayer，不重新起播，进度自然保留。 */
    private void bindExistingPlayer() {
        if (mediaPlayer == null || currentSong == null) return;
        sPlayingSongKey = currentSong.getUniqueKey();
        sPlayingSong = currentSong;
        if (tvSongTitle != null) {
            tvSongTitle.setText(currentSong.getName());
            tvSongTitle.setSelected(true);
        }
        if (tvArtist != null) {
            String cached = getCachedArtist(currentSong);
            tvArtist.setText(cached != null ? cached : "加载中...");
        }
        rebindPlayerCallbacks(mediaPlayer, currentSong);
        int dur = 0, cur = 0;
        boolean playing = false;
        try {
            dur = mediaPlayer.getDuration();
            cur = mediaPlayer.getCurrentPosition();
            playing = mediaPlayer.isPlaying();
        } catch (Exception ignored) {}
        if (cur > 0) lastPlayedMs = cur;

        float durScaled = dur / currentSpeed / 1000f;
        float curScaled = cur / currentSpeed / 1000f;
        if (durScaled > 0 && slider != null) {
            slider.setValueRange(0f, durScaled, 0.001f);
            slider.setValue(curScaled);
            sliderRangeEnd = durScaled;
        }
        if (tvDuration != null && durScaled > 0) tvDuration.setText(formatTime((int) durScaled));
        if (tvCurrentTime != null) tvCurrentTime.setText(formatTime((int) curScaled));
        if (btnPlayPause != null) {
            btnPlayPause.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
        }
        syncVinylSpin();
        startSeekBarUpdate();

        String onlineId = currentSong.getOnlineSongId();
        if (onlineId != null && !onlineId.startsWith("-KUGOU_")) {
            loadSongDetail(onlineId);
            try {
                loadLyricsForSingleLine(Long.parseLong(onlineId));
            } catch (Exception ignored) {}
            fetchArtistFromWeb(onlineId);
        } else if (onlineId != null && onlineId.startsWith("-KUGOU_")) {
            String hash = onlineId.replace("-KUGOU_", "");
            loadKugouLyricWithFallback(hash, currentSong);
            loadKugouCover(hash, currentSong);
        } else if (currentSong.getCustomFilePath() != null) {
            final File f = new File(currentSong.getCustomFilePath());
            if (f.exists()) executor.execute(() -> loadLocalSongMetadata(f));
        } else if (currentSong.isDownloaded()) {
            final File f = new File(Environment.getExternalStorageDirectory()
                    + "/内部存储/" + currentSong.getName() + ".mp3");
            if (f.exists()) executor.execute(() -> loadLocalSongMetadata(f));
        }

        if (appSettingsPrefs.getBoolean("save_progress", true)) {
            playbackPrefs.edit()
                    .putString("last_song_key", currentSong.getUniqueKey())
                    .putInt("last_index", currentIndex)
                    .apply();
        }
    }

    @Override
protected void onStart() {
    super.onStart();
    isForeground = true;
    
    // ★ 核心修复：从其他页面切回播放器时，如果还在播放，立刻恢复计时逻辑
    if (mediaPlayer != null && mediaPlayer.isPlaying()) {
        lastPositionForStats = mediaPlayer.getCurrentPosition();
        tickStartTime = System.currentTimeMillis();
        startSeekBarUpdate();
    }
}

    @Override
protected void onStop() {
    super.onStop();
    isForeground = false;
    savePlaybackState();

    // 停止 UI 刷新、频谱仪、3D渲染，释放资源给后台
    stopSeekBarUpdate();
    releaseVisualizer();
    releaseGLVisualizer();
    
    // ★ 核心修改：默认改为 true，确保切到其他页面时音乐继续播放并计时
    boolean leavePlay = appSettingsPrefs.getBoolean("leave_page_play", true); 
    boolean bgPlay = appSettingsPrefs.getBoolean("background_play", true);    
    
    if (isBackToHome || leavePlay || bgPlay) {
        isBackToHome = false; 
        // 如果切到了后台，确保计时任务继续跑
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            startSeekBarUpdate();
        }
    } else {
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_play);
            tickStartTime = 0; 
            flushPendingDuration();
        }
    }
}

    @Override
    public void onBackPressed() {
        isBackToHome = true;
        Intent intent = new Intent(Player2Activity.this, HomeActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
    super.onDestroy();
    savePlaybackState();
    try { unregisterReceiver(statsFlushReceiver); } catch (Exception ignored) {}

    // ★ 核心：退出时，清空计时起点，并强制把残留的听歌时长存盘
    tickStartTime = 0;
    flushPendingDuration();

    // 与 onStop 的默认值保持一致：默认允许后台播放，避免离开播放页就被销毁播放器
    boolean bgPlay = appSettingsPrefs.getBoolean("background_play", true);

    releaseVisualizer();
    releaseGLVisualizer();
    executor.shutdownNow(); // 关闭线程池

    if (visualizerDialog != null && visualizerDialog.isShowing()) {
        visualizerDialog.dismiss();
        visualizerDialog = null;
    }
    if (fullLyricDialog != null && fullLyricDialog.isShowing()) {
        fullLyricDialog.dismiss();
        fullLyricDialog = null;
    }
    if (mvDialog != null && mvDialog.isShowing()) {
        mvDialog.dismiss();
        mvDialog = null;
    }

    if (floatingReceiver != null) {
        try { unregisterReceiver(floatingReceiver); } catch (Exception ignored) {}
        floatingReceiver = null;
    }
    if (selectSongReceiver != null) {
        try { unregisterReceiver(selectSongReceiver); } catch (Exception ignored) {}
        selectSongReceiver = null;
    }
    if (seekReceiver != null) {
        try { unregisterReceiver(seekReceiver); } catch (Exception ignored) {}
        seekReceiver = null;
    }
    if (floatingSearchReceiver != null) {
        try { unregisterReceiver(floatingSearchReceiver); } catch (Exception ignored) {}
        floatingSearchReceiver = null;
    }
    try { unregisterReceiver(liquidSliderReceiver); } catch (Exception ignored) {}

    stopSeekBarUpdate();
    handler.removeCallbacksAndMessages(null);

    if (mediaSession != null) {
        mediaSession.release();
        mediaSession = null;
    }
    if (imgAlbumCover != null) {
        imgAlbumCover.setImageDrawable(null);
    }
    if (imgMiniCover != null) {
        imgMiniCover.setImageDrawable(null);
    }
    if (btnMoreInCircle != null && btnMoreInCircle.getParent() != null) {
        ((ViewGroup) btnMoreInCircle.getParent()).removeView(btnMoreInCircle);
    }

    if (!bgPlay) {
        releaseMediaPlayer();
        if (notificationManager != null) notificationManager.cancel(NOTIFICATION_ID);
    }
}

    private void setupLiquidGlassUi() {
        applyLiquidSliderSettings();
        setupProgressBarWithGlassFallback();
    }

    private void applyLiquidSliderSettings() {
        SharedPreferences prefs = getSharedPreferences("liquid_glass_prefs", MODE_PRIVATE);
        int accent = prefs.getInt("accent_color", 0);
        if (slider != null) {
            slider.setAccentColor(accent != 0 ? accent : Color.rgb(0x6B, 0x56, 0x4C));
            slider.setTrackColor(0x335A443B);
        }
    }

    private void seekToScaledSeconds(float scaledSeconds) {
    if (mediaPlayer == null) return;
    int dur = mediaPlayer.getDuration();
    if (dur <= 0) return;
    int targetMs = (int) (scaledSeconds * currentSpeed * 1000f);
    if (targetMs < 0) targetMs = 0;
    if (targetMs > dur) targetMs = dur;
    mediaPlayer.seekTo(targetMs);
    lastPlayedMs = targetMs;
    if (appSettingsPrefs.getBoolean("save_progress", true) && currentSong != null) {
        getSharedPreferences("playback_prefs", MODE_PRIVATE).edit()
                .putInt("last_position_" + currentSong.getName(), targetMs).apply();
    }
    if (tvCurrentTime != null) tvCurrentTime.setText(formatTime((int) scaledSeconds));
    
    // ★ 同步原生进度条
    if (normalProgressBar != null && sliderRangeEnd > 0) {
        int progress = (int) ((scaledSeconds / sliderRangeEnd) * 100);
        normalProgressBar.setProgress(Math.min(100, Math.max(0, progress)));
    }

    if (!mediaPlayer.isPlaying()) {
        mediaPlayer.start();
        if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
    }
    startSeekBarUpdate();
    syncVinylSpin();
}

    private void addMoreButton() {
        // 悬浮调节钮已移除：设置入口统一由底部齿轮按钮承担
    }

    private void showPlayerMoreMenu() {
    LinearLayout rootLayout = new LinearLayout(this);
    rootLayout.setOrientation(LinearLayout.VERTICAL);
    rootLayout.setPadding(dpToPx(24), dpToPx(16), dpToPx(24), dpToPx(8));

    TextView tvMv = new TextView(this);
    tvMv.setText("观看 MV (全屏视频)");
    tvMv.setTextSize(16);
    tvMv.setTextColor(0xFF8B5CF6);
    tvMv.setPadding(0, dpToPx(12), 0, dpToPx(12));
    tvMv.setGravity(Gravity.CENTER);
    tvMv.setOnClickListener(v -> loadAndPlayMv());
    rootLayout.addView(tvMv);
    addDivider(rootLayout);

    addSwitchItem(rootLayout, "是否开启黑胶唱片", "enable_vinyl", true);
    addDivider(rootLayout);

    LinearLayout speedBlock = new LinearLayout(this);
    speedBlock.setOrientation(LinearLayout.VERTICAL);
    speedBlock.setPadding(0, dpToPx(8), 0, dpToPx(16));

    LinearLayout speedHeader = new LinearLayout(this);
    speedHeader.setOrientation(LinearLayout.HORIZONTAL);
    speedHeader.setGravity(Gravity.CENTER_VERTICAL);

    TextView tvSpeedLabel = new TextView(this);
    tvSpeedLabel.setText("播放倍速");
    tvSpeedLabel.setTextSize(16);
    tvSpeedLabel.setTextColor(dialogTextColor()); 
    tvSpeedLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

    TextView tvSpeedValue = new TextView(this);
    tvSpeedValue.setText(String.format(Locale.getDefault(), "%.1fx", currentSpeed));
    tvSpeedValue.setTextSize(16);
    tvSpeedValue.setTextColor(0xFF8B5CF6);
    tvSpeedValue.setTypeface(null, android.graphics.Typeface.BOLD);

    speedHeader.addView(tvSpeedLabel);
    speedHeader.addView(tvSpeedValue);

    // ★ 判断液态玻璃
    boolean liquidEnabled = getSharedPreferences("liquid_glass_prefs", MODE_PRIVATE).getBoolean("enabled", true);

    if (liquidEnabled) {
        LiquidSlider speedSlider = new LiquidSlider(this);
        speedSlider.setValueRange(0.5f, 2.0f, 0.05f); 
        speedSlider.setValue(currentSpeed, false);
        speedSlider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        speedSlider.setPadding(0, dpToPx(12), 0, dpToPx(12));
        LiquidUi.applyGlobalStyle(speedSlider);
        speedSlider.setAutoBackdropEnabled(false);

        speedSlider.setOnValueChangeListener((slider, value) -> {
            float newSpeed = Math.round(value * 10.0f) / 10.0f;
            tvSpeedValue.setText(String.format(Locale.getDefault(), "%.1fx", newSpeed));
            speedSlider.setValue(newSpeed, true);
            applySpeed(newSpeed);
        });
        speedBlock.addView(speedHeader);
        speedBlock.addView(speedSlider);
    } else {
        android.widget.SeekBar normalSpeedBar = new android.widget.SeekBar(this);
        normalSpeedBar.setMax(30); // 0.5 到 2.0，步进 0.05 -> (2.0-0.5)/0.05 = 30
        normalSpeedBar.setProgress((int) ((currentSpeed - 0.5f) / 0.05f));
        normalSpeedBar.setPadding(0, dpToPx(12), 0, dpToPx(12));
        
        normalSpeedBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float newSpeed = 0.5f + (progress * 0.05f);
                    newSpeed = Math.round(newSpeed * 10.0f) / 10.0f;
                    tvSpeedValue.setText(String.format(Locale.getDefault(), "%.1fx", newSpeed));
                    applySpeed(newSpeed);
                }
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar seekBar) {}
        });
        speedBlock.addView(speedHeader);
        speedBlock.addView(normalSpeedBar);
    }
    rootLayout.addView(speedBlock);

    addDivider(rootLayout);

    TextView tvSpecificOrder = new TextView(this);
    tvSpecificOrder.setText("加入/移出 特定顺序列表");
    tvSpecificOrder.setTextSize(16);
    tvSpecificOrder.setTextColor(dialogTextColor());
    tvSpecificOrder.setPadding(0, dpToPx(12), 0, dpToPx(12));
    tvSpecificOrder.setOnClickListener(v -> {
        if (currentSong != null) {
            String key = currentSong.getUniqueKey();
            Set<String> set = new HashSet<>(customOrderPrefs.getStringSet("keys", new HashSet<>()));
            if (set.contains(key)) {
                set.remove(key);
                Toast.makeText(this, "已移出特定顺序", Toast.LENGTH_SHORT).show();
            } else {
                set.add(key);
                Toast.makeText(this, "已加入特定顺序", Toast.LENGTH_SHORT).show();
            }
            customOrderPrefs.edit().putStringSet("keys", set).apply();
            customOrderList = new ArrayList<>(set); 
        }
    });
    rootLayout.addView(tvSpecificOrder);
    addDivider(rootLayout);

    addSwitchItem(rootLayout, "离开页面继续播放", "leave_page_play", false);
    addSwitchItem(rootLayout, "后台播放", "background_play", false);
    addSwitchItem(rootLayout, "音频可视化设置", "enable_visualizer", true);
    addSwitchItem(rootLayout, "播放进度保存", "save_progress", true);

    rootLayout.setBackgroundColor(dynSheetBg);

    TextView menuTitle = new TextView(this);
    menuTitle.setText("播放器设置");
    menuTitle.setTextSize(18);
    menuTitle.setTextColor(contrastTextColor(dynSheetBg));
    menuTitle.setTypeface(null, android.graphics.Typeface.BOLD);
    menuTitle.setGravity(Gravity.CENTER);
    menuTitle.setPadding(0, dpToPx(8), 0, dpToPx(16));
    rootLayout.addView(menuTitle, 0);

    ScrollView scrollView = new ScrollView(this);
    scrollView.addView(rootLayout);

    final com.google.android.material.bottomsheet.BottomSheetDialog dialog =
            new com.google.android.material.bottomsheet.BottomSheetDialog(this);
    dialog.setContentView(scrollView);
    setupBottomSheet(dialog);

    dialog.show();
    FontUtils.applyDialog(dialog);
}
    
    private final BroadcastReceiver statsFlushReceiver = new BroadcastReceiver() {
    @Override
    public void onReceive(Context context, Intent intent) {
        if ("ACTION_FLUSH_STATS".equals(intent.getAction())) {
            flushPendingDuration();
        }
    }
};

    private void loadAndPlayMv() {
        if (currentSong == null || currentSong.getOnlineSongId() == null) {
            showToast("当前为本地歌曲或无网络资源，暂无 MV");
            return;
        }
        String idStr = currentSong.getOnlineSongId();
        if (idStr.startsWith("-KUGOU_")) {
            showToast("暂不支持获取酷狗 MV");
            return;
        }

        final long songId;
        try {
            songId = Long.parseLong(idStr);
        } catch (NumberFormatException e) {
            showToast("歌曲 ID 异常");
            return;
        }

        boolean wasPlaying = mediaPlayer != null && mediaPlayer.isPlaying();
        if (wasPlaying) pausePlayback();
        showToast("正在解析 MV 地址...");

        executor.execute(() -> {
            try {
                long mvid = 0;
                String detailUrl = "https://music.163.com/api/song/detail?ids=[" + songId + "]";
                HttpURLConnection conn = (HttpURLConnection) new URL(detailUrl).openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONObject root = new JSONObject(sb.toString());
                JSONArray songs = root.optJSONArray("songs");
                if (songs != null && songs.length() > 0) {
                    mvid = songs.getJSONObject(0).optLong("mvid", 0);
                }

                if (mvid == 0) {
                    runOnUiThread(() -> {
                        showToast("该歌曲暂无 MV 视频");
                        if (wasPlaying) btnPlayPause.performClick();
                    });
                    return;
                }

                String mvApi = "https://music.163.com/api/mv/url?id=" + mvid + "&r=1080";
                conn = (HttpURLConnection) new URL(mvApi).openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                sb = new StringBuilder();
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                root = new JSONObject(sb.toString());
                JSONObject data = root.optJSONObject("data");
                String mvUrl = data != null ? data.optString("url", "") : "";

                if (mvUrl.isEmpty()) {
                    runOnUiThread(() -> {
                        showToast("无法获取 MV 播放地址");
                        if (wasPlaying) btnPlayPause.performClick();
                    });
                    return;
                }

                runOnUiThread(() -> showFullScreenMvDialog(mvUrl, wasPlaying));

            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    showToast("解析 MV 失败");
                    if (wasPlaying) btnPlayPause.performClick();
                });
            }
        });
    }
    
    private void show3DLyricDialog() {
        if (lyric3DDialog != null && lyric3DDialog.isShowing()) return;

        lyric3DDialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        lyricsGLView = new LyricsGLView(this);
        
        if (timedLyrics != null) {
            lyricsGLView.setLyrics(timedLyrics);
        }
        
        if (mediaPlayer != null) {
            try { 
                lyricsGLView.updateTime(mediaPlayer.getCurrentPosition()); 
                lyricsGLView.updateAudioData(smoothedBass, smoothedTreble); 
            } catch (Exception ignored) {}
        }

        lyric3DDialog.setContentView(lyricsGLView);
        lyric3DDialog.setOnDismissListener(d -> {
            releaseGLVisualizer(); 
            if (lyricsGLView != null) {
                lyricsGLView.onPauseGL();
                lyricsGLView = null;
            }
            lyric3DDialog = null;
        });
        lyric3DDialog.show();
        lyricsGLView.onResumeGL();
        
        initGLVisualizer(); 
    }
    
    /**
 * ★ 新增：根据液态玻璃开关，动态替换原生进度条
 */
private void setupProgressBarWithGlassFallback() {
    boolean liquidEnabled = getSharedPreferences("liquid_glass_prefs", MODE_PRIVATE).getBoolean("enabled", true);
    if (!liquidEnabled && slider != null && normalProgressBar == null) {
        slider.setVisibility(View.GONE);
        ViewGroup parent = (ViewGroup) slider.getParent();
        int index = parent.indexOfChild(slider);
        android.widget.LinearLayout.LayoutParams lp = (android.widget.LinearLayout.LayoutParams) slider.getLayoutParams();
        
        normalProgressBar = new android.widget.SeekBar(this);
        normalProgressBar.setLayoutParams(lp);
        normalProgressBar.setPadding(dpToPx(16), dpToPx(10), dpToPx(16), dpToPx(10));
        normalProgressBar.setProgressDrawable(getDrawable(R.drawable.seekbar_md3));
        normalProgressBar.setThumb(getDrawable(R.drawable.thumb_circle));
        normalProgressBar.setThumbOffset(0);
        normalProgressBar.setMax(100);
        parent.addView(normalProgressBar, index);

        normalProgressBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float durScaled = sliderRangeEnd > 0 ? sliderRangeEnd : 100f;
                    float targetScaled = (progress / 100f) * durScaled;
                    seekToScaledSeconds(targetScaled);
                }
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar seekBar) {}
        });
    }
}
    
    private void loadStatsFromFile() {
    if (!statsFile.exists()) return;
    try (java.io.FileInputStream fis = new java.io.FileInputStream(statsFile);
         java.io.InputStreamReader isr = new java.io.InputStreamReader(fis, "UTF-8");
         BufferedReader reader = new BufferedReader(isr)) {
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        JSONObject json = new JSONObject(sb.toString());
        
        memTotalDuration = json.optLong("totalDuration", 0);
        memTotalCount = json.optInt("totalCount", 0);
        
        JSONObject source = json.optJSONObject("source");
        if (source != null) {
            memNeteaseCount = source.optInt("netease", 0);
            memKugouCount = source.optInt("kugou", 0);
            memLocalCount = source.optInt("local", 0);
        }
        
        JSONObject songs = json.optJSONObject("songs");
        if (songs != null) {
            java.util.Iterator<String> keys = songs.keys();
            while (keys.hasNext()) {
                String name = keys.next();
                JSONObject songObj = songs.getJSONObject(name);
                memSongDurations.put(name, songObj.optLong("duration", 0));
                memSongCounts.put(name, songObj.optInt("count", 0));
            }
        }
        
        JSONObject daily = json.optJSONObject("daily");
        if (daily != null) {
            java.util.Iterator<String> keys = daily.keys();
            while (keys.hasNext()) {
                String date = keys.next();
                memDailyDurations.put(date, daily.optLong(date, 0));
            }
        }
    } catch (Exception e) { e.printStackTrace(); }
}

private void saveStatsToFile() {
    try {
        JSONObject json = new JSONObject();
        json.put("totalDuration", memTotalDuration);
        json.put("totalCount", memTotalCount);
        
        JSONObject source = new JSONObject();
        source.put("netease", memNeteaseCount);
        source.put("kugou", memKugouCount);
        source.put("local", memLocalCount);
        json.put("source", source);
        
        JSONObject songs = new JSONObject();
        for (String name : memSongDurations.keySet()) {
            JSONObject songObj = new JSONObject();
            songObj.put("duration", memSongDurations.get(name));
            songObj.put("count", memSongCounts.getOrDefault(name, 0));
            songs.put(name, songObj);
        }
        json.put("songs", songs);
        
        JSONObject daily = new JSONObject();
        for (String date : memDailyDurations.keySet()) {
            daily.put(date, memDailyDurations.get(date));
        }
        json.put("daily", daily);
        
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(statsFile)) {
            fos.write(json.toString().getBytes("UTF-8"));
        }
    } catch (Exception e) { e.printStackTrace(); }
}

private void commitDurationToMemory(long durationMs, String songName) {
    memTotalDuration += durationMs;
    String today = statsDateFormat.format(new java.util.Date());
    memDailyDurations.put(today, memDailyDurations.getOrDefault(today, 0L) + durationMs);
    if (songName != null && !songName.trim().isEmpty()) {
        memSongDurations.put(songName, memSongDurations.getOrDefault(songName, 0L) + durationMs);
    }
}

private String buildStatsJsonString() {
    try {
        JSONObject json = new JSONObject();
        json.put("totalDuration", memTotalDuration + pendingDurationMs);
        json.put("totalCount", memTotalCount);
        
        JSONObject source = new JSONObject();
        source.put("netease", memNeteaseCount);
        source.put("kugou", memKugouCount);
        source.put("local", memLocalCount);
        json.put("source", source);
        
        JSONObject songs = new JSONObject();
        String currentSongName = currentSong != null ? currentSong.getName() : null;
        for (String name : memSongDurations.keySet()) {
            JSONObject songObj = new JSONObject();
            long dur = memSongDurations.get(name);
            if (name.equals(currentSongName)) dur += pendingDurationMs;
            songObj.put("duration", dur);
            songObj.put("count", memSongCounts.getOrDefault(name, 0));
            songs.put(name, songObj);
        }
        if (currentSongName != null && !memSongDurations.containsKey(currentSongName)) {
            JSONObject songObj = new JSONObject();
            songObj.put("duration", pendingDurationMs);
            songObj.put("count", memSongCounts.getOrDefault(currentSongName, 0));
            songs.put(currentSongName, songObj);
        }
        json.put("songs", songs);
        
        JSONObject daily = new JSONObject();
        String today = statsDateFormat.format(new java.util.Date());
        for (String date : memDailyDurations.keySet()) {
            long dur = memDailyDurations.get(date);
            if (date.equals(today)) dur += pendingDurationMs;
            daily.put(date, dur);
        }
        if (!memDailyDurations.containsKey(today)) daily.put(today, pendingDurationMs);
        json.put("daily", daily);
        
        return json.toString();
    } catch (Exception e) { return "{}"; }
}

private void flushPendingDuration() {
    if (pendingDurationMs > 0) {
        String currentSongName = currentSong != null ? currentSong.getName() : "未知歌曲";
        commitDurationToMemory(pendingDurationMs, currentSongName);
        pendingDurationMs = 0;
        saveStatsToFile();
        
        Intent statsIntent = new Intent("ACTION_UPDATE_STATS_JSON");
        statsIntent.putExtra("stats_json", buildStatsJsonString());
        sendBroadcast(statsIntent);
    }
}

    /** 启动 3D 歌词的音频频谱分析 */
    private void initGLVisualizer() {
        releaseGLVisualizer();
        if (mediaPlayer == null) return;
        
        int audioSessionId = mediaPlayer.getAudioSessionId();
        if (audioSessionId == 0) return;

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return; 
        }

        try {
            glVisualizer = new Visualizer(audioSessionId);
            glVisualizer.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
            glVisualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override
                public void onWaveFormDataCapture(Visualizer visualizer, byte[] waveform, int samplingRate) {}

                @Override
                public void onFftDataCapture(Visualizer visualizer, byte[] fft, int samplingRate) {
                    float bassSum = 0f, trebleSum = 0f;
                    int bassCount = 0, trebleCount = 0;
                    
                    for (int i = 0; i < fft.length / 2; i++) {
                        float real = fft[i * 2];
                        float imag = fft[i * 2 + 1];
                        float magnitude = (float) Math.sqrt(real * real + imag * imag);
                        
                        if (i < 10) {
                            bassSum += magnitude;
                            bassCount++;
                        } 
                        else if (i > 40 && i < 80) {
                            trebleSum += magnitude;
                            trebleCount++;
                        }
                    }
                    
                    float avgBass = bassCount > 0 ? bassSum / bassCount : 0;
                    float avgTreble = trebleCount > 0 ? trebleSum / trebleCount : 0;
                    
                    avgBass = Math.min(1.0f, avgBass / 150f);
                    avgTreble = Math.min(1.0f, avgTreble / 100f);

                    smoothedBass = smoothedBass * 0.8f + avgBass * 0.2f;
                    smoothedTreble = smoothedTreble * 0.8f + avgTreble * 0.2f;

                    if (lyricsGLView != null) {
                        lyricsGLView.updateAudioData(smoothedBass, smoothedTreble);
                    }
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true);
            
            glVisualizer.setEnabled(true);
        } catch (Exception e) {
            e.printStackTrace(); 
        }
    }

    /** 释放 3D 歌词的音频频谱分析 */
    private void releaseGLVisualizer() {
        if (glVisualizer != null) {
            try {
                glVisualizer.setEnabled(false);
                glVisualizer.release();
            } catch (Exception ignored) {}
            glVisualizer = null;
        }
        smoothedBass = 0f;
        smoothedTreble = 0f;
    }

    private void showFullScreenMvDialog(String url, boolean resumeAfterClose) {
        if (mvDialog != null && mvDialog.isShowing()) return;

        mvDialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        SurfaceView surfaceView = new SurfaceView(this);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.CENTER;
        root.addView(surfaceView, lp);

        ImageButton btnClose = new ImageButton(this);
        btnClose.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        btnClose.setBackgroundColor(Color.TRANSPARENT);
        FrameLayout.LayoutParams closeLp = new FrameLayout.LayoutParams(dpToPx(48), dpToPx(48));
        closeLp.gravity = Gravity.TOP | Gravity.END;
        closeLp.topMargin = dpToPx(32);
        closeLp.rightMargin = dpToPx(16);
        root.addView(btnClose, closeLp);

        mvPlayer = new MediaPlayer();
        mvPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);

        surfaceView.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(@NonNull SurfaceHolder holder) {
                mvPlayer.setDisplay(holder);
                try {
                    Map<String, String> headers = new HashMap<>();
                    headers.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
                    headers.put("Referer", "https://music.163.com/");
                    mvPlayer.setDataSource(Player2Activity.this, Uri.parse(url), headers);
                    
                    mvPlayer.setOnPreparedListener(mp -> {
                        mp.setLooping(true);
                        mp.start();
                    });
                    mvPlayer.prepareAsync();
                } catch (Exception e) {
                    e.printStackTrace();
                    showToast("播放 MV 失败：" + e.getMessage());
                    mvDialog.dismiss();
                }
            }

            @Override
            public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) {}
            @Override
            public void surfaceDestroyed(@NonNull SurfaceHolder holder) {}
        });

        btnClose.setOnClickListener(v -> mvDialog.dismiss());

        mvDialog.setOnDismissListener(d -> {
            if (mvPlayer != null) {
                try { mvPlayer.stop(); mvPlayer.release(); } catch (Exception ignored) {}
                mvPlayer = null;
            }
            if (resumeAfterClose && mediaPlayer != null) {
                mediaPlayer.start();
                if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
                startSeekBarUpdate();
                syncVinylSpin();
            }
        });

        mvDialog.setContentView(root);
        mvDialog.show();
        if (mvDialog.getWindow() != null) {
            mvDialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            mvDialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void addSwitchItem(LinearLayout parent, String title, String prefKey, boolean defaultValue) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dpToPx(12), 0, dpToPx(12));

    TextView tvTitle = new TextView(this);
    tvTitle.setText(title);
    tvTitle.setTextSize(16);
    tvTitle.setTextColor(dialogTextColor());
    tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

    // ★ 判断是否开启液态玻璃
    boolean liquidEnabled = getSharedPreferences("liquid_glass_prefs", MODE_PRIVATE).getBoolean("enabled", true);

    if (liquidEnabled) {
        LiquidToggle liquidSwitch = new LiquidToggle(this);
        liquidSwitch.setSelected(appSettingsPrefs.getBoolean(prefKey, defaultValue), false);
        liquidSwitch.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(64), dpToPx(28)));
        LiquidUi.applyGlobalStyle(liquidSwitch);
        liquidSwitch.setAutoBackdropEnabled(false); // ★ 关键：防止在 Dialog 里飞出去

        liquidSwitch.setOnSelectListener((toggle, isChecked) -> {
            appSettingsPrefs.edit().putBoolean(prefKey, isChecked).apply();
            handleSwitchLogic(prefKey, isChecked);
        });

        row.addView(tvTitle);
        row.addView(liquidSwitch);
    } else {
        com.google.android.material.materialswitch.MaterialSwitch materialSwitch = new com.google.android.material.materialswitch.MaterialSwitch(this);
        materialSwitch.setChecked(appSettingsPrefs.getBoolean(prefKey, defaultValue));
        materialSwitch.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        materialSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            appSettingsPrefs.edit().putBoolean(prefKey, isChecked).apply();
            handleSwitchLogic(prefKey, isChecked);
        });

        row.addView(tvTitle);
        row.addView(materialSwitch);
    }

    parent.addView(row);
    addDivider(parent);
}

// ★ 新增：抽取开关的通用逻辑，避免代码重复
private void handleSwitchLogic(String prefKey, boolean isChecked) {
    if ("save_progress".equals(prefKey)) {
        if (!isChecked) {
            playbackPrefs.edit().clear().apply();
            getSharedPreferences("playback_prefs", MODE_PRIVATE).edit().clear().apply();
            Toast.makeText(Player2Activity.this, "已清除历史播放进度", Toast.LENGTH_SHORT).show();
        }
    } else if ("leave_page_play".equals(prefKey)) {
        Toast.makeText(Player2Activity.this, isChecked ? "已开启：离开页面继续播放" : "已关闭：离开页面立即暂停", Toast.LENGTH_SHORT).show();
    } else if ("background_play".equals(prefKey)) {
        Toast.makeText(Player2Activity.this, isChecked ? "已开启后台播放" : "已关闭后台播放", Toast.LENGTH_SHORT).show();
    } else if ("enable_visualizer".equals(prefKey)) {
        Toast.makeText(Player2Activity.this, isChecked ? "已开启可视化" : "已关闭可视化", Toast.LENGTH_SHORT).show();
    } else if ("enable_vinyl".equals(prefKey)) {
        vinylEnabled = isChecked;
        applyVinylVisibility();
        Toast.makeText(Player2Activity.this, isChecked ? "已开启黑胶唱片" : "已关闭黑胶唱片", Toast.LENGTH_SHORT).show();
    }
}

    private void addDivider(LinearLayout parent) {
        View divider = new View(this);
        divider.setBackgroundColor(0x1F000000);
        parent.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1)));
    }

    private void applySpeed(float speed) {
        currentSpeed = speed;
        appSettingsPrefs.edit().putFloat("playback_speed", speed).apply();

        if (tvSpeed != null) {
            tvSpeed.setText(String.format(Locale.getDefault(), "%.1fx", speed));
        }

        if (mediaPlayer == null) return;
        try {
            boolean wasPlaying = false;
            try { wasPlaying = mediaPlayer.isPlaying(); } catch (Exception ignored) {}
            
            PlaybackParams params = mediaPlayer.getPlaybackParams();
            params.setSpeed(speed);
            mediaPlayer.setPlaybackParams(params);
            
            if (!wasPlaying) {
                try { mediaPlayer.pause(); } catch (Exception ignored) {}
            }

            int cur = mediaPlayer.getCurrentPosition();
            int dur = mediaPlayer.getDuration();
            float curScaled = cur / currentSpeed / 1000f;
            float durScaled = dur / currentSpeed / 1000f;
            if (slider != null && durScaled > 0f) {
                slider.setValueRange(0f, durScaled, 0.001f);
                sliderRangeEnd = durScaled;
                slider.setValue(Math.min(curScaled, slider.getRangeEnd()));
            }
            if (tvDuration != null) tvDuration.setText(formatTime((int) durScaled));
            if (tvCurrentTime != null) tvCurrentTime.setText(formatTime((int) curScaled));

            // 倍速改变后立即用新速度重算当前句和逐字进度，不等下一次 80ms 轮询
            if (timedLyrics != null && !timedLyrics.isEmpty()) {
                int idx = getCurrentLyricIndex(cur);
                if (idx >= 0 && idx < timedLyrics.size()) updatePlayerLyricList(idx, cur);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void addFullLyricButton() {
        // 全屏歌词悬浮入口已移除：歌词直接在播放器内联显示
    }

    private void showFullLyricDialog() {
    if (timedLyrics == null || timedLyrics.isEmpty()) {
        showToast("暂无歌词，请稍后再试");
        return;
    }
    if (fullLyricDialog != null && fullLyricDialog.isShowing()) fullLyricDialog.dismiss();

    // ★ 应用 MD3 的 Dialog 主题
    fullLyricDialog = new Dialog(this, com.google.android.material.R.style.ThemeOverlay_Material3_Dialog_Alert);
    fullLyricDialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
    if (fullLyricDialog.getWindow() != null) {
        fullLyricDialog.getWindow().setWindowAnimations(R.style.DialogMotionAnimation);
    }

    // ★ 使用 MaterialCardView 作为根布局来实现 MD3 的大圆角和背景色
    com.google.android.material.card.MaterialCardView cardView = new com.google.android.material.card.MaterialCardView(this);
    com.google.android.material.card.MaterialCardView.LayoutParams cardLp = new com.google.android.material.card.MaterialCardView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    cardLp.setMargins(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16));
    cardView.setLayoutParams(cardLp);
    cardView.setRadius(dpToPx(28)); // MD3 推荐的大圆角
    cardView.setCardElevation(dpToPx(6));
    cardView.setCardBackgroundColor(0xF02E2420); // 暗棕模糊质感背景

    LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(16));

    TextView titleView = new TextView(this);
    titleView.setText("完整歌词");
    titleView.setTextSize(20);
    titleView.setTextColor(0xFFFFFFFF);
    titleView.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    titleParams.bottomMargin = dpToPx(12);
    container.addView(titleView, titleParams);

    if (currentSong != null) {
        TextView subTitle = new TextView(this);
        String titleText = tvSongTitle != null ? tvSongTitle.getText().toString() : currentSong.getName();
        String artistText = tvArtist != null ? tvArtist.getText().toString() : "未知歌手";
        if (titleText.contains(" - ")) {
            subTitle.setText(titleText);
        } else {
            if (!artistText.isEmpty() && !artistText.equals("未知歌手") && !artistText.equals("努力加载中[可能会有bug]...")) {
                subTitle.setText(titleText + " - " + artistText);
            } else {
                subTitle.setText(titleText);
            }
        }
        subTitle.setTextSize(14);
        subTitle.setTextColor(0xFFB0B0B0);
        subTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subParams.bottomMargin = dpToPx(16);
        container.addView(subTitle, subParams);
    }

    fullLyricScrollView = new ScrollView(this);
    // 歌词区域背景，使用稍暗一点的颜色
    android.graphics.drawable.GradientDrawable scrollBg = new android.graphics.drawable.GradientDrawable();
    scrollBg.setColor(0x33000000);
    scrollBg.setCornerRadius(dpToPx(16));
    fullLyricScrollView.setBackground(scrollBg);
    
    final LinearLayout lyricContainer = new LinearLayout(this);
    lyricContainer.setOrientation(LinearLayout.VERTICAL);
    lyricContainer.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16));

    fullLyricLineViews.clear();
    for (int i = 0; i < timedLyrics.size(); i++) {
        final LyricLoader.LyricLine line = timedLyrics.get(i);
        final long timeMs = line.time;

        TextView tv = new TextView(this);
        tv.setText(line.text);
        tv.setTextSize(15);
        tv.setTextColor(0x66FFFFFF);
        tv.setPadding(dpToPx(8), dpToPx(10), dpToPx(8), dpToPx(10));
        tv.setGravity(Gravity.CENTER);
        tv.setOnClickListener(v -> seekToLyricTime(timeMs));

        lyricContainer.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        fullLyricLineViews.add(tv);
    }
    fullLyricScrollView.addView(lyricContainer);

    int screenHeight = getResources().getDisplayMetrics().heightPixels;
    LinearLayout.LayoutParams svParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (screenHeight * 0.6));
    container.addView(fullLyricScrollView, svParams);

    LinearLayout btnRow = new LinearLayout(this);
    btnRow.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams btnRowParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    btnRowParams.topMargin = dpToPx(20);
    btnRow.setLayoutParams(btnRowParams);

    // ★ 使用 MaterialButton 替换普通 Button
    com.google.android.material.button.MaterialButton copyBtn = new com.google.android.material.button.MaterialButton(this);
    copyBtn.setText("复制歌词");
    copyBtn.setTextColor(0xFFFFFFFF);
    copyBtn.setBackgroundColor(0xFF6B564C); // 暖棕
    LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    copyParams.rightMargin = dpToPx(8);
    copyBtn.setLayoutParams(copyParams);
    copyBtn.setOnClickListener(v -> copyLyricsToClipboard());
    btnRow.addView(copyBtn);

    com.google.android.material.button.MaterialButton closeBtn = new com.google.android.material.button.MaterialButton(this);
    closeBtn.setText("关闭");
    closeBtn.setTextColor(0xFFFFFFFF);
    closeBtn.setBackgroundColor(0xFF4A3831); // 深棕
    LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    closeParams.leftMargin = dpToPx(8);
    closeBtn.setLayoutParams(closeParams);
    closeBtn.setOnClickListener(v -> {
        fullLyricDialog.dismiss();
        fullLyricDialog = null;
        fullLyricCurrentHighlightIndex = -1;
    });
    btnRow.addView(closeBtn);

    container.addView(btnRow);
    cardView.addView(container); // 将 linearLayout 放入卡片
    fullLyricDialog.setContentView(cardView); // 把卡片设为 Dialog 的视图
    fullLyricDialog.show();
    FontUtils.applyDialog(fullLyricDialog);

    fullLyricCurrentHighlightIndex = -1;
    if (mediaPlayer != null) {
        int currentPos = 0;
        try { currentPos = mediaPlayer.getCurrentPosition(); } catch (Exception ignored) {}
        int idx = getCurrentLyricIndex(currentPos);
        updateFullLyricHighlightIfOpen(idx, true);

        if (idx >= 0 && idx < timedLyrics.size() && tvLyricCurrent != null) {
            tvLyricCurrent.setText(timedLyrics.get(idx).text);
            refreshLyricNeighbors(idx);
            long start = timedLyrics.get(idx).time;
            long end = (idx + 1 < timedLyrics.size()) ? timedLyrics.get(idx + 1).time : start + 4000L;
            long durL = Math.max(1L, end - start);
            tvLyricCurrent.setProgress((currentPos - start) / (float) durL);
        }
    }
}

    private void seekToLyricTime(long timeMs) {
        if (mediaPlayer == null) { showToast("播放器未准备好"); return; }
        try {
            int duration = mediaPlayer.getDuration();
            if (duration > 0 && timeMs >= 0 && timeMs <= duration) {
                mediaPlayer.seekTo((int) timeMs);
                if (!mediaPlayer.isPlaying()) {
                    mediaPlayer.start();
                    if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
                }
                float durScaled = duration / currentSpeed / 1000f;
                float targetScaled = timeMs / currentSpeed / 1000f;
                if (slider != null) {
                    slider.setValueRange(0f, durScaled, 0.001f);
                    slider.setValue(targetScaled);
                }
                if (tvDuration != null) tvDuration.setText(formatTime((int) durScaled));
                if (tvCurrentTime != null) tvCurrentTime.setText(formatTime((int) targetScaled));

                startSeekBarUpdate();
                int newIdx = getCurrentLyricIndex(timeMs);
                updateFullLyricHighlightIfOpen(newIdx, true);
                // 立即把主列表高亮并定位到目标句，避免等待下一帧导致位置滞后、列表下坠
                updatePlayerLyricList(newIdx, timeMs);
                pendingSeekLyricIdx = newIdx;
                pendingSeekUntil = android.os.SystemClock.elapsedRealtime() + 1500L;

                if (timedLyrics != null && newIdx >= 0 && newIdx < timedLyrics.size() && tvLyricCurrent != null) {
                    tvLyricCurrent.setText(timedLyrics.get(newIdx).text);
                    refreshLyricNeighbors(newIdx);
                    long start = timedLyrics.get(newIdx).time;
                    long end = (newIdx + 1 < timedLyrics.size()) ? timedLyrics.get(newIdx + 1).time : start + 4000L;
                    long durL = Math.max(1L, end - start);
                    tvLyricCurrent.setProgress((timeMs - start) / (float) durL);
                }

                showToast("已跳转到 " + formatTime((int) targetScaled));
            } else {
                showToast("时间超出范围");
            }
        } catch (Exception e) {
            e.printStackTrace();
            showToast("跳转失败：" + e.getMessage());
        }
    }

    private void copyLyricsToClipboard() {
        if (timedLyrics == null || timedLyrics.isEmpty()) { showToast("暂无歌词可复制"); return; }
        StringBuilder sb = new StringBuilder();
        if (currentSong != null && currentSong.getName() != null) sb.append(currentSong.getName()).append("\n\n");
        for (LyricLoader.LyricLine line : timedLyrics) {
            if (line != null && line.text != null && !line.text.isEmpty()) sb.append(line.text).append("\n");
        }
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("歌词", sb.toString()));
                showToast("歌词已复制到剪贴板");
            } else {
                showToast("复制失败：剪贴板不可用");
            }
        } catch (Exception e) {
            e.printStackTrace();
            showToast("复制失败：" + e.getMessage());
        }
    }

    private void updateFullLyricHighlightIfOpen(int currentIdx) {
        updateFullLyricHighlightIfOpen(currentIdx, false);
    }

    private void updateFullLyricHighlightIfOpen(int currentIdx, boolean forceScroll) {
        if (fullLyricDialog == null || !fullLyricDialog.isShowing()) return;
        if (fullLyricLineViews.isEmpty()) return;
        if (currentIdx < 0 || currentIdx >= fullLyricLineViews.size()) return;

        boolean indexChanged = (currentIdx != fullLyricCurrentHighlightIndex);
        if (!indexChanged && !forceScroll) return;

        int oldIndex = fullLyricCurrentHighlightIndex;
        fullLyricCurrentHighlightIndex = currentIdx;

        if (oldIndex >= 0 && oldIndex < fullLyricLineViews.size()) {
            TextView oldTv = fullLyricLineViews.get(oldIndex);
            oldTv.setTextColor(0x66FFFFFF);
            oldTv.setTextSize(15);
            oldTv.setTypeface(android.graphics.Typeface.DEFAULT);
        }

        TextView newTv = fullLyricLineViews.get(currentIdx);
        newTv.setTextColor(0xFFFFFFFF);
        newTv.setTextSize(17);
        newTv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);

        final int scrollToIdx = currentIdx;
        if (fullLyricScrollView != null) {
            fullLyricScrollView.post(() -> {
                try {
                    if (scrollToIdx >= 0 && scrollToIdx < fullLyricLineViews.size()) {
                        int top = fullLyricLineViews.get(scrollToIdx).getTop();
                        int scrollHeight = fullLyricScrollView.getHeight();
                        int targetY = Math.max(0, top - scrollHeight / 2);
                        fullLyricScrollView.smoothScrollTo(0, targetY);
                    }
                } catch (Exception ignored) {}
            });
        }
    }

    private int dialogTextColor() {
        return contrastTextColor(dynSheetBg);
    }

    /**
     * 根据莫奈取色得到的底色亮度，自动选黑色或白色文字，保证深浅底色上都清晰可读。
     * 亮度 ≥ 0.5 视为浅底用深色字，否则视为深底用白色字。
     */
    private int contrastTextColor(int bgColor) {
        double luminance = ColorUtils.calculateLuminance(bgColor);
        return luminance >= 0.5 ? 0xFF1C1C1C : 0xFFFFFFFF;
    }

    /** 对比文字的次级色：在对比主色基础上降低不透明度，用于副标题 / 说明文字。 */
    private int contrastSubColor(int bgColor) {
        int main = contrastTextColor(bgColor);
        return ColorUtils.setAlphaComponent(main, 0x99);
    }

    /** 递归把视图树内的文字按底色对比色染色，保留原有加粗/字号。 */
    private void applyContrastTextTree(View view, int bgColor) {
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(contrastTextColor(bgColor));
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyContrastTextTree(group.getChildAt(i), bgColor);
            }
        }
    }
    
/**
 * ★ 初始化额外 UI：歌名/歌手跑马灯、歌词翻译行
 */
private void setupExtraUi() {
    enableMarquee(tvSongTitle);
    enableMarquee(tvArtist);
    enableMarquee(tvMiniTitle);

    if (tvLyricTranslation != null) {
        tvLyricTranslation.setTextSize(13);
        tvLyricTranslation.setTextColor(0xCCFFFFFF);
        tvLyricTranslation.setGravity(Gravity.CENTER_VERTICAL);
        tvLyricTranslation.setVisibility(View.GONE);
        tvLyricTranslation.setPadding(0, 0, 0, 0);
    }
}

private void enableMarquee(TextView tv) {
    if (tv == null) return;
    tv.setSingleLine(true);
    tv.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
    tv.setMarqueeRepeatLimit(-1);
    tv.setSelected(true);
    tv.setFocusable(true);
    tv.setFocusableInTouchMode(true);
}

private void fetchArtistFromWeb(String songId) {
    if (songId == null || songId.isEmpty()) return;

    executor.execute(() -> {
        HttpURLConnection conn = null;
        BufferedReader reader = null;
        String finalArtist = "";
        try {
            String urlStr = "https://y.music.163.com/m/song?id=" + songId;
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (iPhone; CPU iPhone OS 16_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/16.6 Mobile/15E148 Safari/604.1");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            conn.setRequestProperty("Accept-Encoding", "identity");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);

            if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                String html = sb.toString();

                // 策略1：Meta
                Pattern metaPattern = Pattern.compile("<meta\\s+[^>]*?(?:property|name)=[\"']og:music:artist[\"'][^>]*?content=[\"'](.*?)[\"']", Pattern.CASE_INSENSITIVE);
                Matcher metaMatcher = metaPattern.matcher(html);
                if (metaMatcher.find()) {
                    finalArtist = metaMatcher.group(1).trim();
                }
                
                // 策略2：JSON
                if (finalArtist.isEmpty()) {
                    Pattern jsonPattern = Pattern.compile("\"artist\"\\s*:\\s*\\[.*?\"name\"\\s*:\\s*\"(.*?)\"");
                    Matcher jsonMatcher = jsonPattern.matcher(html);
                    if (jsonMatcher.find()) finalArtist = jsonMatcher.group(1).trim();
                }

                // 策略3：Title 标签
                if (finalArtist.isEmpty()) {
                    Pattern titlePattern = Pattern.compile("<title>(.*?)</title>", Pattern.CASE_INSENSITIVE);
                    Matcher titleMatcher = titlePattern.matcher(html);
                    if (titleMatcher.find()) {
                        String titleContent = titleMatcher.group(1).trim();
                        String[] parts = titleContent.split(" - ");
                        // 如果切割出来有3部分以上，通常第2部分是歌手
                        if (parts.length >= 3) {
                            finalArtist = parts[1].trim(); 
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (conn != null) conn.disconnect();
            try { if (reader != null) reader.close(); } catch (IOException ignored) {}
        }

        // ★ 网络请求彻底结束后，统一更新 UI
        final String resultArtist = finalArtist;
        runOnUiThread(() -> {
            if (isCurrentSong(songId)) {
                if (!resultArtist.isEmpty() && !resultArtist.contains("网易云") && !resultArtist.contains("单曲")) {
                    if (tvArtist != null) tvArtist.setText(resultArtist);
                    cacheArtist(currentSong, resultArtist);
                } else {
                    // 只有网页都没抓到歌手，才显示未知歌手
                    if (tvArtist != null && "努力加载中[可能会出bug]...".equals(tvArtist.getText().toString())) {
                        tvArtist.setText("未知歌手");
                    }
                }
            }
        });
    });
}

/**
 * ★ 核心校验：判断当前请求回来的歌曲ID是否与正在播放的一致，防止切歌错乱
 */
private boolean isCurrentSong(String songId) {
    if (currentSong == null) return false;
    String playingId = currentSong.getOnlineSongId();
    if (playingId == null || songId == null) return false;
    return playingId.equals(songId) || playingId.equals("-KUGOU_" + songId);
}

/** 按歌曲唯一 key 判断异步回调属于哪一首，本地 / 在线 / 酷狗都适用。 */
private boolean isCurrentSongKey(String songKey) {
    return currentSong != null && songKey != null
            && songKey.equals(currentSong.getUniqueKey());
}

/**
 * ★ 获取评论数（点赞数由详情接口直接返回）
 */
private void fetchCommentCount(String songId, long likedCount) {
    executor.execute(() -> {
        try {
            String url = "https://music.163.com/api/v1/resource/comments/R_SO_4_" + songId + "?limit=1";
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close(); conn.disconnect();
            JSONObject json = new JSONObject(sb.toString());
            long total = json.optLong("total", 0);
            runOnUiThread(() -> updateStatsUi(likedCount, total));
        } catch (Exception e) {
            runOnUiThread(() -> updateStatsUi(likedCount, 0));
        }
    });
}

private void updateStatsUi(long likedCount, long commentCount) {
    if (tvStats != null) {
        String likedStr = likedCount >= 10000 ? String.format(Locale.getDefault(), "%.1fw+", likedCount / 10000f) : String.valueOf(likedCount);
        String commentStr = commentCount >= 10000 ? String.format(Locale.getDefault(), "%.1fw+", commentCount / 10000f) : String.valueOf(commentCount);
        tvStats.setText("❤️ " + likedStr + "      💬 " + commentStr);
    }
}

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private void loadAllSongs() {
        if (songList == null) songList = new ArrayList<>();
        songList.clear();

        String[] names = { /* 请填入你的107首歌名 */ };
        String[] files = { /* 请填入对应文件名 */ };
        for (int i = 0; i < names.length; i++) {
            songList.add(new Song(names[i], files[i]));
        }

        SharedPreferences customPrefs = getSharedPreferences("app_settings", MODE_PRIVATE);
        Set<String> customSet = customPrefs.getStringSet("custom_songs", new HashSet<>());
        for (String entry : customSet) {
            String[] parts = entry.split("::", 2);
            if (parts.length == 2) {
                Song s = new Song(parts[0], parts[1], true);
                if (!songList.contains(s)) songList.add(s);
            }
        }

        if (PlaylistMode.isNetease(this)) {
            // 网易云账号听歌模式：列表使用登录账号后同步的网易云歌单
            for (Song s : PlaylistMode.getNeteaseSongs(this)) {
                if (!songList.contains(s)) songList.add(s);
            }
        } else {
            SharedPreferences onlinePrefs = getSharedPreferences("online_songs", MODE_PRIVATE);
            int count = onlinePrefs.getInt("online_count", 0);
            for (int i = 0; i < count; i++) {
                String val = onlinePrefs.getString("online_" + i, null);
                if (val != null) {
                    String[] parts = val.split("::", 2);
                    if (parts.length == 2) {
                        Song s = new Song(parts[0], parts[1], true, true);
                        if (!songList.contains(s)) songList.add(s);
                    }
                }
            }
        }

        SharedPreferences likedPrefs = getSharedPreferences("liked_songs", MODE_PRIVATE);
        Set<String> liked = likedPrefs.getStringSet("liked", new HashSet<>());
        Collections.sort(songList, (s1, s2) -> {
            boolean l1 = liked.contains(s1.getUniqueKey());
            boolean l2 = liked.contains(s2.getUniqueKey());
            if (l1 && !l2) return -1;
            if (!l1 && l2) return 1;
            return 0;
        });

        customOrderList = new ArrayList<>(customOrderPrefs.getStringSet("keys", new HashSet<>()));
    }

    private void playSong(int index, int startPositionMs) {
    if (isFinishing() || isDestroyed()) return;
    stopSeekBarUpdate();
    savePlaybackState();
    
    // ★ 核心：切歌前，清空计时起点，并强制把上一首残留的时长存盘
   // tickStartTime = 0;
   // flushPendingDuration();
   // tickStartTime = 0;
    pendingDurationMs = 0; 
    lastPositionForStats = startPositionMs; // ★ 切歌时重置起始进度
    flushPendingDuration(); 

    if (mediaPlayer != null) {
        try {
            if (mediaPlayer.isPlaying()) mediaPlayer.stop();
            mediaPlayer.release();
        } catch (Exception ignored) {}
        mediaPlayer = null;
    }

    if (songList == null || index < 0 || index >= songList.size()) {
        showToast("无效的歌曲索引");
        return;
    }

    Song song = songList.get(index);
    if (song == null) return;
    currentSong = song;
    sPlayingSongKey = song.getUniqueKey();
    sPlayingSong = song;
    lastPlayedMs = startPositionMs;

    // ★ 起播即记录“当前歌曲”，不再依赖播放进度 > 0 才保存，
    //   否则刚点开就退出（进度为 0）会丢失歌曲信息，回来变成列表第一首。
    if (appSettingsPrefs.getBoolean("save_progress", true)) {
        playbackPrefs.edit()
                .putString("last_song_key", song.getUniqueKey())
                .putInt("last_index", index)
                .apply();
        // 从 0 开始播放（切歌 / 返回列表）时清掉这首歌旧的残留进度
        if (startPositionMs <= 0) {
            getSharedPreferences("playback_prefs", MODE_PRIVATE).edit()
                    .remove("last_position_" + song.getName()).apply();
            playbackPrefs.edit().putInt("last_position", 0).apply();
        }
    }

    // ★ 核心：重置当前计时起点，并记录播放次数与单曲来源
    tickStartTime = 0;
    recordPlayCountAndSource(song);
    RecentHistory.add(this, song.getUniqueKey());

    // 原样显示歌名，绝对不对 " - " 进行切分猜歌手
    if (tvSongTitle != null) {
        tvSongTitle.setText(song.getName());
        tvSongTitle.setSelected(true);
    }
    
    if (tvArtist != null) {
        String cachedArtist = getCachedArtist(song);
        tvArtist.setText(cachedArtist != null ? cachedArtist : "加载中...");
    }
    
    if (tvLyricCurrent != null) {
        tvLyricCurrent.setText("歌词加载中...");
        tvLyricCurrent.setProgress(0f);
    }
    
    if (tvComposer != null) tvComposer.setText("作曲：未知");
    if (tvDuration != null) tvDuration.setText("00:00");
    if (tvCurrentTime != null) tvCurrentTime.setText("00:00");
    
    // 切歌时重置统计数据及翻译控件状态（翻译默认自带开启）
    translationMap.clear();
    isTranslationEnabled = true;
    hasTranslation = false;
    if (tvStats != null) tvStats.setText("❤️ 加载中...  💬 加载中...");
    if (btnTranslateLyric != null) {
        btnTranslateLyric.setText("翻译歌词：关闭");
        btnTranslateLyric.setVisibility(View.GONE);
    }
    clearLyricNeighbors();

    if (slider != null) {
        slider.setValueRange(0f, 100f, 0.001f);
        sliderRangeEnd = -1f;
    }
    // ★ 彻底清空 ImageView，防止显示上一首歌的残留封面
    if (imgAlbumCover != null) imgAlbumCover.setImageDrawable(null);
    if (imgMiniCover != null) imgMiniCover.setImageDrawable(null);
    setCoverPlaceholder();
    timedLyrics = new ArrayList<>();
    fullLyricCurrentHighlightIndex = -1;
    if (lyricsGLView != null) lyricsGLView.setLyrics(new ArrayList<>());
    refreshPlayerLyricList();

    sendBroadcast(new Intent("ACTION_SYNC_LYRICS_EMPTY"));

    try {
        if (song.getOnlineSongId() != null) {
            String songId = song.getOnlineSongId();

            // ================= 酷狗分支 =================
            if (songId.startsWith("-KUGOU_")) {
                String hash = songId.replace("-KUGOU_", "");
                String kugouApi = "http://m.kugou.com/app/i/getSongInfo.php?cmd=playInfo&hash=" + hash;

                // 关键：必须绑定到本次创建的局部实例。之前异步回调直接写静态 mediaPlayer，
                // 用户快速切歌后会写到“下一首”的新实例上，造成音频是上一首、界面是下一首。
                final MediaPlayer kugouPlayer = new MediaPlayer();
                mediaPlayer = kugouPlayer;
                kugouPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
                kugouPlayer.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);

                executor.execute(() -> {
                    try {
                        HttpURLConnection conn = (HttpURLConnection) new URL(kugouApi).openConnection();
                        conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) sb.append(line);
                        reader.close();

                        JSONObject json = new JSONObject(sb.toString());
                        String playUrl = json.optString("url", "");

                        if (playUrl.isEmpty()) {
                            runOnUiThread(() -> showToast("酷狗版权限制或VIP歌曲，无法获取直链"));
                            return;
                        }

                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()
                                    || mediaPlayer != kugouPlayer
                                    || !isCurrentSong(songId)) {
                                try { kugouPlayer.release(); } catch (Exception ignored) {}
                                return;
                            }
                            try {
                                kugouPlayer.setDataSource(playUrl);

                                final int finalStart = startPositionMs;
                                kugouPlayer.setOnPreparedListener(mp -> {
                                    if (isFinishing() || isDestroyed() || mediaPlayer != mp || !isCurrentSong(songId)) return;
                                    
                                    int duration = mp.getDuration() / 1000;
                                    if (duration > 0) {
                                        float durScaled = duration / currentSpeed;
                                        if (slider != null) {
                                            slider.setValueRange(0f, durScaled, 0.001f);
                                            slider.setValue(0f);
                                        }
                                        if (tvDuration != null) tvDuration.setText(formatTime((int) durScaled));
                                    }
                                    
                                    try {
                                        if (currentSpeed != 1.0f) {
                                            PlaybackParams params = mp.getPlaybackParams();
                                            params.setSpeed(currentSpeed);
                                            mp.setPlaybackParams(params);
                                        }
                                    } catch (Exception ignored) {}

                                    mp.start();
                                    // ★ 开始播放，启动时长统计
                                    tickStartTime = System.currentTimeMillis();

                                    if (finalStart > 0 && finalStart < mp.getDuration()) {
                                        mp.seekTo(finalStart);
                                        float startScaled = finalStart / currentSpeed / 1000f;
                                        if (slider != null) slider.setValue(startScaled);
                                        if (tvCurrentTime != null) tvCurrentTime.setText(formatTime((int) startScaled));
                                        
                                        handler.postDelayed(() -> {
                                            if (mediaPlayer == mp && Math.abs(mp.getCurrentPosition() - finalStart) > 2000) {
                                                mp.seekTo(finalStart);
                                            }
                                        }, 500);
                                    }
                                    
                                    if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
                                    startSeekBarUpdate();
                                    sendFloatingUpdate();
                                    updateNotification();

                                    // 酷狗：先取酷狗歌词，未命中再按歌名回退网易云
                                    String kugouHash = songId.replace("-KUGOU_", "");
                                    loadKugouLyricWithFallback(kugouHash, song);
                                    loadKugouCover(kugouHash, song);
                                });

                                kugouPlayer.setOnErrorListener((mp, what, extra) -> {
                                    if (mediaPlayer == kugouPlayer) {
                                        runOnUiThread(() -> Toast.makeText(this, "酷狗音频流播放失败", Toast.LENGTH_SHORT).show());
                                        releaseMediaPlayer();
                                    }
                                    return true;
                                });

                                kugouPlayer.setOnCompletionListener(mp -> {
                                    if (mediaPlayer == mp) handleCompletion();
                                });

                                kugouPlayer.prepareAsync();
                            } catch (Exception e) {
                                e.printStackTrace();
                                showToast("加载音频流失败");
                            }
                        });

                    } catch (Exception e) {
                        e.printStackTrace();
                        runOnUiThread(() -> showToast("获取酷狗直链异常"));
                    }
                });

                return;
            }

            // ================= 网易云分支 =================
            final String neteaseSongId = songId;
            final String defaultStreamUrl = "https://music.163.com/song/media/outer/url?id=" + songId + ".mp3";
            final Song neteaseSong = song;
            final int neteaseStart = startPositionMs;
            String neteaseCookie = NeteaseAccountManager.getCookie(this);
            if (!neteaseCookie.isEmpty()) {
                // 登录账号：后台换取账号权限内的直链，避免在 UI 线程发起网络请求
                executor.execute(() -> {
                    String resolved = NeteaseAccountManager.resolvePlayUrl(getApplicationContext(), neteaseSongId);
                    final String finalUrl = (resolved != null && !resolved.isEmpty())
                            ? resolved : defaultStreamUrl;
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed() || !isCurrentSong(neteaseSongId)) return;
                        startNeteasePlayback(neteaseSongId, finalUrl, neteaseStart, neteaseSong);
                    });
                });
            } else {
                startNeteasePlayback(neteaseSongId, defaultStreamUrl, neteaseStart, neteaseSong);
            }
            return;
        }

        // ================= 本地/自定义/已下载分支 =================
        File file = null;
        if (song.getCustomFilePath() != null) {
            file = new File(song.getCustomFilePath());
            if (!file.exists()) throw new Exception("自定义歌曲文件不存在");
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(file.getAbsolutePath());
        } else if (song.isDownloaded()) {
            file = new File(Environment.getExternalStorageDirectory() + "/内部存储/" + song.getName() + ".mp3");
            if (!file.exists()) { song.setDownloaded(false); throw new Exception("下载文件不存在"); }
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(file.getAbsolutePath());
        } else if (song.getFileName() != null) {
            AssetFileDescriptor afd = getAssets().openFd(song.getFileName());
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
        }
        if (mediaPlayer == null) throw new Exception("无法打开本地歌曲文件");

        mediaPlayer.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);

        final File finalFile = file;
        final Song enteringSong = song;
        final int finalStart = startPositionMs;
        final boolean hasLocalFile = file != null && file.exists();

        // 异步准备：不再在主线程同步 prepare()，避免卡顿 / ANR；准备完成后回调回主线程起播
        mediaPlayer.setOnPreparedListener(mp -> {
            if (isFinishing() || isDestroyed() || mediaPlayer != mp || enteringSong != currentSong) return;

            int duration = mp.getDuration() / 1000;
            if (duration > 0) {
                float durScaled = duration / currentSpeed;
                if (slider != null) {
                    slider.setValueRange(0f, durScaled, 0.001f);
                    slider.setValue(0f);
                }
                if (tvDuration != null) tvDuration.setText(formatTime((int) durScaled));
            }

            try {
                if (currentSpeed != 1.0f) {
                    PlaybackParams params = mp.getPlaybackParams();
                    params.setSpeed(currentSpeed);
                    mp.setPlaybackParams(params);
                }
            } catch (Exception ignored) {}

            mp.start();
            // ★ 开始播放，启动时长统计
            tickStartTime = System.currentTimeMillis();

            if (finalStart > 0 && finalStart < mp.getDuration()) {
                mp.seekTo(finalStart);
                float startScaled = finalStart / currentSpeed / 1000f;
                if (slider != null) slider.setValue(startScaled);
                if (tvCurrentTime != null) tvCurrentTime.setText(formatTime((int) startScaled));
                handler.postDelayed(() -> {
                    if (mediaPlayer == mp && Math.abs(mp.getCurrentPosition() - finalStart) > 2000) {
                        mp.seekTo(finalStart);
                    }
                }, 500);
            }

            if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
            startSeekBarUpdate();
            sendFloatingUpdate();
            updateNotification();
        });

        mediaPlayer.setOnCompletionListener(mp -> {
            if (mediaPlayer != mp) return;
            if (appSettingsPrefs.getBoolean("save_progress", true)) {
                getSharedPreferences("playback_prefs", MODE_PRIVATE).edit().remove("last_position_" + song.getName()).apply();
            }
            handleCompletion();
        });

        // 本地元数据 / 内嵌封面 / 本地歌词读取放到后台线程，避免阻塞主线程导致封面晚出、界面卡顿
        executor.execute(() -> {
            try {
                if (hasLocalFile) {
                    loadLocalSongMetadata(finalFile);
                } else {
                    runOnUiThread(() -> {
                        if (tvArtist != null && "加载中...".equals(tvArtist.getText().toString())) {
                            tvArtist.setText("未知歌手");
                        }
                    });
                }
            } catch (Exception ignored) {}
        });

        mediaPlayer.prepareAsync();

    } catch (Exception e) {
        e.printStackTrace();
        runOnUiThread(() -> Toast.makeText(this, "播放失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        releaseMediaPlayer();
    }
}

    /** 创建网易云 MediaPlayer 并起播（直链解析完成后调用）。 */
    private void startNeteasePlayback(final String songId, String streamUrl,
                                      final int startPositionMs, final Song song) {
        if (isFinishing() || isDestroyed()) return;
        // 直链是异步解析的：解析返回时可能已经切到别的歌，绝不能再释放“当前”播放器
        if (song == null || sPlayingSongKey == null
                || !sPlayingSongKey.equals(song.getUniqueKey())) return;
        try {
            if (mediaPlayer != null) {
                try {
                    if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                    mediaPlayer.release();
                } catch (Exception ignored) {}
                mediaPlayer = null;
            }
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
            java.util.Map<String, String> headers = new java.util.HashMap<>();
            String cookie = NeteaseAccountManager.getCookie(this);
            if (!cookie.isEmpty()) headers.put("Cookie", cookie);
            headers.put("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");
            headers.put("Referer", "https://music.163.com/");
            mediaPlayer.setDataSource(this, Uri.parse(streamUrl), headers);
            mediaPlayer.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);

            final int finalStart = startPositionMs;
            mediaPlayer.setOnPreparedListener(mp -> {
                if (isFinishing() || isDestroyed() || mediaPlayer != mp
                        || sPlayingSongKey == null || !sPlayingSongKey.equals(song.getUniqueKey())
                        || !isCurrentSong(songId)) return;

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || mediaPlayer != mp
                            || sPlayingSongKey == null || !sPlayingSongKey.equals(song.getUniqueKey())
                            || !isCurrentSong(songId)) return;

                    int duration = mp.getDuration() / 1000;
                    if (duration > 0) {
                        float durScaled = duration / currentSpeed;
                        if (slider != null) {
                            slider.setValueRange(0f, durScaled, 0.001f);
                            slider.setValue(0f);
                        }
                        if (tvDuration != null) tvDuration.setText(formatTime((int) durScaled));
                    }

                    try {
                        if (currentSpeed != 1.0f) {
                            PlaybackParams params = mp.getPlaybackParams();
                            params.setSpeed(currentSpeed);
                            mp.setPlaybackParams(params);
                        }
                    } catch (Exception ignored) {}

                    mp.start();
                    tickStartTime = System.currentTimeMillis();

                    if (finalStart > 0 && finalStart < mp.getDuration()) {
                        mp.seekTo(finalStart);
                        lastPlayedMs = finalStart;
                        float startScaled = finalStart / currentSpeed / 1000f;
                        if (slider != null) slider.setValue(startScaled);
                        if (tvCurrentTime != null) tvCurrentTime.setText(formatTime((int) startScaled));

                        handler.postDelayed(() -> {
                            if (mediaPlayer == mp && Math.abs(mp.getCurrentPosition() - finalStart) > 2000) {
                                mp.seekTo(finalStart);
                            }
                        }, 500);
                    }

                    if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
                    startSeekBarUpdate();
                    syncVinylSpin();
                    sendFloatingUpdate();
                    updateNotification();

                    loadSongDetail(songId);
                    try {
                        loadLyricsForSingleLine(Long.parseLong(songId));
                    } catch (NumberFormatException e) { e.printStackTrace(); }
                    fetchArtistFromWeb(songId);
                });
            });

            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                // 旧解析回调的播放器报错不能释放当前新播放器
                if (mp != mediaPlayer) return true;
                runOnUiThread(() -> Toast.makeText(this, "在线播放失败", Toast.LENGTH_SHORT).show());
                releaseMediaPlayer();
                return true;
            });

            mediaPlayer.setOnCompletionListener(mp -> {
                if (mediaPlayer != mp || !isCurrentSong(songId)
                        || sPlayingSongKey == null
                        || !sPlayingSongKey.equals(song.getUniqueKey())) return;
                if (appSettingsPrefs.getBoolean("save_progress", true) && song != null) {
                    getSharedPreferences("playback_prefs", MODE_PRIVATE).edit()
                            .remove("last_position_" + song.getName()).apply();
                }
                handleCompletion();
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            e.printStackTrace();
            runOnUiThread(() -> Toast.makeText(this, "在线播放失败", Toast.LENGTH_SHORT).show());
            releaseMediaPlayer();
        }
    }

    private void loadLocalSongMetadata(File file) {
    final Song enteringSong = currentSong;
    boolean hasCover = false;
    boolean hasArtist = false;
    MediaMetadataRetriever mmr = null;
    try {
        mmr = new MediaMetadataRetriever();
        mmr.setDataSource(file.getAbsolutePath());

        // 封面优先：先取内嵌图并降采样解码，尽快贴到黑胶中心；文字元数据随后补
        byte[] albumArt = mmr.getEmbeddedPicture();
        if (albumArt != null && imgAlbumCover != null) {
            Bitmap bitmap = decodeCoverBitmap(albumArt, 600);
            if (bitmap != null) {
                runOnUiThread(() -> {
                    if (enteringSong == currentSong) setCoverBitmap(bitmap);
                });
                hasCover = true;
            }
        }

        String artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
        String title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
        if (artist != null && !artist.isEmpty()) {
            final String finalArtist = artist;
            runOnUiThread(() -> {
                if (enteringSong == currentSong && tvArtist != null) {
                    tvArtist.setText(finalArtist);
                    cacheArtist(currentSong, finalArtist);
                }
            });
            hasArtist = true;
        }
        if (title != null && !title.isEmpty()) {
            runOnUiThread(() -> { if (enteringSong == currentSong) tvSongTitle.setText(title); });
        }
    } catch (Exception e) { e.printStackTrace(); } finally {
        if (mmr != null) { try { mmr.release(); } catch (Exception ignored) {} }
    }

    String lyricBase = file.getAbsolutePath().replaceFirst("[.][^.]+$", "");
    // 优先同目录 TTML（逐字），没有再用 LRC
    File ttmlFile = new File(lyricBase + ".ttml");
    File lrcFile = new File(lyricBase + ".lrc");
    File localLyricFile = ttmlFile.exists() ? ttmlFile : (lrcFile.exists() ? lrcFile : null);
    if (localLyricFile != null) {
        try {
            List<LyricLoader.LyricLine> lines = ttmlFile.exists() ? parseLocalTtml(ttmlFile) : null;
            if ((lines == null || lines.isEmpty()) && lrcFile.exists()) {
                lines = parseLocalLrc(lrcFile);
            }
            if (lines != null && !lines.isEmpty() && enteringSong == currentSong) {
                timedLyrics = lines;
                runOnUiThread(() -> {
                    if (enteringSong != currentSong) return;
                    refreshPlayerLyricList();
                    sendLyricsToFloatingService();
                    maybeStartAutoVocalCalibration();
                });

                // 从歌词提取兜底歌手
                if (!hasArtist) {
                    String extracted = extractArtistFromLyrics(lines);
                    if (extracted != null && !extracted.isEmpty()) {
                        runOnUiThread(() -> {
                            if (enteringSong == currentSong && tvArtist != null) tvArtist.setText(extracted);
                        });
                        hasArtist = true;
                    }
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    if (enteringSong == currentSong && (!hasArtist || !hasCover || timedLyrics.isEmpty())) {
        // 如果本地没有歌手信息，直接拿清理后的纯文件名去网络搜索
        String fileName = file.getName();
        int dotIndex = fileName.lastIndexOf('.');
        String searchTitle = (dotIndex > 0) ? fileName.substring(0, dotIndex) : fileName;
        if (!searchTitle.isEmpty()) fetchSongDetailByTitle(searchTitle);
    }
}

    private List<LyricLoader.LyricLine> parseLocalTtml(File ttmlFile) {
        try (BufferedReader reader = new BufferedReader(new FileReader(ttmlFile))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line).append('\n');
            return LyricLoader.parseTtml(sb.toString());
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private List<LyricLoader.LyricLine> parseLocalLrc(File lrcFile) {
        List<LyricLoader.LyricLine> list = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(lrcFile))) {
            Pattern pattern = Pattern.compile("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})\\]");
            String line;
            while ((line = reader.readLine()) != null) {
                Matcher matcher = pattern.matcher(line);
                if (matcher.find()) {
                    int min = Integer.parseInt(matcher.group(1));
                    int sec = Integer.parseInt(matcher.group(2));
                    String msStr = matcher.group(3);
                    if (msStr.length() == 2) msStr += "0";
                    int ms = Integer.parseInt(msStr);
                    long time = (min * 60L + sec) * 1000 + ms;
                    String text = line.substring(matcher.end()).trim();
                    if (!LyricLoader.isMetaText(text)) list.add(new LyricLoader.LyricLine(time, text));
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        Collections.sort(list, (a, b) -> Long.compare(a.time, b.time));
        LyricLoader.normalizeEndTimes(list);
        return list;
    }

    private void fetchSongDetailByTitle(String rawTitle) {
    String searchTitle = rawTitle;
    if (searchTitle.contains("::")) searchTitle = searchTitle.split("::")[0];
    searchTitle = searchTitle.replaceAll("\\(.*?\\)", "").replaceAll("（.*?）", "");
    searchTitle = searchTitle.replaceAll("\\[.*?\\]", "").replaceAll("【.*?】", "");
    searchTitle = searchTitle.replaceAll("(?i)prod\\.?.*", "");
    searchTitle = searchTitle.replaceAll("(?i)remix", "").replaceAll("(?i)feat.*", "");
    if (searchTitle.contains(" - ")) searchTitle = searchTitle.split(" - ")[0].trim();
    searchTitle = searchTitle.trim();

    final String finalSearchTitle = searchTitle;
    if (finalSearchTitle.isEmpty()) return;
    
    executor.execute(() -> {
        try {
            String encoded = URLEncoder.encode(finalSearchTitle, "UTF-8");
            String url = "http://music.163.com/api/search/get?s=" + encoded + "&type=1&offset=0&total=true&limit=1";
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close(); conn.disconnect();

            JSONObject json = new JSONObject(sb.toString());
            JSONObject result = json.optJSONObject("result");
            if (result != null) {
                JSONArray songs = result.optJSONArray("songs");
                if (songs != null && songs.length() > 0) {
                    JSONObject songObj = songs.getJSONObject(0);
                    long id = songObj.getLong("id");
                    String targetId = String.valueOf(id);
                    
                    // 立刻触发网页抓取歌手
                    fetchArtistFromWeb(targetId);
                    
                    // 加载歌词
                    loadLyricsForSingleLine(id);
                    loadAlbumCover(targetId);

                    JSONArray artists = songObj.optJSONArray("artists");
                    StringBuilder artistBuilder = new StringBuilder();
                    if (artists != null && artists.length() > 0) {
                        for (int i = 0; i < artists.length(); i++) {
                            String name = artists.getJSONObject(i).optString("name", "").trim();
                            if (!name.isEmpty()) {
                                if (artistBuilder.length() > 0) artistBuilder.append(" / ");
                                artistBuilder.append(name);
                            }
                        }
                    }
                    String finalArtist = artistBuilder.toString();
                    
                    runOnUiThread(() -> {
                        // 同样需要校验，如果在这期间用户切歌了，就不更新
                        if (isCurrentSong(targetId) || (currentSong != null && currentSong.getOnlineSongId() == null)) {
                            if (!finalArtist.isEmpty() && tvArtist != null) {
                                tvArtist.setText(finalArtist);
                                cacheArtist(currentSong, finalArtist);
                            }
                        }
                    });
                } else {
                    updateArtistIfLoading("未知歌手");
                }
            } else {
                updateArtistIfLoading("未知歌手");
            }
        } catch (Exception e) { 
            e.printStackTrace();
            updateArtistIfLoading("未知歌手");
        }
    });
}

    private void loadLyricsForSingleLine(long songId) {
    final String strSongId = String.valueOf(songId);
    if (tvLyricCurrent != null) {
        runOnUiThread(() -> tvLyricCurrent.setText("歌词加载中..."));
    }
    
    Handler timeoutHandler = new Handler(Looper.getMainLooper());
    timeoutHandler.postDelayed(() -> {
        if (isCurrentSong(strSongId) && tvLyricCurrent != null && "歌词加载中...".equals(tvLyricCurrent.getText())) {
            tvLyricCurrent.setText("暂无歌词");
            clearLyricNeighbors();
        }
    }, 8000);

    executor.execute(() -> {
        String jsonStr = null;
        String neCookie = NeteaseAccountManager.getCookie(this);
        // 尝试接口1
        try {
            String url = "https://music.163.com/api/song/lyric?id=" + songId
                    + "&lv=-1&kv=-1&tv=-1&yv=1&ytv=1&yrv=1&cp=false";
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (iPhone; CPU iPhone OS 16_6 like Mac OS X)");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            // 登录后带 Cookie 请求，部分歌曲才会返回 yrc / ttml 逐字歌词
            if (neCookie != null && !neCookie.isEmpty()) conn.setRequestProperty("Cookie", neCookie);
            conn.setConnectTimeout(5000);
            if (conn.getResponseCode() == 200) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                jsonStr = sb.toString();
            }
            conn.disconnect();
        } catch (Exception ignored) {}

        // 尝试接口2
        if (jsonStr == null || (!jsonStr.contains("\"lyric\"") && !jsonStr.contains("\"ttml\"")
                && !jsonStr.contains("\"yrc\""))) {
            try {
                String url2 = "http://music.163.com/api/song/lyric?os=pc&id=" + songId
                        + "&lv=-1&kv=-1&tv=-1&yv=1&ytv=1&yrv=1&cp=false";
                HttpURLConnection conn2 = (HttpURLConnection) new URL(url2).openConnection();
                conn2.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
                conn2.setRequestProperty("Referer", "https://music.163.com/");
                if (neCookie != null && !neCookie.isEmpty()) conn2.setRequestProperty("Cookie", neCookie);
                conn2.setConnectTimeout(5000);
                if (conn2.getResponseCode() == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn2.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    jsonStr = sb.toString();
                }
                conn2.disconnect();
            } catch (Exception ignored) {}
        }

        // ★ 切歌校验
        if (!isCurrentSong(strSongId)) return;

        if (jsonStr == null) {
            runOnUiThread(() -> {
                if (isCurrentSong(strSongId) && tvLyricCurrent != null) tvLyricCurrent.setText("暂无歌词");
                clearLyricNeighbors();
            });
            timeoutHandler.removeCallbacksAndMessages(null);
            return;
        }

        try {
            JSONObject json = new JSONObject(jsonStr);
            JSONObject lrcObj = json.optJSONObject("lrc");
            String lrc = lrcObj != null ? lrcObj.optString("lyric", "") : "";
            List<LyricLoader.LyricLine> lines = parseRichLyric(json, lrc);
            if (lines != null && !lines.isEmpty()) {
                    // ★ 切歌校验
                    if (!isCurrentSong(strSongId)) return;
                    
                    timedLyrics = lines;
                    sendLyricsToFloatingService();
                    
                    // 解析翻译歌词（翻译默认自带开启）
                    translationMap.clear();
                    isTranslationEnabled = true;
                    if (btnTranslateLyric != null) {
                        btnTranslateLyric.setText("翻译歌词:关闭");
                        btnTranslateLyric.setVisibility(View.GONE);
                    }
                    if (tvLyricTranslation != null) tvLyricTranslation.setVisibility(View.GONE);
                    
                    // ★ 新增：检测是否外文歌
                    boolean isEnglish = isEnglishSong(lines);
                    
                    JSONObject tlyricObj = json.optJSONObject("tlyric");
                    if (tlyricObj != null) {
                        String tlyric = tlyricObj.optString("lyric", "");
                        if (!tlyric.isEmpty()) {
                            List<LyricLoader.LyricLine> tLines = parseLrcString(tlyric);
                            for (LyricLoader.LyricLine tLine : tLines) {
                                translationMap.put(tLine.time, tLine.text);
                            }
                            if (!translationMap.isEmpty()) {
                                hasTranslation = true;
                            }
                        }
                    }
                    
                    // ★ 核心修改：只要检测到是外文歌（哪怕没返回翻译），或者有翻译，就显示按钮
                    if (isEnglish || hasTranslation) {
                        runOnUiThread(() -> {
                            if (isCurrentSong(strSongId) && btnTranslateLyric != null) {
                                btnTranslateLyric.setVisibility(View.VISIBLE);
                                // 如果是外文歌但网易云没给翻译，改个文案提示
                                if (!hasTranslation) {
                                    btnTranslateLyric.setText("翻译歌词:暂无官方翻译");
                                }
                            }
                        });
                    }

                    if (lyricsGLView != null) lyricsGLView.setLyrics(timedLyrics);
                    refreshPlayerLyricList();

                    timeoutHandler.removeCallbacksAndMessages(null);
                    String firstLine = lines.get(0).text;
                    runOnUiThread(() -> {
                        if (isCurrentSong(strSongId) && tvLyricCurrent != null) {
                            tvLyricCurrent.setText(firstLine);
                            tvLyricCurrent.setProgress(0f);
                        }
                        maybeStartAutoVocalCalibration();
                    });
            } else {
                    runOnUiThread(() -> {
                        // 这里只是“接口没返回歌词”，不能断言歌曲是纯音乐；真正纯音乐的 LRC
                        // 本身会带“纯音乐，请欣赏”这一行，走的是上面的有歌词分支。
                        if (isCurrentSong(strSongId) && tvLyricCurrent != null) tvLyricCurrent.setText("暂无歌词");
                        clearLyricNeighbors();
                    });
                    timeoutHandler.removeCallbacksAndMessages(null);
                }
        } catch (Exception e) {
            runOnUiThread(() -> {
                if (isCurrentSong(strSongId) && tvLyricCurrent != null) tvLyricCurrent.setText("歌词解析失败");
                clearLyricNeighbors();
            });
            timeoutHandler.removeCallbacksAndMessages(null);
        }
    });
}

/**
 * ★ 改进版：检测是否为外文（英文）歌曲
 * 直接覆盖原有的 isEnglishSong 方法即可
 */
private boolean isEnglishSong(List<LyricLoader.LyricLine> lines) {
    if (lines == null || lines.isEmpty()) return false;
    
    int englishCount = 0;
    int chineseCount = 0;
    
    // 跳过前 3 行（避开 "作词: 某某" 的干扰），最多扫描 50 行正文
    int startIndex = Math.min(3, lines.size() / 2);
    int endIndex = Math.min(startIndex + 50, lines.size());
    
    for (int i = startIndex; i < endIndex; i++) {
        String text = lines.get(i).text;
        if (text == null || text.trim().isEmpty()) continue;
        
        for (char c : text.toCharArray()) {
            // 只提取纯英文字母
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                englishCount++;
            } 
            // 只提取纯中文汉字
            else if (c >= 0x4E00 && c <= 0x9FA5) {
                chineseCount++;
            }
            // 括号、特殊符号、数字统统忽略
        }
    }
    
    int total = englishCount + chineseCount;
    if (total == 0) return false;
    
    // ★ 核心判断：英文字母超过 5 个，且英文字母占比达到 60% 以上
    // 这样即使带有 technology(呃) 这种轻微中文，也能被精准识别
    return englishCount > 5 && (englishCount / (float) total >= 0.6f);
}

    /** 尝试从歌词头几行提取歌手名 */
    private String extractArtistFromLyrics(List<LyricLoader.LyricLine> lines) {
        for (int i = 0; i < Math.min(10, lines.size()); i++) {
            String text = lines.get(i).text;
            if (text == null) continue;
            String lower = text.toLowerCase();
            if (lower.contains("作曲") || lower.contains("作词") || lower.contains("演唱")) {
                String[] parts = text.split("[:：]");
                if (parts.length > 1) {
                    String artist = parts[1].trim();
                    if (!artist.isEmpty() && !artist.contains("未知") && artist.length() < 20) {
                        return artist;
                    }
                }
            }
        }
        return null;
    }

    private List<LyricLoader.LyricLine> parseLrcString(String lrc) {
        List<LyricLoader.LyricLine> list = new ArrayList<>();
        Pattern pattern = Pattern.compile("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})\\]");
        String[] lines = lrc.split("\n");
        for (String line : lines) {
            Matcher matcher = pattern.matcher(line);
            while (matcher.find()) {
                int min = Integer.parseInt(matcher.group(1));
                int sec = Integer.parseInt(matcher.group(2));
                String msStr = matcher.group(3);
                if (msStr.length() == 2) msStr += "0";
                int ms = Integer.parseInt(msStr);
                long time = (min * 60L + sec) * 1000 + ms;
                String text = line.substring(matcher.end()).trim();
                if (!LyricLoader.isMetaText(text)) list.add(new LyricLoader.LyricLine(time, text));
            }
        }
        Collections.sort(list, (a, b) -> Long.compare(a.time, b.time));
        LyricLoader.normalizeEndTimes(list);
        return list;
    }

    private String lyricField(JSONObject json, String key) {
        if (json == null) return "";
        Object value = json.opt(key);
        if (value instanceof JSONObject) return ((JSONObject) value).optString("lyric", "");
        if (value instanceof String) return (String) value;
        return "";
    }

    /** 优先 TTML，其次 YRC 逐字，最后普通 LRC。 */
    private List<LyricLoader.LyricLine> parseRichLyric(JSONObject json, String fallbackLrc) {
        String ttml = lyricField(json, "ttml");
        if (ttml.isEmpty()) ttml = lyricField(json, "ttml2");
        if (!ttml.isEmpty()) {
            List<LyricLoader.LyricLine> parsed = LyricLoader.parseTtml(ttml);
            if (parsed != null && !parsed.isEmpty()) return parsed;
        }
        String yrc = lyricField(json, "yrc");
        if (yrc.isEmpty()) yrc = lyricField(json, "yrcl");
        if (!yrc.isEmpty()) {
            List<LyricLoader.LyricLine> parsed = LyricLoader.parseYrc(yrc);
            if (parsed != null && !parsed.isEmpty()) return parsed;
        }
        if (fallbackLrc == null || fallbackLrc.isEmpty()) return null;
        return parseLrcString(fallbackLrc);
    }

    private void sendLyricsToFloatingService() {
        if (timedLyrics != null && !timedLyrics.isEmpty()) {
            Intent intent = new Intent("ACTION_SYNC_LYRICS");
            ArrayList<Long> times = new ArrayList<>();
            ArrayList<String> texts = new ArrayList<>();
            for (LyricLoader.LyricLine line : timedLyrics) {
                times.add(line.time);
                texts.add(line.text);
            }
            intent.putExtra("lyric_times", times);
            intent.putExtra("lyric_texts", texts);
            sendBroadcast(intent);
        }
    }
    
private void recordPlayCountAndSource(Song song) {
    memTotalCount++;
    String songId = song.getOnlineSongId();
    if (songId != null && songId.startsWith("-KUGOU_")) {
        memKugouCount++;
    } else if (songId != null) {
        memNeteaseCount++;
    } else {
        memLocalCount++;
    }
    
    String songName = song.getName();
    if (songName != null && !songName.trim().isEmpty()) {
        memSongCounts.put(songName, memSongCounts.getOrDefault(songName, 0) + 1);
    }
    saveStatsToFile(); // 记录播放次数后立刻存盘
}

    private void pausePlayback() {
    if (mediaPlayer != null && mediaPlayer.isPlaying()) {
        // ★ 核心：暂停时，清空计时起点，并强制把残留的听歌时长存盘
        tickStartTime = 0; 
        flushPendingDuration();
        lastPositionForStats = mediaPlayer != null ? mediaPlayer.getCurrentPosition() : 0;

        mediaPlayer.pause();
        if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_play);
        stopSeekBarUpdate();
        syncVinylSpin();
        sendFloatingUpdate();
        updateNotification();
        savePlaybackState();
    }
}

    private void handleCompletion() {
        if (songList.isEmpty()) return;

        // ★ 歌曲自然播完：清掉这首歌的存档进度，避免下次进入又从结尾开始
        clearSavedProgress(currentSong);

        switch (repeatMode) {
            case 0: 
                currentIndex = (currentIndex + 1) % songList.size();
                playSong(currentIndex, 0);
                break;
            case 1: 
                if (mediaPlayer != null) {
                    mediaPlayer.seekTo(0);
                    mediaPlayer.start();
                    startSeekBarUpdate();
                }
                break;
            case 2: 
                if (songList.size() > 1) {
                    Random random = new Random();
                    int newIndex;
                    do {
                        newIndex = random.nextInt(songList.size());
                    } while (newIndex == currentIndex);
                    currentIndex = newIndex;
                }
                playSong(currentIndex, 0);
                break;
            case 3: 
                if (currentIndex < songList.size() - 1) {
                    currentIndex++;
                    playSong(currentIndex, 0);
                } else {
                    releaseMediaPlayer();
                    clearSavedProgress(currentSong);
                    updateSongInfo();
                    if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
                    if (slider != null) slider.setValue(0f);
                    if (tvDuration != null) tvDuration.setText("00:00");
                    if (tvCurrentTime != null) tvCurrentTime.setText("00:00");
                    stopSeekBarUpdate();
                    sendFloatingUpdate();
                    updateNotification();
                }
                break;
            case 4: 
                nextSong();
                break;
        }
    }

    private void updateSongInfo() {
        if (currentIndex < 0 || currentIndex >= songList.size()) return;
        Song song = songList.get(currentIndex);
        tvSongTitle.setText(song.getName());
        tvArtist.setText("未知歌手");
        tvComposer.setText("作曲：未知");
        updateLikeIcon();
        syncMiniInfo();
    }

    // 同步迷你条（歌词视图）上的歌名 / 歌手
    private void refreshLyricNeighbors(int idx) {
        if (timedLyrics == null || timedLyrics.isEmpty()) return;
        if (tvLyricPrev != null) tvLyricPrev.setText(idx > 0 ? timedLyrics.get(idx - 1).text : "");
        if (tvLyricNext != null) tvLyricNext.setText(idx + 1 < timedLyrics.size() ? timedLyrics.get(idx + 1).text : "");
    }

    // 清空上下句与翻译行，避免切到无歌词歌曲时残留上一首歌词
    private void clearLyricNeighbors() {
        if (tvLyricPrev != null) tvLyricPrev.setText("");
        if (tvLyricNext != null) tvLyricNext.setText("");
        if (tvLyricTranslation != null) {
            tvLyricTranslation.setText("");
            tvLyricTranslation.setVisibility(View.GONE);
        }
    }

    // 重新加载歌词后刷新主界面列表
    private void refreshPlayerLyricList() {
        if (playerLyricAdapter == null) return;
        currentLyricPos = -1;
        lastScrolledLyricIdx = -1;
        final List<LyricLoader.LyricLine> snapshot = timedLyrics;
        runOnUiThread(() -> {
            if (playerLyricAdapter != null) playerLyricAdapter.setLines(snapshot);
            updateEmptyLyricHint();
        });
    }

    // 高亮当前句并滚动到可视区域（尽量居中）
    private void updatePlayerLyricList(int idx) {
        long pos = 0;
        if (mediaPlayer != null) {
            try { pos = mediaPlayer.getCurrentPosition(); } catch (Exception ignored) {}
        }
        updatePlayerLyricList(idx, pos);
    }

    // 带播放位置的高亮刷新：逐字歌词靠这个位置计算当前唱到第几个字
    private void updatePlayerLyricList(int idx, long positionMs) {
        if (playerLyricAdapter == null) return;
        currentLyricPos = idx;
        runOnUiThread(() -> {
            if (playerLyricAdapter == null) return;
            long curPos = positionMs;
            if (curPos <= 0 && mediaPlayer != null) {
                try { curPos = mediaPlayer.getCurrentPosition(); } catch (Exception ignored) {}
            }
            playerLyricAdapter.setCurrent(idx, curPos);
            if (rvPlayerLyrics == null || idx < 0) return;
            // 只有切换到新的一句才重新定位；同一句不重复滚动，避免列表每帧回弹、下坠
            int oldIdx = lastScrolledLyricIdx;
            boolean changed = idx != oldIdx;
            lastScrolledLyricIdx = idx;
            if (!changed) return;
            rvPlayerLyrics.post(() -> {
                if (rvPlayerLyrics == null) return;
                RecyclerView.LayoutManager lm = rvPlayerLyrics.getLayoutManager();
                if (!(lm instanceof LinearLayoutManager)) {
                    rvPlayerLyrics.smoothScrollToPosition(idx);
                    return;
                }
                LinearLayoutManager llm = (LinearLayoutManager) lm;
                float density = getResources().getDisplayMetrics().density;
                int halfItem = (int) (32 * density);
                int centerOffset = Math.max(0, rvPlayerLyrics.getHeight() / 2 - halfItem);

                // 首次进入、切歌或拖动进度条造成的大跨度跳转：直接定位居中，避免长距离缓慢滚动
                boolean largeJump = oldIdx < 0 || Math.abs(idx - oldIdx) > 2;
                // 快歌相邻两句间隔很短：直接居中定位，不用平滑动画，避免动画叠动画造成列表拖尾、跟不上时间戳
                boolean fastLine = false;
                if (!largeJump && oldIdx >= 0 && timedLyrics != null
                        && oldIdx < timedLyrics.size() && idx < timedLyrics.size()) {
                    long gap = timedLyrics.get(idx).time - timedLyrics.get(oldIdx).time;
                    fastLine = gap >= 0 && gap < 1200L;
                }
                if (largeJump || fastLine) {
                    llm.scrollToPositionWithOffset(idx, centerOffset);
                } else {
                    // 常规慢速一句句推进：平滑滚动到居中，形成“跟着阅读往下走”的感觉
                    CenterSmoothScroller scroller = new CenterSmoothScroller(this, centerOffset);
                    scroller.setTargetPosition(idx);
                    llm.startSmoothScroll(scroller);
                }
            });
        });
    }

    // 舒缓居中滚动器：把目标句平滑滚动到列表垂直居中位置，速度比默认更慢、更有阅读跟随感
    private class CenterSmoothScroller extends LinearSmoothScroller {
        private final int centerOffset;

        CenterSmoothScroller(Context context, int centerOffset) {
            super(context);
            this.centerOffset = centerOffset;
        }

        @Override
        protected int getVerticalSnapPreference() {
            return SNAP_TO_ANY;
        }

        @Override
        public int calculateDyToMakeVisible(View view, int snapPreference) {
            RecyclerView.LayoutManager lm = getLayoutManager();
            if (!(lm instanceof LinearLayoutManager)) {
                return super.calculateDyToMakeVisible(view, snapPreference);
            }
            LinearLayoutManager llm = (LinearLayoutManager) lm;
            int childTop = llm.getDecoratedTop(view);
            int childBottom = llm.getDecoratedBottom(view);
            int childCenter = (childTop + childBottom) / 2;
            int parentCenter = rvPlayerLyrics.getHeight() / 2;
            // 以子项实际高度居中，带译文的长句也能准确落到中央
            return parentCenter - childCenter;
        }

        @Override
        protected float calculateSpeedPerPixel(DisplayMetrics displayMetrics) {
            // ms/px，数值越大滚动越慢；取较小值让列表紧跟 LRC 时间戳推进，快歌不拖尾
            return 16f / displayMetrics.density;
        }
    }

    // 无歌词时在列表区给出空态提示，避免一片空白被误认为“不显示”
    private void updateEmptyLyricHint() {
        if (rvPlayerLyrics == null) return;
        boolean empty = timedLyrics == null || timedLyrics.isEmpty();
        TextView hint = findViewById(R.id.tv_lyric_empty);
        if (hint != null) hint.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void syncMiniInfo() {
        if (tvMiniTitle != null && tvSongTitle != null) {
            tvMiniTitle.setText(tvSongTitle.getText());
        }
        if (tvMiniArtist != null && tvArtist != null) {
            tvMiniArtist.setText(tvArtist.getText());
        }
    }

    // 切换 封面视图 / 歌词视图
    private void toggleCoverLyric() {
        showingLyric = !showingLyric;
        if (coverPanel != null) coverPanel.setVisibility(showingLyric ? View.GONE : View.VISIBLE);
        if (lyricPanel != null) lyricPanel.setVisibility(showingLyric ? View.VISIBLE : View.GONE);
        if (showingLyric) {
            syncMiniInfo();
            // 进入歌词视图时立即按当前播放位置刷新一次高亮与居中，避免进入后仍是空白/无高亮
            if (timedLyrics != null && !timedLyrics.isEmpty() && mediaPlayer != null) {
                try {
                    long pos = mediaPlayer.getCurrentPosition();
                    int idx = getCurrentLyricIndex(pos);
                    if (idx >= 0 && idx < timedLyrics.size()) updatePlayerLyricList(idx, pos);
                } catch (Exception ignored) {}
            }
            updateEmptyLyricHint();
        }
    }

    // 封面持久缓存目录：放在应用私有 filesDir，系统清理缓存时不会被删除，下次播放无需重新下载
    private File getCoverCacheDir() {
        File dir = new File(getFilesDir(), "album_covers");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    // 按目标宽度采样解码封面，避免大图全尺寸解码造成卡顿/OOM，加快加载
    private Bitmap decodeCoverBitmap(File file, int reqWidth) {
        if (file == null || !file.exists() || file.length() <= 0) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
            opts.inSampleSize = Math.max(1, Math.round(opts.outWidth / (float) reqWidth));
            opts.inJustDecodeBounds = false;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Exception e) {
            return null;
        }
    }

    // 内嵌封面字节数组降采样解码，逻辑与文件版本一致，避免全尺寸解码拖慢黑胶中心封面
    private Bitmap decodeCoverBitmap(byte[] data, int reqWidth) {
        if (data == null || data.length == 0) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, opts);
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
            opts.inSampleSize = Math.max(1, Math.round(opts.outWidth / (float) reqWidth));
            opts.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (Exception e) {
            return null;
        }
    }

    // 应用 assets/bn.ttf 自定义字体（缺失时自动回退默认字体）
    private void applyAppFont() {
        android.graphics.Typeface tf = FontManager.get(this);
        applyTypeface(tvSongTitle, tf, android.graphics.Typeface.BOLD);
        applyTypeface(tvArtist, tf, android.graphics.Typeface.NORMAL);
        applyTypeface(tvLyricTranslation, tf, android.graphics.Typeface.NORMAL);
        applyTypeface(tvComposer, tf, android.graphics.Typeface.NORMAL);
        applyTypeface(tvDuration, tf, android.graphics.Typeface.NORMAL);
        applyTypeface(tvCurrentTime, tf, android.graphics.Typeface.NORMAL);
        applyTypeface(tvSpeed, tf, android.graphics.Typeface.NORMAL);
        applyTypeface(tvMiniTitle, tf, android.graphics.Typeface.BOLD);
        applyTypeface(tvMiniArtist, tf, android.graphics.Typeface.NORMAL);
    }

    private void applyTypeface(TextView tv, android.graphics.Typeface tf, int style) {
        if (tv != null) tv.setTypeface(tf, style);
    }

    // 歌手名缓存：下次进入直接显示，避免等待网络解析
    private String getCachedArtist(Song song) {
        if (song == null) return null;
        SharedPreferences p = getSharedPreferences("artist_cache", MODE_PRIVATE);
        String v = p.getString(song.getUniqueKey(), null);
        return (v == null || v.trim().isEmpty()) ? null : v.trim();
    }

    private void cacheArtist(Song song, String artist) {
        if (song == null || artist == null) return;
        String a = artist.trim();
        if (a.isEmpty() || a.equals("未知歌手") || a.equals("加载中...")) return;
        getSharedPreferences("artist_cache", MODE_PRIVATE).edit()
                .putString(song.getUniqueKey(), a).apply();
    }

    // 同步大封面与迷你封面
    private void setCoverBitmap(Bitmap bitmap) {
        currentCoverBitmap = bitmap;
        if (imgAlbumCover != null) imgAlbumCover.setImageBitmap(bitmap);
        if (imgMiniCover != null) imgMiniCover.setImageBitmap(bitmap);
        ThemeUtils.applyImageNightOverlay(imgAlbumCover);
        ThemeUtils.applyImageNightOverlay(imgMiniCover);
        updateVinylLabel();
        if (bitmap == null) {
            applyDefaultPalette();
            return;
        }
        try {
            // 莫奈取色：从封面像素提取主色，异步生成配色方案
            Palette.from(bitmap).maximumColorCount(32).generate(palette -> {
                if (palette != null) {
                    applyDynamicPalette(palette);
                } else {
                    applyDefaultPalette();
                }
            });
        } catch (Throwable t) {
            applyDefaultPalette();
        }
    }

    private void setCoverPlaceholder() {
        currentCoverBitmap = null;
        if (imgAlbumCover != null) imgAlbumCover.setImageResource(android.R.drawable.ic_menu_gallery);
        if (imgMiniCover != null) imgMiniCover.setImageResource(android.R.drawable.ic_menu_gallery);
        updateVinylLabel();
        applyDefaultPalette();
    }

    // 从 Palette 提取并派生配色：背景渐变三端、圆按钮底色、按钮图标色
    private void applyDynamicPalette(Palette p) {
        Palette.Swatch dom = p.getDominantSwatch();
        Palette.Swatch vib = p.getVibrantSwatch();
        Palette.Swatch dark = p.getDarkVibrantSwatch() != null ? p.getDarkVibrantSwatch() : p.getDarkMutedSwatch();
        Palette.Swatch light = p.getLightMutedSwatch() != null ? p.getLightMutedSwatch() : p.getLightVibrantSwatch();
        Palette.Swatch muted = p.getMutedSwatch() != null ? p.getMutedSwatch() : dom;

        int base = rgb(dom, rgb(vib, rgb(muted, dynMid)));
        int baseDark = rgb(dark, ColorUtils.blendARGB(base, Color.BLACK, 0.45f));
        int baseLight = rgb(light, ColorUtils.blendARGB(base, Color.WHITE, 0.55f));
        int buttonBg = ColorUtils.blendARGB(baseLight, Color.WHITE, 0.32f);
        int onBtn = ColorUtils.blendARGB(baseDark, Color.BLACK, 0.12f);

        dynDark = baseDark;
        dynMid = base;
        dynLight = baseLight;
        dynButton = buttonBg;
        dynOnButton = onBtn;
        dynSheetBg = ColorUtils.blendARGB(baseLight, Color.WHITE, 0.55f);

        runOnUiThread(() -> {
            if (rootPlayer != null) {
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{baseDark, base, baseLight});
                rootPlayer.setBackground(g);
            }
            getWindow().setNavigationBarColor(baseDark);
            applyButtonTints();
            matchVinylTexture(currentCoverBitmap);
        });
    }

    // 黑胶显隐切换：开启时隐藏原方形封面，展示旋转唱片；关闭时恢复封面
    private void applyVinylVisibility() {
        if (vinylDisc == null) return;
        boolean show = vinylEnabled;
        vinylDisc.setVisibility(show ? View.VISIBLE : View.GONE);
        if (imgAlbumCover != null) imgAlbumCover.setVisibility(show ? View.GONE : View.VISIBLE);
        // 黑胶为圆形碟片：开启时把方形卡片底色置透明，消除圆盘四角露出的深色方块空隙；
        // 关闭（方形封面）时恢复原暖棕底色。
        if (cardSongInfo != null) {
            cardSongInfo.setCardBackgroundColor(show ? 0x00000000 : 0xFF2A211D);
            // 圆形碟片不需要方形卡片的抬升阴影，避免圆盘外残留方形投影
            cardSongInfo.setCardElevation(show ? 0f : dpToPx(10));
        }
        if (show) {
            updateVinylLabel();
            matchVinylTexture(currentCoverBitmap);
            syncVinylSpin();
        }
    }

    private void updateVinylLabel() {
        if (vinylDisc != null) vinylDisc.setLabel(currentCoverBitmap);
    }

    // 按封面色板匹配最近纹理（Cirro 思路：用封面位图本身取色板，而非派生主题色），后台线程解码
    private void matchVinylTexture(Bitmap cover) {
        if (vinylDisc == null || !vinylEnabled) return;
        new Thread(() -> {
            try {
                String file = com.vkbivp.VinylMatcher.matchFile(this, cover);
                if (file == null) return;
                android.graphics.Bitmap tex = com.vkbivp.VinylMatcher.getTexture(this, file, 480);
                runOnUiThread(() -> {
                    if (vinylDisc != null) vinylDisc.setTexture(tex);
                });
            } catch (Throwable ignored) {}
        }).start();
    }

    // 唱片随播放状态旋转 / 暂停
    private void syncVinylSpin() {
        if (vinylDisc == null || !vinylEnabled) return;
        boolean playing = false;
        try { playing = mediaPlayer != null && mediaPlayer.isPlaying(); } catch (Exception ignored) {}
        vinylDisc.setSpinning(playing);
    }

    // 无封面 / 取色失败时回退到默认暖棕配色
    private void applyDefaultPalette() {
        dynDark = 0xFF4B3E38;
        dynMid = 0xFF7E675C;
        dynLight = 0xFFD9C5B9;
        dynButton = 0xFFF3DDD4;
        dynOnButton = 0xFF5A443B;
        dynSheetBg = 0xFFF7EDE7;
        runOnUiThread(() -> {
            if (rootPlayer != null) rootPlayer.setBackgroundResource(R.drawable.bg_player_gradient);
            getWindow().setNavigationBarColor(dynDark);
            applyButtonTints();
        });
    }

    private int rgb(Palette.Swatch sw, int def) {
        return sw == null ? def : sw.getRgb();
    }

    // 把派生配色应用到圆按钮底色与图标色；大播放键用深色底 + 浅色图标
    private void applyButtonTints() {
        tintCircleButton(btnLike, dynButton, dynOnButton);
        tintCircleButton(btnMore, dynButton, dynOnButton);
        tintCircleButton(ivLikeMini, dynButton, dynOnButton);
        tintCircleButton(ivMoreMini, dynButton, dynOnButton);
        tintCircleButton(btnPrev, dynButton, dynOnButton);
        tintCircleButton(btnNext, dynButton, dynOnButton);
        tintCircleButton(btnToggleView, dynButton, dynOnButton);
        tintCircleButton(btnPlaceholder, dynButton, dynOnButton);
        tintCircleButton(btnSettings, dynButton, dynOnButton);

        if (btnPlayPause != null) {
            btnPlayPause.setBackgroundTintList(ColorStateList.valueOf(dynDark));
            btnPlayPause.setImageTintList(ColorStateList.valueOf(0xFFF3DDD4));
        }
    }

    private void tintCircleButton(View v, int bg, int iconTint) {
        if (v == null) return;
        v.setBackgroundTintList(ColorStateList.valueOf(bg));
        if (v instanceof ImageView) {
            ((ImageView) v).setImageTintList(ColorStateList.valueOf(iconTint));
        }
    }

    // ★ 三点弹出的底部弹窗（非对话框）
    // 底部抽屉配置：仅平板强制铺满宽度、直接展开避免只露出一行被遮挡；普通手机保持系统默认抽屉行为
    private void setupBottomSheet(com.google.android.material.bottomsheet.BottomSheetDialog dialog) {
        if (dialog == null) return;
        if (dialog.getWindow() != null) {
            dialog.getWindow().setWindowAnimations(R.style.SheetMotionAnimation);
        }
        if (!ThemeUtils.isTablet(this)) return;
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setDimAmount(0.5f);
        }
        try {
            com.google.android.material.bottomsheet.BottomSheetBehavior<android.widget.FrameLayout> behavior = dialog.getBehavior();
            behavior.setSkipCollapsed(true);
            behavior.setPeekHeight(com.google.android.material.bottomsheet.BottomSheetBehavior.PEEK_HEIGHT_AUTO);
        } catch (Exception ignored) {}
    }

    // ==================== MDX-Net 人声分离 / 逐字歌词校准 ====================

    /** 在线网易云歌曲没有本地文件时，先把外链音频缓存到 cacheDir 再分离。 */
    private File ensureVocalSourceAudio(String songId, String songName) throws IOException {
        if (songId == null || songId.trim().isEmpty()) throw new IOException("没有在线歌曲 ID");
        File dir = new File(getCacheDir(), "mdx_audio");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("无法创建音频缓存目录");
        String safeName = (songName == null ? "song" : songName).replaceAll("[\\\\/:*?\"<>|]", "_");
        if (safeName.length() > 50) safeName = safeName.substring(0, 50);
        String safeId = songId.replaceAll("[^0-9a-zA-Z_-]", "_");
        File target = new File(dir, safeId + "_" + safeName + ".mp3");
        if (target.isFile() && target.length() > 20_000) return target;

        String baseUrl = "https://music.163.com/song/media/outer/url?id=" + songId + ".mp3";
        URL url = new URL(baseUrl);
        HttpURLConnection conn = null;
        for (int redirect = 0; redirect < 5; redirect++) {
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            String cookie = NeteaseAccountManager.getCookie(getApplicationContext());
            if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.isEmpty()) throw new IOException("音频重定向地址为空");
                url = new URL(url, location);
                continue;
            }
            if (code != 200) {
                conn.disconnect();
                throw new IOException("音频服务器返回 " + code);
            }
            String contentType = conn.getContentType();
            if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("text/")) {
                conn.disconnect();
                throw new IOException("该歌曲没有可用的音频外链");
            }
            File tmp = new File(dir, target.getName() + ".part");
            if (tmp.exists()) tmp.delete();
            try (InputStream is = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(tmp)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) != -1) fos.write(buf, 0, len);
                fos.flush();
            } finally {
                conn.disconnect();
            }
            if (tmp.length() < 20_000) {
                tmp.delete();
                throw new IOException("音频文件为空或被版权限制");
            }
            try (FileInputStream fis = new FileInputStream(tmp)) {
                byte[] head = new byte[8];
                int n = fis.read(head);
                if (n > 0 && head[0] == '<') {
                    tmp.delete();
                    throw new IOException("该歌曲返回了网页而不是音频");
                }
            }
            if (target.exists()) target.delete();
            if (!tmp.renameTo(target)) throw new IOException("音频缓存写入失败");
            return target;
        }
        throw new IOException("音频重定向次数过多");
    }

    private void maybeStartAutoVocalCalibration() {
        try {
            if (currentSong == null || appSettingsPrefs == null) return;
            if (!appSettingsPrefs.getBoolean("mdx_vocal_calibration", false)) return;
            String key = currentSong.getUniqueKey();
            if (key == null || key.equals(vocalCalibrationDoneKey) || key.equals(vocalCalibrationSongKey)) return;
            if (timedLyrics == null || timedLyrics.isEmpty()) return;
            boolean needsWords = false;
            for (LyricLoader.LyricLine line : timedLyrics) {
                if (line != null && line.text != null && !line.text.isEmpty()
                        && (line.words == null || line.words.isEmpty())) {
                    needsWords = true;
                    break;
                }
            }
            if (!needsWords) return;
            if (currentSong.getCustomFilePath() == null) return;
            startVocalCalibration(false);
        } catch (Exception e) {
            Log.e("VocalCalibration", "自动校准启动失败", e);
        }
    }

    /**
     * @param manual true 表示用户从菜单主动触发；false 表示设置里的自动校准
     */
    private void startVocalCalibration(boolean manual) {
        if (currentSong == null) {
            if (manual) showToast("当前没有歌曲");
            return;
        }
        String path = currentSong.getCustomFilePath();
        String onlineId = currentSong.getOnlineSongId();
        boolean canFetchOnline = onlineId != null && !onlineId.trim().isEmpty()
                && !onlineId.startsWith("-KUGOU_");
        File localAudio = path == null || path.trim().isEmpty() ? null : new File(path);
        if ((localAudio == null || !localAudio.isFile() || localAudio.length() <= 0) && !canFetchOnline) {
            if (manual) showToast("该歌曲没有可用的音频源，请先下载后再校准");
            return;
        }
        if (vocalCalibrationRunning) {
            if (manual) showToast("人声分离正在进行，请稍候");
            return;
        }

        final String songKey = currentSong.getUniqueKey();
        final String songName = currentSong.getName();
        final String onlineIdFinal = onlineId;
        float[] cached = vocalEnvelopeCache.get(songKey);
        if (cached != null) {
            vocalCalibrationDoneKey = songKey;
            applyVocalEnvelope(songKey, cached, manual);
            return;
        }

        vocalCalibrationRunning = true;
        vocalCalibrationSongKey = songKey;
        if (manual) showToast("MDX-Net 人声分离开始，耗时取决于歌曲长度");

        Context app = getApplicationContext();
        vocalExecutor.execute(() -> {
            boolean ok = false;
            String error = null;
            float[] env = null;
            try {
                File audio = localAudio;
                if (audio == null || !audio.isFile() || audio.length() <= 0) {
                    runOnUiThread(() -> {
                        if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                        showToast("正在缓存在线音频，用于人声分离");
                    });
                    audio = ensureVocalSourceAudio(onlineIdFinal, songName);
                }
                env = MdxVocalSeparator.buildVocalEnvelope(app, audio, (percent, message) -> {
                    if (percent == 12 || percent == 48 || percent == 80 || percent == 96) {
                        final String msg = message + "（" + percent + "%）";
                        runOnUiThread(() -> {
                            if (!isFinishing() && songKey.equals(currentSong != null ? currentSong.getUniqueKey() : null)) {
                                showToast(msg);
                            }
                        });
                    }
                });
                ok = env != null && env.length > 4;
                if (!ok) error = "没有拿到有效人声包络";
            } catch (Throwable t) {
                error = t.getMessage();
                Log.e("VocalCalibration", "MDX-Net 分离失败", t);
            } finally {
                vocalCalibrationRunning = false;
            }

            final float[] finalEnv = env;
            final String finalError = error == null ? "未知错误" : error;
            if (ok && finalEnv != null) {
                vocalEnvelopeCache.put(songKey, finalEnv);
                vocalCalibrationDoneKey = songKey;
                runOnUiThread(() -> {
                    if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                    if (currentSong == null || !songKey.equals(currentSong.getUniqueKey())) return;
                    applyVocalEnvelope(songKey, finalEnv, manual);
                });
            } else {
                runOnUiThread(() -> {
                    if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                    showToast("人声分离失败：" + finalError);
                });
            }
        });
    }

    private void applyVocalEnvelope(String songKey, float[] envelope, boolean manual) {
        if (timedLyrics == null || timedLyrics.isEmpty()) {
            if (manual) showToast("暂无歌词，先等歌词加载完成");
            return;
        }
        List<LyricLoader.LyricLine> refined = VocalLyricRefiner.refine(timedLyrics, envelope, 20);
        if (refined == null || refined == timedLyrics) return;
        // 只有原本没有逐字时间轴、现在被补出来的行才算真正校准过；
        // 已有 TTML/YRC 的行保持原样，不能误报“已校准”。
        boolean generated = false;
        int count = Math.min(timedLyrics.size(), refined.size());
        for (int i = 0; i < count; i++) {
            LyricLoader.LyricLine oldLine = timedLyrics.get(i);
            LyricLoader.LyricLine newLine = refined.get(i);
            if (oldLine != null && newLine != null
                    && (oldLine.words == null || oldLine.words.isEmpty())
                    && newLine.words != null && !newLine.words.isEmpty()) {
                generated = true;
                break;
            }
        }
        if (!generated) {
            if (manual) showToast("当前歌词已有逐字时间轴，已保留原有时间");
            return;
        }
        timedLyrics = refined;
        if (lyricsGLView != null) lyricsGLView.setLyrics(timedLyrics);
        refreshPlayerLyricList();
        sendLyricsToFloatingService();
        if (manual) showToast("已按人声能量校准逐字歌词");
    }

    private void showMoreBottomSheet() {
        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dpToPx(20), dpToPx(20), dpToPx(20), dpToPx(28));
        root.setBackgroundColor(dynSheetBg);

        // 顶部两大按钮：喜爱 / 分享
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout favBtn = buildSheetBigAction(R.drawable.ic_hexagon_star, "喜爱", v -> {
            toggleLike();
            dialog.dismiss();
        });
        LinearLayout shareBtn = buildSheetBigAction(R.drawable.ic_share, "分享", v -> {
            dialog.dismiss();
            showShareDialog();
        });
        LinearLayout.LayoutParams favLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams shareLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        shareLp.leftMargin = dpToPx(14);
        topRow.addView(favBtn, favLp);
        topRow.addView(shareBtn, shareLp);
        root.addView(topRow);

        // 列表项
        root.addView(buildSheetItem(R.drawable.ic_download, "下载", null, v -> {
            dialog.dismiss();
            showDownloadDialog();
        }));
        String albumName = currentSong != null ? currentSong.getName() : null;
        root.addView(buildSheetItem(R.drawable.ic_daily, "前往专辑", albumName, v -> {
            dialog.dismiss();
            openAlbumFromCurrentSong();
        }));
        String artistName = tvArtist != null ? tvArtist.getText().toString() : null;
        root.addView(buildSheetItem(R.drawable.ic_singer, "前往艺人", artistName, v -> {
            dialog.dismiss();
            openArtistFromCurrentSong();
        }));
        root.addView(buildSheetItem(R.drawable.ic_timer, "定时关闭", null, v -> showSleepTimerDialog()));
        root.addView(buildSheetItem(R.drawable.ic_daily, "人声分离校准歌词（MDX-Net）", null, v -> {
            dialog.dismiss();
            startVocalCalibration(true);
        }));
        root.addView(buildSheetItem(R.drawable.ic_share, "二维码分享歌曲", null, v -> {
            dialog.dismiss();
            showShareQrDialog();
        }));

        dialog.setContentView(root);
        setupBottomSheet(dialog);
        dialog.show();
        FontUtils.applyDialog(dialog);
    }

    private interface SongMetaCallback {
        void onReady(long id, String title, String cover);
    }

    private void fetchCurrentSongMeta(SongMetaCallback cb, boolean wantAlbum) {
        if (currentSong == null || currentSong.getOnlineSongId() == null) {
            showToast("本地歌曲暂不支持查看" + (wantAlbum ? "专辑" : "艺人"));
            return;
        }
        final String idStr = currentSong.getOnlineSongId();
        executor.execute(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                String urlStr = "https://music.163.com/api/song/detail?ids=[" + idStr + "]";
                conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setRequestProperty("Referer", "https://music.163.com/");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                if (conn.getResponseCode() != 200) {
                    postMetaFail();
                    return;
                }
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);

                JSONObject json = new JSONObject(sb.toString());
                JSONArray songs = json.optJSONArray("songs");
                if (songs == null || songs.length() == 0) {
                    postMetaFail();
                    return;
                }
                JSONObject songObj = songs.getJSONObject(0);

                long rid = -1;
                String title = "";
                String cover = "";
                if (wantAlbum) {
                    JSONObject al = songObj.optJSONObject("al");
                    if (al == null) al = songObj.optJSONObject("album");
                    if (al != null) {
                        rid = al.optLong("id", -1);
                        title = al.optString("name", "专辑");
                        cover = al.optString("picUrl", "");
                    }
                } else {
                    JSONArray ar = songObj.optJSONArray("ar");
                    if (ar == null) ar = songObj.optJSONArray("artists");
                    if (ar != null && ar.length() > 0) {
                        JSONObject a0 = ar.getJSONObject(0);
                        rid = a0.optLong("id", -1);
                        title = a0.optString("name", "歌手");
                        cover = a0.optString("picUrl", "");
                        if (cover.isEmpty()) cover = a0.optString("img1v1Url", "");
                    }
                }

                final long fId = rid;
                final String fTitle = title;
                final String fCover = cover;
                runOnUiThread(() -> {
                    if (fId < 0) {
                        showToast("未找到对应" + (wantAlbum ? "专辑" : "艺人"));
                        return;
                    }
                    cb.onReady(fId, fTitle, fCover);
                });
            } catch (Exception e) {
                postMetaFail();
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            }
        });
    }

    private void postMetaFail() {
        runOnUiThread(() -> showToast("网络异常，暂无法打开"));
    }

    /** 把当前歌曲与进度带给专辑详情页，返回播放页时原样带回。 */
    private void attachPlaybackStateToDetailIntent(Intent intent) {
        if (intent == null || currentSong == null) return;
        intent.putExtra("play_song_key", currentSong.getUniqueKey());
        int pos = lastPlayedMs;
        if (mediaPlayer != null) {
            try {
                int cur = mediaPlayer.getCurrentPosition();
                int dur = mediaPlayer.getDuration();
                if (cur > 0) {
                    // 结尾 0.8 秒内视作已播完，避免恢复时一进去就触发完成、跳到别的歌
                    pos = (dur > 0 && cur >= dur - 800) ? 0 : cur;
                }
            } catch (Exception ignored) {}
        }
        if (pos > 0) intent.putExtra("play_position_ms", pos);
    }

    private void openAlbumFromCurrentSong() {
        fetchCurrentSongMeta((id, title, cover) -> {
            Intent intent = new Intent(Player2Activity.this, HomeActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            intent.putExtra("open_kind", "album");
            intent.putExtra("open_id", id);
            intent.putExtra("open_title", title);
            intent.putExtra("open_cover", cover);
            intent.putExtra("open_from_player", true);
            attachPlaybackStateToDetailIntent(intent);
            startActivity(intent);
            finish();
        }, true);
    }

    private void openArtistFromCurrentSong() {
        fetchCurrentSongMeta((id, title, cover) -> {
            Intent intent = new Intent(Player2Activity.this, HomeActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            intent.putExtra("open_kind", "artist");
            intent.putExtra("open_id", id);
            intent.putExtra("open_title", title);
            intent.putExtra("open_cover", cover);
            intent.putExtra("open_from_player", true);
            attachPlaybackStateToDetailIntent(intent);
            startActivity(intent);
            finish();
        }, false);
    }

    private LinearLayout buildSheetBigAction(int iconRes, String label, View.OnClickListener listener) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setBackgroundResource(R.drawable.bg_sheet_action);
        item.setBackgroundTintList(ColorStateList.valueOf(dynButton));
        item.setPadding(dpToPx(16), dpToPx(18), dpToPx(16), dpToPx(18));
        item.setClickable(true);
        item.setOnClickListener(listener);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(dynOnButton);
        int sz = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 26, getResources().getDisplayMetrics());
        icon.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        item.addView(icon);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(15);
        tv.setTextColor(contrastTextColor(dynSheetBg));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dpToPx(8), 0, 0);
        item.addView(tv);
        return item;
    }

    private LinearLayout buildSheetItem(int iconRes, String title, String subtitle, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dpToPx(4), dpToPx(14), dpToPx(4), dpToPx(14));
        row.setClickable(true);
        row.setOnClickListener(listener);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(dynOnButton);
        int sz = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 24, getResources().getDisplayMetrics());
        icon.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        row.addView(icon);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.leftMargin = dpToPx(16);
        col.setLayoutParams(colLp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(16);
        t.setTextColor(contrastTextColor(dynSheetBg));
        col.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = new TextView(this);
            s.setText(subtitle);
            s.setTextSize(13);
            s.setTextColor(contrastSubColor(dynSheetBg));
            s.setPadding(0, dpToPx(2), 0, 0);
            col.addView(s);
        }
        row.addView(col);
        return row;
    }

    private void addToPlaylist() {
        if (currentSong == null) return;
        String key = currentSong.getUniqueKey();
        Set<String> set = new HashSet<>(customOrderPrefs.getStringSet("keys", new HashSet<>()));
        if (set.contains(key)) {
            showToast("已在播放列表中");
        } else {
            set.add(key);
            customOrderPrefs.edit().putStringSet("keys", set).apply();
            customOrderList = new ArrayList<>(set);
            showToast("已添加到播放列表");
        }
    }

    private void showSleepTimerDialog() {
        String[] items = {"15 分钟后", "30 分钟后", "60 分钟后", "取消定时"};
        androidx.appcompat.app.AlertDialog d = new MaterialAlertDialogBuilder(this)
                .setTitle("定时关闭")
                .setItems(items, (dlg, w) -> {
                    if (w == 3) {
                        cancelSleepTimer();
                        showToast("已取消定时关闭");
                        return;
                    }
                    int[] minutes = {15, 30, 60};
                    scheduleSleepTimer(minutes[w]);
                })
                .show();
        applyDialogMotion(d);
        FontUtils.applyDialog(d);
    }

    private void scheduleSleepTimer(int minutes) {
        cancelSleepTimer();
        sleepTimerRunnable = () -> {
            pausePlayback();
            showToast("定时关闭：已暂停播放");
        };
        handler.postDelayed(sleepTimerRunnable, minutes * 60_000L);
        showToast("已设置 " + minutes + " 分钟后暂停");
    }

    private void cancelSleepTimer() {
        if (sleepTimerRunnable != null) {
            handler.removeCallbacks(sleepTimerRunnable);
            sleepTimerRunnable = null;
        }
    }

    private void sendFloatingUpdate() {
        if (currentIndex < 0 || currentIndex >= songList.size()) return;
        Song song = songList.get(currentIndex);
        boolean isPlaying = (mediaPlayer != null && mediaPlayer.isPlaying());
        Intent intent = new Intent("ACTION_UPDATE_FLOATING");
        intent.putExtra("song_name", song.getName());
        intent.putExtra("is_playing", isPlaying);
        sendBroadcast(intent);
    }

    /**
     * 返回播放页 / 复用播放页实例时的统一恢复入口。
     * 真实在播的 sPlayingSongKey 优先于 Intent 里的旧 key，避免界面和音频不是同一首歌。
     */
    private void handleReturnToPlayer(Intent intent) {
        if (intent == null || songList == null) return;
        boolean restore = intent.getBooleanExtra("restore_from_detail", false);
        String intentKey = intent.getStringExtra("song_key");
        int intentPos = intent.getIntExtra("play_position_ms", -1);

        String actualKey = mediaPlayer != null ? sPlayingSongKey : null;
        String targetKey;
        if (restore && actualKey != null && !actualKey.isEmpty()) {
            targetKey = actualKey;
        } else if (intentKey != null && !intentKey.isEmpty()) {
            targetKey = intentKey;
        } else {
            targetKey = actualKey;
        }

        Song target = null;
        if (restore && mediaPlayer != null && sPlayingSong != null
                && sPlayingSong.getUniqueKey().equals(targetKey)) {
            target = sPlayingSong;
        }
        if (target == null) target = findSongByKey(targetKey);
        if (target == null) {
            loadAllSongs();
            target = findSongByKey(targetKey);
        }
        if (target == null && mediaPlayer != null) target = sPlayingSong;
        if (target == null) target = findSongByKey(actualKey);
        if (target == null) target = buildSongFromKey(targetKey, intent.getStringExtra("song_name"));
        if (target == null) return;

        int idx = ensureSongInList(target);
        if (idx < 0) return;
        Song old = currentSong;
        currentIndex = idx;

        boolean canAdopt = mediaPlayer != null && actualKey != null
                && actualKey.equals(target.getUniqueKey());
        if (canAdopt) {
            currentSong = target;
            if (old == null || !old.getUniqueKey().equals(target.getUniqueKey())) {
                resetPlayerUiForSong(target);
            }
            // 不重新起播，只把界面、歌词、封面和播放器回调重新对齐
            bindExistingPlayer();
        } else {
            // 交给 playSong 自己切换 currentSong；先切会让 savePlaybackState 把旧进度记到新歌上
            playSong(idx, intentPos > 0 ? intentPos : 0);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        // 从专辑 / 艺人详情返回，或外部显式指定歌曲：必须先对齐当前真实在播歌曲
        if (intent != null && (intent.getBooleanExtra("restore_from_detail", false)
                || (intent.getStringExtra("song_key") != null
                && !intent.getStringExtra("song_key").isEmpty()))) {
            handleReturnToPlayer(intent);
            return;
        }
        String action = intent.getAction();
        if (action != null) {
            switch (action) {
                case "prev":
                    prevSong();
                    break;
                case "next":
                    nextSong();
                    break;
                case "play_pause":
                    if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                        pausePlayback();
                    } else if (mediaPlayer != null) {
                        mediaPlayer.start();
                        if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
                        startSeekBarUpdate();
                        sendFloatingUpdate();
                    } else {
                        playSong(currentIndex, 0);
                    }
                    break;
            }
        }
    }

    /** 清除某首歌的存档进度（自然播完 / 手动清空时调用）。 */
    private void clearSavedProgress(Song song) {
        if (!appSettingsPrefs.getBoolean("save_progress", true)) return;
        playbackPrefs.edit().putInt("last_position", 0).apply();
        if (song != null) {
            getSharedPreferences("playback_prefs", MODE_PRIVATE)
                    .edit().remove("last_position_" + song.getName()).apply();
        }
    }

    private void savePlaybackState() {
        if (!appSettingsPrefs.getBoolean("save_progress", true)) return;
        // ★ 以真实在播歌曲为准，而不是 currentIndex（切歌过程中索引可能已经变了）
        Song song = null;
        if (mediaPlayer != null && sPlayingSongKey != null) {
            for (Song cand : songList) {
                if (sPlayingSongKey.equals(cand.getUniqueKey())) { song = cand; break; }
            }
            // 歌曲不在当前列表（搜索结果 / 列表已切换）时，用静态保存的真实在播对象。
            // 绝不能退回 currentSong，否则会把上一首的进度写到刚点的新歌上。
            if (song == null && sPlayingSong != null
                    && sPlayingSongKey.equals(sPlayingSong.getUniqueKey())) {
                song = sPlayingSong;
            }
        }
        if (song == null && mediaPlayer == null) song = currentSong;
        if (song == null) {
            if (songList.isEmpty()) return;
            int idx = Math.max(0, Math.min(currentIndex, songList.size() - 1));
            song = songList.get(idx);
        }

        int pos = lastPlayedMs;
        if (mediaPlayer != null) {
            try {
                int cur = mediaPlayer.getCurrentPosition();
                if (cur > 0) {
                    pos = cur;
                } else if (currentSong != null && sPlayingSongKey != null
                        && sPlayingSongKey.equals(currentSong.getUniqueKey())) {
                    // 同一首歌且播放器还在 prepare：保留刚恢复的进度
                    pos = lastPlayedMs;
                } else {
                    // 不是当前 UI 歌曲（例如刚点开新歌、旧歌还在 0 位）：不要串进度
                    pos = 0;
                }
            } catch (Exception ignored) {
                pos = 0;
            }
        }

        int idx = songList.indexOf(song);
        if (idx < 0) idx = Math.max(0, Math.min(currentIndex, Math.max(0, songList.size() - 1)));

        // 即使进度为 0 也保存歌曲信息和索引，保证返回时还是这首歌
        // ★ 注意：last_position 必须无条件覆盖，否则切到新歌时会残留上一首的全局进度
        SharedPreferences.Editor editor = playbackPrefs.edit()
                .putString("last_song_key", song.getUniqueKey())
                .putInt("last_index", idx)
                .putInt("last_position", Math.max(0, pos));
        editor.commit();

        SharedPreferences.Editor perSong = getSharedPreferences("playback_prefs", MODE_PRIVATE).edit();
        if (pos > 0) {
            perSong.putInt("last_position_" + song.getName(), pos);
        } else {
            perSong.remove("last_position_" + song.getName());
        }
        perSong.commit();
        lastProgressSaveTime = System.currentTimeMillis();
    }

    @Override
    protected void onPause() {
        super.onPause();
        savePlaybackState();
    }

    private int getCurrentLyricIndex(long virtualPos) {
        if (timedLyrics == null || timedLyrics.isEmpty()) return -1;
        // 二分定位最后一条时间戳 <= 当前播放位置的歌词（LRC 已按时间升序）
        int lo = 0, hi = timedLyrics.size() - 1, ans = 0;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (timedLyrics.get(mid).time <= virtualPos) {
                ans = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        // 如果当前句已经有逐字时间轴，但第一个字还没开始唱（LRC 时间比真实开口早），
        // 先保留上一句，等真正开口再切换，最多等 900ms，避免“提前切到下一句”。
        if (ans > 0) {
            LyricLoader.LyricLine cur = timedLyrics.get(ans);
            long firstWordStart = cur.time;
            if (cur.words != null && !cur.words.isEmpty() && cur.words.get(0) != null) {
                firstWordStart = cur.words.get(0).start;
            }
            if (firstWordStart > virtualPos && firstWordStart - cur.time <= 900L) {
                return ans - 1;
            }
        }
        // 上一句最后一个逐字词的结束时间如果刚跨过下一句的开头，先让上一句唱完再切，
        // 否则短间隔歌词会在最后一个字还没变白时就跳到下一句。最多只延迟 400ms。
        if (ans > 0) {
            LyricLoader.LyricLine prev = timedLyrics.get(ans - 1);
            long tail = getLyricDisplayEnd(prev);
            long nextStart = timedLyrics.get(ans).time;
            if (tail > virtualPos && tail > nextStart && tail - nextStart <= 400L) {
                return ans - 1;
            }
        }
        return ans;
    }

    private long getLyricDisplayEnd(LyricLoader.LyricLine line) {
        if (line == null) return 0L;
        long end = line.endTime > line.time ? line.endTime : 0L;
        if (line.words != null) {
            for (LyricLoader.LyricWord word : line.words) {
                if (word != null && word.end > end) end = word.end;
            }
        }
        return end > line.time ? end : line.time + 4000L;
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 100);
        }
    }

    private void downloadCurrentSong() {
        if (currentIndex < 0 || currentIndex >= songList.size()) { showToast("无歌曲可下载"); return; }
        Song song = songList.get(currentIndex);
        if (song.getOnlineSongId() == null) { showToast("本地歌曲无需下载"); return; }
        if (!hasStoragePermission()) {
            showToast("请授予存储权限以进行下载");
            requestStoragePermission(); return;
        }
        downloadOnlineSongWithFormat(song, "mp3");
    }

    private void downloadOnlineSongWithFormat(Song song, String format) {
        showToast("开始下载 " + song.getName());
        executor.execute(() -> {
            String safeName = song.getName().replaceAll("[\\\\/:*?\"<>|]", "_");
            File dir = new File(Environment.getExternalStorageDirectory(), "内部存储");
            if (!dir.exists() && !dir.mkdirs()) {
                runOnUiThread(() -> showToast("无法创建存储目录")); return;
            }
            if (dir.getFreeSpace() < 10 * 1024 * 1024) {
                runOnUiThread(() -> showToast("存储空间不足")); return;
            }
            int retry = 0;
            final int MAX_RETRIES = 3;
            boolean success = false;
            Exception lastException = null;
            while (!success && retry <= MAX_RETRIES) {
                try {
                    String urlStr = "https://music.163.com/song/media/outer/url?id=" + song.getOnlineSongId() + "." + format;
                    if (retry > 0) urlStr = "http://music.163.com/song/media/outer/url?id=" + song.getOnlineSongId() + "." + format;
                    HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
                    conn.setRequestProperty("Referer", "https://music.163.com/");
                    String downloadCookie = NeteaseAccountManager.getCookie(this);
                    if (!downloadCookie.isEmpty()) conn.setRequestProperty("Cookie", downloadCookie);
                    conn.setInstanceFollowRedirects(true);
                    conn.setConnectTimeout(30000);
                    conn.setReadTimeout(30000);
                    int code = conn.getResponseCode();
                    if (code == HttpURLConnection.HTTP_MOVED_TEMP || code == HttpURLConnection.HTTP_MOVED_PERM || code == HttpURLConnection.HTTP_SEE_OTHER) {
                        String newUrl = conn.getHeaderField("Location");
                        if (newUrl != null && !newUrl.isEmpty()) {
                            conn.disconnect();
                            conn = (HttpURLConnection) new URL(newUrl).openConnection();
                            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                            conn.setInstanceFollowRedirects(true);
                            code = conn.getResponseCode();
                        }
                    }
                    if (code != HttpURLConnection.HTTP_OK) throw new Exception("服务器响应错误：" + code);
                    File outFile = new File(dir, safeName + "." + format);
                    try (InputStream is = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(outFile)) {
                        byte[] buf = new byte[8192];
                        int len;
                        while ((len = is.read(buf)) != -1) fos.write(buf, 0, len);
                    }
                    conn.disconnect();
                    success = true;
                    downloadLyricsAndCover(song, dir, safeName);
                    song.setDownloaded(true);
                    song.setCustomFilePath(outFile.getAbsolutePath());
                    runOnUiThread(() -> showToast("下载完成：" + outFile.getName()));
                } catch (Exception e) {
                    lastException = e;
                    retry++;
                }
            }
            if (!success && lastException != null) {
                String msg = lastException.getMessage();
                runOnUiThread(() -> showToast("下载失败：" + msg));
            }
        });
    }

    private void downloadLyricsAndCover(Song song, File dir, String safeName) {
        try {
            File externalCoverFile = new File(dir, safeName + ".jpg");
            File cacheDir = getCoverCacheDir();
            File cachedCoverFile = new File(cacheDir, song.getOnlineSongId() + ".jpg");
            if (cachedCoverFile.exists() && cachedCoverFile.length() > 0) {
                try (FileInputStream fis = new FileInputStream(cachedCoverFile); FileOutputStream fos = new FileOutputStream(externalCoverFile)) {
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = fis.read(buf)) != -1) fos.write(buf, 0, len);
                }
            }
        } catch (Exception e) { Log.e("Download", "下载封面失败", e); }

        try {
            File lrcFile = new File(dir, safeName + ".lrc");
            boolean lyricSaved = false;
            if (timedLyrics != null && !timedLyrics.isEmpty()) {
                StringBuilder lrcBuilder = new StringBuilder();
                for (LyricLoader.LyricLine line : timedLyrics) {
                    lrcBuilder.append(formatLrcTime(line.time)).append(line.text).append("\n");
                }
                try (FileOutputStream out = new FileOutputStream(lrcFile)) {
                    out.write(lrcBuilder.toString().getBytes("UTF-8"));
                }
                lyricSaved = true;
            }
            if (!lyricSaved) {
                String lyricUrl = "https://music.163.com/api/song/lyric?id=" + song.getOnlineSongId() + "&lv=1&kv=1&tv=-1";
                HttpURLConnection conn = (HttpURLConnection) new URL(lyricUrl).openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                if (conn.getResponseCode() == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    reader.close();
                    JSONObject root = new JSONObject(sb.toString());
                    JSONObject lrcObj = root.optJSONObject("lrc");
                    if (lrcObj != null) {
                        String lyric = lrcObj.optString("lyric", "");
                        if (lyric != null && !lyric.isEmpty()) {
                            try (FileOutputStream out = new FileOutputStream(lrcFile)) {
                                out.write(lyric.getBytes("UTF-8"));
                            }
                        }
                    }
                }
                conn.disconnect();
            }
        } catch (Exception e) { Log.e("Download", "下载歌词失败", e); }
    }

    private String formatLrcTime(long timeMs) {
        long totalSeconds = timeMs / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        long milliseconds = (timeMs % 1000) / 10;
        return String.format(Locale.getDefault(), "[%02d:%02d.%02d]", minutes, seconds, milliseconds);
    }

    private void updateLikeIcon() {
    if (currentIndex < 0 || currentIndex >= songList.size()) return;
    Song song = songList.get(currentIndex);
    if (song == null) return;
    boolean liked = likedSongs.contains(song.getUniqueKey());
    applyLikeIcon(btnLike, liked);
    applyLikeIcon(ivLikeMini, liked);
}

    private void applyLikeIcon(ImageView iv, boolean liked) {
    if (iv == null) return;
    iv.setImageResource(liked ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
    iv.setColorFilter(liked ? 0xFFFF5252 : 0xFF5A443B);
}

    private void toggleLike() {
    if (currentIndex < 0 || currentIndex >= songList.size()) return;
    Song song = songList.get(currentIndex);
    if (song == null) return;

    String key = song.getUniqueKey();
    boolean isLiked;

    Set<String> newLiked = new HashSet<>(likedSongs);
    if (newLiked.contains(key)) {
        newLiked.remove(key);
        isLiked = false;
    } else {
        newLiked.add(key);
        isLiked = true;
    }
    likedSongs = newLiked;
    updateLikeIcon();

    // 持久化保存到 SharedPreferences
    Set<String> toSave = new HashSet<>(likedSongs);
    boolean success = likedPrefs.edit().putStringSet("liked", toSave).commit();

    if (success) {
        Toast.makeText(this, isLiked ? "已收藏" : "已取消收藏", Toast.LENGTH_SHORT).show();
    } else {
        Toast.makeText(this, "收藏保存失败，请重试", Toast.LENGTH_SHORT).show();
    }

    // 发送广播，通知其他界面（如首页列表）更新收藏状态
    Intent likeIntent = new Intent("ACTION_LIKE_CHANGED");
    likeIntent.putExtra("song_key", key);
    likeIntent.putExtra("is_liked", isLiked);
    sendBroadcast(likeIntent);
}

    private void showShareDialog() {
    if (currentSong == null) { showToast("暂无歌曲可分享"); return; }
    String onlineId = currentSong.getOnlineSongId();
    if (onlineId == null || onlineId.isEmpty()) {
        showToast("该歌曲暂无可分享链接");
        return;
    }
    String shareLink = "https://music.163.com/#/song?id=" + onlineId;

    String songName = currentSong.getName() != null ? currentSong.getName() : "未知歌曲";
    String artist = (tvArtist != null) ? tvArtist.getText().toString().trim() : "";
    if (artist.isEmpty() || artist.equals("未知歌手") || artist.equals("加载中...")) artist = "";

    StringBuilder shareText = new StringBuilder();
    shareText.append(songName);
    if (!artist.isEmpty()) shareText.append(" - ").append(artist);
    shareText.append("\n").append(shareLink);

    Intent sendIntent = new Intent();
    sendIntent.setAction(Intent.ACTION_SEND);
    sendIntent.putExtra(Intent.EXTRA_TEXT, shareText.toString());
    sendIntent.setType("text/plain");
    startActivity(Intent.createChooser(sendIntent, "分享歌曲"));
}

    // 弹出二维码分享对话框：二维码内容为歌曲分享链接（本地歌曲退化为歌名 - 歌手）
    private void showShareQrDialog() {
        if (currentSong == null) { showToast("暂无歌曲可分享"); return; }
        String songName = currentSong.getName() != null ? currentSong.getName() : "未知歌曲";
        String artist = (tvArtist != null) ? tvArtist.getText().toString().trim() : "";
        if (artist.isEmpty() || artist.equals("未知歌手") || artist.equals("加载中...")) artist = "";

        String onlineId = currentSong.getOnlineSongId();
        String qrContent;
        if (onlineId != null && !onlineId.isEmpty()) {
            qrContent = "https://music.163.com/#/song?id=" + onlineId;
        } else {
            qrContent = artist.isEmpty() ? songName : songName + " - " + artist;
        }

        Bitmap qrBitmap = buildQrBitmap(qrContent, 720);
        if (qrBitmap == null) { showToast("二维码生成失败"); return; }

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(20));
        root.setBackgroundColor(0xFFFFFFFF);

        TextView title = new TextView(this);
        title.setText(songName);
        title.setTextSize(18);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF1C1C1C);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        root.addView(title);

        if (!artist.isEmpty()) {
            TextView sub = new TextView(this);
            sub.setText(artist);
            sub.setTextSize(14);
            sub.setTextColor(0xFF5F5650);
            sub.setGravity(Gravity.CENTER);
            sub.setPadding(0, dpToPx(6), 0, 0);
            root.addView(sub);
        }

        ImageView qrView = new ImageView(this);
        int qrSize = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 220, getResources().getDisplayMetrics());
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(qrSize, qrSize);
        qrLp.topMargin = dpToPx(18);
        qrView.setLayoutParams(qrLp);
        qrView.setImageBitmap(qrBitmap);
        qrView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(qrView);

        TextView link = new TextView(this);
        link.setText(qrContent);
        link.setTextSize(12);
        link.setTextColor(0xFF5F5650);
        link.setGravity(Gravity.CENTER);
        link.setPadding(0, dpToPx(12), 0, 0);
        link.setMaxLines(2);
        root.addView(link);

        builder.setView(root);
        builder.setPositiveButton("关闭", (d, w) -> d.dismiss());
        android.app.AlertDialog dialog = builder.create();
        applyDialogMotion(dialog);
        dialog.show();
        FontUtils.applyDialog(dialog);
    }

    // 使用 zxing 本地生成二维码位图（白底黑码）
    private Bitmap buildQrBitmap(String text, int size) {
        try {
            com.google.zxing.qrcode.QRCodeWriter writer = new com.google.zxing.qrcode.QRCodeWriter();
            com.google.zxing.common.BitMatrix matrix =
                    writer.encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size);
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    bmp.setPixel(x, y, matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
                }
            }
            return bmp;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private LinearLayout createActionButton(String text, int iconRes, View.OnClickListener listener) {
    LinearLayout item = new LinearLayout(this);
    item.setOrientation(LinearLayout.VERTICAL);
    item.setGravity(Gravity.CENTER);
    item.setPadding(16, 16, 16, 16);
    item.setClickable(true);
    item.setBackgroundResource(android.R.drawable.list_selector_background);
    item.setOnClickListener(listener);

    ImageView icon = new ImageView(this);
    icon.setImageResource(iconRes);
    int size = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 100, getResources().getDisplayMetrics());
    icon.setLayoutParams(new LinearLayout.LayoutParams(size, size));
    icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
    // ★ 移除了 colorFilter，完美保留你原图的色彩
    item.addView(icon);

    TextView label = new TextView(this);
    label.setText(text);
    label.setGravity(Gravity.CENTER);
    label.setTextSize(14);
    label.setTextColor(dialogTextColor()); // 文字颜色依然自适应深浅色模式
    label.setPadding(0, 16, 0, 0);
    item.addView(label);
    return item;
}

    private void initMediaSession() {
        mediaSession = new MediaSession(this, "Player2");
        mediaSession.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() {
                if (mediaPlayer != null && !mediaPlayer.isPlaying()) {
                    mediaPlayer.start();
                    startSeekBarUpdate();
                }
            }
            @Override public void onPause() { pausePlayback(); }
            @Override public void onSkipToNext() { nextSong(); }
            @Override public void onSkipToPrevious() { prevSong(); }
        });
        mediaSession.setActive(true);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "音乐播放";
            String description = "用于后台音乐播放控制";
            int importance = NotificationManager.IMPORTANCE_LOW;
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
            channel.setDescription(description);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (notificationManager != null) notificationManager.createNotificationChannel(channel);
        }
    }

    private void updateNotification() {
        if (currentIndex < 0 || currentIndex >= songList.size()) return;
        Song song = songList.get(currentIndex);
        boolean isPlaying = mediaPlayer != null && mediaPlayer.isPlaying();
        if (!isPlaying) {
            if (notificationManager != null) notificationManager.cancel(NOTIFICATION_ID);
            return;
        }

        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle(song.getName())
                .setContentText(tvArtist.getText().toString())
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setOngoing(true)
                .setStyle(new Notification.MediaStyle()
                        .setMediaSession(mediaSession.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2))
                .addAction(android.R.drawable.ic_media_previous, "上一首", getPendingIntentForAction("prev"))
                .addAction(android.R.drawable.ic_media_pause, "暂停", getPendingIntentForAction("play_pause"))
                .addAction(android.R.drawable.ic_media_next, "下一首", getPendingIntentForAction("next"))
                .setVisibility(Notification.VISIBILITY_PUBLIC);

        Intent intent = new Intent(this, Player2Activity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE);
        builder.setContentIntent(pi);

        Notification notification = builder.build();
        if (notificationManager != null) notificationManager.notify(NOTIFICATION_ID, notification);
    }

    private PendingIntent getPendingIntentForAction(String action) {
        Intent intent = new Intent(this, Player2Activity.class);
        intent.setAction(action);
        return PendingIntent.getActivity(this, action.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private void nextSong() {
        if (songList.isEmpty()) return;
        savePlaybackState();
        
        if (repeatMode == 2) {
            if (songList.size() > 1) {
                Random random = new Random();
                int newIndex;
                do {
                    newIndex = random.nextInt(songList.size());
                } while (newIndex == currentIndex);
                currentIndex = newIndex;
            }
        } else if (repeatMode == 4) {
            if (!customOrderList.isEmpty()) {
                int idx = customOrderList.indexOf(currentSong.getUniqueKey());
                int nextIdx = (idx + 1) % customOrderList.size();
                String nextKey = customOrderList.get(nextIdx);
                for (int i = 0; i < songList.size(); i++) {
                    if (songList.get(i).getUniqueKey().equals(nextKey)) {
                        currentIndex = i;
                        break;
                    }
                }
            } else {
                currentIndex = (currentIndex + 1) % songList.size();
            }
        } else {
            currentIndex = (currentIndex + 1) % songList.size();
        }
        
        updateSongInfo();
        sendFloatingUpdate();
        playSong(currentIndex, 0); 
    }

    private void prevSong() {
        if (songList.isEmpty()) return;
        savePlaybackState();
        
        if (repeatMode == 2) {
            if (songList.size() > 1) {
                Random random = new Random();
                int newIndex;
                do {
                    newIndex = random.nextInt(songList.size());
                } while (newIndex == currentIndex);
                currentIndex = newIndex;
            }
        } else if (repeatMode == 4) {
            if (!customOrderList.isEmpty()) {
                int idx = customOrderList.indexOf(currentSong.getUniqueKey());
                int prevIdx = (idx - 1 + customOrderList.size()) % customOrderList.size();
                String prevKey = customOrderList.get(prevIdx);
                for (int i = 0; i < songList.size(); i++) {
                    if (songList.get(i).getUniqueKey().equals(prevKey)) {
                        currentIndex = i;
                        break;
                    }
                }
            } else {
                currentIndex = (currentIndex - 1 + songList.size()) % songList.size();
            }
        } else {
            currentIndex = (currentIndex - 1 + songList.size()) % songList.size();
        }
        
        updateSongInfo();
        sendFloatingUpdate();
        playSong(currentIndex, 0); 
    }

    private void showSearchDialog() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        final Spinner sourceSpinner = new Spinner(this);
        sourceSpinner.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new String[]{"网易云", "酷狗"}));
        container.addView(sourceSpinner);
        final EditText input = new EditText(this);
        input.setHint("输入歌曲名");
        container.addView(input);
        builder.setTitle("搜索歌曲");
        builder.setView(container);
        builder.setPositiveButton("搜索", (dialog, which) -> {
            String query = input.getText().toString().trim();
            if (query.isEmpty()) return;
            int src = sourceSpinner.getSelectedItemPosition();
            if (src == 0) searchNetease(query);
            else searchKugou(query);
        });
        builder.setNegativeButton("取消", null);
        androidx.appcompat.app.AlertDialog d = builder.show();
        applyDialogMotion(d);
        FontUtils.applyDialog(d);
    }

    private List<OnlineSong> parseNeteaseResult(String json) {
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
                if (artists != null && artists.length() > 0) artist = artists.getJSONObject(0).optString("name");
                long id = song.optLong("id");
                list.add(new OnlineSong(name, artist, String.valueOf(id)));
            }
        } catch (Exception e) { e.printStackTrace(); }
        return list;
    }

    private static class OnlineSong {
        String name; String artist; String songId;
        OnlineSong(String name, String artist, String songId) { this.name = name; this.artist = artist; this.songId = songId; }
    }

    private void searchNetease(String query) {
        executor.execute(() -> {
            try {
                String url = "http://music.163.com/api/search/get?s=" + URLEncoder.encode(query, "UTF-8") + "&type=1&offset=0&total=true&limit=30";
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close(); conn.disconnect();
                List<OnlineSong> songs = parseNeteaseResult(sb.toString());
                runOnUiThread(() -> showSearchResultDialog(songs));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "搜索失败", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void searchKugou(String keyword) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            BufferedReader reader = null;
            try {
                String urlStr = "http://mobilecdn.kugou.com/api/v3/search/song?format=json&keyword=" + URLEncoder.encode(keyword, "UTF-8") + "&page=1&pagesize=20";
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
                String json = sb.toString();
                List<OnlineSong> songs = parseKugouSearchResult(json);
                if (songs.isEmpty()) { showToast("未找到相关歌曲"); return; }
                runOnUiThread(() -> {
                    String[] items = new String[songs.size()];
                    for (int i = 0; i < songs.size(); i++) {
                        OnlineSong s = songs.get(i);
                        items[i] = s.name + " - " + s.artist;
                    }
                    AlertDialog d = new AlertDialog.Builder(this)
                            .setTitle("酷狗搜索结果（点击直接添加）")
                            .setItems(items, (dialog, which) -> {
                                OnlineSong selected = songs.get(which);
                                addOnlineSong(selected);
                            })
                            .setNegativeButton("取消", null)
                            .show();
                    FontUtils.applyDialog(d);
                });
            } catch (Exception e) {
                showToast("网络异常");
            } finally {
                if (conn != null) conn.disconnect();
                try { if (reader != null) reader.close(); } catch (IOException e) {}
            }
        });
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

    private void showSearchResultDialog(List<OnlineSong> songs) {
        String[] items = new String[songs.size()];
        for (int i = 0; i < songs.size(); i++) {
            OnlineSong s = songs.get(i);
            items[i] = s.name + " - " + s.artist;
        }
        androidx.appcompat.app.AlertDialog d = new MaterialAlertDialogBuilder(this)
                .setTitle("搜索结果")
                .setItems(items, (dialog, which) -> addOnlineSong(songs.get(which)))
                .show();
        applyDialogMotion(d);
        FontUtils.applyDialog(d);
    }

    private void startSeekBarUpdate() {
        stopSeekBarUpdate();
        handler.post(progressRunnable);
    }

    private void stopSeekBarUpdate() {
        handler.removeCallbacks(progressRunnable);
    }

    private void loadSongDetail(String songId) {
    if (songId == null || songId.isEmpty()) return;
    if (imgAlbumCover == null) return;
    
    File cacheDir = getCoverCacheDir();
    File cachedFile = new File(cacheDir, songId + ".jpg");
    boolean hasCoverCache = false;
    
    // ★ 1. 优先从本地缓存加载（秒开，且不耗流量）；先校验缓存属于当前歌曲，不匹配则不加载
    if (cachedFile.exists() && cachedFile.length() > 0) {
        try {
            Bitmap bitmap = decodeCoverBitmap(cachedFile, 600);
            if (bitmap != null) {
                if (isCurrentSong(songId)) {
                    setCoverBitmap(bitmap);
                    hasCoverCache = true;
                } else {
                    bitmap.recycle(); // 已切歌，丢弃旧封面缓存
                }
            } else {
                cachedFile.delete(); // 文件损坏则删除
            }
        } catch (Exception e) {
            cachedFile.delete();
        }
    }

    // 如果没有缓存，先显示默认图
    if (!hasCoverCache) {
        setCoverPlaceholder();
    }

    final boolean isCoverCached = hasCoverCache;

    // ★ 2. 异步请求详情信息（同时下载封面并缓存）
    executor.execute(() -> {
        try {
            String detailUrl = "https://music.163.com/api/song/detail?ids=[" + songId + "]";
            HttpURLConnection conn = (HttpURLConnection) new URL(detailUrl).openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            
            if (conn.getResponseCode() != 200) {
                if (!isCoverCached) updateArtistIfLoading("未知歌手");
                return;
            }
            
            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();
            conn.disconnect();
            
            JSONObject root = new JSONObject(sb.toString());
            JSONArray songs = root.optJSONArray("songs");
            if (songs == null || songs.length() == 0) {
                if (!isCoverCached) updateArtistIfLoading("未知歌手");
                return;
            }
            
            JSONObject song = songs.optJSONObject(0);
            if (song == null) return;
            
            // 解析歌手
            JSONArray artists = song.optJSONArray("ar");
            if (artists != null && artists.length() > 0) {
                StringBuilder artistBuilder = new StringBuilder();
                for (int i = 0; i < artists.length(); i++) {
                    JSONObject ar = artists.optJSONObject(i);
                    if (ar != null) {
                        String artistName = ar.optString("name", "").trim();
                        if (!artistName.isEmpty()) {
                            if (artistBuilder.length() > 0) artistBuilder.append(" & ");
                            artistBuilder.append(artistName);
                        }
                    }
                }
                String finalArtist = artistBuilder.toString();
                if (!finalArtist.isEmpty()) {
                    runOnUiThread(() -> {
                        // ★ 校验：确保回到主线程时，这首歌还是当前播放的歌
                        if (isCurrentSong(songId) && tvArtist != null) {
                            tvArtist.setText(finalArtist);
                            cacheArtist(currentSong, finalArtist);
                        }
                    });
                }
            }

            // ★ 3. 下载封面并写入缓存
            if (!isCoverCached) {
                String picUrl = null;
                JSONObject al = song.optJSONObject("al");
                if (al != null) {
                    picUrl = al.optString("picUrl", null);
                    if (picUrl == null) picUrl = al.optString("pic_str", null);
                }
                if (picUrl == null) {
                    JSONObject album = song.optJSONObject("album");
                    if (album != null) picUrl = album.optString("picUrl", null);
                }
                
                if (picUrl != null && !picUrl.isEmpty()) {
                    URL imgUrl = new URL(picUrl);
                    HttpURLConnection imgConn = (HttpURLConnection) imgUrl.openConnection();
                    imgConn.setRequestProperty("User-Agent", "Mozilla/5.0");
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inJustDecodeBounds = true;
                    BitmapFactory.decodeStream(imgConn.getInputStream(), null, opts);
                    imgConn.disconnect();
                    
                    int reqWidth = 600;
                    opts.inSampleSize = Math.max(1, Math.round(opts.outWidth / (float) reqWidth));
                    opts.inJustDecodeBounds = false;
                    
                    imgConn = (HttpURLConnection) imgUrl.openConnection();
                    InputStream is = imgConn.getInputStream();
                    Bitmap bitmap = BitmapFactory.decodeStream(is, null, opts);
                    is.close();
                    imgConn.disconnect();
                    
                    if (bitmap != null) {
                        // 写入缓存文件，下次播放同一首歌直接秒开
                        try (FileOutputStream fos = new FileOutputStream(cachedFile)) {
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos);
                        } catch (Exception e) { e.printStackTrace(); }
                        
                        // ★ 校验：确保图片下载完时，这首歌还是当前播放的歌，防止串图
                        runOnUiThread(() -> {
                            if (isCurrentSong(songId) && imgAlbumCover != null) {
                                setCoverBitmap(bitmap);
                            }
                        });
                    }
                }
            }
        } catch (Exception e) { 
            e.printStackTrace(); 
            if (!isCoverCached) updateArtistIfLoading("未知歌手");
        }
    });
}


    /** 酷狗歌词：先取酷狗 LRC，未命中再按歌名回退网易云。 */
    private void loadKugouLyricWithFallback(String hash, Song song) {
        if (song == null) return;
        final String strSongId = song.getUniqueKey();
        final String songName = song.getName();
        executor.execute(() -> {
            List<LyricLoader.LyricLine> lines = LyricLoader.fetchKugouLyric(hash);
            if (lines == null || lines.isEmpty()) {
                lines = LyricLoader.fetchOnlineTimedLyric(songName, null);
            }
            final List<LyricLoader.LyricLine> finalLines = lines;
            runOnUiThread(() -> {
                if (!isCurrentSongKey(strSongId)) return;
                if (finalLines != null && !finalLines.isEmpty()) {
                    timedLyrics = finalLines;
                    if (lyricsGLView != null) lyricsGLView.setLyrics(timedLyrics);
                    refreshPlayerLyricList();
                    if (tvLyricCurrent != null) tvLyricCurrent.setText(finalLines.get(0).text);
                } else {
                    if (tvLyricCurrent != null) tvLyricCurrent.setText("未找到歌词");
                    clearLyricNeighbors();
                }
            });
        });
    }

    /** 酷狗封面：playInfo 取专辑封面，下载并写入本地缓存。 */
    private void loadKugouCover(String hash, Song song) {
        if (song == null) return;
        final String strSongId = song.getUniqueKey();
        File cacheDir = getCoverCacheDir();
        File cachedFile = new File(cacheDir, strSongId + ".jpg");
        if (cachedFile.exists() && cachedFile.length() > 0) {
            try {
                Bitmap cached = decodeCoverBitmap(cachedFile, 600);
                if (cached != null) {
                    if (isCurrentSongKey(strSongId)) setCoverBitmap(cached);
                    return;
                } else {
                    cachedFile.delete();
                }
            } catch (Exception ignored) { cachedFile.delete(); }
        }
        setCoverPlaceholder();

        executor.execute(() -> {
            try {
                String urlStr = "http://m.kugou.com/app/i/getSongInfo.php?cmd=playInfo&hash=" + hash;
                HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                if (conn.getResponseCode() != 200) return;
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();
                conn.disconnect();

                JSONObject root = new JSONObject(sb.toString());
                String picUrl = null;
                JSONObject trans = root.optJSONObject("trans_param");
                if (trans != null) picUrl = trans.optString("union_cover", "");
                if (picUrl == null || picUrl.isEmpty()) picUrl = root.optString("album_img", "");
                if (picUrl == null || picUrl.isEmpty()) picUrl = root.optString("imgUrl", "");
                if (picUrl != null && picUrl.contains("{size}")) picUrl = picUrl.replace("{size}", "400");

                String author = root.optString("author_name", "");
                if (!author.isEmpty()) {
                    runOnUiThread(() -> {
                        if (isCurrentSongKey(strSongId) && tvArtist != null) tvArtist.setText(author);
                    });
                }

                if (picUrl == null || picUrl.isEmpty()) return;
                URL imgUrl = new URL(picUrl);
                HttpURLConnection imgConn = (HttpURLConnection) imgUrl.openConnection();
                imgConn.setRequestProperty("User-Agent", "Mozilla/5.0");
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(imgConn.getInputStream(), null, opts);
                imgConn.disconnect();
                opts.inSampleSize = Math.max(1, Math.round(opts.outWidth / 600f));
                opts.inJustDecodeBounds = false;
                imgConn = (HttpURLConnection) imgUrl.openConnection();
                InputStream is = imgConn.getInputStream();
                Bitmap bitmap = BitmapFactory.decodeStream(is, null, opts);
                is.close();
                imgConn.disconnect();

                if (bitmap != null) {
                    try (FileOutputStream fos = new FileOutputStream(cachedFile)) {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos);
                    } catch (Exception e) { e.printStackTrace(); }
                    if (song != null) song.setCoverUrl(picUrl);
                    runOnUiThread(() -> {
                        if (isCurrentSongKey(strSongId) && imgAlbumCover != null) setCoverBitmap(bitmap);
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }


    /** 如果界面还卡在“加载中”，强制替换为兜底文本 */
    private void updateArtistIfLoading(String fallbackName) {
        runOnUiThread(() -> {
            if (tvArtist != null && "努力加载中[可能会出bug]...".equals(tvArtist.getText().toString())) {
                tvArtist.setText(fallbackName);
            }
        });
    }

    /** 给居中弹窗套用 Cirro 风格的淡入 + 轻微上移动画。 */
    private void applyDialogMotion(android.app.Dialog d) {
        if (d != null && d.getWindow() != null) {
            d.getWindow().setWindowAnimations(R.style.DialogMotionAnimation);
        }
    }

    private void showToast(String msg) {
        runOnUiThread(() -> Toast.makeText(Player2Activity.this, msg, Toast.LENGTH_SHORT).show());
    }

    private void loadAlbumCover(String songId) {
    if (songId == null || songId.isEmpty() || imgAlbumCover == null) return;

    // 1. 检查缓存目录
    File cacheDir = getCoverCacheDir();
    File cachedFile = new File(cacheDir, songId + ".jpg");

    // 2. 优先读取本地缓存（实现瞬间加载）
    if (cachedFile.exists() && cachedFile.length() > 0) {
        try {
            Bitmap bitmap = decodeCoverBitmap(cachedFile, 600);
            if (bitmap != null) {
                runOnUiThread(() -> {
                    if (isCurrentSong(songId) && imgAlbumCover != null) {
                        setCoverBitmap(bitmap);
                    }
                });
                return; // 缓存读取成功，直接结束，不请求网络
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 3. 异步请求网络下载封面
    executor.execute(() -> {
        HttpURLConnection conn = null;
        InputStream is = null;
        try {
            String urlStr = "https://music.163.com/api/song/detail?ids=[" + songId + "]";
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);

            if (conn.getResponseCode() != 200) return;
            
            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();
            conn.disconnect();

            // 解析出图片链接
            JSONObject json = new JSONObject(sb.toString());
            JSONArray songs = json.optJSONArray("songs");
            if (songs == null || songs.length() == 0) return;
            
            JSONObject songObj = songs.getJSONObject(0);
            String picUrl = null;
            if (songObj.has("al")) {
                picUrl = songObj.getJSONObject("al").optString("picUrl", null);
            } else if (songObj.has("album")) {
                picUrl = songObj.getJSONObject("album").optString("picUrl", null);
            }

            if (picUrl == null || picUrl.isEmpty()) return;

            // 开始下载图片
            HttpURLConnection imgConn = (HttpURLConnection) new URL(picUrl).openConnection();
            imgConn.setRequestProperty("User-Agent", "Mozilla/5.0");
            imgConn.setConnectTimeout(8000);
            imgConn.setReadTimeout(8000);
            is = imgConn.getInputStream();

            // 解码图片并设置采样率，防止大图导致 OOM
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(is, null, opts);
            is.close();
            imgConn.disconnect();

            opts.inSampleSize = 1;
            if (opts.outWidth > 600 || opts.outHeight > 600) {
                int halfWidth = opts.outWidth / 2;
                int halfHeight = opts.outHeight / 2;
                while ((halfWidth / opts.inSampleSize) >= 600 && (halfHeight / opts.inSampleSize) >= 600) {
                    opts.inSampleSize *= 2;
                }
            }
            opts.inJustDecodeBounds = false;

            // 再次请求获取实际的流
            imgConn = (HttpURLConnection) new URL(picUrl).openConnection();
            imgConn.setRequestProperty("User-Agent", "Mozilla/5.0");
            is = imgConn.getInputStream();
            Bitmap bitmap = BitmapFactory.decodeStream(is, null, opts);
            is.close();
            imgConn.disconnect();

            if (bitmap != null) {
                // 保存到本地缓存，下次听这首歌就不用联网了
                try {
                    FileOutputStream fos = new FileOutputStream(cachedFile);
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos);
                    fos.close();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                // ★ 关键：在主线程更新 UI 前，校验是不是当前正在播放的歌
                runOnUiThread(() -> {
                    if (isCurrentSong(songId) && imgAlbumCover != null) {
                        setCoverBitmap(bitmap);
                    }
                });
            }

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            try { if (is != null) is.close(); } catch (Exception ignored) {}
        }
    });
}

    private class LyricAdapter extends RecyclerView.Adapter<LyricAdapter.VH> {
        private List<LyricLoader.LyricLine> lines;
        LyricAdapter(List<LyricLoader.LyricLine> lines) { this.lines = lines != null ? lines : new ArrayList<>(); }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_lyric_line, parent, false);
            return new VH(v);
        }
        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            if (lines == null || position < 0 || position >= lines.size()) return;
            LyricLoader.LyricLine line = lines.get(position);
            if (holder.tvLine != null) holder.tvLine.setText(line != null ? line.text : "");
        }
        @Override public int getItemCount() { return lines != null ? lines.size() : 0; }
        class VH extends RecyclerView.ViewHolder {
            TextView tvLine;
            VH(View v) { super(v); tvLine = v.findViewById(R.id.tv_lyric_line); }
        }
    }

    // 主界面可滚动歌词列表：当前句高亮加粗居中，英文在上、翻译在下，点击跳转
    private class PlayerLyricAdapter extends RecyclerView.Adapter<PlayerLyricAdapter.VH> {
        private List<LyricLoader.LyricLine> lines;
        private int current = -1;
        private long currentPosition;
        private VH currentHolder;

        PlayerLyricAdapter(List<LyricLoader.LyricLine> lines) { this.lines = lines; }

        void setLines(List<LyricLoader.LyricLine> l) {
            this.lines = l;
            this.current = -1;
            this.currentHolder = null;
            this.currentPosition = 0;
            // 切歌/重新装载后必须清空旧高亮位置，避免残留索引导致高亮错乱
            notifyDataSetChanged();
        }

        void setCurrent(int pos) {
            setCurrent(pos, currentPosition);
        }

        void setCurrent(int pos, long positionMs) {
            this.currentPosition = positionMs;
            if (pos == this.current) {
                // 同一句内每帧只更新逐字进度，不触发 rebind，避免闪烁
                updateProgress(positionMs);
                return;
            }
            int old = this.current;
            this.current = pos;
            // 刷新新旧句及其邻域，保证回退进度时已读/未读状态不残留
            refreshAround(old);
            refreshAround(pos);
        }

        void updateProgress(long positionMs) {
            this.currentPosition = positionMs;
            if (currentHolder != null) {
                currentHolder.progress.setPlaybackSpeed(currentSpeed);
                currentHolder.progress.setPosition(positionMs);
            }
        }

        private void refreshAround(int center) {
            if (center < 0) return;
            int count = lines != null ? lines.size() : 0;
            for (int d = -2; d <= 2; d++) {
                int p = center + d;
                if (p >= 0 && p < count) notifyItemChanged(p);
            }
        }

        // 仅平板加大歌词行距与上下留白；普通手机保持原有紧凑间距
        private void applyItemSpacing(VH holder) {
            Context ctx = holder.itemView.getContext();
            boolean tablet = ThemeUtils.isTablet(ctx);
            float density = ctx.getResources().getDisplayMetrics().density;
            int pad = Math.round((tablet ? 22 : 14) * density);
            holder.itemView.setPadding(holder.itemView.getPaddingLeft(), pad,
                    holder.itemView.getPaddingRight(), pad);
            holder.tvLine.setLineSpacing(0f, tablet ? 1.35f : 1.15f);
            if (holder.progress != null) {
                holder.progress.setLineSpacingMultiplier(tablet ? 1.35f : 1.15f);
            }
            if (holder.tvTranslation != null) {
                LinearLayout.LayoutParams tp =
                        (LinearLayout.LayoutParams) holder.tvTranslation.getLayoutParams();
                tp.topMargin = Math.round((tablet ? 8 : 6) * density);
                holder.tvTranslation.setLineSpacing(0f, tablet ? 1.2f : 1.1f);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_player_lyric, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            if (lines == null || position < 0 || position >= lines.size()) return;
            LyricLoader.LyricLine line = lines.get(position);
            boolean isCur = position == current;

            applyItemSpacing(holder);
            holder.tvLine.setText(line != null ? line.text : "");

            // 当前句用逐字视图（TTML/YRC 有词时间轴时逐字扫白，普通 LRC 则整行均速扫过）
            if (isCur) {
                holder.tvLine.setVisibility(View.GONE);
                holder.progress.setVisibility(View.VISIBLE);
                holder.progress.setTextSizeSp(18f);
                holder.progress.setPlaybackSpeed(currentSpeed);
                holder.progress.setLine(line);
                holder.progress.setPosition(currentPosition);
                currentHolder = holder;
            } else {
                holder.progress.setVisibility(View.GONE);
                holder.tvLine.setVisibility(View.VISIBLE);
                if (currentHolder == holder) currentHolder = null;
            }

            String tr = (isTranslationEnabled && line != null) ? translationMap.get(line.time) : null;
            boolean hasTr = tr != null && !tr.isEmpty();
            if (hasTr) {
                holder.tvTranslation.setText(tr);
                holder.tvTranslation.setVisibility(View.VISIBLE);
            } else {
                holder.tvTranslation.setVisibility(View.GONE);
            }

            android.graphics.Typeface tf = FontManager.get(holder.itemView.getContext());
            if (holder.progress != null) holder.progress.setTypeface(tf);
            // 播放器背景为莫奈取色的动态渐变（多为中深色调），歌词统一用白色系，避免黑色在深色/彩色背景上看不清
            // 阅读进度三态：未读（还没唱到）灰色；已读（唱过了）提亮；当前句纯白加粗最醒目
            boolean isPast = position < current;
            int lineColor;
            int lineStyle;
            float lineSize;
            if (isCur) {
                lineColor = 0xFFFFFFFF;                                // 当前句：纯白粗体最大
                lineStyle = android.graphics.Typeface.BOLD;
                lineSize = 18f;
            } else if (isPast) {
                lineColor = 0x99FFFFFF;                                // 已读：明显压暗，避免整行像当前句一样白
                lineStyle = android.graphics.Typeface.NORMAL;
                lineSize = 16f;
            } else {
                lineColor = 0x4DFFFFFF;                                // 未读：灰色暗淡
                lineStyle = android.graphics.Typeface.NORMAL;
                lineSize = 16f;
            }
            holder.tvLine.setTextColor(lineColor);
            holder.tvLine.setTypeface(tf, lineStyle);
            holder.tvLine.setTextSize(lineSize);

            // 译文与原文同组同步：未读译文偏灰，已读译文提亮，当前句译文一起加粗提亮
            if (holder.tvTranslation != null) {
                int trColor;
                int trStyle;
                float trSize;
                if (hasTr && isCur) {
                    trColor = 0xF2FFFFFF;
                    trStyle = android.graphics.Typeface.BOLD;
                    trSize = 13.5f;
                } else if (hasTr && isPast) {
                    trColor = 0x80FFFFFF;
                    trStyle = android.graphics.Typeface.NORMAL;
                    trSize = 13f;
                } else {
                    trColor = 0x59FFFFFF;
                    trStyle = android.graphics.Typeface.NORMAL;
                    trSize = 13f;
                }
                holder.tvTranslation.setTextColor(trColor);
                holder.tvTranslation.setTypeface(tf, trStyle);
                holder.tvTranslation.setTextSize(trSize);
            }

            holder.itemView.setOnClickListener(v -> {
                if (line != null) seekToLyricTime(line.time);
            });
        }

        @Override
        public int getItemCount() { return lines == null ? 0 : lines.size(); }

        class VH extends RecyclerView.ViewHolder {
            TextView tvLine, tvTranslation;
            LyricProgressView progress;
            VH(View v) {
                super(v);
                tvLine = v.findViewById(R.id.tv_lyric_line);
                tvTranslation = v.findViewById(R.id.tv_lyric_translation);
                progress = v.findViewById(R.id.view_lyric_progress);
            }
        }
    }

    private void addOnlineSong(OnlineSong song) {
        String entry = song.name + " - " + song.artist + "::" + song.songId;
        SharedPreferences onlinePrefs = getSharedPreferences("online_songs", MODE_PRIVATE);
        int count = onlinePrefs.getInt("online_count", 0);
        for (int i = 0; i < count; i++) {
            if (entry.equals(onlinePrefs.getString("online_" + i, ""))) {
                Toast.makeText(this, "歌曲已存在", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        onlinePrefs.edit().putString("online_" + count, entry).putInt("online_count", count + 1).apply();
        loadAllSongs();
        Toast.makeText(this, "已添加", Toast.LENGTH_SHORT).show();
    }

    private void showExportImportDialog() {
        LiquidDialogs.showFull(this, "歌曲数据", "导出会把当前歌曲列表写入文件，导入会从文件恢复歌曲列表。",
                "导入", "导出",
                this::exportSongs, this::importSongs);
    }

    private byte[] xorEncrypt(byte[] data, String key) {
        byte[] keyBytes = key.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] result = new byte[data.length];
        for (int i = 0; i < data.length; i++) result[i] = (byte) (data[i] ^ keyBytes[i % keyBytes.length]);
        return result;
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4) + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }

    private void exportSongs() {
        if (!hasStoragePermission()) { requestStoragePermission(); return; }
        executor.execute(() -> {
            try {
                File dir = new File(Environment.getExternalStorageDirectory(), "内部存储");
                if (!dir.exists()) dir.mkdirs();
                File file = new File(dir, "song_list.tex");
                StringBuilder sb = new StringBuilder();
                SharedPreferences customPrefs = getSharedPreferences("app_settings", MODE_PRIVATE);
                Set<String> customSet = customPrefs.getStringSet("custom_songs", new HashSet<>());
                Set<String> likedSet = getSharedPreferences("liked_songs", MODE_PRIVATE).getStringSet("liked", new HashSet<>());
                for (String entry : likedSet) sb.append("liked::").append(entry).append("\n");
                for (String entry : customSet) sb.append("custom::").append(entry).append("\n");
                SharedPreferences onlinePrefs = getSharedPreferences("online_songs", MODE_PRIVATE);
                int onlineCount = onlinePrefs.getInt("online_count", 0);
                for (int i = 0; i < onlineCount; i++) {
                    String val = onlinePrefs.getString("online_" + i, null);
                    if (val != null) sb.append("online::").append(val).append("\n");
                }
                String plainText = sb.toString();
                byte[] encrypted = xorEncrypt(plainText.getBytes("UTF-8"), "我是扫福瑞");
                String hexEncrypted = bytesToHex(encrypted);
                FileOutputStream fos = new FileOutputStream(file);
                fos.write(hexEncrypted.getBytes());
                fos.close();
                runOnUiThread(() -> Toast.makeText(this, "导出到 " + file.getAbsolutePath(), Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "导出失败", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void importSongs() {
        if (!hasStoragePermission()) { requestStoragePermission(); return; }
        executor.execute(() -> {
            try {
                File dir = new File(Environment.getExternalStorageDirectory(), "内部存储");
                File file = new File(dir, "song_list.tex");
                if (!file.exists()) {
                    runOnUiThread(() -> Toast.makeText(this, "文件不存在", Toast.LENGTH_SHORT).show());
                    return;
                }
                BufferedReader reader = new BufferedReader(new FileReader(file));
                StringBuilder hexBuilder = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) hexBuilder.append(line.trim());
                reader.close();
                byte[] encryptedBytes = hexToBytes(hexBuilder.toString());
                byte[] decrypted = xorEncrypt(encryptedBytes, "我是扫福瑞");
                String plainText = new String(decrypted, "UTF-8");
                
                SharedPreferences customPrefs = getSharedPreferences("app_settings", MODE_PRIVATE);
                SharedPreferences onlinePrefs = getSharedPreferences("online_songs", MODE_PRIVATE);
                SharedPreferences likedPrefs = getSharedPreferences("liked_songs", MODE_PRIVATE);
                
                Set<String> currentCustom = new HashSet<>(customPrefs.getStringSet("custom_songs", new HashSet<>()));
                Set<String> currentLiked = new HashSet<>(likedPrefs.getStringSet("liked", new HashSet<>()));
                
                List<String> currentOnlineList = new ArrayList<>();
                int currentOnlineCount = onlinePrefs.getInt("online_count", 0);
                for (int i = 0; i < currentOnlineCount; i++) {
                    String val = onlinePrefs.getString("online_" + i, null);
                    if (val != null) currentOnlineList.add(val);
                }
                
                Set<String> importedCustom = new HashSet<>();
                Set<String> importedOnline = new HashSet<>();
                Set<String> importedLiked = new HashSet<>();
                
                for (String lineStr : plainText.split("\n")) {
                    if (!lineStr.contains("::")) continue;
                    String[] parts = lineStr.split("::", 3);
                    if (parts.length < 2) continue;
                    String type = parts[0];
                    
                    if ("custom".equals(type) && parts.length == 3) {
                        String name = parts[1];
                        String path = parts[2];
                        File songFile = new File(path);
                        if (songFile.exists()) importedCustom.add(name + "::" + path);
                    } else if ("online".equals(type) && parts.length == 3) {
                        String name = parts[1];
                        String songId = parts[2];
                        importedOnline.add(name + "::" + songId);
                    } else if ("liked".equals(type) && parts.length == 2) {
                        importedLiked.add(parts[1]);
                    }
                }
                
                currentCustom.addAll(importedCustom);
                customPrefs.edit().putStringSet("custom_songs", currentCustom).apply();
                
                Set<String> finalOnlineSet = new HashSet<>(currentOnlineList);
                finalOnlineSet.addAll(importedOnline);
                
                SharedPreferences.Editor onlineEditor = onlinePrefs.edit();
                onlineEditor.clear();
                int onlineCount = 0;
                for (String song : finalOnlineSet) {
                    onlineEditor.putString("online_" + onlineCount, song);
                    onlineCount++;
                }
                onlineEditor.putInt("online_count", onlineCount);
                onlineEditor.apply();
                
                if (!importedLiked.isEmpty()) {
                    currentLiked.addAll(importedLiked);
                    likedPrefs.edit().putStringSet("liked", currentLiked).apply();
                }
                
                int finalAdded = importedCustom.size() + importedOnline.size();
                runOnUiThread(() -> {
                    Toast.makeText(this, "导入成功，合并了 " + finalAdded + " 首歌曲", Toast.LENGTH_LONG).show();
                    loadAllSongs();
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "导入失败", Toast.LENGTH_SHORT).show());
            }
        });
    }
    
    private void showDownloadDialog() {
        if (currentIndex < 0 || currentIndex >= songList.size()) {
            showToast("无歌曲可下载");
            return;
        }
        Song song = songList.get(currentIndex);
        if (song.getOnlineSongId() == null) {
            showToast("本地歌曲无需下载");
            return;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_download, null);
        dialogView.setBackgroundColor(dynSheetBg);
        applyContrastTextTree(dialogView, dynSheetBg);

        TextView tvSongName = dialogView.findViewById(R.id.tv_download_song_name);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel);
        Button btnConfirm = dialogView.findViewById(R.id.btn_confirm_download);
        Button btnViewErrors = dialogView.findViewById(R.id.btn_view_errors);

        tvSongName.setText(song.getName());

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .create();
        applyDialogMotion(dialog);

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnConfirm.setOnClickListener(v -> {
            dialog.dismiss(); 
            if (!hasStoragePermission()) {
                showToast("请授予存储权限以进行下载");
                requestStoragePermission();
            } else {
                downloadOnlineSongWithFormat(song, "mp3");
            }
        });

        btnViewErrors.setOnClickListener(v -> LiquidDialogs.alert(this, "下载错误指南",
                "如果下载长时间无响应或失败，可能是以下原因：\n\n1. 该歌曲受网易云版权保护或为 VIP 歌曲，无法获取直链。\n2. 当前网络环境较差。\n3. 存储空间不足。\n\n建议尝试搜索其他音源、登录网易云账号或稍后重试。"));

        dialog.show();
    }

    private void showPlayModeMenu() {
    // ★ 使用 MD3 主题包裹 Context，让 PopupMenu 获得 MD3 圆角和配色
    android.view.ContextThemeWrapper wrapper = new android.view.ContextThemeWrapper(this, com.google.android.material.R.style.Widget_Material3_PopupMenu);
    
    PopupMenu popup = new PopupMenu(wrapper, btnMore);
    popup.getMenu().add(0, 0, 0, "顺序播放");
    popup.getMenu().add(0, 1, 0, "单曲循环");
    popup.getMenu().add(0, 2, 0, "随机播放");
    popup.getMenu().add(0, 3, 0, "单次播放");
    popup.getMenu().add(0, 4, 0, "特定顺序");
    
    popup.setOnMenuItemClickListener(item -> {
        repeatMode = item.getItemId();
        String modeName = "";
        switch (repeatMode) {
            case 0: modeName = "顺序播放"; break;
            case 1: modeName = "单曲循环"; break;
            case 2: modeName = "随机播放"; break;
            case 3: modeName = "单次播放"; break;
            case 4: modeName = "特定顺序"; break;
        }
        Toast.makeText(this, "已切换为：" + modeName, Toast.LENGTH_SHORT).show();
        return true;
    });
    popup.show();
}

    private void showVisualizerDialog() {
        if (!appSettingsPrefs.getBoolean("enable_visualizer", true)) {
            showToast("音频可视化已关闭，可在更多设置中开启");
            return;
        }
        if (visualizerDialog == null) {
            visualizerDialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            visualizerDialog.setContentView(R.layout.dialog_visualizer);
            visualizerDialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            visualizerDialog.getWindow().setGravity(Gravity.BOTTOM);
            visualizerDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

            visualizerView = visualizerDialog.findViewById(R.id.visualizer_view);
            ImageButton btnClose = visualizerDialog.findViewById(R.id.btn_close_visualizer);
            RadioGroup rgType = visualizerDialog.findViewById(R.id.rg_chart_type);

            rgType.setOnCheckedChangeListener((group, checkedId) -> {
                if (checkedId == R.id.rb_waveform) visualizerView.setChartType(VisualizerView.TYPE_WAVEFORM);
                else if (checkedId == R.id.rb_bar) visualizerView.setChartType(VisualizerView.TYPE_BAR);
                else if (checkedId == R.id.rb_pie) visualizerView.setChartType(VisualizerView.TYPE_PIE);
            });

            btnClose.setOnClickListener(v -> {
                visualizerDialog.dismiss();
                releaseVisualizer();
            });
        }
        visualizerDialog.show();
        initVisualizer();
    }

    private void initVisualizer() {
        releaseVisualizer();
        if (mediaPlayer == null) { showToast("请先播放歌曲"); return; }
        try {
            int audioSessionId = mediaPlayer.getAudioSessionId();
            if (audioSessionId == 0) { showToast("音频会话无效，请稍后重试"); return; }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                showToast("需要录音权限才能使用可视化功能");
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO);
                return;
            }
            visualizer = new Visualizer(audioSessionId);
            visualizer.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
            visualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override public void onWaveFormDataCapture(Visualizer visualizer, byte[] waveform, int samplingRate) {
                    if (visualizerView != null) visualizerView.post(() -> visualizerView.updateWaveform(waveform));
                }
                @Override public void onFftDataCapture(Visualizer visualizer, byte[] fft, int samplingRate) {
                    if (visualizerView != null) visualizerView.post(() -> visualizerView.updateFft(fft));
                }
            }, Visualizer.getMaxCaptureRate() / 2, true, true);
            visualizer.setEnabled(true);
        } catch (Exception e) {
            e.printStackTrace();
            showToast("可视化初始化失败：" + e.getMessage());
        }
    }

    private void releaseVisualizer() {
        if (visualizer != null) {
            try { visualizer.setEnabled(false); visualizer.release(); } catch (Exception ignored) {}
            visualizer = null;
        }
    }

    private void registerFloatingReceivers() {
        floatingReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if ("ACTION_FLOATING_CONTROL".equals(intent.getAction())) {
                    String command = intent.getStringExtra("command");
                    if (command != null) {
                        if ("play_pause".equals(command) && btnPlayPause != null) {
                            btnPlayPause.performClick();
                        } else if ("prev".equals(command)) {
                            prevSong();
                        } else if ("next".equals(command)) {
                            nextSong();
                        } else if ("set_speed".equals(command)) {
                            float speed = intent.getFloatExtra("speed", 1.0f);
                            applySpeed(speed);
                        }
                    }
                }
            }
        };
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(floatingReceiver, new IntentFilter("ACTION_FLOATING_CONTROL"), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(floatingReceiver, new IntentFilter("ACTION_FLOATING_CONTROL"));
        }

        selectSongReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String type = intent.getStringExtra("type");
                if ("custom".equals(type)) {
                    String path = intent.getStringExtra("customPath");
                    for (int i = 0; i < songList.size(); i++) {
                        if (path.equals(songList.get(i).getCustomFilePath())) {
                            currentIndex = i;
                            updateSongInfo();
                            playSong(currentIndex, 0);
                            break;
                        }
                    }
                } else if ("online".equals(type)) {
                    String onlineId = intent.getStringExtra("onlineId");
                    for (int i = 0; i < songList.size(); i++) {
                        if (onlineId.equals(songList.get(i).getOnlineSongId())) {
                            currentIndex = i;
                            updateSongInfo();
                            playSong(currentIndex, 0);
                            break;
                        }
                    }
                }
            }
        };
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(selectSongReceiver, new IntentFilter("ACTION_FLOATING_SELECT_SONG"), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(selectSongReceiver, new IntentFilter("ACTION_FLOATING_SELECT_SONG"));
        }

        seekReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if ("ACTION_FLOATING_SEEK".equals(intent.getAction())) {
                    int targetMs = intent.getIntExtra("target_position", 0);
                    if (mediaPlayer != null) {
                        int duration = mediaPlayer.getDuration();
                        if (targetMs >= 0 && targetMs <= duration) {
                            mediaPlayer.seekTo(targetMs);
                            if (!mediaPlayer.isPlaying()) {
                                mediaPlayer.start();
                                if (btnPlayPause != null) btnPlayPause.setImageResource(R.drawable.ic_pause);
                            }
                            startSeekBarUpdate();
                        }
                    }
                }
            }
        };
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(seekReceiver, new IntentFilter("ACTION_FLOATING_SEEK"), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(seekReceiver, new IntentFilter("ACTION_FLOATING_SEEK"));
        }
        
        floatingSearchReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if ("ACTION_FLOATING_SEARCH".equals(intent.getAction())) {
                    String query = intent.getStringExtra("query");
                    if (query != null && !query.isEmpty()) {
                        searchNetease(query);
                    }
                }
            }
        };
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(floatingSearchReceiver, new IntentFilter("ACTION_FLOATING_SEARCH"), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(floatingSearchReceiver, new IntentFilter("ACTION_FLOATING_SEARCH"));
        }
    }

    private String formatTime(int seconds) {
        int min = seconds / 60;
        int sec = seconds % 60;
        return String.format(Locale.getDefault(), "%02d:%02d", min, sec);
    }

    private void releaseMediaPlayer() {
        stopSeekBarUpdate();
        // 释放前再落一次盘，避免异常销毁路径丢掉最后进度（进度为 0 时不覆盖已有存档）
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.getCurrentPosition() > 0) savePlaybackState();
            } catch (Exception ignored) {}
        }
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        sPlayingSongKey = null;
        sPlayingSong = null;
    }
}