/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.zuj;

public final class IOSTheme {
    public static final int COLOR_SYSTEM_BLUE = 0xFF0A84FF;
    public static final int COLOR_SYSTEM_GREEN = 0xFF30D158;
    public static final int COLOR_SYSTEM_RED = 0xFFFF453A;
    public static final int COLOR_LABEL = 0xFF202124;
    public static final int COLOR_SECONDARY_LABEL = 0xFF707078;
    public static final int COLOR_TERTIARY_LABEL = 0xFFA5A5AD;
    public static final int COLOR_BACKGROUND = 0xFFF4F4F6;
    public static final int COLOR_GROUPED_BACKGROUND = 0xFFE9E9EC;
    public static final int COLOR_CARD = 0xFFFFFFFF;
    public static final int COLOR_SEPARATOR = 0x24787880;
    public static final int COLOR_CONTROL_OFF = 0xFFD7D7DC;
    public static final int COLOR_PRESSED_OVERLAY = 0x16000000;
    public static final int COLOR_SHADOW = 0x20000000;

    public static final int COLOR_SIDEBAR_DARK = 0xFF292A2E;
    public static final int COLOR_SIDEBAR_DARK_GLASS = 0xD925262A;
    public static final int COLOR_SIDEBAR_LABEL = 0xFFF5F5F7;
    public static final int COLOR_SIDEBAR_SECONDARY_LABEL = 0xFFB8B8BE;
    public static final int COLOR_SIDEBAR_SELECTION = 0x38FFFFFF;
    public static final int COLOR_MATERIAL_HIGHLIGHT = 0xA8FFFFFF;
    public static final int COLOR_MATERIAL_EDGE = 0x5CFFFFFF;
    public static final int COLOR_MATERIAL_SHADE = 0x12000000;
    public static final int COLOR_MODAL_SCRIM = 0x66000000;
    public static final int COLOR_MODAL_PANEL = 0xF2FFFFFF;
    public static final int COLOR_MODAL_EDGE = 0x70FFFFFF;

    public static final float RADIUS_CARD_DP = 13f;
    public static final float RADIUS_SECTION_ICON_DP = 7f;
    public static final float RADIUS_BUTTON_DP = 9f;
    public static final float RADIUS_CONTROL_DP = 16f;
    public static final float RADIUS_MODAL_DP = 18f;
    public static final float CONTINUOUS_ROW_INSET_DP = 16f;
    public static final float MATERIAL_EDGE_DP = 1f;
    public static final float PRESSED_SCALE = 0.985f;

    public static final float TEXT_CAPTION_SP = 12f;
    public static final float TEXT_FOOTNOTE_SP = 13f;
    public static final float TEXT_BODY_SP = 17f;
    public static final float TEXT_HEADLINE_SP = 17f;
    public static final float TEXT_TITLE_SP = 22f;
    public static final float TEXT_LARGE_TITLE_SP = 34f;

    public static final long MOTION_FAST_MS = 160L;
    public static final long MOTION_NORMAL_MS = 240L;
    public static final long MOTION_SLOW_MS = 360L;
    public static final long MOTION_MODAL_OPEN_MS = 280L;
    public static final long MOTION_MODAL_CLOSE_MS = 220L;

    public final float density;
    public final float scaledDensity;

    public final float radiusCard;
    public final float radiusSectionIcon;
    public final float radiusButton;
    public final float radiusControl;
    public final float radiusModal;
    public final float continuousRowInset;
    public final float materialEdgeWidth;

    public final int modalScrimColor = COLOR_MODAL_SCRIM;
    public final int modalPanelColor = COLOR_MODAL_PANEL;
    public final int modalEdgeColor = COLOR_MODAL_EDGE;
    public final int materialHighlightColor = COLOR_MATERIAL_HIGHLIGHT;
    public final int materialEdgeColor = COLOR_MATERIAL_EDGE;

