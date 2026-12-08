package com.vkbivp;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.media.AudioManager;
import android.widget.Toast;
import android.app.ProgressDialog;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.LayoutInflater;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.app.AlertDialog;
import android.widget.ImageView;
import android.widget.TextView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URLEncoder;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import android.content.res.ColorStateList;
import android.view.View;
import android.content.BroadcastReceiver;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.content.res.ColorStateList; // 如果原来没有
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import androidx.annotation.NonNull;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.provider.Settings;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.slider.Slider;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import androidx.appcompat.app.AppCompatActivity;
import android.widget.EditText;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.widget.EditText;
import java.io.File;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import android.content.res.ColorStateList;
import android.graphics.Color;
import java.util.Map;
import java.util.HashMap;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.List;
import java.util.Locale;
import android.view.MotionEvent;
import android.view.ViewGroup;
import java.util.HashSet;
import java.io.File;
import java.io.FileOutputStream;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.content.res.AssetFileDescriptor;
import java.io.ByteArrayOutputStream;
import android.widget.ScrollView;
import android.widget.TextView;
import java.nio.ByteBuffer;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;
import android.os.AsyncTask;  // 或使用 Executor
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Environment;
import java.util.Objects;
import android.content.res.AssetFileDescriptor;
import java.io.File;
import java.util.Set;
import android.content.SharedPreferences;
import androidx.appcompat.app.AppCompatDelegate;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {

    private static final int PERMISSION_REQUEST_CODE = 100;
    private static final int MANAGE_STORAGE_REQUEST_CODE = 101;
    private View dragHandle;
    private int minListHeight = 100;   // 最小高度（dp）
    private int maxListHeight;         // 最大高度（动态计算）
    private float startY;
    private int startHeight;
    private FloatingActionButton fabSearch;
    private ExecutorService featureExecutor = Executors.newSingleThreadExecutor();
    
    private static Context appContext;
    private static List<Song> songList = new ArrayList<>();
    private MediaPlayer mediaPlayer;
    private int currentIndex = 0;
  //  private static List<Song> songList = new ArrayList<>();


    private float currentSpeed = 1.0f;
    // 在 MainActivity 类的成员变量区域添加
    private FloatingActionButton fabRepeat;
    private int repeatMode = 1;
    private boolean isUserSeeking = false;
    private BroadcastReceiver floatingReceiver;
    private BroadcastReceiver selectSongReceiver;
    private TextView tvSongName;
    private TextView tvCurrentTime, tvTotalTime;
    private BroadcastReceiver themeReceiver;
    private boolean isDarkMode = false;   
    private Slider slider;
    private TextView tvSpeed;
    private FloatingActionButton fabPlay;
    private List<Song> customSongs = new ArrayList<>();   
    private Button btnPrev, btnNext, btnMore;
    private RecyclerView recyclerSongList;
    private SongAdapter songListAdapter;
    private SharedPreferences playbackPrefs;   // 专用于保存播放状态
    //private Handler handler = new Handler();
    private Runnable updateSeekBarRunnable;
    private Handler handler = new Handler(Looper.getMainLooper());
  //  private int repeatMode = 0; // 0顺序 1单曲 2列表
    private List<String> downloadErrors = new ArrayList<>();
    private static final int FEATURE_SAMPLE_RATE = 44100;
    private static final int FEATURE_DURATION_SEC = 10;      // 取前10秒
    private static final int FEATURE_WINDOW_SIZE = 1024;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_main);

    try {
            loadAllSongs();
        } catch (Exception e) {
            songList = new ArrayList<>();
        }

        // 根据传递的唯一键查找要播放的歌曲
        String songKey = getIntent().getStringExtra("song_key");
        int targetIndex = -1;
        if (songKey != null && !songList.isEmpty()) {
            for (int i = 0; i < songList.size(); i++) {
                Song s = songList.get(i);
                if (s != null && songKey.equals(s.getUniqueKey())) {
                    targetIndex = i;
                    break;
                }
            }
        }
        // 回退逻辑
        if (targetIndex == -1) {
            int fallback = getIntent().getIntExtra("song_index", -1);
            if (fallback >= 0 && fallback < songList.size()) targetIndex = fallback;
        }
        if (targetIndex == -1 && !songList.isEmpty()) targetIndex = 0;
        currentIndex = targetIndex;

        // 安全绑定控件（允许为 null，后续操作均有判断）
        tvSongName = findViewById(R.id.tv_song_name);
        tvCurrentTime = findViewById(R.id.tv_current_time);
        tvTotalTime = findViewById(R.id.tv_total_time);
        slider = findViewById(R.id.slider);
        tvSpeed = findViewById(R.id.tv_speed);
        fabPlay = findViewById(R.id.fab_play);
        fabRepeat = findViewById(R.id.fab_repeat);
        btnPrev = findViewById(R.id.btn_prev);
        btnNext = findViewById(R.id.btn_next);
        btnMore = findViewById(R.id.btn_more);

        // 播放/暂停 FAB
        if (fabPlay != null) {
            fabPlay.setOnClickListener(v -> {
                if (mediaPlayer == null || !mediaPlayer.isPlaying()) {
                    playSong(currentIndex);
                } else {
                    pausePlayback();
                }
            });
        }

        // 上一首 / 下一首
        if (btnPrev != null) {
            btnPrev.setOnClickListener(v -> {
                if (songList != null && !songList.isEmpty()) {
                    currentIndex = (currentIndex - 1 + songList.size()) % songList.size();
                    switchSong();
                }
            });
        }
        if (btnNext != null) {
            btnNext.setOnClickListener(v -> {
                if (songList != null && !songList.isEmpty()) {
                    currentIndex = (currentIndex + 1) % songList.size();
                    switchSong();
                }
            });
        }

        // 下载按钮（保留原有功能）
        if (btnMore != null) {
            btnMore.setOnClickListener(v -> showDownloadDialog());
        }

        // 循环模式按钮
        if (fabRepeat != null) {
            fabRepeat.setOnClickListener(v -> {
                repeatMode = (repeatMode + 1) % 3;
              //  updateRepeatIcon();
            });
        }

        // 速度调节
        View btnSpeedUp = findViewById(R.id.btn_speed_up);
        View btnSpeedDown = findViewById(R.id.btn_speed_down);
        if (btnSpeedUp != null) {
            btnSpeedUp.setOnClickListener(v -> {
                if (currentSpeed < 2.0f) currentSpeed += 0.25f;
               // updateSpeedDisplay();
                applySpeed();
            });
        }
        if (btnSpeedDown != null) {
            btnSpeedDown.setOnClickListener(v -> {
                if (currentSpeed > 0.5f) currentSpeed -= 0.25f;
               // updateSpeedDisplay();
                applySpeed();
            });
        }

        // 进度条 Slider（仅当控件存在时启用）
        if (slider != null) {
            slider.addOnChangeListener((slider, value, fromUser) -> {
                if (fromUser && tvCurrentTime != null)
                    tvCurrentTime.setText(formatTime((int) value));
            });
            slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
                @Override public void onStartTrackingTouch(@NonNull Slider slider) {
                    isUserSeeking = true;
                    if (mediaPlayer != null && mediaPlayer.isPlaying()) mediaPlayer.pause();
                }
                @Override public void onStopTrackingTouch(@NonNull Slider slider) {
                    if (mediaPlayer != null) {
                        mediaPlayer.seekTo((int) slider.getValue() * 1000);
                        if (!mediaPlayer.isPlaying()) {
                            mediaPlayer.start();
                            if (fabPlay != null) fabPlay.setImageResource(android.R.drawable.ic_media_pause);
                            startSeekBarUpdate();
                        }
                    }
                    isUserSeeking = false;
                }
            });

    requestStoragePermission();

    // 开始播放
    // 显示当前歌曲名
    if (tvSongName != null && currentIndex < songList.size()) {
        tvSongName.setText(songList.get(currentIndex).getName());
    playSong(currentIndex);
    }

    // ---------- 广播接收器 ----------
    floatingReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if ("ACTION_FLOATING_CONTROL".equals(intent.getAction())) {
                String command = intent.getStringExtra("command");
                if (command != null) {
                    switch (command) {
                        case "play_pause": if (fabPlay != null) fabPlay.performClick(); break;
                        case "prev": if (btnPrev != null) btnPrev.performClick(); break;
                        case "next": if (btnNext != null) btnNext.performClick(); break;
                    }
                }
            }
        }
    };
    registerReceiver(floatingReceiver, new IntentFilter("ACTION_FLOATING_CONTROL"));

    BroadcastReceiver selectSongReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (songList == null) return;
            String type = intent.getStringExtra("type");
            if ("custom".equals(type)) {
                String path = intent.getStringExtra("customPath");
                for (int i = 0; i < songList.size(); i++) {
                    Song s = songList.get(i);
                    if (s != null && path != null && path.equals(s.getCustomFilePath())) {
                        currentIndex = i;
                        switchSong();
                        break;
                    }
                }
            } else if ("online".equals(type)) {
                String onlineId = intent.getStringExtra("onlineId");
                for (int i = 0; i < songList.size(); i++) {
                    Song s = songList.get(i);
                    if (s != null && onlineId != null && onlineId.equals(s.getOnlineSongId())) {
                        currentIndex = i;
                        switchSong();
                        break;
                    }
                }
            }
        }
    };
    registerReceiver(selectSongReceiver, new IntentFilter("ACTION_FLOATING_SELECT_SONG"));

    themeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if ("ACTION_UPDATE_THEME".equals(intent.getAction())) {
                boolean dark = intent.getBooleanExtra("is_dark", false);
                applyDarkMode(dark);
            }
        }
    };
    registerReceiver(themeReceiver, new IntentFilter("ACTION_UPDATE_THEME"));

    // ---------- 播放状态恢复 ----------
    playbackPrefs = getSharedPreferences("playback_state", MODE_PRIVATE);
    try {
        restorePlaybackState();
    } catch (Exception ignored) {}

    // 如果没有恢复播放，则主动播放传递的歌曲
    if (mediaPlayer == null || !mediaPlayer.isPlaying()) {
        try {
            playSong(currentIndex);
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "播放失败", Toast.LENGTH_SHORT).show();
        }
    }

    // 应用深色模式
    applyDarkMode(isDarkMode);

    // 提取内置歌曲特征（首次）
    try {
     //   extractBuiltinFeaturesIfNeeded();
    } catch (Exception ignored) {}
}
}

