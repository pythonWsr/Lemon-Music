package com.vkbivp;

import android.Manifest;
import android.app.ProgressDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.util.Base64;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.liquidglass.java.miba.LiquidToggle;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SettingsFragment extends Fragment {

	// ---------- 常量 ----------
	private static final int REQUEST_CODE_OVERLAY = 200;
	private static final int REQUEST_CODE_PICK_SONG = 300;
	private static final int REQUEST_WRITE_STORAGE = 401;
	private static final int REQUEST_RECORD_AUDIO = 500;
	private static final int REQUEST_NOTIFICATION_PERMISSION = 600;
	private static final String XOR_KEY = "FodzteKey2024";

	// ---------- 视图 & 状态 ----------
	private SharedPreferences prefs;
	private SharedPreferences onlineSongsPrefs;
	private SharedPreferences deepSeekPrefs;
	private BroadcastReceiver themeReceiver;
	private boolean isDarkMode = false;
	private boolean pendingPlaylistSwitch = false;

	// ---------- 音频格式转换 ----------
	private Uri pendingAudioUri;
	private String pendingTargetFormat = "wav";
	private final ActivityResultLauncher<String> pickAudioLauncher = registerForActivityResult(
			new ActivityResultContracts.GetContent(), this::onPickedAudioUri);

	// ---------- DeepSeek ----------
	private List<ChatMessage> chatMessages = new ArrayList<>();
	private ChatAdapter chatAdapter;
	private AlertDialog chatDialog;
	private String currentApiKey;
	private Button btnSend;
	private Spinner modeSpinner;
	private TextView tvTokenInfo;
	private RecyclerView recyclerChat;
	private static final String DEEPSEEK_PREFS = "deepseek_prefs";
	private static final String KEY_API_KEY = "api_key";
	private static final String KEY_CHAT_HISTORY = "chat_history";
	private static final String KEY_LAST_VERIFY = "last_verify";
	private static final String KEY_SESSIONS = "chat_sessions";
	private static final String KEY_CURRENT_SESSION_ID = "current_session_id";
	private int dailyTokenLimit = 1000;
	private int remainingTokens = 1000;
	private String tokenDate = "";
	private List<ChatSession> chatSessions = new ArrayList<>();
	private ChatSession currentChatSession;

	// ---------- 分类数据 ----------
	private static final Map<String, String[]> CATEGORIES_MAP = new LinkedHashMap<>();
	static {
		CATEGORIES_MAP.put("风格", new String[]{"流行", "摇滚", "民谣", "电子", "舞曲", "说唱", "轻音乐", "爵士", "乡村", "R&B/Soul", "古典", "民族", "英伦", "金属", "朋克", "蓝调", "雷鬼", "世界音乐", "拉丁", "New Age", "古风", "后摇", "Bossa Nova"});
		CATEGORIES_MAP.put("场景", new String[]{"清晨", "夜晚", "学习", "工作", "午休", "下午茶", "地铁", "驾车", "运动", "旅行", "散步", "酒吧"});
		CATEGORIES_MAP.put("情感", new String[]{"怀旧", "清新", "浪漫", "伤感", "治愈", "放松", "孤独", "感动", "兴奋", "快乐", "安静", "思念"});
		CATEGORIES_MAP.put("主题", new String[]{"综艺", "影视原声", "ACG", "儿童", "校园", "游戏", "70后", "80后", "90后", "网络歌曲", "KTV", "经典", "翻唱", "吉他", "钢琴", "器乐", "榜单", "00后"});
	}

	@Nullable @Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
			@Nullable Bundle savedInstanceState) {
		View view = inflater.inflate(R.layout.activity_settings, container, false);

		prefs = requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE);
		onlineSongsPrefs = requireContext().getSharedPreferences("online_songs", Context.MODE_PRIVATE);
		deepSeekPrefs = requireContext().getSharedPreferences(DEEPSEEK_PREFS, Context.MODE_PRIVATE);

		Button btnAbout = view.findViewById(R.id.btn_about);
		Button btnDonate = view.findViewById(R.id.btn_donate);
		Button btnDonorList = view.findViewById(R.id.btn_donor_list);
		Button btnViewBuiltin = view.findViewById(R.id.btn_view_builtin);
		Button btngay = view.findViewById(R.id.btn_gay);
		Button btnmynoisgay = view.findViewById(R.id.btn_mynoisgay);
		Button btndhcfe = view.findViewById(R.id.btn_dhcfe);
		Button btnFxcjd = view.findViewById(R.id.btn_fxcjd);

		Button btnDeepSeek = view.findViewById(R.id.btn_deepseek_test);
		Button btnLiquidGlass = view.findViewById(R.id.btn_liquid_glass);
		Button btnAudioConvert = view.findViewById(R.id.btn_audio_convert);
		Button btnQrGenerator = view.findViewById(R.id.btn_qr_generator);
		Button btnPlaylistMode = view.findViewById(R.id.btn_playlist_mode);
		Button btnVocalSeparation = view.findViewById(R.id.btn_vocal_separation);

		btngay.setOnClickListener(v -> ColorThemeManager.showColorPicker(requireActivity()));

		btnAbout.setOnClickListener(v -> showAboutDialog());
		btnViewBuiltin.setOnClickListener(v -> show开发者Dialog());
		btnDonate.setOnClickListener(v -> showDonateDialog());
		btnDonorList.setOnClickListener(v -> showDonorListDialog());
		btnmynoisgay.setOnClickListener(v -> showGayDialog());
		btndhcfe.setOnClickListener(v -> showImageGalleryDialog());
		btnFxcjd.setOnClickListener(v -> showjxvkitDialog());
		btnDeepSeek.setOnClickListener(v -> showDeepSeekDialog());
		btnLiquidGlass.setOnClickListener(v -> showLiquidGlassManageDialog());
		btnAudioConvert.setOnClickListener(v -> showAudioConvertDialog());
		btnQrGenerator.setOnClickListener(v -> showQrGeneratorDialog());
		btnPlaylistMode.setOnClickListener(v -> showPlaylistModeDialog());
		updatePlaylistModeButton(btnPlaylistMode);
		btnVocalSeparation.setOnClickListener(v -> {
			boolean enabled = !prefs.getBoolean("mdx_vocal_calibration", false);
			prefs.edit().putBoolean("mdx_vocal_calibration", enabled).apply();
			updateVocalSeparationButton(btnVocalSeparation);
			android.widget.Toast.makeText(requireContext(),
					enabled ? "已开启：本地/已下载歌曲播放时会自动做人声分离校准"
							: "已关闭 MDX-Net 人声分离校准",
					android.widget.Toast.LENGTH_LONG).show();
		});
		updateVocalSeparationButton(btnVocalSeparation);

		// ★ 核心修改：根据液态玻璃开关状态决定是否升级按钮
		SharedPreferences liquidPrefs = requireContext().getSharedPreferences("liquid_glass_prefs", Context.MODE_PRIVATE);
		boolean liquidEnabled = liquidPrefs.getBoolean("enabled", true);
		if (liquidEnabled) {
			LiquidUi.upgradeButtons(view);
		}
		applyPageBackground(view);

		return view;
	}

	// ==================== 液态玻璃管理 ====================
	/** 设置页背景色（在“液态玻璃管理”里选，0 = 跟随明暗主题）。 */
	private void applyPageBackground(View view) {
		if (view == null)
			return;
		int color = requireContext()
				.getSharedPreferences("liquid_glass_prefs", Context.MODE_PRIVATE)
				.getInt("settings_bg_color", 0);
		if (color == 0) {
			boolean dark = (getResources().getConfiguration().uiMode
					& android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
			color = dark ? 0xFF121212 : 0xFFF7F9FF;
		}
		view.setBackgroundColor(color);
	}

	private void showLiquidGlassManageDialog() {
		SharedPreferences prefs = requireContext()
				.getSharedPreferences("liquid_glass_prefs", Context.MODE_PRIVATE);

		boolean enabled = prefs.getBoolean("enabled", true);
		int theme = prefs.getInt("theme", 0);
		int accent = prefs.getInt("accent_color", 0);
		float highlight = prefs.getFloat("highlight_strength", 0.0f);
		float glow = prefs.getFloat("glow_strength", 1.0f);

		LinearLayout container = new LinearLayout(requireContext());
		container.setOrientation(LinearLayout.VERTICAL);
		container.setPadding(24, 20, 24, 10);

		LinearLayout switchRow = new LinearLayout(requireContext());
		switchRow.setOrientation(LinearLayout.HORIZONTAL);
		switchRow.setGravity(Gravity.CENTER_VERTICAL);

		TextView tvEnabled = new TextView(requireContext());
		tvEnabled.setText("启用液态玻璃导航栏");
		tvEnabled.setTextSize(16);
		tvEnabled.setLayoutParams(new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

		LiquidToggle swEnabled = new LiquidToggle(requireContext());
		swEnabled.setSelected(enabled, false);
		LiquidUi.applyGlobalStyle(swEnabled);
		swEnabled.setAutoBackdropEnabled(false); // 弹窗滚动时不跟随占位符抖动
		float d = getResources().getDisplayMetrics().density;
		switchRow.addView(tvEnabled);
		switchRow.addView(swEnabled, new LinearLayout.LayoutParams(
				Math.round(64 * d), Math.round(28 * d)));
		container.addView(switchRow);

		TextView tvTheme = new TextView(requireContext());
		tvTheme.setText("主题");
		tvTheme.setTextSize(14);
		tvTheme.setPadding(0, 20, 0, 8);
		container.addView(tvTheme);

		final Spinner spinnerTheme = new Spinner(requireContext());
		String[] themeNames = {"跟随系统", "浅色", "深色"};
		ArrayAdapter<String> themeAdapter = new ArrayAdapter<>(requireContext(),
				android.R.layout.simple_spinner_item, themeNames);
		themeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		spinnerTheme.setAdapter(themeAdapter);
		spinnerTheme.setSelection(theme);
		container.addView(spinnerTheme);

		TextView tvFloatAnim = new TextView(requireContext());
		tvFloatAnim.setText("悬浮窗动画");
		tvFloatAnim.setTextSize(14);
		tvFloatAnim.setPadding(0, 20, 0, 8);
		container.addView(tvFloatAnim);

		final String[] floatAnimNames = {"macOS 精灵动画", "普通模糊动画", "简洁淡入淡出"};
		final int curFloatAnim = prefs.getInt("floating_anim_style", 0);
		final Spinner spinnerFloatAnim = new Spinner(requireContext());
		ArrayAdapter<String> floatAnimAdapter = new ArrayAdapter<>(requireContext(),
				android.R.layout.simple_spinner_item, floatAnimNames);
		floatAnimAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		spinnerFloatAnim.setAdapter(floatAnimAdapter);
		spinnerFloatAnim.setSelection(curFloatAnim >= 0 && curFloatAnim <= 2 ? curFloatAnim : 0);
		container.addView(spinnerFloatAnim);

		TextView tvAccent = new TextView(requireContext());
		tvAccent.setText("强调色");
		tvAccent.setTextSize(14);
		tvAccent.setPadding(0, 20, 0, 8);
		container.addView(tvAccent);

		final int[] accentColors = {0, 0xFF2196F3, 0xFF4CAF50, 0xFFFF9800,
				0xFFE91E63, 0xFF9C27B0, 0xFF00BCD4};
		final String[] accentNames = {"默认", "蓝", "绿", "橙", "粉", "紫", "青"};

		final Spinner spinnerAccent = new Spinner(requireContext());
		ArrayAdapter<String> accentAdapter = new ArrayAdapter<>(requireContext(),
				android.R.layout.simple_spinner_item, accentNames);
		accentAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		spinnerAccent.setAdapter(accentAdapter);
		for (int i = 0; i < accentColors.length; i++) {
			if (accentColors[i] == accent) {
				spinnerAccent.setSelection(i);
				break;
			}
		}
		container.addView(spinnerAccent);

		TextView tvHighlight = new TextView(requireContext());
		tvHighlight.setText("高光强度：" + String.format(Locale.getDefault(), "%.2f", highlight));
		tvHighlight.setTextSize(14);
		tvHighlight.setPadding(0, 20, 0, 8);
		container.addView(tvHighlight);

		final SeekBar sbHighlight = new SeekBar(requireContext());
		sbHighlight.setMax(100);
		sbHighlight.setProgress((int) (highlight * 100));
		sbHighlight.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
			@Override
			public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
				tvHighlight.setText("高光强度：" + String.format(Locale.getDefault(),
						"%.2f", progress / 100f));
			}
			@Override
			public void onStartTrackingTouch(SeekBar seekBar) {
			}
			@Override
			public void onStopTrackingTouch(SeekBar seekBar) {
			}
		});
		container.addView(sbHighlight);

		TextView tvGlow = new TextView(requireContext());
		tvGlow.setText("发光强度：" + String.format(Locale.getDefault(), "%.2f", glow));
		tvGlow.setTextSize(14);
		tvGlow.setPadding(0, 20, 0, 8);
		container.addView(tvGlow);

		final SeekBar sbGlow = new SeekBar(requireContext());
		sbGlow.setMax(200);
		sbGlow.setProgress((int) (glow * 100));
		sbGlow.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
			@Override
			public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
				tvGlow.setText("发光强度：" + String.format(Locale.getDefault(),
						"%.2f", progress / 100f));
			}
			@Override
			public void onStartTrackingTouch(SeekBar seekBar) {
			}
			@Override
			public void onStopTrackingTouch(SeekBar seekBar) {
			}
		});
		container.addView(sbGlow);

		TextView tvBg = new TextView(requireContext());
		tvBg.setText("设置页背景");
		tvBg.setTextSize(14);
		tvBg.setPadding(0, 20, 0, 8);
		container.addView(tvBg);

		final int[] bgColors = {0, 0xFFF7F9FF, 0xFFFFFFFF, 0xFF121212, 0xFF1B2A4A, 0xFF2A1B45};
		final String[] bgNames = {"跟随主题", "浅蓝白", "纯白", "纯黑", "深蓝", "深紫"};
		final int curBg = prefs.getInt("settings_bg_color", 0);
		final Spinner spinnerBg = new Spinner(requireContext());
		ArrayAdapter<String> bgAdapter = new ArrayAdapter<>(requireContext(),
				android.R.layout.simple_spinner_item, bgNames);
		bgAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		spinnerBg.setAdapter(bgAdapter);
		for (int i = 0; i < bgColors.length; i++) {
			if (bgColors[i] == curBg) {
				spinnerBg.setSelection(i);
				break;
			}
		}
		container.addView(spinnerBg);

		TextView tvFloatStyle = new TextView(requireContext());
		tvFloatStyle.setText("悬浮窗样式");
		tvFloatStyle.setTextSize(14);
		tvFloatStyle.setPadding(0, 20, 0, 8);
		container.addView(tvFloatStyle);

		final String[] floatStyleNames = {"经典深色", "液态玻璃"};
		final int curFloatStyle = prefs.getInt("floating_ui_style", 1);
		final Spinner spinnerFloatStyle = new Spinner(requireContext());
		ArrayAdapter<String> floatStyleAdapter = new ArrayAdapter<>(requireContext(),
				android.R.layout.simple_spinner_item, floatStyleNames);
		floatStyleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		spinnerFloatStyle.setAdapter(floatStyleAdapter);
		spinnerFloatStyle.setSelection(curFloatStyle == 0 ? 0 : 1);
		container.addView(spinnerFloatStyle);

		ScrollView scrollView = new ScrollView(requireContext());
		scrollView.addView(container);

		new MaterialAlertDialogBuilder(requireContext())
				.setTitle("液态玻璃管理")
				.setView(scrollView)
				.setPositiveButton("应用", (dialog, which) -> {
					int newTheme = spinnerTheme.getSelectedItemPosition();
					int newAccent = accentColors[spinnerAccent.getSelectedItemPosition()];
					float newHighlight = sbHighlight.getProgress() / 100f;
					float newGlow = sbGlow.getProgress() / 100f;
					boolean newEnabled = swEnabled.isSelected();

					prefs.edit()
							.putBoolean("enabled", newEnabled)
							.putInt("theme", newTheme)
							.putInt("accent_color", newAccent)
							.putFloat("highlight_strength", newHighlight)
							.putFloat("glow_strength", newGlow)
							.putInt("settings_bg_color",
									bgColors[spinnerBg.getSelectedItemPosition()])
							.putInt("floating_ui_style",
									spinnerFloatStyle.getSelectedItemPosition())
							.putInt("floating_anim_style",
									spinnerFloatAnim.getSelectedItemPosition())
							.commit();

					requireContext().sendBroadcast(new Intent("ACTION_UPDATE_LIQUID_GLASS"));
					requireContext().sendBroadcast(new Intent("ACTION_UPDATE_LIQUID_SLIDER"));
					requireContext().sendBroadcast(new Intent("ACTION_UPDATE_FLOATING_STYLE"));
					requireContext().sendBroadcast(new Intent("ACTION_UPDATE_FLOATING_ANIM"));
					if (getView() != null)
						applyPageBackground(getView());

					Toast.makeText(requireContext(), "液态玻璃设置已应用",
							Toast.LENGTH_SHORT).show();

					// ★ 核心修改：重启 Activity 让按钮组件样式立即生效
					requireActivity().recreate();
				})
				.setNegativeButton("取消", null)
				.setNeutralButton("恢复默认", (dialog, which) -> {
					prefs.edit()
							.putBoolean("enabled", true)
							.putInt("theme", 0)
							.putInt("accent_color", 0)
							.putFloat("highlight_strength", 0.0f)
							.putFloat("glow_strength", 1.0f)
							.putInt("floating_ui_style", 1)
							.commit();
					requireContext().sendBroadcast(new Intent("ACTION_UPDATE_LIQUID_GLASS"));
					requireContext().sendBroadcast(new Intent("ACTION_UPDATE_LIQUID_SLIDER"));
					requireContext().sendBroadcast(new Intent("ACTION_UPDATE_FLOATING_STYLE"));
					requireContext().sendBroadcast(new Intent("ACTION_UPDATE_FLOATING_ANIM"));
					Toast.makeText(requireContext(), "已恢复默认",
							Toast.LENGTH_SHORT).show();

					// ★ 核心修改：重启 Activity 让按钮组件样式立即生效
					requireActivity().recreate();
				})
				.show();
	}

	// ==================== 捐赠 ====================
	private void showDonateDialog() {
		MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
		builder.setTitle("感谢支持");
		ImageView imageView = new ImageView(requireContext());
		imageView.setPadding(16, 16, 16, 16);

		try {
			InputStream is = requireContext().getAssets().open("donate.txt");
			BufferedReader reader = new BufferedReader(new InputStreamReader(is));
			StringBuilder sb = new StringBuilder();
			String line;
			while ((line = reader.readLine()) != null)
				sb.append(line);
			reader.close();
			is.close();

			byte[] decodedBytes = Base64.decode(sb.toString(), Base64.DEFAULT);
			Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
			if (bitmap != null)
				imageView.setImageBitmap(bitmap);
			else
				imageView.setImageResource(android.R.drawable.ic_dialog_info);
		} catch (Exception e) {
			e.printStackTrace();
			imageView.setImageResource(android.R.drawable.ic_dialog_info);
			Toast.makeText(requireContext(), "捐赠图片加载失败", Toast.LENGTH_SHORT).show();
		}

		builder.setView(imageView).setPositiveButton("关闭", null).show();
	}

	// ==================== DeepSeek ====================
	private void showDeepSeekDialog() {
		String savedApiKey = getSavedApiKey();

		MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
		builder.setTitle("DeepSeek AI 测试");

		LinearLayout layout = new LinearLayout(requireContext());
		layout.setOrientation(LinearLayout.VERTICAL);
		layout.setPadding(24, 16, 24, 8);

		TextView tvInfo = new TextView(requireContext());
		tvInfo.setText(
				"📌 使用须知：\n" +
						"每日限制1500tokens，单次对话最多35字。\n" +
						"费用扣减:token 消耗量×模型单价,优先从赠送余额扣减。\n");
		tvInfo.setTextSize(13);
		tvInfo.setTextColor(Color.GRAY);
		tvInfo.setPadding(0, 0, 0, 16);
		layout.addView(tvInfo);

		final EditText inputKey = new EditText(requireContext());
		inputKey.setHint("请输入DeepSeek API Key");
		inputKey.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
		if (savedApiKey != null && !savedApiKey.isEmpty())
			inputKey.setText(savedApiKey);
		layout.addView(inputKey);

		builder.setView(layout);
		builder.setPositiveButton("连接", (dialog, which) -> {
			String key = inputKey.getText().toString().trim();
			if (key.isEmpty()) {
				Toast.makeText(requireContext(), "API Key 不能为空", Toast.LENGTH_SHORT).show();
				return;
			}
			testDeepSeekConnection(key);
		});
		builder.setNegativeButton("取消", null);
		builder.show();
	}

	private void testDeepSeekConnection(String apiKey) {
		new Thread(() -> {
			HttpURLConnection conn = null;
			try {
				URL url = new URL("https://api.deepseek.com/v1/models");
				conn = (HttpURLConnection) url.openConnection();
				conn.setRequestMethod("GET");
				conn.setRequestProperty("Authorization", "Bearer " + apiKey);
				conn.setConnectTimeout(10000);
				conn.setReadTimeout(10000);

				int code = conn.getResponseCode();
				if (code == 200) {
					saveApiKey(apiKey);
					if (getActivity() == null)
						return;
					requireActivity().runOnUiThread(() -> {
						Toast.makeText(requireContext(), "连接成功！", Toast.LENGTH_SHORT).show();
						showChatDialog(apiKey);
					});
				} else {
					if (getActivity() == null)
						return;
					requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "连接失败，状态码：" + code, Toast.LENGTH_LONG).show());
				}
			} catch (Exception e) {
				e.printStackTrace();
				if (getActivity() == null)
					return;
				requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "网络异常：" + e.getMessage(), Toast.LENGTH_LONG).show());
			} finally {
				if (conn != null)
					conn.disconnect();
			}
		}).start();
	}

	private void saveApiKey(String apiKey) {
		String encrypted = encryptApiKey(apiKey);
		deepSeekPrefs.edit().putString(KEY_API_KEY, encrypted).apply();
	}

	private String getSavedApiKey() {
		String encrypted = deepSeekPrefs.getString(KEY_API_KEY, null);
		if (encrypted == null)
			return null;
		return decryptApiKey(encrypted);
	}

	private String encryptApiKey(String original) {
		String key = "DeepSeekSave2024";
		byte[] originalBytes = original.getBytes(StandardCharsets.UTF_8);
		byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
		byte[] encrypted = new byte[originalBytes.length];
		for (int i = 0; i < originalBytes.length; i++) {
			encrypted[i] = (byte) (originalBytes[i] ^ keyBytes[i % keyBytes.length]);
		}
		return Base64.encodeToString(encrypted, Base64.NO_WRAP);
	}

	private String decryptApiKey(String encryptedBase64) {
		String key = "DeepSeekSave2024";
		try {
			byte[] encrypted = Base64.decode(encryptedBase64, Base64.NO_WRAP);
			byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
			byte[] original = new byte[encrypted.length];
			for (int i = 0; i < encrypted.length; i++) {
				original[i] = (byte) (encrypted[i] ^ keyBytes[i % keyBytes.length]);
			}
			return new String(original, StandardCharsets.UTF_8);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	private void showChatDialog(String apiKey) {
		this.currentApiKey = apiKey;
		if (deepSeekPrefs == null) {
			deepSeekPrefs = requireContext().getSharedPreferences(DEEPSEEK_PREFS, Context.MODE_PRIVATE);
		}
		initDailyTokens();
		loadChatSessions();

		View dialogView = LayoutInflater.from(requireContext())
				.inflate(R.layout.dialog_deepseek_chat, null);
		final RecyclerView recyclerChat = dialogView.findViewById(R.id.recycler_chat);
		final EditText etMessage = dialogView.findViewById(R.id.et_message);
		ImageButton btnSendLocal = dialogView.findViewById(R.id.btn_send);
		ImageButton btnClose = dialogView.findViewById(R.id.btn_close);
		ImageButton btnSessions = dialogView.findViewById(R.id.btn_sessions);
		modeSpinner = dialogView.findViewById(R.id.spinner_mode);
		tvTokenInfo = dialogView.findViewById(R.id.tv_token_info);

		if (modeSpinner != null) {
			String[] modes = {"为人民服务", "深度思考(flash)", "猪肉免费了", "求求帮帮我", "这次的AI测试没多少钱"};
			ArrayAdapter<String> modeAdapter = new ArrayAdapter<>(requireContext(),
					android.R.layout.simple_spinner_item, modes);
			modeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
			modeSpinner.setAdapter(modeAdapter);
			modeSpinner.setSelection(0);
		}

		updateTokenDisplay();

		chatAdapter = new ChatAdapter(currentChatSession.messages);
		recyclerChat.setLayoutManager(new LinearLayoutManager(requireContext()));
		recyclerChat.setAdapter(chatAdapter);
		if (currentChatSession.messages.size() > 0) {
			recyclerChat.scrollToPosition(currentChatSession.messages.size() - 1);
		}

		if (btnSessions != null) {
			btnSessions.setOnClickListener(v -> showSessionsDialog(recyclerChat, etMessage));
		}

		btnClose.setOnClickListener(v -> {
			saveChatSessions();
			if (chatDialog != null && chatDialog.isShowing())
				chatDialog.dismiss();
		});

		etMessage.addTextChangedListener(new android.text.TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {
			}
			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {
				if (s.length() > 1500) {
					etMessage.setText(s.subSequence(0, 1500));
					etMessage.setSelection(1500);
					Toast.makeText(requireContext(), "已达到最大输入长度", Toast.LENGTH_SHORT).show();
				}
			}
			@Override
			public void afterTextChanged(android.text.Editable s) {
			}
		});

		if (btnSendLocal != null) {
			btnSendLocal.setOnClickListener(v -> {
				String msg = etMessage.getText().toString().trim();
				if (msg.isEmpty())
					return;

				if (remainingTokens <= 0) {
					Toast.makeText(requireContext(), "今日 Token 已用完", Toast.LENGTH_SHORT).show();
					return;
				}
				int estimatedTokens = estimateTokens(msg);
				if (estimatedTokens > remainingTokens) {
					Toast.makeText(requireContext(), "Token 不足，剩余 " + remainingTokens, Toast.LENGTH_SHORT).show();
					return;
				}

				remainingTokens -= estimatedTokens;
				saveRemainingTokens();
				updateTokenDisplay();

				currentChatSession.messages.add(new ChatMessage(msg, true));
				chatAdapter.notifyItemInserted(currentChatSession.messages.size() - 1);
				recyclerChat.smoothScrollToPosition(currentChatSession.messages.size() - 1);
				etMessage.setText("");

				String selectedMode = modeSpinner != null ? modeSpinner.getSelectedItem().toString() : "快速模式";

				new Thread(() -> {
					DeepSeekResponse response = getDeepSeekReply(apiKey, currentChatSession.messages, selectedMode);
					if (getActivity() == null)
						return;
					requireActivity().runOnUiThread(() -> {
						currentChatSession.messages.add(new ChatMessage(response.content, false, response.reasoning));
						chatAdapter.notifyItemInserted(currentChatSession.messages.size() - 1);
						recyclerChat.smoothScrollToPosition(currentChatSession.messages.size() - 1);
						saveChatSessions();
					});
				}).start();
			});
		}

		chatDialog = new AlertDialog.Builder(requireContext())
				.setView(dialogView)
				.setCancelable(true)
				.create();

		chatDialog.setOnDismissListener(dialog -> saveChatSessions());
		chatDialog.show();
		if (chatDialog.getWindow() != null) {
			chatDialog.getWindow().setLayout(
					ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
		}
	}

	private void showSessionsDialog(RecyclerView recyclerChat, EditText etMessage) {
		if (chatSessions == null || chatSessions.isEmpty()) {
			showNewSessionDialog(recyclerChat, etMessage);
			return;
		}

		String[] sessionNames = new String[chatSessions.size()];
		for (int i = 0; i < chatSessions.size(); i++) {
			sessionNames[i] = chatSessions.get(i).name.isEmpty() ? "匿名会话" : chatSessions.get(i).name;
		}

		new AlertDialog.Builder(requireContext())
				.setTitle("切换对话")
				.setItems(sessionNames, (dialog, which) -> {
					currentChatSession = chatSessions.get(which);
					deepSeekPrefs.edit().putString(KEY_CURRENT_SESSION_ID, currentChatSession.id).apply();

					chatAdapter = new ChatAdapter(currentChatSession.messages);
					recyclerChat.setAdapter(chatAdapter);
					if (currentChatSession.messages.size() > 0) {
						recyclerChat.scrollToPosition(currentChatSession.messages.size() - 1);
					}
					etMessage.setText("");
				})
				.setNeutralButton("新建对话", (dialog, which) -> showNewSessionDialog(recyclerChat, etMessage))
				.setNegativeButton("取消", null)
				.show();
	}

	private void showNewSessionDialog(RecyclerView recyclerChat, EditText etMessage) {
		MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
		builder.setTitle("新建对话");

		LinearLayout layout = new LinearLayout(requireContext());
		layout.setOrientation(LinearLayout.VERTICAL);
		layout.setPadding(24, 16, 24, 8);

		final EditText inputName = new EditText(requireContext());
		inputName.setHint("输入对话名称（可留空为匿名）");
		layout.addView(inputName);

		builder.setView(layout);
		builder.setPositiveButton("创建", (dialog, which) -> {
			String name = inputName.getText().toString().trim();
			ChatSession newSession = new ChatSession(generateSessionId(), name, new ArrayList<>());
			chatSessions.add(newSession);
			currentChatSession = newSession;
			deepSeekPrefs.edit().putString(KEY_CURRENT_SESSION_ID, newSession.id).apply();

			chatAdapter = new ChatAdapter(currentChatSession.messages);
			recyclerChat.setAdapter(chatAdapter);
			etMessage.setText("");
			saveChatSessions();
			Toast.makeText(requireContext(), "已创建新对话", Toast.LENGTH_SHORT).show();
		});
		builder.setNegativeButton("取消", null);
		builder.show();
	}

	private void initDailyTokens() {
		try {
			String today = new SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(new Date());
			String savedDate = deepSeekPrefs.getString(KEY_LAST_VERIFY, "");
			if (!today.equals(savedDate)) {
				remainingTokens = dailyTokenLimit;
				deepSeekPrefs.edit().putString(KEY_LAST_VERIFY, today)
						.putInt("remaining_tokens", remainingTokens).apply();
			} else {
				remainingTokens = deepSeekPrefs.getInt("remaining_tokens", dailyTokenLimit);
			}
		} catch (Exception e) {
			remainingTokens = dailyTokenLimit;
		}
	}

	private void updateTokenDisplay() {
		if (tvTokenInfo != null) {
			tvTokenInfo.setText("剩余 Token: " + remainingTokens + " / " + dailyTokenLimit
					+ "（约 " + (remainingTokens / 40) + " 字）");
		}
	}

	private int estimateTokens(String text) {
		if (text == null || text.isEmpty())
			return 0;
		int chineseCount = 0;
		int otherCount = 0;
		for (char c : text.toCharArray()) {
			if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS) {
				chineseCount++;
			} else if (Character.isLetter(c)) {
				otherCount++;
			}
		}
		double total = chineseCount * 0.6 + otherCount * 0.3
				+ (text.length() - chineseCount - otherCount) * 0.5;
		return (int) Math.ceil(total);
	}

	private void saveRemainingTokens() {
		if (deepSeekPrefs != null) {
			deepSeekPrefs.edit().putInt("remaining_tokens", remainingTokens).apply();
		}
	}

	private void saveChatSessions() {
		try {
			JSONArray array = new JSONArray();
			for (ChatSession session : chatSessions) {
				JSONObject sessionObj = new JSONObject();
				sessionObj.put("id", session.id);
				sessionObj.put("name", session.name);
				JSONArray messagesArray = new JSONArray();
				for (ChatMessage msg : session.messages) {
					JSONObject msgObj = new JSONObject();
					msgObj.put("content", msg.content);
					msgObj.put("isUser", msg.isUser);
					msgObj.put("reasoning", msg.reasoning != null ? msg.reasoning : "");
					messagesArray.put(msgObj);
				}
				sessionObj.put("messages", messagesArray);
				array.put(sessionObj);
			}
			deepSeekPrefs.edit().putString(KEY_SESSIONS, array.toString()).apply();
			if (currentChatSession != null) {
				deepSeekPrefs.edit().putString(KEY_CURRENT_SESSION_ID, currentChatSession.id).apply();
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private void loadChatSessions() {
		chatSessions.clear();
		String saved = deepSeekPrefs.getString(KEY_SESSIONS, null);
		if (saved != null && !saved.isEmpty()) {
			try {
				JSONArray array = new JSONArray(saved);
				for (int i = 0; i < array.length(); i++) {
					JSONObject sessionObj = array.getJSONObject(i);
					String id = sessionObj.optString("id", "");
					String name = sessionObj.optString("name", "");
					JSONArray messagesArray = sessionObj.optJSONArray("messages");
					List<ChatMessage> messages = new ArrayList<>();
					if (messagesArray != null) {
						for (int j = 0; j < messagesArray.length(); j++) {
							JSONObject msgObj = messagesArray.getJSONObject(j);
							String content = msgObj.optString("content", "");
							boolean isUser = msgObj.optBoolean("isUser", false);
							String reasoning = msgObj.optString("reasoning", "");
							if (isUser)
								messages.add(new ChatMessage(content, true));
							else
								messages.add(new ChatMessage(content, false, reasoning));
						}
					}
					chatSessions.add(new ChatSession(id, name, messages));
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
		String currentId = deepSeekPrefs.getString(KEY_CURRENT_SESSION_ID, null);
		currentChatSession = null;
		if (currentId != null) {
			for (ChatSession s : chatSessions) {
				if (s.id.equals(currentId)) {
					currentChatSession = s;
					break;
				}
			}
		}
		if (chatSessions.isEmpty()) {
			currentChatSession = new ChatSession(generateSessionId(), "", new ArrayList<>());
			chatSessions.add(currentChatSession);
		} else if (currentChatSession == null) {
			currentChatSession = chatSessions.get(0);
		}
	}

	private String generateSessionId() {
		return java.util.UUID.randomUUID().toString();
	}

	private DeepSeekResponse getDeepSeekReply(String apiKey, List<ChatMessage> history, String mode) {
		HttpURLConnection conn = null;
		try {
			URL url = new URL("https://api.deepseek.com/chat/completions");
			conn = (HttpURLConnection) url.openConnection();
			conn.setRequestMethod("POST");
			conn.setRequestProperty("Content-Type", "application/json");
			conn.setRequestProperty("Authorization", "Bearer " + apiKey);
			conn.setDoOutput(true);
			conn.setConnectTimeout(15000);
			conn.setReadTimeout(15000);

			JSONObject body = new JSONObject();
			body.put("model", "deepseek-chat");
			body.put("stream", false);

			switch (mode) {
				case "深度思考" :
					JSONObject thinking = new JSONObject();
					thinking.put("type", "enabled");
					body.put("thinking", thinking);
					body.put("reasoning_effort", "high");
					break;
				case "专家模式" :
					body.put("reasoning_effort", "max");
					break;
				case "在线求索" :
					body.put("search", true);
					break;
				case "识图模式" :
					body.put("vision", true);
					break;
				default :
					break;
			}

			JSONArray messagesArray = new JSONArray();
			JSONObject systemMsg = new JSONObject();
			systemMsg.put("role", "system");
			systemMsg.put("content", "You are a helpful assistant.");
			messagesArray.put(systemMsg);

			for (ChatMessage msg : history) {
				JSONObject msgObj = new JSONObject();
				if (msg.isUser) {
					msgObj.put("role", "user");
					msgObj.put("content", msg.content);
				} else {
					msgObj.put("role", "assistant");
					msgObj.put("content", msg.content);
				}
				messagesArray.put(msgObj);
			}

			body.put("messages", messagesArray);

			OutputStream os = conn.getOutputStream();
			os.write(body.toString().getBytes("UTF-8"));
			os.close();

			int code = conn.getResponseCode();
			if (code == 200) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
				StringBuilder sb = new StringBuilder();
				String line;
				while ((line = reader.readLine()) != null)
					sb.append(line);
				reader.close();

				JSONObject resp = new JSONObject(sb.toString());
				JSONArray choices = resp.getJSONArray("choices");
				if (choices.length() > 0) {
					JSONObject message = choices.getJSONObject(0).getJSONObject("message");
					String content = message.getString("content");
					String reasoning = message.optString("reasoning_content", "");
					return new DeepSeekResponse(content, reasoning);
				}
			} else {
				BufferedReader errorReader = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
				StringBuilder errorSb = new StringBuilder();
				String errorLine;
				while ((errorLine = errorReader.readLine()) != null)
					errorSb.append(errorLine);
				errorReader.close();
				return new DeepSeekResponse("API错误 " + code + ": " + errorSb.toString(), null);
			}
		} catch (Exception e) {
			e.printStackTrace();
			return new DeepSeekResponse("网络异常: " + e.getMessage(), null);
		} finally {
			if (conn != null)
				conn.disconnect();
		}
		return new DeepSeekResponse("未知错误", null);
	}

	private class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.VH> {
		private List<ChatMessage> messages;

		ChatAdapter(List<ChatMessage> messages) {
			this.messages = (messages != null) ? messages : new ArrayList<>();
		}

		@NonNull @Override
		public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
			View v = LayoutInflater.from(parent.getContext())
					.inflate(R.layout.item_chat_message, parent, false);
			return new VH(v);
		}

		@Override
		public void onBindViewHolder(@NonNull VH holder, int position) {
			if (messages == null || position < 0 || position >= messages.size())
				return;
			ChatMessage msg = messages.get(position);
			if (msg == null)
				return;

			holder.tvMessage.setText(msg.content != null ? msg.content : "");

			if (!msg.isUser && msg.reasoning != null && !msg.reasoning.isEmpty()) {
				holder.tvReasoning.setVisibility(View.VISIBLE);
				holder.tvReasoning.setText(msg.reasoning);
				holder.tvReasoning.setTextColor(Color.GRAY);
				holder.tvReasoning.setMaxLines(2);
				holder.tvReasoning.setOnClickListener(v -> holder.tvReasoning.setMaxLines(
						holder.tvReasoning.getMaxLines() == 2 ? Integer.MAX_VALUE : 2));
			} else {
				holder.tvReasoning.setVisibility(View.GONE);
			}

			if (msg.isUser) {
				holder.tvMessage.setBackgroundResource(R.drawable.bg_message_user);
				holder.tvMessage.setTextColor(Color.WHITE);
				holder.ivAvatar.setVisibility(View.GONE);
				holder.ivAvatar.setImageDrawable(null);

				if (holder.llBubbleContainer != null) {
					ViewGroup.LayoutParams params = holder.llBubbleContainer.getLayoutParams();
					if (params instanceof ConstraintLayout.LayoutParams) {
						ConstraintLayout.LayoutParams clp = (ConstraintLayout.LayoutParams) params;
						clp.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID;
						clp.startToStart = ConstraintLayout.LayoutParams.UNSET;
						clp.startToEnd = ConstraintLayout.LayoutParams.UNSET;
						holder.llBubbleContainer.setLayoutParams(clp);
					}
				}
			} else {
				holder.tvMessage.setBackgroundResource(R.drawable.bg_message_ai);
				holder.tvMessage.setTextColor(Color.WHITE);
				holder.ivAvatar.setVisibility(View.VISIBLE);
				holder.ivAvatar.setImageResource(R.drawable.ic_avatar_ai);

				if (holder.llBubbleContainer != null) {
					ViewGroup.LayoutParams params = holder.llBubbleContainer.getLayoutParams();
					if (params instanceof ConstraintLayout.LayoutParams) {
						ConstraintLayout.LayoutParams clp = (ConstraintLayout.LayoutParams) params;
						clp.startToEnd = R.id.iv_avatar;
						clp.endToEnd = ConstraintLayout.LayoutParams.UNSET;
						clp.startToStart = ConstraintLayout.LayoutParams.UNSET;
						holder.llBubbleContainer.setLayoutParams(clp);
					}
				}
			}

			FontUtils.applyToViewTree(holder.itemView);
		}

		@Override
		public int getItemCount() {
			return (messages != null) ? messages.size() : 0;
		}

		class VH extends RecyclerView.ViewHolder {
			TextView tvMessage;
			TextView tvReasoning;
			ImageView ivAvatar;
			LinearLayout llBubbleContainer;

			VH(View v) {
				super(v);
				tvMessage = v.findViewById(R.id.tv_message);
				tvReasoning = v.findViewById(R.id.tv_reasoning);
				ivAvatar = v.findViewById(R.id.iv_avatar);
				llBubbleContainer = v.findViewById(R.id.ll_bubble_container);
			}
		}
	}

	private static class DeepSeekResponse {
		String content;
		String reasoning;
		DeepSeekResponse(String content, String reasoning) {
			this.content = content;
			this.reasoning = reasoning;
		}
	}

	private static class ChatSession {
		String id;
		String name;
		List<ChatMessage> messages;
		ChatSession(String id, String name, List<ChatMessage> messages) {
			this.id = id;
			this.name = name;
			this.messages = messages;
		}
	}

	private static class ChatMessage {
		String content;
		boolean isUser;
		String reasoning;
		ChatMessage(String content, boolean isUser) {
			this.content = content;
			this.isUser = isUser;
			this.reasoning = null;
		}
		ChatMessage(String content, boolean isUser, String reasoning) {
			this.content = content;
			this.isUser = isUser;
			this.reasoning = reasoning;
		}
	}

	// ==================== 各类对话框 ====================
	private void showAboutDialog() {
		LiquidDialogs.showFull(requireActivity(), "关于应用",
				"柠檬播放器 v1.4.1beta主要设计灵感来源于未重置的Xo播放器，有该软件是谁开发的，是由最早陈希开发，天团里面的人都是最早的时候加入我的开发团队进行开发，后面全部因为一些原因离开，然后后面被ParkerStudio收编为项目,对她进行重置并美化",
				"开放源代码协议", "确定", null,
				() -> startActivity(new Intent(requireContext(), OpenSourceActivity.class)));
	}

	private void showDonorListDialog() {
		String donorList = "感谢你们让我感到美好,真心感谢\n\n神秘的创想鸭～[谢谢你的捐赠,没有你，我的维护没有意义,你是我义父啊，兄弟,谢谢bro,请受我一拜,不透露太多信息,捐赠总共7.8元]\n\n鱿鱼的肾-谢谢您٩(˃̶͈̀௰˂̶͈́)و\n\nAaron-谢谢你٩(˃̶͈̀௰˂̶͈́)و\n\ncures-治愈版-谢谢您٩(˃̶͈̀௰˂̶͈́)و\n\n又新-谢谢你的陪伴和鼓励٩(˃̶͈̀௰˂̶͈́)و\n\n寒寒-谢谢你的陪伴和鼓励٩(˃̶͈̀௰˂̶͈́)و\n\n凡墨沫(凡) -谢谢你的陪伴和鼓励٩(˃̶͈̀௰˂̶͈́)و\n\n可爱的 神秘人 -谢谢你的陪伴和鼓励٩(˃̶͈̀௰˂̶͈́)و\n\n真心感谢这些捐赠者的陪伴和鼓励和激励,我会越做越好的，哥们们,我说句实话，捐不捐赠都一样，反正能给应用带来热度就行了";
		LiquidDialogs.alert(requireActivity(), "捐赠名单", donorList);
	}

	// ==================== 歌单模式（API 听歌 / 网易云账号听歌） ====================

	private void updatePlaylistModeButton(Button button) {
		if (button == null || !isAdded()) return;
		if (PlaylistMode.isNetease(requireContext())) {
			String name = PlaylistMode.getPlaylistName(requireContext());
			button.setText("歌单模式：网易云账号听歌" + (name.isEmpty() ? "" : "（" + name + "）"));
		} else {
			button.setText("歌单模式：API 听歌（默认）");
		}
	}

	private void updateVocalSeparationButton(Button button) {
		if (button == null) return;
		boolean enabled = prefs != null && prefs.getBoolean("mdx_vocal_calibration", false);
		button.setText("MDX-Net 人声分离校准：" + (enabled ? "开启" : "关闭"));
	}

	private void showPlaylistModeDialog() {
		final Context ctx = requireContext();
		final boolean netease = PlaylistMode.isNetease(ctx);
		final boolean logged = NeteaseAccountManager.isLoggedIn(ctx);
		final String playlistName = PlaylistMode.getPlaylistName(ctx);

		String status;
		if (netease) {
			status = "当前：网易云账号听歌" + (playlistName.isEmpty() ? "（尚未选择歌单）" : "（" + playlistName + "）");
			if (!logged) status += "\n登录状态已失效，请重新登录网易云账号";
		} else {
			status = "当前：API 听歌（使用已添加的在线歌曲）";
		}

		List<String> items = new ArrayList<>();
		items.add("API 听歌（默认）");
		items.add("网易云账号听歌（使用我的网易云歌单）");
		items.add(logged ? "更换网易云账号 / 使用 Cookie 登录" : "登录网易云账号");
		if (logged) {
			items.add("选择网易云歌单" + (playlistName.isEmpty() ? "" : "（当前：" + playlistName + "）"));
			items.add("退出网易云账号");
		}

		String[] arr = items.toArray(new String[0]);
		AlertDialog dialog = new MaterialAlertDialogBuilder(ctx)
				.setTitle("歌单模式")
				.setMessage(status)
				.setItems(arr, (d, which) -> {
					if (which == 0) {
						PlaylistMode.setMode(ctx, PlaylistMode.MODE_API);
						PlaylistMode.notifyChanged(ctx);
						Toast.makeText(ctx, "已切换为 API 听歌模式", Toast.LENGTH_SHORT).show();
					} else if (which == 1) {
						if (!NeteaseAccountManager.isLoggedIn(ctx)) {
							Toast.makeText(ctx, "请先登录网易云账号", Toast.LENGTH_SHORT).show();
							showNeteaseLoginDialog(true);
							} else if (PlaylistMode.getNeteaseSongs(ctx).isEmpty()) {
							showNeteasePlaylistPickerDialog();
						} else {
							PlaylistMode.setMode(ctx, PlaylistMode.MODE_NETEASE);
							PlaylistMode.notifyChanged(ctx);
							Toast.makeText(ctx, "已切换为网易云账号听歌模式", Toast.LENGTH_SHORT).show();
						}
					} else if (which == 2) {
						showNeteaseLoginDialog(false);
					} else if (which == 3) {
						showNeteasePlaylistPickerDialog();
					} else if (which == 4) {
						confirmLogoutNetease();
					}
				})
				.setNegativeButton("取消", null)
				.show();
		FontUtils.applyDialog(dialog);
	}

	private void confirmLogoutNetease() {
		LiquidDialogs.confirm(requireActivity(), "退出网易云账号",
				"退出后将回到 API 听歌模式，并清空资料库的歌单缓存，确定退出吗？",
				"取消", "退出", () -> {
					NeteaseAccountManager.logout(requireContext());
					PlaylistMode.clearNeteasePlaylist(requireContext());
					PlaylistMode.setMode(requireContext(), PlaylistMode.MODE_API);
					PlaylistMode.notifyChanged(requireContext());
					Toast.makeText(requireContext(), "已退出网易云账号", Toast.LENGTH_SHORT).show();
				});
	}

	private void showNeteaseLoginDialog(boolean switchAfterLogin) {
		final Context ctx = requireContext();
		pendingPlaylistSwitch = switchAfterLogin;

		LinearLayout box = new LinearLayout(ctx);
		box.setOrientation(LinearLayout.VERTICAL);
		box.setPadding(dpToPx(20), dpToPx(8), dpToPx(20), dpToPx(4));

		TextView tips = new TextView(ctx);
		tips.setText("使用网易云账号登录后，可以用账号权限播放歌单歌曲（含部分 VIP 歌曲）。也可以点“Cookie 登录”直接粘贴浏览器里的 Cookie。");
		tips.setTextSize(13);
		tips.setPadding(0, 0, 0, dpToPx(8));
		box.addView(tips);

		final EditText etAccount = new EditText(ctx);
		etAccount.setHint("手机号 / 邮箱 / 用户名");
		etAccount.setSingleLine(true);
		box.addView(etAccount);

		final EditText etPassword = new EditText(ctx);
		etPassword.setHint("密码");
		etPassword.setSingleLine(true);
		etPassword.setInputType(android.text.InputType.TYPE_CLASS_TEXT
				| android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
		box.addView(etPassword);

		final CheckBox cbPhone = new CheckBox(ctx);
		cbPhone.setText("使用手机号登录");
		cbPhone.setChecked(true);
		box.addView(cbPhone);

		AlertDialog dialog = new MaterialAlertDialogBuilder(ctx)
				.setTitle("登录网易云账号")
				.setView(box)
				.setPositiveButton("登录", null)
				.setNeutralButton("Cookie 登录", (d, w) -> showNeteaseCookieDialog())
				.setNegativeButton("取消", null)
				.create();
		dialog.setOnShowListener(d -> {
			dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
				String account = etAccount.getText().toString().trim();
				String password = etPassword.getText().toString();
				if (account.isEmpty() || password.isEmpty()) {
					Toast.makeText(ctx, "请输入账号和密码", Toast.LENGTH_SHORT).show();
					return;
				}
				dialog.dismiss();
				doNeteasePasswordLogin(account, password, cbPhone.isChecked());
			});
		});
		dialog.show();
		FontUtils.applyDialog(dialog);
	}

	private void showNeteaseCookieDialog() {
		final Context ctx = requireContext();
		LinearLayout box = new LinearLayout(ctx);
		box.setOrientation(LinearLayout.VERTICAL);
		box.setPadding(dpToPx(20), dpToPx(8), dpToPx(20), dpToPx(4));

		TextView tips = new TextView(ctx);
		tips.setText("在网易云网页版登录后，从浏览器开发者工具复制 Cookie（需包含 MUSIC_U），粘贴到下面：");
		tips.setTextSize(13);
		tips.setPadding(0, 0, 0, dpToPx(8));
		box.addView(tips);

		final EditText etCookie = new EditText(ctx);
		etCookie.setHint("MUSIC_U=...; __csrf=...");
		etCookie.setMinLines(3);
		etCookie.setGravity(Gravity.TOP | Gravity.START);
		etCookie.setTextSize(12);
		box.addView(etCookie);

		AlertDialog dialog = new MaterialAlertDialogBuilder(ctx)
				.setTitle("Cookie 登录网易云")
				.setView(box)
				.setPositiveButton("登录", null)
				.setNegativeButton("取消", null)
				.create();
		dialog.setOnShowListener(d -> {
			dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
				String cookie = etCookie.getText().toString().trim();
				if (cookie.isEmpty()) {
					Toast.makeText(ctx, "请粘贴 Cookie", Toast.LENGTH_SHORT).show();
					return;
				}
				dialog.dismiss();
				doNeteaseCookieLogin(cookie);
			});
		});
		dialog.show();
		FontUtils.applyDialog(dialog);
	}

	private void doNeteasePasswordLogin(final String account, final String password, final boolean cellphone) {
		final Context appCtx = requireContext().getApplicationContext();
		final ProgressDialog progress = new ProgressDialog(requireContext());
		progress.setMessage("正在登录网易云账号…");
		progress.setCancelable(false);
		progress.show();
		new Thread(() -> {
			final NeteaseAccountManager.LoginResult result =
					NeteaseAccountManager.loginByPassword(appCtx, account, password, cellphone);
			new Handler(Looper.getMainLooper()).post(() -> {
				progress.dismiss();
				if (!isAdded()) return;
				if (result.success) {
					Toast.makeText(requireContext(), "登录成功：" + result.nickname, Toast.LENGTH_SHORT).show();
					if (pendingPlaylistSwitch || PlaylistMode.isNetease(requireContext())) {
						showNeteasePlaylistPickerDialog();
					}
				} else {
					LiquidDialogs.alert(requireActivity(), "登录失败", result.message);
				}
			});
		}).start();
	}

	private void doNeteaseCookieLogin(final String cookie) {
		final Context appCtx = requireContext().getApplicationContext();
		final ProgressDialog progress = new ProgressDialog(requireContext());
		progress.setMessage("正在校验 Cookie…");
		progress.setCancelable(false);
		progress.show();
		new Thread(() -> {
			final NeteaseAccountManager.LoginResult result =
					NeteaseAccountManager.loginByCookie(appCtx, cookie);
			new Handler(Looper.getMainLooper()).post(() -> {
				progress.dismiss();
				if (!isAdded()) return;
				if (result.success) {
					Toast.makeText(requireContext(), "登录成功：" + result.nickname, Toast.LENGTH_SHORT).show();
					if (pendingPlaylistSwitch || PlaylistMode.isNetease(requireContext())) {
						showNeteasePlaylistPickerDialog();
					}
				} else {
					LiquidDialogs.alert(requireActivity(), "Cookie 登录失败", result.message);
				}
			});
		}).start();
	}

	private void showNeteasePlaylistPickerDialog() {
		pendingPlaylistSwitch = false;
		final Context ctx = requireContext();
		final ProgressDialog progress = new ProgressDialog(ctx);
		progress.setMessage("正在获取网易云歌单…");
		progress.setCancelable(false);
		progress.show();
		new Thread(() -> {
			try {
				final List<NeteaseAccountManager.Playlist> playlists =
						NeteaseAccountManager.fetchPlaylists(ctx.getApplicationContext());
				new Handler(Looper.getMainLooper()).post(() -> {
					progress.dismiss();
					if (!isAdded()) return;
					if (playlists.isEmpty()) {
						LiquidDialogs.alert(requireActivity(), "没有找到歌单",
								"该账号下没有可用的歌单，请先在网易云创建或收藏歌单。");
						return;
					}
					String[] names = new String[playlists.size()];
					for (int i = 0; i < playlists.size(); i++) {
						names[i] = playlists.get(i).name + "（" + playlists.get(i).trackCount + " 首）";
					}
					AlertDialog dialog = new MaterialAlertDialogBuilder(ctx)
							.setTitle("选择网易云歌单")
							.setItems(names, (d, which) ->
									syncNeteasePlaylist(playlists.get(which)))
							.setNegativeButton("取消", null)
							.show();
					FontUtils.applyDialog(dialog);
				});
			} catch (Exception e) {
				final String msg = e.getMessage();
				new Handler(Looper.getMainLooper()).post(() -> {
					progress.dismiss();
					if (!isAdded()) return;
					LiquidDialogs.alert(requireActivity(), "获取歌单失败",
							"请检查网络或重新登录网易云账号。\n" + (msg == null ? "" : msg));
				});
			}
		}).start();
	}

	private void syncNeteasePlaylist(final NeteaseAccountManager.Playlist playlist) {
		final Context ctx = requireContext();
		final ProgressDialog progress = new ProgressDialog(ctx);
		progress.setMessage("正在同步歌单歌曲…");
		progress.setCancelable(false);
		progress.show();
		new Thread(() -> {
			try {
				final List<NeteaseAccountManager.Track> tracks =
						NeteaseAccountManager.fetchPlaylistTracks(ctx.getApplicationContext(), playlist.id);
				PlaylistMode.saveNeteasePlaylist(ctx.getApplicationContext(), playlist.id,
						playlist.name, tracks);
				new Handler(Looper.getMainLooper()).post(() -> {
					progress.dismiss();
					if (!isAdded()) return;
					if (tracks.isEmpty()) {
						LiquidDialogs.alert(requireActivity(), "歌单为空", "该歌单没有可播放的歌曲。");
						return;
					}
					PlaylistMode.setMode(requireContext(), PlaylistMode.MODE_NETEASE);
					PlaylistMode.notifyChanged(requireContext());
					Toast.makeText(requireContext(),
							"已启用网易云账号听歌：" + playlist.name + "（" + tracks.size() + " 首）",
							Toast.LENGTH_SHORT).show();
				});
			} catch (Exception e) {
				final String msg = e.getMessage();
				new Handler(Looper.getMainLooper()).post(() -> {
					progress.dismiss();
					if (!isAdded()) return;
					LiquidDialogs.alert(requireActivity(), "同步歌单失败",
							"请检查网络后重试。\n" + (msg == null ? "" : msg));
				});
			}
		}).start();
	}

	private GradientDrawable createColorCircle(int color) {
		GradientDrawable drawable = new GradientDrawable();
		drawable.setShape(GradientDrawable.OVAL);
		drawable.setColor(color);
		return drawable;
	}

	private void showImageGalleryDialog() {
		String[] imageNames = {
				"img1", "img2", "img3", "img4", "img5",
				"img6", "img7", "img8", "img9", "img10",
				"img11", "img12", "img13", "img14", "img15",
				"img16", "img17", "img18", "img19", "img20",
				"img21", "img22", "img23", "img24", "img25",
				"img26", "img27", "img28", "img29", "img30",
				"img31"
		};

		ProgressDialog loadingDialog = new ProgressDialog(requireContext());
		loadingDialog.setMessage("正在加载...");
		loadingDialog.setCancelable(false);
		loadingDialog.show();

		new Thread(() -> {
			List<Bitmap> bitmaps = new ArrayList<>();
			for (String name : imageNames) {
				try {
					Bitmap bmp = decryptImageFromAssets(name + ".txt");
					if (bmp != null)
						bitmaps.add(bmp);
					else {
						bitmaps.add(null);
						Log.e("ImageGallery", "Failed to decrypt: " + name);
					}
				} catch (Exception e) {
					Log.e("ImageGallery", "Exception for " + name, e);
					bitmaps.add(null);
				}
			}

			if (getActivity() == null)
				return;
			requireActivity().runOnUiThread(() -> {
				loadingDialog.dismiss();
				if (bitmaps.isEmpty()) {
					Toast.makeText(requireContext(), "没有可显示的图片", Toast.LENGTH_SHORT).show();
					return;
				}

				LinearLayout container = new LinearLayout(requireContext());
				container.setOrientation(LinearLayout.VERTICAL);
				container.setPadding(8, 8, 8, 8);

				TextView title = new TextView(requireContext());
				title.setText("如有走丢，孩童已找到，请联系");
				title.setTextSize(20);
				title.setTypeface(null, Typeface.BOLD);
				title.setTextColor(ThemeUtils.color(requireContext(), R.color.on_surface));
				title.setGravity(Gravity.CENTER);
				title.setPadding(0, 0, 0, 16);
				container.addView(title);

				for (int i = 0; i < bitmaps.size(); i++) {
					Bitmap bmp = bitmaps.get(i);
					ImageView imageView = new ImageView(requireContext());
					if (bmp != null)
						imageView.setImageBitmap(bmp);
					else {
						imageView.setImageResource(android.R.drawable.ic_menu_report_image);
						imageView.setTag("failed");
					}
					imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
					imageView.setAdjustViewBounds(true);

					LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
							ViewGroup.LayoutParams.MATCH_PARENT,
							ViewGroup.LayoutParams.WRAP_CONTENT);
					params.setMargins(0, 8, 0, 8);
					imageView.setLayoutParams(params);

					final int index = i;
					imageView.setOnClickListener(v -> {
						if (bitmaps.get(index) != null)
							showFullImage(bitmaps.get(index));
						else
							Toast.makeText(requireContext(), "该图片加载失败", Toast.LENGTH_SHORT).show();
					});

					container.addView(imageView);
				}

				ScrollView scrollView = new ScrollView(requireContext());
				scrollView.addView(container);

				new MaterialAlertDialogBuilder(requireContext())
						.setView(scrollView)
						.setPositiveButton("关闭", null)
						.show();
			});
		}).start();
	}

	private void showFullImage(Bitmap bitmap) {
		if (bitmap == null)
			return;

		ImageView fullImage = new ImageView(requireContext());
		fullImage.setImageBitmap(bitmap);
		fullImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
		fullImage.setAdjustViewBounds(true);
		fullImage.setMinimumHeight(1500);
		fullImage.setLayoutParams(new ViewGroup.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT));

		ScrollView scrollView = new ScrollView(requireContext());
		scrollView.addView(fullImage);

		new MaterialAlertDialogBuilder(requireContext())
				.setView(scrollView)
				.setPositiveButton("关闭", null)
				.show();
	}

	private Bitmap decryptImageFromAssets(String fileName) {
		try {
			InputStream is = requireContext().getAssets().open(fileName);
			BufferedReader reader = new BufferedReader(new InputStreamReader(is));
			StringBuilder rawBuilder = new StringBuilder();
			String line;
			int lineCount = 0;
			while ((line = reader.readLine()) != null) {
				lineCount++;
				if (lineCount <= 2)
					continue;
				rawBuilder.append(line);
			}
			reader.close();
			is.close();

			String raw = rawBuilder.toString();
			StringBuilder hexBuilder = new StringBuilder();
			for (char c : raw.toCharArray()) {
				if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')) {
					hexBuilder.append(c);
				}
			}
			String hexStr = hexBuilder.toString();
			if (hexStr.isEmpty()) {
				Log.e("Decrypt", "No hex data found in " + fileName);
				return null;
			}

			byte[] encryptedBytes = hexStringToByteArray(hexStr);
			if (encryptedBytes == null || encryptedBytes.length == 0) {
				Log.e("Decrypt", "Invalid hex for " + fileName);
				return null;
			}

			byte[] keyBytes = XOR_KEY.getBytes();
			byte[] decrypted = new byte[encryptedBytes.length];
			for (int i = 0; i < encryptedBytes.length; i++) {
				decrypted[i] = (byte) (encryptedBytes[i] ^ keyBytes[i % keyBytes.length]);
			}

			Bitmap bitmap = BitmapFactory.decodeByteArray(decrypted, 0, decrypted.length);
			if (bitmap == null)
				Log.e("Decrypt", "BitmapFactory returned null for " + fileName);
			return bitmap;
		} catch (Exception e) {
			Log.e("Decrypt", "Error decrypting " + fileName, e);
			return null;
		}
	}

	private byte[] hexStringToByteArray(String s) {
		int len = s.length();
		if (len % 2 != 0) {
			s = s + "0";
			len++;
		}
		byte[] data = new byte[len / 2];
		try {
			for (int i = 0; i < len; i += 2) {
				data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
						+ Character.digit(s.charAt(i + 1), 16));
			}
		} catch (Exception e) {
			Log.e("Hex", "Error converting hex string", e);
			return null;
		}
		return data;
	}

	private void showGayDialog() {
		String donorList = "v1.0.0-7月25号-26号\n\n更新可变换文字-按钮颜色,目前，这套功能还有点问题\n还有下载对话框中的查看下载报错按钮,并且支持导出为文本txtฅ՞•ﻌ•՞ฅ\n还有设置里面添加了删除在线歌曲和自定义歌曲的按钮\n\nv1.0.1-7月26号下午:14:00-16:00\n\n更新设置中添加更新日志ღ(✞╹◡╹✞)ற,给添加下载报错原因的按钮的图标,接入了歌曲热度榜(热歌榜)APi,热度榜加载过久是正常的，因为还要获取网址的歌曲名字和歌手文本\n添加了酷狗搜索,还添加了酷狗歌手不过没有办法使用\n\n1.0.2-7月26号-晚上23:33\n\n稍微修改了更新日志,加入了分类歌曲推荐和原创榜和新歌榜和飙升榜,修复无法使用酷狗歌手\n\n1.0.3-8月1号下午18:19\n\n更新了悬浮窗大小控制，不过属于内测阶段,功能还不稳定,并且添加了悬浮窗布局的歌曲，对照播放页面的歌曲,预计在下版本更新更好的ui\n\n1.0.3 pre 1-8月3号早上6点:43\n\n将设置中的酷狗音乐搜索移到了主页面，搜索对话框可以自选网易云和酷狗,目前只是一个小版本,将应用图标进行了更新，增大了一些安装包体积,添加了导入，导出歌曲列表数据\n\n1.0.4 8月7号早上5:50\n\n为了节省内存，将图片资源都进行了加密处理,音频和捐赠图片也进行了Base64加密处理，不过,走失儿童图片进行XOR和16进制和哈希MP5处理,不过都能正常显示了,给悬浮窗添加设置功能，可以设置圆圈大小和颜色和形状和悬浮球主题和检测更新,今天过的很好，没有不开心的事情，还有剩下的一大半天吧，很感谢你们的一直支持\n\n1.1.0~08-20 05:19:33\n\n更新AI(DeepSeek)功能目前需要自己填入自己的key,全新UI,目前还存在一些问题，比如歌曲速度调整，没有做新增专辑,图片下载和歌词文件下载,球球给我git HUB的开源代码，点个star吧,如果出现很多的问题，及时反馈开发者,还有新增长按应用页面的快捷方式\n\n1.1.1~08-23 14:23:56\n\n孩子们，你们觉得我更新了什么，自己去猜吧，我不知道孩子\n\n09-27 05:54:51-1.2.0\n\n更改模式是安装包体积缩小，同样的带来了一些问题，进行了大量的修复，然后更新了液态玻璃的导航栏，只支持安卓14至安卓17,感谢你们的使用，没有你们，我们怎么进行维护,最近生活过的不好,谢谢你们,感谢群里面的高冷乐子，再见\n\n1.3.0-2026-10-01 12:45:31 更新了以下内容[添加对收藏功能的正是实装添加删除歌曲时添加按照排列和收藏来删除或者搜索要删除的歌曲\n添加一个按钮，可以用来排序歌曲和搜索歌曲和收藏歌曲等\n添加全部歌词按钮(可以自动跳转到相应歌词和复制所有歌词)\n添加离开播放页面后，也可以进行播放，但是点击下一首歌曲时，停止上一首的播放\n添加歌曲倍速(0.5x-2.0x)\n将设置的activity类改为Fragment(使导航栏滑到设置的tab时不会跳转，导致液态玻璃效果很差)\n添加关于开发者中的(头像)\n修复一些bug,更新公告,和缅怀革命先烈们],MONTAGEM ONE MORE GAME,最近过的并不好，谢谢你们的支持，谢谢谢,再见了\n\n1.4.0版本-2026-11-10 晚上22:05 将设置液态玻璃化,还有播放页面的播放器设置的那个开关换成液态玻璃的添加3d歌词，目前处于测试,还有歌词高亮，目前有点问题需要搞,就这些了,然后更加完善了一些东西，拜拜,最近过的不好，谢谢了";
		LiquidDialogs.alert(requireActivity(), "18码的更新", donorList);
	}

	private void showjxvkitDialog() {
		String donorList = "1945年8月15日，日本军国主义宣布无条件投降，这是四万万先烈用血换来的胜利，我们应当铭记历史，追忆先烈，向抗击日本侵略者的先烈们致敬!希望使用这个软件的用户们能对他们献上一朵电子鲜花吧，还有今年是日本投降81周年。还有最近几天[11月7日]最后一位开国将军离世了，能给她送上一朵电子鲜花吗？还有近期网络上明星因为一点破事就上新闻，我只能说英雄目前无人问，戏子破事天下知，希望能给他们送上一朵电子鲜花吧，不是因为情怀热度，添加这段文本是因为对这些革命英雄表示最高的意义，希望你们能不要骂开发者，还有今年是毛泽东逝世50周年，希望也能对他们送上一些电子鲜花吧，表示最高的敬意，同志们，希望会有人用我们软件吧";
		LiquidDialogs.alert(requireActivity(), "永远缅怀革命先烈", donorList);
	}

	private void show开发者Dialog() {
		String[][] developers = {
				{"youtou.png", "鱿鱼的肾", "测试人员和捐赠人员"},
				{"aaron.png", "Aaron", "捐赠人员"},
				{"zone.png", "晨曦瑶", "测试人员和问题指出"},
				{"zteopf.png", "ParkerStudio-陈希", "主要维护人员和测试人员和开发者"},
				{"youxin.png", "又新", "测试人员和技术指导和应用图标设计"},
				{"op.png", "底层OP-QQ:斑", "API贡献"},
				{"cures.png", "cures治愈", "捐赠人员"},
				{"hanhan.png", "Parker", "协助开发 ٩(˃̶͈̀௰˂̶͈́)و"},
				{"fanzi.png", "星辰云工作室-宸逸leoj喵～", "反馈问题和测试٩(˃̶͈̀௰˂̶͈́)و"},
				{"lion.png", "可爱的纳棂", "提供服务器支持和测试人员和技术指导，谢谢你的帮助，非常谢谢 ٩(˃̶͈̀௰˂̶͈́)"},
				{"mystery.png", "ParkerStudio-1", "协助开发 ٩(˃̶͈̀௰˂̶͈́)"}
		};

		LinearLayout container = new LinearLayout(requireContext());
		container.setOrientation(LinearLayout.VERTICAL);
		container.setPadding(dpToPx(20), dpToPx(12), dpToPx(20), dpToPx(12));

		for (int i = 0; i < developers.length; i++) {
			final String avatarFile = developers[i][0];
			final String name = developers[i][1];
			final String desc = developers[i][2];

			LinearLayout row = new LinearLayout(requireContext());
			row.setOrientation(LinearLayout.HORIZONTAL);
			row.setGravity(Gravity.CENTER_VERTICAL);
			row.setPadding(0, dpToPx(12), 0, dpToPx(12));

			ImageView avatar = new ImageView(requireContext());
			int avatarSize = dpToPx(52);
			LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(avatarSize, avatarSize);
			avatar.setLayoutParams(avatarLp);
			avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
			avatar.setImageResource(android.R.drawable.sym_def_app_icon);
			try {
				InputStream is = requireContext().getAssets().open("avatars/" + avatarFile);
				Bitmap bmp = BitmapFactory.decodeStream(is);
				is.close();
				if (bmp != null) {
					avatar.setImageBitmap(bmp);
				}
			} catch (Exception e) {
				Log.w("DeveloperDialog", "头像加载失败: " + avatarFile, e);
			}
			row.addView(avatar);

			LinearLayout textCol = new LinearLayout(requireContext());
			textCol.setOrientation(LinearLayout.VERTICAL);
			LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
					0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
			textLp.leftMargin = dpToPx(14);
			textCol.setLayoutParams(textLp);

			TextView tvName = new TextView(requireContext());
			tvName.setText(name);
			tvName.setTextSize(15);
			tvName.setTextColor(Color.parseColor("#222222"));
			tvName.setTypeface(null, Typeface.BOLD);
			textCol.addView(tvName);

			TextView tvDesc = new TextView(requireContext());
			tvDesc.setText(desc);
			tvDesc.setTextSize(12);
			tvDesc.setTextColor(Color.parseColor("#888888"));
			tvDesc.setPadding(0, dpToPx(3), 0, 0);
			textCol.addView(tvDesc);

			row.addView(textCol);
			container.addView(row);

			if (i < developers.length - 1) {
				View divider = new View(requireContext());
				LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
						ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1));
				divLp.leftMargin = dpToPx(66);
				divider.setLayoutParams(divLp);
				divider.setBackgroundColor(Color.parseColor("#22000000"));
				container.addView(divider);
			}
		}

		ScrollView scrollView = new ScrollView(requireContext());
		scrollView.addView(container);

		new MaterialAlertDialogBuilder(requireContext())
				.setTitle("很感谢这些开发者")
				.setView(scrollView)
				.setPositiveButton("关闭", null)
				.show();
	}

	private int dpToPx(int dp) {
		return (int) TypedValue.applyDimension(
				TypedValue.COMPLEX_UNIT_DIP, dp,
				getResources().getDisplayMetrics());
	}

	// ==================== 音频格式转换 ====================
	private Spinner audioFormatSpinner;
	private TextView audioFileLabel;
	private AlertDialog audioDialog;

	private void showAudioConvertDialog() {
		LinearLayout container = new LinearLayout(requireContext());
		container.setOrientation(LinearLayout.VERTICAL);
		container.setPadding(24, 20, 24, 16);

		TextView desc = new TextView(requireContext());
		desc.setText("选择本地音频文件，转换为目标格式。输出保存在应用音乐目录。");
		desc.setTextSize(13);
		desc.setTextColor(Color.GRAY);
		desc.setPadding(0, 0, 0, 14);
		container.addView(desc);

		TextView tvFormat = new TextView(requireContext());
		tvFormat.setText("目标格式");
		tvFormat.setTextSize(14);
		container.addView(tvFormat);

		audioFormatSpinner = new Spinner(requireContext());
		String[] formats = {"WAV (无损 PCM)", "AAC / M4A (有损压缩)"};
		ArrayAdapter<String> fmtAdapter = new ArrayAdapter<>(requireContext(),
				android.R.layout.simple_spinner_item, formats);
		fmtAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		audioFormatSpinner.setAdapter(fmtAdapter);
		container.addView(audioFormatSpinner);

		audioFileLabel = new TextView(requireContext());
		audioFileLabel.setText("未选择文件");
		audioFileLabel.setTextSize(14);
		audioFileLabel.setPadding(0, dpToPx(16), 0, 0);
		container.addView(audioFileLabel);

		audioDialog = new MaterialAlertDialogBuilder(requireContext())
				.setTitle("音频格式转换")
				.setView(container)
				.setPositiveButton("选择音频并转换", null)
				.setNegativeButton("关闭", null)
				.create();

		audioDialog.setOnShowListener(d -> audioDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> pickAudioLauncher.launch("audio/*")));
		audioDialog.show();
	}

	private void onPickedAudioUri(Uri uri) {
		if (uri == null)
			return;
		pendingAudioUri = uri;
		String name = queryDisplayName(uri);
		if (audioFileLabel != null)
			audioFileLabel.setText("已选择：" + name);

		pendingTargetFormat = audioFormatSpinner != null
				&& audioFormatSpinner.getSelectedItemPosition() == 1 ? "aac" : "wav";

		ProgressDialog progress = new ProgressDialog(requireContext());
		progress.setMessage("正在转换...");
		progress.setCancelable(false);
		progress.show();

		File outDir = new File(requireContext().getExternalFilesDir(Environment.DIRECTORY_MUSIC), "converted");
		AudioConverter.convert(requireContext(), uri, pendingTargetFormat, outDir,
				new AudioConverter.Callback() {
					@Override
					public void onSuccess(String outPath) {
						if (getActivity() == null)
							return;
						requireActivity().runOnUiThread(() -> {
							progress.dismiss();
							Toast.makeText(requireContext(), "转换完成：" + outPath,
									Toast.LENGTH_LONG).show();
						});
					}

					@Override
					public void onError(String message) {
						if (getActivity() == null)
							return;
						requireActivity().runOnUiThread(() -> {
							progress.dismiss();
							Toast.makeText(requireContext(), "转换失败：" + message,
									Toast.LENGTH_LONG).show();
						});
					}
				});
	}

	private String queryDisplayName(Uri uri) {
		String name = null;
		try (android.database.Cursor c = requireContext().getContentResolver()
				.query(uri, null, null, null, null)) {
			if (c != null && c.moveToFirst()) {
				int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
				if (idx >= 0)
					name = c.getString(idx);
			}
		} catch (Exception ignored) {
		}
		if (name == null || name.isEmpty())
			name = uri.getLastPathSegment();
		return name != null ? name : "音频文件";
	}

	// ==================== 二维码生成器 ====================
	private Bitmap qrBitmap;

	private void showQrGeneratorDialog() {
		LinearLayout container = new LinearLayout(requireContext());
		container.setOrientation(LinearLayout.VERTICAL);
		container.setPadding(24, 20, 24, 16);

		final EditText input = new EditText(requireContext());
		input.setHint("输入文本或链接，例如 https://example.com");
		input.setSingleLine(false);
		container.addView(input);

		final ImageView qrView = new ImageView(requireContext());
		int qrSize = dpToPx(220);
		LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(qrSize, qrSize);
		qrLp.topMargin = dpToPx(18);
		qrLp.gravity = Gravity.CENTER_HORIZONTAL;
		qrView.setLayoutParams(qrLp);
		qrView.setScaleType(ImageView.ScaleType.FIT_CENTER);
		qrView.setBackgroundColor(0xFFFFFFFF);
		container.addView(qrView);

		TextView hint = new TextView(requireContext());
		hint.setText("");
		hint.setTextSize(12);
		hint.setTextColor(Color.GRAY);
		hint.setGravity(Gravity.CENTER_HORIZONTAL);
		hint.setPadding(0, dpToPx(10), 0, 0);
		container.addView(hint);

		AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
				.setTitle("二维码生成器")
				.setView(container)
				.setPositiveButton("生成", null)
				.setNeutralButton("保存", null)
				.setNegativeButton("关闭", null)
				.create();

		dialog.setOnShowListener(d -> {
			dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
				String text = input.getText().toString().trim();
				if (text.isEmpty()) {
					Toast.makeText(requireContext(), "请输入要生成二维码的内容", Toast.LENGTH_SHORT).show();
					return;
				}
				qrBitmap = buildQrBitmap(text, 720);
				if (qrBitmap == null) {
					hint.setText("二维码生成失败，内容可能过长");
					return;
				}
				qrView.setImageBitmap(qrBitmap);
				hint.setText("已生成二维码");
			});
			dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
				if (qrBitmap == null) {
					Toast.makeText(requireContext(), "请先生成二维码", Toast.LENGTH_SHORT).show();
					return;
				}
				String path = saveQrBitmap(qrBitmap);
				if (path != null) {
					Toast.makeText(requireContext(), "已保存到：" + path, Toast.LENGTH_LONG).show();
				} else {
					Toast.makeText(requireContext(), "保存失败", Toast.LENGTH_SHORT).show();
				}
			});
		});
		dialog.show();
	}

	// 使用本地 zxing 生成白底黑码二维码
	private Bitmap buildQrBitmap(String text, int size) {
		try {
			com.google.zxing.qrcode.QRCodeWriter writer = new com.google.zxing.qrcode.QRCodeWriter();
			com.google.zxing.common.BitMatrix matrix = writer.encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size);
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

	// 保存二维码到应用私有图片目录，返回文件路径
	private String saveQrBitmap(Bitmap bitmap) {
		OutputStream os = null;
		try {
			File dir = new File(requireContext().getExternalFilesDir(Environment.DIRECTORY_PICTURES), "QR");
			if (!dir.exists())
				dir.mkdirs();
			String name = "qr_" + System.currentTimeMillis() + ".png";
			File out = new File(dir, name);
			os = new FileOutputStream(out);
			bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
			os.flush();
			return out.getAbsolutePath();
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		} finally {
			try {
				if (os != null)
					os.close();
			} catch (IOException ignored) {
			}
		}
	}

	// ==================== 生命周期 ====================
	@Override
	public void onDestroyView() {
		super.onDestroyView();
		if (themeReceiver != null) {
			try {
				requireContext().unregisterReceiver(themeReceiver);
			} catch (Exception ignored) {
			}
			themeReceiver = null;
		}
	}
}