    public final float textCaption;
    public final float textFootnote;
    public final float textBody;
    public final float textHeadline;
    public final float textTitle;
    public final float textLargeTitle;

    private int accentColor = COLOR_SYSTEM_BLUE;
    private boolean liquidMaterial;
    private boolean frostedMaterial;
    private boolean dynamicBlurMaterial;

    public IOSTheme() {
        this(1f, 1f);
    }

    public IOSTheme(float density, float scaledDensity) {
        this.density = density > 0f ? density : 1f;
        this.scaledDensity = scaledDensity > 0f ? scaledDensity : this.density;
        radiusCard = dp(RADIUS_CARD_DP);
        radiusSectionIcon = dp(RADIUS_SECTION_ICON_DP);
        radiusButton = dp(RADIUS_BUTTON_DP);
        radiusControl = dp(RADIUS_CONTROL_DP);
        radiusModal = dp(RADIUS_MODAL_DP);
        continuousRowInset = dp(CONTINUOUS_ROW_INSET_DP);
        materialEdgeWidth = Math.max(1f, dp(MATERIAL_EDGE_DP));
        textCaption = sp(TEXT_CAPTION_SP);
        textFootnote = sp(TEXT_FOOTNOTE_SP);
        textBody = sp(TEXT_BODY_SP);
        textHeadline = sp(TEXT_HEADLINE_SP);
        textTitle = sp(TEXT_TITLE_SP);
        textLargeTitle = sp(TEXT_LARGE_TITLE_SP);
    }

    public float dp(float value) {
        return value * density;
    }

    public float sp(float value) {
        return value * scaledDensity;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public void setAccentColor(int color) {
        accentColor = color;
    }

    public void setMaterialMode(boolean liquid, boolean frosted) {
        setMaterialMode(liquid, frosted, frosted);
    }

    public void setMaterialMode(boolean liquid, boolean frosted, boolean dynamicBlur) {
        liquidMaterial = liquid;
        frostedMaterial = frosted;
        dynamicBlurMaterial = dynamicBlur;
    }

    public void setDynamicBlurMaterial(boolean enabled) { dynamicBlurMaterial = enabled; }
    public boolean isLiquidMaterial() { return liquidMaterial; }
    public boolean isFrostedMaterial() { return frostedMaterial; }
    public boolean isDynamicBlurMaterial() { return dynamicBlurMaterial; }
    public boolean hasGlassMaterial() {
        return liquidMaterial || frostedMaterial || dynamicBlurMaterial;
    }

    public int getCardColor() {
        if (dynamicBlurMaterial) return 0xD9FFFFFF;
        if (frostedMaterial) return 0xE8FFFFFF;
        if (liquidMaterial) return 0xB8FFFFFF;
        return COLOR_CARD;
    }

    public int getSidebarColor() {
        if (dynamicBlurMaterial) return 0xE6222327;
        if (frostedMaterial) return 0xEB27282C;
        if (liquidMaterial) return COLOR_SIDEBAR_DARK_GLASS;
        return COLOR_SIDEBAR_DARK;
    }

    public int getContinuousPanelColor() {
        if (dynamicBlurMaterial) return 0xD6FFFFFF;
        if (frostedMaterial) return 0xE4FFFFFF;
        if (liquidMaterial) return 0xB5FFFFFF;
        return 0xFAFFFFFF;
    }

    public int getControlMaterialColor() {
        if (dynamicBlurMaterial) return 0xA8FFFFFF;
        if (frostedMaterial) return 0xC7FFFFFF;
        if (liquidMaterial) return 0x8FFFFFFF;
        return 0xE8FFFFFF;
    }

    public int getModalPanelColor() {
        if (dynamicBlurMaterial) return 0xE2FFFFFF;
        if (frostedMaterial) return 0xEDFFFFFF;
        if (liquidMaterial) return 0xC8FFFFFF;
        return modalPanelColor;
    }

    public int getShadowColor() {
        return hasGlassMaterial() ? 0x18000000 : COLOR_SHADOW;
    }
}