private void loadAllSongs() {
    if (songList == null) songList = new ArrayList<>();
    songList.clear();

    // 内置歌曲（使用您的107首歌曲数组）
    String[] names = { "晴天", "七里香", "稻香", "夜曲" }; // 请替换为您的完整歌名和文件名
    String[] files = { "song1.ogg", "song2.ogg", "song3.ogg", "song4.ogg" };
    for (int i = 0; i < names.length; i++) {
        songList.add(new Song(names[i], files[i]));
    }

    // 自定义歌曲
    SharedPreferences customPrefs = getSharedPreferences("app_settings", MODE_PRIVATE);
    Set<String> customSet = customPrefs.getStringSet("custom_songs", new HashSet<>());
    for (String entry : customSet) {
        String[] parts = entry.split("::", 2);
        if (parts.length == 2) {
            Song s = new Song(parts[0], parts[1], true);
            if (!songList.contains(s)) songList.add(s);
        }
    }

    // 在线歌曲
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

    private void initSongList() {
    songList = new ArrayList<>();

    // 内置歌曲文件名（与 assets 中的 .mp3 文件对应）
    String[] musicFiles = {
        "music1.mp3", "music2.mp3"/*, "music3.mp3", "music4.mp3",
        "music5.mp3", "music6.mp3", "music7.mp3", "music8.mp3",
        "music9.mp3", "music10.mp3", "music11.mp3", "music12.mp3",
        "music13.mp3", "music14.mp3", "music15.mp3", "music16.mp3",
        "music17.mp3", "music18.mp3", "music19.mp3", "music20.mp3",
        "music21.mp3", "music22.mp3", "music23.mp3", "music24.mp3",
        "music25.mp3", "music26.mp3", "music27.mp3", "music28.mp3",
        "music29.mp3", "music30.mp3", "music31.mp3", "music32.mp3",
        "music33.mp3", "music34.mp3", "music35.mp3", "music36.mp3",
        "music37.mp3", "music38.mp3", "music39.mp3", "music40.mp3",
        "music41.mp3", "music42.mp3", "music43.mp3", "music44.mp3",
        "music45.mp3", "music46.mp3", "music47.mp3", "music48.mp3",
        "music49.mp3", "music50.mp3", "music51.mp3", "music52.mp3",
        "music53.mp3", "music54.mp3", "music55.mp3", "music56.mp3",
        "music57.mp3", "music58.mp3", "music59.mp3", "music60.mp3",
        "music61.mp3", "music62.mp3", "music63.mp3", "music64.mp3",
        "music65.mp3", "music66.mp3", "music67.mp3", "music68.mp3",
        "music69.mp3", "music70.mp3", "music71.mp3", "music72.mp3",
        "music73.mp3", "music74.mp3", "music75.mp3", "music76.mp3",
        "music77.mp3", "music78.mp3", "music79.mp3", "music80.mp3",
        "music81.mp3", "music82.mp3", "music83.mp3", "music84.mp3",
        "music85.mp3", "music86.mp3", "music87.mp3", "music88.mp3",
        "music89.mp3", "music90.mp3", "music91.mp3", "music92.mp3",
        "music93.mp3", "music94.mp3", "music95.mp3", "music96.mp3",
        "music97.mp3", "music98.mp3", "music99.mp3", "music100.mp3",
        "music101.mp3", "music102.mp3", "music103.mp3", "music104.mp3",
        "music105.mp3", "music106.mp3", "music107.mp3"*/
    };

    // 内置歌曲名（与文件名一一对应）
    String[] musicNames = {
        "以前内置歌曲的名字", "感谢您使用我们这款软件同志"/*, "暗区演讲宣言", "暗区电视台拉闸声",
        "MONTAGEM VOZES INDICADOR", "MONTAGEM TENTANA", "LAST CHANCE FUNK",
        "AcTuGmAtU3M..", "KLYN", "X-TALI降速版", "X－MEGA", "Agudo Mágico 3",
        "伯虎说(我听见你心中那动人的天籁)", "ScarFace", "Minecraft", "暗区突围funk",
        "Yhello", "红色高跟鞋", "哪(伴奏)", "unhappy", "Otherside", "情绪回收站",
        "Cryon", "Haggstrom", "Towards the light", "弥渡山歌", "刀枪炮进行曲",
        "Color-X", "IQOO进行曲", "Duvet", "POOR", "UNICUBE", "smezir_2",
        "TUCA_DONKA", "MEMORIZING", "Manasha", "MONTAGEM LIMITADO PRIMEIRO",
        "5:20 p.m卡莫纳特供版", "China-E", "China-X", "ARABIC HARDTEKK",
        "In The Shadow Of The Sun", "Comfort Chain", "Zouzei Funk",
        "Montagem Sonic Ritmado 1.0", "Luvsic", "UNA MAS FUNK 2",
        "没有共产党就没有新中国", "义勇军进行曲", "montagem vozes fantasma",
        "The invisible king", "sunburst", "montagem vou passar",
        "起風了 (新版)【動態歌詞Lyrics】", "下山【動態歌詞/Lyrics Video】",
        "半生雪【動態歌詞】「半生風雪 吹不散歲月留下的眼淚」♪",
        "起風了 (略带有杂音)【音符盒版】", "海闊天空(黄家驹)", "爱如火",
        "离别开出花", "一路生花", "朴树《平凡之路》Official MV",
        "苦茶子(女声翻唱版)", "苦茶子原版", "精卫戏腔DJ版",
        "精卫完整版", "雨爱DJ版", "heavenly Jumpstyle", "KOKORONASHI",
        "求你别离开我", "манго нектар", "BRODYAGA Funk", "OVERLOAD",
        "Dark beach", "MEMORIZING 2", "FUNKED UP", "WAKE UP!",
        "X-CooL", "coffee", "流泪DJ旋律版", "Oialyn Phone Ringing",
        "Phút Hơn Funk", "BARRETE!", "我撕裂我的身体", "Time Reboot",
        "i walk this earth all by myself", "Towards the Light (0.8X版)",
        "像笨蛋一样", "北京欢迎你MV版", "Estilo Horizonte Diamante", "末路狂飙",
        "PASSO BEM SOLTO", "AmberGlow澜风版", "Supersonic Funk", "green to blue",
        "salesman funk", "versatile", "sacred play secret place", "东南苦行山",
        "东南苦行山funk", "悬溺", "今天我要变成一个干瘪瘪的芝士球", "MONTAGEM FEARLESS",
        "LO0K - Super Slowed", "HARPY HARE", "passion", "Higher"*/
    };

    int count = Math.min(musicFiles.length, musicNames.length);
    for (int i = 0; i < count; i++) {
        songList.add(new Song(musicNames[i], musicFiles[i]));
    }

    // 加载用户自定义歌曲
    loadOnlineSongs();
    loadCustomSongs();
}

private void loadCustomSongs() {
    SharedPreferences prefs = getSharedPreferences("app_settings", MODE_PRIVATE);
    Set<String> customSet = prefs.getStringSet("custom_songs", new HashSet<>());
    for (String entry : customSet) {
        String[] parts = entry.split("::", 2);
        if (parts.length == 2) {
            String name = parts[0];
            String filePath = parts[1];
            songList.add(new Song(name, filePath, true));
        }
    }
}

    private void updateSongNameDisplay() {
    tvSongName.setText(songList.get(currentIndex).getName());
    songListAdapter.updateCurrentIndex(currentIndex);
    songListAdapter.updateDarkMode(isDarkMode);
}
    
    private void sendFloatingUpdate() {
    if (songList == null || songList.isEmpty()) return;
    
    // 从 musicNames 数组获取当前歌曲名称
    String songName = songList.get(currentIndex).getName();
    
    // 判断当前播放状态
    boolean isPlaying = (mediaPlayer != null && mediaPlayer.isPlaying());
    
    // 发送广播到悬浮窗服务
    Intent intent = new Intent("ACTION_UPDATE_FLOATING");
    intent.putExtra("song_name", songName);
    intent.putExtra("is_playing", isPlaying);
    sendBroadcast(intent);
}

    private void playSong(int index) {
    if (isFinishing() || isDestroyed()) return;
    if (mediaPlayer != null) {
        try { mediaPlayer.stop(); mediaPlayer.release(); } catch (Exception ignored) {}
        mediaPlayer = null;
    }
    if (songList == null || index < 0 || index >= songList.size()) return;
    Song song = songList.get(index);
    if (song == null) return;

    try {
        if (song.getOnlineSongId() != null) {
            String url = "https://music.163.com/song/media/outer/url?id=" + song.getOnlineSongId() + ".mp3";
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mediaPlayer.setDataSource(url);
            mediaPlayer.setOnPreparedListener(mp -> {
                if (isFinishing() || isDestroyed()) return;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    mp.start();
                    if (fabPlay != null) fabPlay.setImageResource(android.R.drawable.ic_media_pause);
                    if (slider != null) {
                        slider.setValueTo(mp.getDuration() / 1000);
                        slider.setValue(0);
                    }
                    if (tvTotalTime != null) tvTotalTime.setText(formatTime(mp.getDuration() / 1000));
                });
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                runOnUiThread(() -> Toast.makeText(this, "在线播放失败", Toast.LENGTH_SHORT).show());
                releaseMediaPlayer();
                return true;
            });
            mediaPlayer.setOnCompletionListener(mp -> handleSongCompletion());
            mediaPlayer.prepareAsync();
            return;
        }

        // 本地歌曲
        if (song.getCustomFilePath() != null) {
            File file = new File(song.getCustomFilePath());
            if (!file.exists()) throw new Exception("自定义歌曲文件不存在");
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(file.getAbsolutePath());
        } else if (song.isDownloaded()) {
            File file = new File(Environment.getExternalStorageDirectory() + "/内部存储/" + song.getName() + ".mp3");
            if (!file.exists()) { song.setDownloaded(false); throw new Exception("下载文件不存在"); }
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(file.getAbsolutePath());
        } else if (song.getFileName() != null) {
            AssetFileDescriptor afd = getAssets().openFd(song.getFileName());
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
        }
        mediaPlayer.prepare();
        mediaPlayer.setOnCompletionListener(mp -> handleSongCompletion());
        mediaPlayer.start();
        if (fabPlay != null) fabPlay.setImageResource(android.R.drawable.ic_media_pause);
        if (slider != null) {
            slider.setValueTo(mediaPlayer.getDuration() / 1000);
            slider.setValue(0);
        }
        if (tvTotalTime != null) tvTotalTime.setText(formatTime(mediaPlayer.getDuration() / 1000));
    } catch (Exception e) {
        e.printStackTrace();
        runOnUiThread(() -> Toast.makeText(this, "播放失败", Toast.LENGTH_SHORT).show());
        releaseMediaPlayer();
    }
}

