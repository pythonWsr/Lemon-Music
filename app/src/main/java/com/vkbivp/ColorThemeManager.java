package com.vkbivp;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.slider.Slider;

import java.lang.reflect.Method;

public class ColorThemeManager {

    private static final String PREFS_NAME = "color_theme_prefs";
    private static final String KEY_BUTTON_COLOR = "button_color";
    private static final String KEY_TEXT_COLOR = "text_color";
    private static final String KEY_SLIDER_COLOR = "slider_color";

    // 30种预设颜色
    private static final int[] PRESET_COLORS = {
            0xFFF44336, 0xFFE91E63, 0xFF9C27B0, 0xFF673AB7, 0xFF3F51B5,
            0xFF2196F3, 0xFF03A9F4, 0xFF00BCD4, 0xFF009688, 0xFF4CAF50,
            0xFF8BC34A, 0xFFCDDC39, 0xFFFFEB3B, 0xFFFFC107, 0xFFFF9800,
            0xFFFF5722, 0xFF795548, 0xFF9E9E9E, 0xFF607D8B, 0xFF000000,
            0xFFFFFFFF, 0xFFE040FB, 0xFF00E5FF, 0xFF76FF03, 0xFFFF6D00,
            0xFFDD2C00, 0xFF3E2723, 0xFF212121, 0xFFB71C1C, 0xFF880E4F
    };

    // ========== 存储 / 获取 ==========
    public static void setButtonColor(Context context, int color) {
        getPrefs(context).edit().putInt(KEY_BUTTON_COLOR, color).apply();
    }

    public static void setTextColor(Context context, int color) {
        getPrefs(context).edit().putInt(KEY_TEXT_COLOR, color).apply();
    }

    public static void setSliderColor(Context context, int color) {
        getPrefs(context).edit().putInt(KEY_SLIDER_COLOR, color).apply();
    }

    public static int getButtonColor(Context context) {
        return getPrefs(context).getInt(KEY_BUTTON_COLOR, -1);
    }

    public static int getTextColor(Context context) {
        return getPrefs(context).getInt(KEY_TEXT_COLOR, -1);
    }

    public static int getSliderColor(Context context) {
        return getPrefs(context).getInt(KEY_SLIDER_COLOR, -1);
    }

    // ========== 恢复默认（清除所有设置） ==========
    public static void resetToDefault(Context context) {
        getPrefs(context).edit().clear().apply();
    }

    // ========== 应用主题到 Activity ==========
    public static void applyTheme(Activity activity) {
        View root = activity.findViewById(android.R.id.content);
        if (root == null) return;

        Context context = activity.getApplicationContext();
        int buttonColor = getButtonColor(context);
        int textColor = getTextColor(context);
        int sliderColor = getSliderColor(context);

        applyColorsToView(root, buttonColor, textColor, sliderColor);
    }

