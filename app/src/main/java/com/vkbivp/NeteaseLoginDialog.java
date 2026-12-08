package com.vkbivp;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.Intent;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

/**
 * 网易云账号登录 / 歌单选择的可复用弹窗。
 *
 * <p>“我的”页面的登录卡片和设置页共用同一套账号体系（{@link NeteaseAccountManager}），
 * 这里只负责界面与流程，网络请求全部放到后台线程，避免阻塞主线程。</p>
 */
public final class NeteaseLoginDialog {

    private NeteaseLoginDialog() {}

    public static void showLogin(Activity activity, boolean setModeAfterSync, Runnable onDone) {
        if (!alive(activity)) return;
        if (NeteaseAccountManager.isLoggedIn(activity)) {
            showAccountMenu(activity, onDone);
            return;
        }
        showPasswordLogin(activity, setModeAfterSync, onDone);
    }

    /** 已登录时的账号管理菜单。 */
    public static void showAccountMenu(final Activity activity, final Runnable onChanged) {
        if (!alive(activity)) return;
        final String nickname = NeteaseAccountManager.getNickname(activity);
        String[] items = new String[]{
                "选择 / 同步我的歌单",
                "更换账号（密码登录）",
                "更换账号（Cookie 登录）",
                "退出网易云账号",
                "应用账号管理"
        };
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle("网易云：" + (nickname.isEmpty() ? "已登录" : nickname))
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            // 只同步“资料库”歌单，不擅自改变当前播放列表模式
                            showPlaylistPicker(activity, false, onChanged);
                            break;
                        case 1:
                            showPasswordLogin(activity, true, onChanged);
                            break;
                        case 2:
                            showCookieLogin(activity, true, onChanged);
                            break;
                        case 3:
                            confirmLogout(activity, onChanged);
                            break;
                        case 4:
                            openAppAccount(activity);
                            break;
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
        FontUtils.applyDialog(dialog);
    }

    private static void confirmLogout(final Activity activity, final Runnable onChanged) {
        LiquidDialogs.confirm(activity, "退出网易云账号",
                "退出后将无法使用“资料库”和网易云歌单听歌，确定退出吗？",
                "取消", "退出", () -> {
                    NeteaseAccountManager.logout(activity);
                    PlaylistMode.clearNeteasePlaylist(activity);
                    if (PlaylistMode.isNetease(activity)) {
                        PlaylistMode.setMode(activity, PlaylistMode.MODE_API);
                        PlaylistMode.notifyChanged(activity);
                    }
                    Toast.makeText(activity, "已退出网易云账号", Toast.LENGTH_SHORT).show();
                    if (onChanged != null) onChanged.run();
                });
    }

    private static void openAppAccount(Activity activity) {
        android.content.SharedPreferences p = activity.getSharedPreferences("login_data", Context.MODE_PRIVATE);
        String name = p.getString("username", null);
        activity.startActivity(new Intent(activity,
                name != null && !name.isEmpty() ? ModifyAccountActivity.class : LoginRegisterActivity.class));
    }

    // ==================== 密码 / Cookie 登录 ====================

    private static void showPasswordLogin(final Activity activity, final boolean setMode,
                                          final Runnable onDone) {
        if (!alive(activity)) return;
        final Context ctx = activity;

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(ctx, 20), dp(ctx, 8), dp(ctx, 20), dp(ctx, 4));

        TextView tips = new TextView(ctx);
        tips.setText("登录网易云账号后，可使用“资料库”（账号歌单里的歌）并按账号权限播放。");
        tips.setTextSize(13);
        tips.setPadding(0, 0, 0, dp(ctx, 8));
        box.addView(tips);

        final EditText etAccount = new EditText(ctx);
        etAccount.setHint("手机号 / 邮箱 / 用户名");
        etAccount.setSingleLine(true);
        box.addView(etAccount);