private void sendProgressUpdate() {
    if (mediaPlayer == null || !mediaPlayer.isPlaying()) return;
    Intent intent = new Intent("ACTION_UPDATE_PROGRESS");
    intent.putExtra("current_position", mediaPlayer.getCurrentPosition());
    intent.putExtra("duration", mediaPlayer.getDuration());
    intent.putExtra("speed", currentSpeed);   // 添加速度
    sendBroadcast(intent);
}

// 播放完成统一处理
private void handleSongCompletion() {
    new Handler(Looper.getMainLooper()).post(() -> {
        switch (repeatMode) {
            case 0: // 顺序播放
                if (currentIndex < songList.size() - 1) currentIndex++;
                else {
                    releaseMediaPlayer();
                    updateSongNameDisplay();
                    fabPlay.setImageResource(android.R.drawable.ic_media_play);
                    slider.setValue(0);
                    tvCurrentTime.setText("00:00");
                    sendFloatingUpdate();
                    return;
                }
                break;
            case 1: // 单曲循环
                break;
            case 2: // 列表循环
                currentIndex = (currentIndex + 1) % songList.size();
                break;
        }
        updateSongNameDisplay();
        playSong(currentIndex);
    });
}

    private void startPlayback() {
    if (mediaPlayer != null && !mediaPlayer.isPlaying()) {
        mediaPlayer.start();
        applySpeed();
        fabPlay.setImageResource(android.R.drawable.ic_media_pause);
        startSeekBarUpdate();
        
        // ★ 更新悬浮窗状态
        sendFloatingUpdate();
    }
}

// 在播放器准备完成后，开启定时任务
private void startProgressUpdate() {
    handler.postDelayed(new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                Intent intent = new Intent("ACTION_UPDATE_PROGRESS");
                intent.putExtra("current_position", mediaPlayer.getCurrentPosition());
                intent.putExtra("duration", mediaPlayer.getDuration());
                sendBroadcast(intent);
                handler.postDelayed(this, 500);
            }
        }
    }, 500);
}

    private void startSeekBarUpdate() {
    // 先移除可能存在的旧回调，避免重复
    stopSeekBarUpdate();
    handler.postDelayed(new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                int currentPos = mediaPlayer.getCurrentPosition();
                int duration = mediaPlayer.getDuration();

                // 1. 更新进度条 (Slider)
                if (slider != null) {
                    slider.setValueTo(duration / 1000);      // 最大值设为总秒数
                    slider.setValue(currentPos / 1000);      // 当前位置
                }

                // 2. 更新时间文本
                if (tvCurrentTime != null) {
                    tvCurrentTime.setText(formatTime(currentPos / 1000));
                }
                if (tvTotalTime != null) {
                    tvTotalTime.setText(formatTime(duration / 1000));
                }

                // 3. 发送进度广播（供悬浮窗、歌词等服务使用）
                Intent intent = new Intent("ACTION_UPDATE_PROGRESS");
                intent.putExtra("current_position", currentPos);
                intent.putExtra("duration", duration);
                intent.putExtra("speed", currentSpeed);   // 当前播放速度
                sendBroadcast(intent);

                // 继续定时更新
                handler.postDelayed(this, 500);
            } else {
                // 如果暂停或停止，停止更新
                stopSeekBarUpdate();
            }
        }
    }, 500);
}