    private static void applyColorsToView(View view, int buttonColor, int textColor, int sliderColor) {
        if (view instanceof MaterialButton) {
            MaterialButton btn = (MaterialButton) view;
            if (buttonColor != -1) {
                btn.setTextColor(ColorStateList.valueOf(buttonColor));
                btn.setStrokeColor(ColorStateList.valueOf(buttonColor));
            }
        } else if (view instanceof FloatingActionButton) {
            FloatingActionButton fab = (FloatingActionButton) view;
            if (buttonColor != -1) {
                fab.setBackgroundTintList(ColorStateList.valueOf(buttonColor));
            }
        } else if (view instanceof Slider) {
            if (sliderColor != -1) {
                try {
                    Method setThumbColor = Slider.class.getMethod("setThumbColor", ColorStateList.class);
                    setThumbColor.invoke(view, ColorStateList.valueOf(sliderColor));
                    Method setTrackColorActive = Slider.class.getMethod("setTrackColorActive", ColorStateList.class);
                    setTrackColorActive.invoke(view, ColorStateList.valueOf(sliderColor));
                    Method setHaloColor = Slider.class.getMethod("setHaloColor", int.class);
                    setHaloColor.invoke(view, sliderColor);
                } catch (Exception ignored) {}
            }
        } else if (view instanceof TextView && !(view instanceof MaterialButton)) {
            if (textColor != -1) {
                ((TextView) view).setTextColor(textColor);
            }
        }

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyColorsToView(group.getChildAt(i), buttonColor, textColor, sliderColor);
            }
        }
    }

    // ========== 颜色选择对话框 ==========
    public static void showColorPicker(Activity activity) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity);
        View dialogView = LayoutInflater.from(activity).inflate(R.layout.dialog_color_picker, null);
        builder.setView(dialogView);
        AlertDialog dialog = builder.create();
        dialog.show();

        // 目标切换按钮
        MaterialButton btnTargetButton = dialogView.findViewById(R.id.btn_target_button);
        MaterialButton btnTargetText = dialogView.findViewById(R.id.btn_target_text);

        // 颜色网格
        LinearLayout colorGrid = dialogView.findViewById(R.id.color_grid);
        EditText etCustomColor = dialogView.findViewById(R.id.et_custom_color);
        MaterialButton btnApplyCustom = dialogView.findViewById(R.id.btn_apply_custom);
        MaterialButton btnResetDefault = dialogView.findViewById(R.id.btn_reset_default);
        MaterialButton btnClose = dialogView.findViewById(R.id.btn_close_picker);

        // 当前目标（String 类型）
        final String[] currentTarget = {KEY_BUTTON_COLOR}; // 默认设置按钮颜色

        // 默认选中按钮颜色
        btnTargetButton.setChecked(true);
        btnTargetText.setChecked(false);

        View.OnClickListener targetListener = v -> {
            btnTargetButton.setChecked(v == btnTargetButton);
            btnTargetText.setChecked(v == btnTargetText);
            if (v == btnTargetButton) {
                currentTarget[0] = KEY_BUTTON_COLOR;
            } else {
                currentTarget[0] = KEY_TEXT_COLOR;
            }
        };
        btnTargetButton.setOnClickListener(targetListener);
        btnTargetText.setOnClickListener(targetListener);

        // 生成颜色圆块
        fillColorGrid(activity, colorGrid, PRESET_COLORS, dialog, currentTarget);

        // 自定义色号
        btnApplyCustom.setOnClickListener(v -> {
            String hex = etCustomColor.getText().toString().trim();
            if (hex.matches("[A-Fa-f0-9]{6}")) {
                int color = Color.parseColor("#" + hex);
                applyColorToTarget(activity, currentTarget[0], color);
                dialog.dismiss();
            } else {
                Toast.makeText(activity, "无效色号", Toast.LENGTH_SHORT).show();
            }
        });

        // 恢复默认
        btnResetDefault.setOnClickListener(v -> {
            resetToDefault(activity);
            applyTheme(activity);
            Toast.makeText(activity, "已恢复默认颜色", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        btnClose.setOnClickListener(v -> dialog.dismiss());
    }

    private static void fillColorGrid(Activity activity, LinearLayout container, int[] colors, AlertDialog dialog, String[] target) {
        container.removeAllViews();
        int columns = 5;
        LinearLayout currentRow = createColorRow(activity);
        for (int i = 0; i < colors.length; i++) {
            if (i % columns == 0 && i > 0) {
                container.addView(currentRow);
                currentRow = createColorRow(activity);
            }
            View circle = new View(activity);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(48, 48);
            params.setMargins(8, 8, 8, 8);
            circle.setLayoutParams(params);
            circle.setBackground(createCircleDrawable(colors[i]));
            final int color = colors[i];
            circle.setOnClickListener(v -> {
                applyColorToTarget(activity, target[0], color);
                dialog.dismiss();
            });
            currentRow.addView(circle);
        }
        if (currentRow.getChildCount() > 0) container.addView(currentRow);
    }

    private static void applyColorToTarget(Activity activity, String target, int color) {
        if (KEY_BUTTON_COLOR.equals(target)) {
            setButtonColor(activity, color);
        } else if (KEY_TEXT_COLOR.equals(target)) {
            setTextColor(activity, color);
        }
        applyTheme(activity);
    }

    private static GradientDrawable createCircleDrawable(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        d.setStroke(2, Color.GRAY);
        return d;
    }

    private static LinearLayout createColorRow(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        return row;
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}