        final EditText etPassword = new EditText(ctx);
        etPassword.setHint("密码");
        etPassword.setSingleLine(true);
        etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(etPassword);

        final CheckBox cbPhone = new CheckBox(ctx);
        cbPhone.setText("使用手机号登录");
        cbPhone.setChecked(true);
        box.addView(cbPhone);

        AlertDialog dialog = new MaterialAlertDialogBuilder(ctx)
                .setTitle("登录网易云账号")
                .setView(box)
                .setPositiveButton("登录", null)
                .setNeutralButton("Cookie 登录", (d, w) -> showCookieLogin(activity, setMode, onDone))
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
                doPasswordLogin(activity, account, password, cbPhone.isChecked(), setMode, onDone);
            });
        });
        dialog.show();
        FontUtils.applyDialog(dialog);
    }

    private static void showCookieLogin(final Activity activity, final boolean setMode,
                                        final Runnable onDone) {
        if (!alive(activity)) return;
        final Context ctx = activity;

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(ctx, 20), dp(ctx, 8), dp(ctx, 20), dp(ctx, 4));

        TextView tips = new TextView(ctx);
        tips.setText("在网易云网页版登录后，从浏览器开发者工具复制 Cookie（需包含 MUSIC_U），粘贴到下面：");
        tips.setTextSize(13);
        tips.setPadding(0, 0, 0, dp(ctx, 8));
        box.addView(tips);

        final EditText etCookie = new EditText(ctx);
        etCookie.setHint("MUSIC_U=...; __csrf=...");
        etCookie.setMinLines(3);
        etCookie.setGravity(Gravity.TOP | Gravity.START);
        etCookie.setTextSize(12);
        box.addView(etCookie, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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
                doCookieLogin(activity, cookie, setMode, onDone);
            });
        });
        dialog.show();
        FontUtils.applyDialog(dialog);
    }

    private static void doPasswordLogin(final Activity activity, final String account,
                                        final String password, final boolean cellphone,
                                        final boolean setMode, final Runnable onDone) {
        final ProgressDialog progress = progress(activity, "正在登录网易云账号…");
        new Thread(() -> {
            final NeteaseAccountManager.LoginResult result =
                    NeteaseAccountManager.loginByPassword(activity.getApplicationContext(),
                            account, password, cellphone);
            activity.runOnUiThread(() -> {
                progress.dismiss();
                if (!alive(activity)) return;
                if (!result.success) {
                    LiquidDialogs.alert(activity, "登录失败", result.message);
                    return;
                }
                Toast.makeText(activity, "登录成功：" + result.nickname, Toast.LENGTH_SHORT).show();
                afterLogin(activity, setMode, onDone);
            });
        }).start();
    }

    private static void doCookieLogin(final Activity activity, final String cookie,
                                      final boolean setMode, final Runnable onDone) {
        final ProgressDialog progress = progress(activity, "正在校验 Cookie…");
        new Thread(() -> {
            final NeteaseAccountManager.LoginResult result =
                    NeteaseAccountManager.loginByCookie(activity.getApplicationContext(), cookie);
            activity.runOnUiThread(() -> {
                progress.dismiss();
                if (!alive(activity)) return;
                if (!result.success) {
                    LiquidDialogs.alert(activity, "Cookie 登录失败", result.message);
                    return;
                }
                Toast.makeText(activity, "登录成功：" + result.nickname, Toast.LENGTH_SHORT).show();
                afterLogin(activity, setMode, onDone);
            });
        }).start();
    }

    /** 登录成功后总是拉起歌单选择，确保资料库对应当前账号，而不是上一个账号的缓存。 */
    private static void afterLogin(final Activity activity, boolean setMode, Runnable onDone) {
        // 登录成功状态通过 ACTION_NETEASE_ACCOUNT_CHANGED 广播刷新卡片；
        // 这里不再提前执行 onDone，避免搜索页回调与歌单选择弹窗重复弹出。
        showPlaylistPicker(activity, setMode, onDone);
    }

    // ==================== 歌单选择 ====================

    public static void showPlaylistPicker(final Activity activity, final boolean setMode,
                                          final Runnable onDone) {
        if (!alive(activity)) return;
        final Context ctx = activity;
        final ProgressDialog progress = progress(ctx, "正在获取网易云歌单…");
        new Thread(() -> {
            try {
                final List<NeteaseAccountManager.Playlist> playlists =
                        NeteaseAccountManager.fetchPlaylists(ctx.getApplicationContext());
                activity.runOnUiThread(() -> {
                    progress.dismiss();
                    if (!alive(activity)) return;
                    if (playlists.isEmpty()) {
                        LiquidDialogs.alert(activity, "没有找到歌单",
                                "该账号下没有可用歌单，请先在网易云创建或收藏歌单。");
                        return;
                    }
                    String[] names = new String[playlists.size()];
                    for (int i = 0; i < playlists.size(); i++) {
                        names[i] = playlists.get(i).name + "（" + playlists.get(i).trackCount + " 首）";
                    }
                    AlertDialog dialog = new MaterialAlertDialogBuilder(ctx)
                            .setTitle("选择我的网易云歌单")
                            .setItems(names, (d, which) ->
                                    sync(activity, playlists.get(which), setMode, onDone))
                            .setNegativeButton("取消", null)
                            .show();
                    FontUtils.applyDialog(dialog);
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                activity.runOnUiThread(() -> {
                    progress.dismiss();
                    if (!alive(activity)) return;
                    LiquidDialogs.alert(activity, "获取歌单失败",
                            "请检查网络或重新登录网易云账号。\n" + (msg == null ? "" : msg));
                });
            }
        }).start();
    }

    private static void sync(final Activity activity, final NeteaseAccountManager.Playlist playlist,
                             final boolean setMode, final Runnable onDone) {
        final ProgressDialog progress = progress(activity, "正在同步歌单歌曲…");
        new Thread(() -> {
            try {
                List<NeteaseAccountManager.Track> tracks = NeteaseAccountManager
                        .fetchPlaylistTracks(activity.getApplicationContext(), playlist.id);
                PlaylistMode.saveNeteasePlaylist(activity.getApplicationContext(),
                        playlist.id, playlist.name, tracks);
                final int count = tracks.size();
                activity.runOnUiThread(() -> {
                    progress.dismiss();
                    if (!alive(activity)) return;
                    if (count == 0) {
                        LiquidDialogs.alert(activity, "歌单为空", "该歌单没有可播放的歌曲。");
                        return;
                    }
                    if (setMode) {
                        PlaylistMode.setMode(activity, PlaylistMode.MODE_NETEASE);
                    }
                    // 让首页 / 悬浮窗重新读取歌单（即使当前是 API 模式也无副作用）
                    PlaylistMode.notifyChanged(activity);
                    Toast.makeText(activity,
                            "已同步歌单：" + playlist.name + "（" + count + " 首）",
                            Toast.LENGTH_SHORT).show();
                    if (onDone != null) onDone.run();
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                activity.runOnUiThread(() -> {
                    progress.dismiss();
                    if (!alive(activity)) return;
                    LiquidDialogs.alert(activity, "同步歌单失败",
                            "请检查网络后重试。\n" + (msg == null ? "" : msg));
                });
            }
        }).start();
    }

    // ==================== 工具 ====================

    private static ProgressDialog progress(Context ctx, String message) {
        ProgressDialog p = new ProgressDialog(ctx);
        p.setMessage(message);
        p.setCancelable(false);
        p.show();
        return p;
    }

    private static boolean alive(Activity activity) {
        return activity != null && !activity.isFinishing()
                && !(android.os.Build.VERSION.SDK_INT >= 17 && activity.isDestroyed());
    }

    private static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }
}