// 停止进度条更新（如果有的话）
private void stopSeekBarUpdate() {
    if (handler != null) {
        handler.removeCallbacksAndMessages(null);
    }
}

    private void pausePlayback() {
    if (mediaPlayer != null && mediaPlayer.isPlaying()) {
        mediaPlayer.pause();
        if (fabPlay != null) fabPlay.setImageResource(android.R.drawable.ic_media_play);
    }
}

private void switchSong() {
    releaseMediaPlayer();
    updateSongNameDisplay();
    playSong(currentIndex);
    sendFloatingUpdate();
        if (fabPlay != null) fabPlay.setImageResource(android.R.drawable.ic_media_play);
}

private void releaseMediaPlayer() {
    if (mediaPlayer != null) {
        try { if (mediaPlayer.isPlaying()) mediaPlayer.stop(); } catch (Exception ignored) {}
        mediaPlayer.release();
        mediaPlayer = null;
        stopSeekBarUpdate();
    }
}

private String formatTime(int seconds) {
    int min = seconds / 60;
    int sec = seconds % 60;
    return String.format(Locale.getDefault(), "%02d:%02d", min, sec);
}

    private void applySpeed() {
        if (mediaPlayer == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                PlaybackParams params = new PlaybackParams();
                params.setSpeed(currentSpeed);
                mediaPlayer.setPlaybackParams(params);
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else {
            Toast.makeText(this, "变速需要 Android 6.0+", Toast.LENGTH_SHORT).show();
        }
    }

    private void showDownloadDialog() {
    Song currentSong = songList.get(currentIndex);
    View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_download, null);

    TextView tvSongName = dialogView.findViewById(R.id.tv_download_song_name);
    Button btnCancel = dialogView.findViewById(R.id.btn_cancel);
    Button btnConfirm = dialogView.findViewById(R.id.btn_confirm_download);
    Button btnViewErrors = dialogView.findViewById(R.id.btn_view_errors);

    tvSongName.setText(currentSong.getName());

    MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
    builder.setView(dialogView);
    builder.setCancelable(true);
    androidx.appcompat.app.AlertDialog dialog = builder.create();  // 使用 AndroidX 类型

    btnCancel.setOnClickListener(v -> dialog.dismiss());
    btnConfirm.setOnClickListener(v -> {
        dialog.dismiss();
        downloadCurrentSong();
    });
    btnViewErrors.setOnClickListener(v -> showDownloadErrorDialog());

    dialog.show();
}

@Override
protected void onStop() {
    super.onStop();
    savePlaybackState();
}

private void savePlaybackState() {
    SharedPreferences.Editor editor = playbackPrefs.edit();
    editor.putInt("last_index", currentIndex);
    editor.putFloat("last_speed", currentSpeed);
    editor.putInt("repeat_mode", repeatMode);
    if (mediaPlayer != null) {
        editor.putInt("last_position", mediaPlayer.getCurrentPosition());
        editor.putBoolean("is_playing", mediaPlayer.isPlaying());
    } else {
        editor.putInt("last_position", 0);
        editor.putBoolean("is_playing", false);
    }
    editor.apply();
}

private void restorePlaybackState() {
    int lastIndex = playbackPrefs.getInt("last_index", -1);
    if (lastIndex < 0 || lastIndex >= songList.size()) return;

    currentIndex = lastIndex;
    currentSpeed = playbackPrefs.getFloat("last_speed", 1.0f);
    repeatMode = playbackPrefs.getInt("repeat_mode", 0);
    int lastPosition = playbackPrefs.getInt("last_position", 0);
    boolean wasPlaying = playbackPrefs.getBoolean("is_playing", false);

    // 更新界面元素
    updateSongNameDisplay();
    tvSpeed.setText(String.format(Locale.getDefault(), "%.1fx", currentSpeed));

    // 将列表滚动到当前歌曲
    if (recyclerSongList != null) {
        recyclerSongList.post(() -> recyclerSongList.scrollToPosition(currentIndex));
    }
    if (songListAdapter != null) {
        songListAdapter.updateCurrentIndex(currentIndex);
        songListAdapter.updateDarkMode(isDarkMode);
    }

    Song song = songList.get(currentIndex);

    try {
        // ---------- 在线歌曲恢复 ----------
        if (song.getOnlineSongId() != null) {
            String streamUrl = "http://music.163.com/song/media/outer/url?id=" + song.getOnlineSongId() + ".mp3";
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mediaPlayer.setDataSource(streamUrl);

            mediaPlayer.setOnPreparedListener(mp -> {
                int totalSeconds = mp.getDuration() / 1000;
                if (slider != null) slider.setValueTo(totalSeconds);
                if (tvTotalTime != null) tvTotalTime.setText(formatTime(totalSeconds));

                // 跳转到上次进度
                if (lastPosition > 0 && lastPosition < mp.getDuration()) {
                    mp.seekTo(lastPosition);
                }
                int currentSec = mp.getCurrentPosition() / 1000;
                if (slider != null) slider.setValue(currentSec);
                if (tvCurrentTime != null) tvCurrentTime.setText(formatTime(currentSec));

                // 根据上次状态决定是否播放
                if (wasPlaying) {
                    mp.start();
                    applySpeed();
                    if (fabPlay != null) fabPlay.setImageResource(android.R.drawable.ic_media_pause);
                    startSeekBarUpdate();
                    sendFloatingUpdate();
                } else {
                    if (fabPlay != null) fabPlay.setImageResource(android.R.drawable.ic_media_play);
                }
            });

            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "在线歌曲恢复失败，请检查网络", Toast.LENGTH_SHORT).show();
                    fabPlay.setImageResource(android.R.drawable.ic_media_play);
                });
                releaseMediaPlayer();
                return true;
            });

            mediaPlayer.setOnCompletionListener(mp -> handleSongCompletion());
            mediaPlayer.prepareAsync();
            return; // 在线歌曲使用异步准备，直接返回
        }

        // ---------- 本地歌曲恢复（原有逻辑）----------
        if (song.getCustomFilePath() != null) {
            File file = new File(song.getCustomFilePath());
            if (file.exists()) {
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setDataSource(file.getAbsolutePath());
            } else {
                throw new Exception("自定义歌曲文件不存在");
            }
        } else if (song.isDownloaded()) {
            File file = new File(Environment.getExternalStorageDirectory() + "/内部存储/" + song.getName() + ".mp3");
            if (file.exists()) {
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setDataSource(file.getAbsolutePath());
            } else {
                song.setDownloaded(false);
                throw new Exception("下载文件不存在");
            }
        }
        if (mediaPlayer == null) {
            AssetFileDescriptor afd = getAssets().openFd(song.getFileName());
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
        }
        mediaPlayer.prepare();

        int totalSeconds = mediaPlayer.getDuration() / 1000;
        slider.setValueTo(totalSeconds);
        tvTotalTime.setText(formatTime(totalSeconds));

        if (lastPosition > 0 && lastPosition < mediaPlayer.getDuration()) {
            mediaPlayer.seekTo(lastPosition);
        }
        int currentSec = mediaPlayer.getCurrentPosition() / 1000;
        slider.setValue(currentSec);
        tvCurrentTime.setText(formatTime(currentSec));

        mediaPlayer.setOnCompletionListener(mp -> handleSongCompletion());

        if (wasPlaying) {
            mediaPlayer.start();
            applySpeed();
            fabPlay.setImageResource(android.R.drawable.ic_media_pause);
            startSeekBarUpdate();
            sendFloatingUpdate();
        } else {
            fabPlay.setImageResource(android.R.drawable.ic_media_play);
        }
    } catch (Exception e) {
        e.printStackTrace();
        releaseMediaPlayer();
        fabPlay.setImageResource(android.R.drawable.ic_media_play);
    }
}

// ========== 在线歌曲持久化 ==========

// 保存在线歌曲列表到 SharedPreferences
private void saveOnlineSongs() {
    SharedPreferences prefs = getSharedPreferences("online_songs", MODE_PRIVATE);
    SharedPreferences.Editor editor = prefs.edit();
    // 清空旧数据
    editor.clear();
    int count = 0;
    for (Song song : songList) {
        if (song.getOnlineSongId() != null) {
            String key = "online_" + count;
            String value = song.getName() + "::" + song.getOnlineSongId();
            editor.putString(key, value);
            count++;
        }
    }
    editor.putInt("online_count", count);
    editor.apply();
}

// 从 SharedPreferences 加载在线歌曲，并添加到 songList
private void loadOnlineSongs() {
    SharedPreferences prefs = getSharedPreferences("online_songs", MODE_PRIVATE);
    int count = prefs.getInt("online_count", 0);
    for (int i = 0; i < count; i++) {
        String key = "online_" + i;
        String value = prefs.getString(key, null);
        if (value != null) {
            String[] parts = value.split("::", 2);
            if (parts.length == 2) {
                String name = parts[0];
                String songId = parts[1];
                // 避免重复添加（如果已存在则跳过）
                boolean exists = false;
                for (Song s : songList) {
                    if (songId.equals(s.getOnlineSongId())) {
                        exists = true;
                        break;
                    }
                }
                if (!exists) {
                    songList.add(new Song(name, songId, true, true));
                }
            }
        }
    }
}

private void applyDarkMode(boolean isDark) {
    isDarkMode = isDark;

    int bgColor = isDark ? Color.BLACK : Color.WHITE;
    int textColor = isDark ? Color.WHITE : Color.BLACK;
    int textSecondaryColor = isDark ? Color.LTGRAY : Color.DKGRAY;

    // 1. 主内容根布局背景
    View contentRoot = findViewById(R.id.content_main_root);
    if (contentRoot != null) {
        contentRoot.setBackgroundColor(bgColor);
    }

    // 2. 所有 TextView 文字颜色（排除按钮）
    if (contentRoot != null) {
        setTextColors(contentRoot, textColor, textSecondaryColor);
    }

    // 3. MaterialButton 文字颜色
    if (isDark && contentRoot != null) {
        setMaterialButtonTextColors(contentRoot, Color.WHITE);
    } else if (!isDark && contentRoot != null) {
        resetMaterialButtonTextColors(contentRoot);
    }

    // 4. RecyclerView 背景
    if (recyclerSongList != null) {
        recyclerSongList.setBackgroundColor(bgColor);
    }

    // ★ FAB 按钮不再修改颜色，保持 MD 原色

    // 5. 刷新歌曲列表颜色
    if (songListAdapter != null) {
        songListAdapter.updateDarkMode(isDark);
    }
}

private void setTextColors(View view, int primaryColor, int secondaryColor) {
    if (view == null) return;
    try {
        if (view instanceof TextView && !(view instanceof Button)) {
            ((TextView) view).setTextColor(primaryColor);
        } else if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                setTextColors(viewGroup.getChildAt(i), primaryColor, secondaryColor);
            }
        }
    } catch (Exception e) {
        e.printStackTrace();
    }
}

private void setMaterialButtonTextColors(View view, int textColor) {
    if (view == null) return;
    try {
        if (view instanceof com.google.android.material.button.MaterialButton) {
            ((com.google.android.material.button.MaterialButton) view).setTextColor(
                ColorStateList.valueOf(textColor));
        } else if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                setMaterialButtonTextColors(viewGroup.getChildAt(i), textColor);
            }
        }
    } catch (Exception e) {
        e.printStackTrace();
    }
}

private void resetMaterialButtonTextColors(View view) {
    if (view == null) return;
    try {
        if (view instanceof com.google.android.material.button.MaterialButton) {
            ((com.google.android.material.button.MaterialButton) view).setTextColor(null);
        } else if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                resetMaterialButtonTextColors(viewGroup.getChildAt(i));
            }
        }
    } catch (Exception e) {
        e.printStackTrace();
    }
}

private void setMaterialButtonColors(ViewGroup viewGroup, int bgColor, int textColor) {
    for (int i = 0; i < viewGroup.getChildCount(); i++) {
        View child = viewGroup.getChildAt(i);
        if (child instanceof com.google.android.material.button.MaterialButton) {
            ((com.google.android.material.button.MaterialButton) child).setBackgroundColor(bgColor);
            ((com.google.android.material.button.MaterialButton) child).setTextColor(textColor);
        } else if (child instanceof ViewGroup) {
            setMaterialButtonColors((ViewGroup) child, bgColor, textColor);
        }
    }
}

private void showSearchDialog() {
    MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
    builder.setTitle("搜索歌曲");

    // 外层容器
    LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(8, 8, 8, 8);

    // 搜索源选择下拉框（网易云 / 酷狗）
    final Spinner sourceSpinner = new Spinner(this);
    // 使用代码构建的字符串数组
    String[] sources = {"网易云", "酷狗"};
    ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, sources);
    spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    sourceSpinner.setAdapter(spinnerAdapter);
    sourceSpinner.setSelection(0); // 默认网易云
    container.addView(sourceSpinner);

    // Material 输入框
    TextInputLayout textInputLayout = new TextInputLayout(this);
    textInputLayout.setHint("输入歌曲名/歌手");
    textInputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
    textInputLayout.setBoxStrokeColor(Color.parseColor("#7C4DFF"));
    textInputLayout.setHintTextColor(ColorStateList.valueOf(Color.parseColor("#7C4DFF")));

    EditText editText = new EditText(this);
    editText.setSingleLine();
    textInputLayout.addView(editText);
    container.addView(textInputLayout);

    builder.setView(container);

    builder.setPositiveButton("搜索", (dialog, which) -> {
        String query = editText.getText().toString().trim();
        if (query.isEmpty()) {
            Toast.makeText(this, "请输入搜索内容", Toast.LENGTH_SHORT).show();
            return;
        }
        int source = sourceSpinner.getSelectedItemPosition(); // 0:网易云, 1:酷狗
        if (source == 0) {
            searchSongOnline(query);      // 原有网易云搜索
        } else {
            searchKugou(query);           // 酷狗搜索
        }
    });
    builder.setNegativeButton("取消", null);
    builder.show();
}

// ========== 酷狗搜索（点击后自动通过网易云搜索添加） ==========
private void searchKugou(String keyword) {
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
            conn.setRequestProperty("Referer", "http://m.kugou.com/");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            int code = conn.getResponseCode();
            if (code != 200) {
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(MainActivity.this, "酷狗搜索失败，错误码：" + code, Toast.LENGTH_SHORT).show());
                return;
            }

            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            String json = sb.toString();

            List<OnlineSong> songs = parseKugouSearchResult(json);
            if (songs.isEmpty()) {
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(MainActivity.this, "未找到相关歌曲", Toast.LENGTH_SHORT).show());
                return;
            }

            new Handler(Looper.getMainLooper()).post(() -> {
                String[] items = new String[songs.size()];
                for (int i = 0; i < songs.size(); i++) {
                    OnlineSong s = songs.get(i);
                    items[i] = s.name + " - " + s.artist;
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("酷狗搜索结果（点击搜索网易云添加）")
                        .setItems(items, (dialog, which) -> {
                            OnlineSong selected = songs.get(which);
                            String query = selected.name + " " + selected.artist;
                            searchAndAddOnlineSong(query);   // 核心：用网易云搜索添加
                        })
                        .setNegativeButton("取消", null)
                        .show();
            });
        } catch (Exception e) {
            e.printStackTrace();
            new Handler(Looper.getMainLooper()).post(() ->
                    Toast.makeText(MainActivity.this, "网络异常", Toast.LENGTH_SHORT).show());
        } finally {
            if (conn != null) conn.disconnect();
            try { if (reader != null) reader.close(); } catch (IOException e) {}
        }
    }).start();
}

// ========== 通过网易云搜索第一个结果并添加到在线歌曲 ==========
private void searchAndAddOnlineSong(String query) {
    new Thread(() -> {
        HttpURLConnection conn = null;
        BufferedReader reader = null;
        try {
            String encoded = URLEncoder.encode(query, "UTF-8");
            String urlStr = "http://music.163.com/api/search/get?s=" + encoded
                    + "&type=1&offset=0&total=true&limit=1";
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            int code = conn.getResponseCode();
            if (code != 200) {
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(MainActivity.this, "搜索失败", Toast.LENGTH_SHORT).show());
                return;
            }

            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            String json = sb.toString();

            JSONObject root = new JSONObject(json);
            JSONObject result = root.optJSONObject("result");
            if (result == null || !result.has("songs")) {
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(MainActivity.this, "未找到对应歌曲", Toast.LENGTH_SHORT).show());
                return;
            }
            JSONArray songs = result.optJSONArray("songs");
            if (songs == null || songs.length() == 0) {
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(MainActivity.this, "未找到对应歌曲", Toast.LENGTH_SHORT).show());
                return;
            }

            JSONObject firstSong = songs.getJSONObject(0);
            String name = firstSong.optString("name");
            JSONArray artists = firstSong.optJSONArray("artists");
            String artist = "";
            if (artists != null && artists.length() > 0) {
                artist = artists.getJSONObject(0).optString("name");
            }
            long id = firstSong.optLong("id");

            OnlineSong online = new OnlineSong(name, artist, id);
            new Handler(Looper.getMainLooper()).post(() -> {
                addOnlineSong(online);   // 调用添加方法
                Toast.makeText(MainActivity.this, "已添加：" + name, Toast.LENGTH_SHORT).show();
            });
        } catch (Exception e) {
            e.printStackTrace();
            new Handler(Looper.getMainLooper()).post(() ->
                    Toast.makeText(MainActivity.this, "搜索异常", Toast.LENGTH_SHORT).show());
        } finally {
            if (conn != null) conn.disconnect();
            try { if (reader != null) reader.close(); } catch (IOException e) {}
        }
    }).start();
}

// ========== 解析酷狗搜索结果 ==========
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
            if (!songname.isEmpty()) {
                list.add(new OnlineSong(songname, singername, -1));
            }
        }
    } catch (Exception e) {
        e.printStackTrace();
    }
    return list;
}
// 放在 MainActivity 类内部，与成员变量同级
public static List<Song> getAllSongs() {
    return songList;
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
            if (code != 200) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "服务器错误：" + code, Toast.LENGTH_SHORT).show());
                return;
            }

            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            String jsonStr = sb.toString();

            List<OnlineSong> songs = parseSearchResult(jsonStr);
            if (songs.isEmpty()) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "未找到相关歌曲", Toast.LENGTH_SHORT).show());
                return;
            }

            runOnUiThread(() -> showSearchResultDialog(songs));

        } catch (Exception e) {
            e.printStackTrace();
            runOnUiThread(() -> {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("网络异常")
                        .setMessage("无法连接网络，请检查网络连接后重试。")
                        .setPositiveButton("打开网络设置", (dialog, which) -> {
                            Intent intent = new Intent(Settings.ACTION_WIRELESS_SETTINGS);
                            startActivity(intent);
                        })
                        .setNegativeButton("关闭", null)
                        .show();
            });
        } finally {
            if (conn != null) conn.disconnect();
            try { if (reader != null) reader.close(); } catch (IOException e) {}
        }
    }).start();
}

// 内部类存储搜索结果
private static class OnlineSong {
    String name;
    String artist;
    long songId;   // 必须使用 songId
    OnlineSong(String name, String artist, long songId) {
        this.name = name;
        this.artist = artist;
        this.songId = songId;
    }
}

// 添加到 MainActivity 类中
private void addOnlineSong(OnlineSong song) {
    String displayName = song.name + " - " + song.artist;
    String songId = String.valueOf(song.songId);
    String entry = displayName + "::" + songId;

    SharedPreferences onlinePrefs = getSharedPreferences("online_songs", MODE_PRIVATE);
    int count = onlinePrefs.getInt("online_count", 0);

    // 检查重复
    for (int i = 0; i < count; i++) {
        String val = onlinePrefs.getString("online_" + i, null);
        if (entry.equals(val)) {
            Toast.makeText(this, "歌曲已存在", Toast.LENGTH_SHORT).show();
            return;
        }
    }

    // 添加到 SharedPreferences
    onlinePrefs.edit()
            .putString("online_" + count, entry)
            .putInt("online_count", count + 1)
            .apply();

    // 更新内存列表（关键：添加到 songList 并刷新适配器）
    Song newSong = new Song(displayName, songId, true, true);
    songList.add(newSong);
    if (songListAdapter != null) {
        songListAdapter.updateSongList(songList);
    }

    // 持久化在线歌曲列表（如果你有 saveOnlineSongs 方法，调用它）
    saveOnlineSongs();
}

// 改为静态


// 添加静态 getter

// 添加静态方法用于添加在线歌曲
public static void addOnlineSongStatic(OnlineSong song) {
    String displayName = song.name + " - " + song.artist;
    String songId = String.valueOf(song.songId);
    String entry = displayName + "::" + songId;

    SharedPreferences onlinePrefs = getAppContext().getSharedPreferences("online_songs", MODE_PRIVATE);
    int count = onlinePrefs.getInt("online_count", 0);
    for (int i = 0; i < count; i++) {
        if (entry.equals(onlinePrefs.getString("online_" + i, ""))) {
            return; // 已存在
        }
    }
    onlinePrefs.edit().putString("online_" + count, entry)
              .putInt("online_count", count + 1).apply();

    Song newSong = new Song(displayName, songId, true, true);
    songList.add(newSong);
}

// 获取 Application Context 的静态方法
public static Context getAppContext() {
    return appContext;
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
            list.add(new OnlineSong(name, artist, id));
        }
    } catch (Exception e) {
        e.printStackTrace();
    }
    return list;
}

private void showSearchResultDialog(List<OnlineSong> onlineSongs) {
    // 使用 MaterialAlertDialogBuilder 确保标题、按钮等采用 Material 主题
    MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
    builder.setTitle("搜索结果（点击添加）");

    // 创建一个垂直 LinearLayout 来容纳所有歌曲按钮
    LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(8, 8, 8, 8);

    for (int i = 0; i < onlineSongs.size(); i++) {
        OnlineSong song = onlineSongs.get(i);
        // 使用 MaterialButton 作为列表项，支持长文本省略
        MaterialButton btn = new MaterialButton(this);
        btn.setText(song.name + " - " + song.artist);
        btn.setSingleLine(true);
        btn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        btn.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        btn.setBackgroundColor(Color.TRANSPARENT);
        btn.setTextColor(Color.BLACK);
        btn.setStrokeWidth(0);
        btn.setRippleColor(ColorStateList.valueOf(Color.LTGRAY));
        // 确保按钮宽度填充
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 4, 0, 4);
        btn.setLayoutParams(params);

        final int index = i;   // 用于闭包
        btn.setOnClickListener(v -> {
            OnlineSong selected = onlineSongs.get(index);
            Song newSong = new Song(
                    selected.name + " - " + selected.artist,
                    String.valueOf(selected.songId),
                    true,   // isOnline
                    true    // dummy 参数
            );
            songList.add(newSong);
            if (songListAdapter != null) {
                songListAdapter.updateSongList(songList);
            }
            saveOnlineSongs();
            Toast.makeText(MainActivity.this, "已添加：" + selected.name, Toast.LENGTH_SHORT).show();
        });
        container.addView(btn);
    }

    // 如果搜索结果过多，将容器放入 ScrollView 中
    ScrollView scrollView = new ScrollView(this);
    scrollView.addView(container);
    builder.setView(scrollView);

    builder.setPositiveButton("关闭", null);
    builder.show();
}

// ========== 音频特征提取（供内置歌曲使用） ==========
/**
 * 从本地音频文件提取短时能量特征
 */
private float[] extractFeatureFromFile(String filePath) {
    List<Float> energies = new ArrayList<>();
    try {
        MediaExtractor extractor = new MediaExtractor();
        extractor.setDataSource(filePath);
        int trackIndex = -1;
        for (int i = 0; i < extractor.getTrackCount(); i++) {
            MediaFormat format = extractor.getTrackFormat(i);
            if (format.getString(MediaFormat.KEY_MIME).startsWith("audio/")) {
                trackIndex = i;
                break;
            }
        }
        if (trackIndex < 0) return null;

        extractor.selectTrack(trackIndex);
        MediaFormat format = extractor.getTrackFormat(trackIndex);
        MediaCodec codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
        codec.configure(format, null, null, 0);
        codec.start();

        ByteBuffer[] inputBuffers = codec.getInputBuffers();
        ByteBuffer[] outputBuffers = codec.getOutputBuffers();
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        long totalSamples = 0;
        long maxSamples = FEATURE_SAMPLE_RATE * FEATURE_DURATION_SEC;
        boolean eos = false;

        while (!eos && totalSamples < maxSamples) {
            int inIndex = codec.dequeueInputBuffer(10000);
            if (inIndex >= 0) {
                ByteBuffer buffer = inputBuffers[inIndex];
                int sampleSize = extractor.readSampleData(buffer, 0);
                if (sampleSize < 0) {
                    codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    eos = true;
                } else {
                    codec.queueInputBuffer(inIndex, 0, sampleSize, extractor.getSampleTime(), 0);
                    extractor.advance();
                }
            }

            int outIndex = codec.dequeueOutputBuffer(info, 10000);
            while (outIndex >= 0) {
                if (info.size > 0) {
                    ByteBuffer buffer = outputBuffers[outIndex];
                    ShortBuffer shortBuf = buffer.asShortBuffer();
                    int numSamples = info.size / 2;
                    long samplesToProcess = Math.min(numSamples, maxSamples - totalSamples);
                    float sum = 0;
                    for (int i = 0; i < samplesToProcess; i++) {
                        short sample = shortBuf.get(i);
                        sum += Math.abs(sample) / 32768.0f;
                    }
                    if (samplesToProcess > 0) {
                        energies.add(sum / samplesToProcess);
                    }
                    totalSamples += samplesToProcess;
                }
                codec.releaseOutputBuffer(outIndex, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    eos = true;
                    break;
                }
                outIndex = codec.dequeueOutputBuffer(info, 0);
            }
        }
        codec.stop();
        codec.release();
        extractor.release();

        float[] result = new float[energies.size()];
        for (int i = 0; i < result.length; i++) result[i] = energies.get(i);
        return result;
    } catch (Exception e) {
        e.printStackTrace();
        return null;
    }
}

private void saveFeature(String filePath, float[] feature) {
    if (feature == null) return;
    StringBuilder sb = new StringBuilder();
    for (float v : feature) sb.append(v).append(",");
    SharedPreferences featPrefs = getSharedPreferences("song_features", MODE_PRIVATE);
    featPrefs.edit().putString(filePath, sb.toString()).apply();
}


private void showLyricDialog(String songName, List<LyricLoader.LyricLine> lyrics) {
    // 构建对话框内容
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(16, 16, 16, 16);

    TextView title = new TextView(this);
    title.setText("歌词 - " + songName);
    title.setTextSize(18);
    title.setTypeface(null, Typeface.BOLD);
    title.setPadding(0, 0, 0, 12);
    content.addView(title);

    // 滚动歌词区域
    LinearLayout lyricContainer = new LinearLayout(this);
    lyricContainer.setOrientation(LinearLayout.VERTICAL);
    for (LyricLoader.LyricLine line : lyrics) {
        TextView tvLine = new TextView(this);
        tvLine.setText(line.text);
        tvLine.setTextSize(14);
        tvLine.setTextColor(Color.BLACK);
        tvLine.setPadding(0, 4, 0, 4);
        lyricContainer.addView(tvLine);
    }
    ScrollView scrollView = new ScrollView(this);
    scrollView.addView(lyricContainer);
    content.addView(scrollView);

    // 按钮区域
    LinearLayout buttonLayout = new LinearLayout(this);
    buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
    buttonLayout.setGravity(Gravity.CENTER);
    buttonLayout.setPadding(0, 12, 0, 0);

    Button btnFloat = new Button(this);
    btnFloat.setText("显示悬浮窗歌词");
    btnFloat.setOnClickListener(btn -> {
        // 启动歌词服务并发送广播
        Intent serviceIntent = new Intent(MainActivity.this, LyricService.class);
        startService(serviceIntent);
        Intent lyricIntent = new Intent("ACTION_SHOW_LYRIC");
        lyricIntent.putExtra("song_name", songName);
        lyricIntent.putExtra("singer", "");
        sendBroadcast(lyricIntent);
    });
    buttonLayout.addView(btnFloat);

    Button btnClose = new Button(this);
    btnClose.setText("关闭");
    buttonLayout.addView(btnClose);

    content.addView(buttonLayout);

         androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
             .setView(content)
             .setCancelable(true)
             .create();

    // 设置关闭按钮监听（此时对话框已存在）
    btnClose.setOnClickListener(btn -> dialog.dismiss());

    dialog.show();
}

private byte[] decodeAssetToPcm(String assetFileName) {
    AssetFileDescriptor afd = null;
    MediaExtractor extractor = null;
    MediaCodec codec = null;
    try {
        afd = getAssets().openFd(assetFileName);
        extractor = new MediaExtractor();
        extractor.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());

        int trackIndex = -1;
        for (int i = 0; i < extractor.getTrackCount(); i++) {
            MediaFormat fmt = extractor.getTrackFormat(i);
            if (fmt.getString(MediaFormat.KEY_MIME).startsWith("audio/")) {
                trackIndex = i;
                break;
            }
        }
        if (trackIndex < 0) return null;

        extractor.selectTrack(trackIndex);
        MediaFormat format = extractor.getTrackFormat(trackIndex);
        codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
        codec.configure(format, null, null, 0);
        codec.start();

        ByteArrayOutputStream pcmStream = new ByteArrayOutputStream();
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean eos = false;
        long maxDurationUs = 10_000_000L; // 前 10 秒

        while (!eos) {
            int inIndex = codec.dequeueInputBuffer(10000);
            if (inIndex >= 0) {
                ByteBuffer inBuf = codec.getInputBuffer(inIndex);
                int sampleSize = extractor.readSampleData(inBuf, 0);
                if (sampleSize < 0) {
                    codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    eos = true;
                } else {
                    long pts = extractor.getSampleTime();
                    codec.queueInputBuffer(inIndex, 0, sampleSize, pts, 0);
                }
            }
            int outIndex = codec.dequeueOutputBuffer(info, 10000);
            while (outIndex >= 0) {
                if (info.size > 0 && info.presentationTimeUs < maxDurationUs) {
                    ByteBuffer outBuf = codec.getOutputBuffer(outIndex);
                    byte[] chunk = new byte[info.size];
                    outBuf.get(chunk);
                    pcmStream.write(chunk);
                }
                codec.releaseOutputBuffer(outIndex, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    eos = true;
                    break;
                }
                outIndex = codec.dequeueOutputBuffer(info, 0);
            }
        }
        return pcmStream.toByteArray();
    } catch (Exception e) {
        e.printStackTrace();
        return null;  // 解码失败返回 null，外部跳过
    } finally {
        if (codec != null) { codec.stop(); codec.release(); }
        if (extractor != null) extractor.release();
        if (afd != null) { try { afd.close(); } catch (IOException e) {} }
    }
}

private int dpToPx(int dp) {
    return (int) (dp * getResources().getDisplayMetrics().density);
}

@Override
protected void onResume() {
    super.onResume();

    // 重新加载歌曲（内置 + 自定义）
    initSongList();
    loadAllSongs(); 

    // 防止 currentIndex 超出范围
    if (currentIndex >= songList.size()) {
        currentIndex = 0;
    }
    
    if (songListAdapter != null) songListAdapter.updateData(songList);

    // ★ 用新列表更新适配器
    if (songListAdapter != null) {
        songListAdapter.updateSongList(songList);
        songListAdapter.updateCurrentIndex(currentIndex);
        songListAdapter.updateDarkMode(isDarkMode);
        songListAdapter.updateData(songList);
    }

    updateSongNameDisplay();

    if (mediaPlayer == null || !mediaPlayer.isPlaying()) {
        fabPlay.setImageResource(android.R.drawable.ic_media_play);
    }
}

    private void downloadCurrentSong() {
    Song song = songList.get(currentIndex);
    if (song.isDownloaded()) {
        Toast.makeText(this, "已经下载过了", Toast.LENGTH_SHORT).show();
        return;
    }

    // 检查存储权限
    if (!hasStoragePermission()) {
        requestStoragePermission();
        return;
    }

    // 在线歌曲下载
    if (song.getOnlineSongId() != null) {
        downloadOnlineSong(song);
        return;
    }

    // 内置歌曲下载
    new Thread(() -> {
        try {
            boolean success = copyAssetToStorage(song.getFileName(), song.getName() + ".mp3");
            runOnUiThread(() -> {
                if (success) {
                    song.setDownloaded(true);
                    if (songListAdapter != null) songListAdapter.notifyItemChanged(currentIndex);
                    Toast.makeText(this, "下载完成", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "下载失败", Toast.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
            runOnUiThread(() -> Toast.makeText(this, "下载出错", Toast.LENGTH_SHORT).show());
        }
    }).start();
}

private void downloadOnlineSong(Song song) {
    Toast.makeText(this, "开始下载 " + song.getName(), Toast.LENGTH_SHORT).show();
    new Thread(() -> {
        HttpURLConnection conn = null;
        InputStream is = null;
        FileOutputStream fos = null;
        try {
            String urlStr = "http://music.163.com/song/media/outer/url?id=" + song.getOnlineSongId() + ".mp3";
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(30000);

            int code = conn.getResponseCode();
            if (code != 200) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "下载失败，错误码：" + code, Toast.LENGTH_SHORT).show());
                return;
            }

            String fileName = song.getName().replaceAll("[\\\\/:*?\"<>|]", "_") + ".mp3";
            File dir = new File(Environment.getExternalStorageDirectory(), "内部存储");
            if (!dir.exists()) dir.mkdirs();
            File outFile = new File(dir, fileName);

            is = conn.getInputStream();
            fos = new FileOutputStream(outFile);
            byte[] buf = new byte[4096];
            int len;
            while ((len = is.read(buf)) != -1) {
                fos.write(buf, 0, len);
            }
            fos.flush();

            song.setDownloaded(true);
            song.setCustomFilePath(outFile.getAbsolutePath());
            runOnUiThread(() -> {
                if (songListAdapter != null) songListAdapter.notifyItemChanged(currentIndex);
                Toast.makeText(MainActivity.this, "下载完成：" + song.getName(), Toast.LENGTH_SHORT).show();
            });
        } catch (Exception e) {
            e.printStackTrace();
            String errorMsg = "下载失败: " + song.getName() + " - " + e.toString();
            downloadErrors.add(errorMsg);
            runOnUiThread(() -> Toast.makeText(MainActivity.this, errorMsg, Toast.LENGTH_SHORT).show());
        } finally {
            if (conn != null) conn.disconnect();
            try { if (is != null) is.close(); } catch (IOException e) {}
            try { if (fos != null) fos.close(); } catch (IOException e) {}
        }
    }).start();
} 

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                Toast.makeText(this, "下载需要\"所有文件访问权限\"，请前往设置开启", Toast.LENGTH_LONG).show();
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, MANAGE_STORAGE_REQUEST_CODE);
            }
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    PERMISSION_REQUEST_CODE);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == MANAGE_STORAGE_REQUEST_CODE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
                Toast.makeText(this, "权限已获取，可以下载了", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE &&
                grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "存储权限已获取", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean copyAssetToStorage(String assetFileName, String outputName) {
        try {
            File dir = new File(Environment.getExternalStorageDirectory(), "内部存储");
            if (!dir.exists()) dir.mkdirs();
            File outFile = new File(dir, outputName);
            InputStream in = getAssets().open(assetFileName);
            FileOutputStream out = new FileOutputStream(outFile);
            byte[] buffer = new byte[1024];
            int length;
            while ((length = in.read(buffer)) > 0) {
                out.write(buffer, 0, length);
            }
            out.close();
            in.close();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    @Override
    protected void onDestroy() {
    super.onDestroy();
    releaseMediaPlayer();
    if (floatingReceiver != null) unregisterReceiver(floatingReceiver);
    if (themeReceiver != null) unregisterReceiver(themeReceiver);
    if (selectSongReceiver != null) unregisterReceiver(selectSongReceiver);
    if (featureExecutor != null && !featureExecutor.isShutdown()) {
        featureExecutor.shutdownNow();
    }
}

private void showDownloadErrorDialog() {
    if (downloadErrors.isEmpty()) {
        Toast.makeText(this, "暂无下载错误记录", Toast.LENGTH_SHORT).show();
        return;
    }

    // 构建文本
    StringBuilder sb = new StringBuilder();
    for (String err : downloadErrors) {
        sb.append(err).append("\n\n");
    }

    // 创建可滚动的 TextView
    TextView textView = new TextView(this);
    textView.setText(sb.toString());
    textView.setPadding(16, 16, 16, 16);
    textView.setTextSize(14);
    textView.setHorizontallyScrolling(false);
    ScrollView scrollView = new ScrollView(this);
    scrollView.addView(textView);

    new MaterialAlertDialogBuilder(this)
        .setTitle("下载错误日志")
        .setView(scrollView)
        .setPositiveButton("导出", (dialog, which) -> {
            exportErrorLogToFile(sb.toString());
        })
        .setNegativeButton("关闭", null)
        .show();
}

private void exportErrorLogToFile(String logContent) {
    try {
        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (!dir.exists()) dir.mkdirs();
        File file = new File(dir, "download_error_log_" + System.currentTimeMillis() + ".txt");
        FileOutputStream fos = new FileOutputStream(file);
        fos.write(logContent.getBytes());
        fos.close();
        Toast.makeText(this, "已导出到 " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();
    } catch (Exception e) {
        e.printStackTrace();
        Toast.makeText(this, "导出失败", Toast.LENGTH_SHORT).show();
    }
}

    // ---------- RecyclerView 适配器（使用 View.OnClickListener，无自定义接口）----------
    private class SongListAdapter extends RecyclerView.Adapter<SongListAdapter.ViewHolder> {

        private List<Song> songs;
        private View.OnClickListener listener;

        SongListAdapter(List<Song> songs) {
            this.songs = songs;
        }

        public void setOnItemClickListener(View.OnClickListener listener) {
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_song_selector, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Song song = songs.get(position);
            String displayText = song.getName();
            if (position == currentIndex) {
                displayText = "▶ " + displayText;
            }
            if (song.isDownloaded()) {
                displayText += " (已下载)";
            }
            holder.tvSongItem.setText(displayText);
            holder.itemView.setTag(position);
            holder.itemView.setOnClickListener(listener);
            FontUtils.applyToViewTree(holder.itemView);
        }

        @Override
        public int getItemCount() {
            return songs.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvSongItem;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvSongItem = itemView.findViewById(R.id.tv_song_item);
            }
        }
    }
}