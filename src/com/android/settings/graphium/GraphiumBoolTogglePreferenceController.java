package com.android.settings.graphium;

import android.content.Context;
import android.ext.settings.BoolSetting;
import android.ext.settings.ExtSettings;
import android.provider.Settings;

import com.android.settings.core.TogglePreferenceController;

/**
 * A plain on/off switch for a GraphiumOS setting. The preference key is the name of the setting,
 * e.g. "lockscreen_charging_stats" for {@link ExtSettings#LOCKSCREEN_CHARGING_STATS}.
 */
public class GraphiumBoolTogglePreferenceController extends TogglePreferenceController {
    private final BoolSetting mSetting;

    public GraphiumBoolTogglePreferenceController(Context context, String key) {
        super(context, key);
        mSetting = settingForKey(key);
    }

    private static BoolSetting settingForKey(String key) {
        switch (key) {
            case "lockscreen_charging_stats": return ExtSettings.LOCKSCREEN_CHARGING_STATS;
            case "heads_up_essential_only": return ExtSettings.HEADS_UP_ESSENTIAL_ONLY;
            case "allow_app_downgrade": return ExtSettings.ALLOW_APP_DOWNGRADE;
            case "no_storage_restrict": return ExtSettings.NO_STORAGE_RESTRICT;
            case "data_disabled_indicator": return ExtSettings.DATA_DISABLED_INDICATOR;
            case "wifi_standard_indicator": return ExtSettings.WIFI_STANDARD_INDICATOR;
            case "status_bar_colored_icons": return ExtSettings.STATUS_BAR_COLORED_ICONS;
            case "compact_heads_up": return ExtSettings.COMPACT_HEADS_UP;
            case "aod_wallpaper": return ExtSettings.AOD_WALLPAPER;
            case "volume_panel_left": return ExtSettings.VOLUME_PANEL_LEFT;
            case "nav_bar_outline_icons": return ExtSettings.NAV_BAR_OUTLINE_ICONS;
            case "fingerprint_icon_animation": return ExtSettings.FINGERPRINT_ICON_ANIMATION;
            case "unlock_ripple": return ExtSettings.UNLOCK_RIPPLE;
            case "lockscreen_media_art": return ExtSettings.LOCKSCREEN_MEDIA_ART;
            case "landscape_split_shade": return ExtSettings.LANDSCAPE_SPLIT_SHADE;
            case "volume_key_music_control": return ExtSettings.VOLUME_KEY_MUSIC_CONTROL;
            case "fingerprint_success_vibration": return ExtSettings.FINGERPRINT_SUCCESS_VIBRATION;
            case "fingerprint_error_vibration": return ExtSettings.FINGERPRINT_ERROR_VIBRATION;
            case "show_4g_for_lte": return ExtSettings.SHOW_4G_FOR_LTE;
            case "qs_tiles_require_unlock": return ExtSettings.QS_TILES_REQUIRE_UNLOCK;
            case "brightness_slider_haptics": return ExtSettings.BRIGHTNESS_SLIDER_HAPTICS;
            case "brightness_percent": return ExtSettings.BRIGHTNESS_PERCENT;
            case "status_bar_logo": return ExtSettings.STATUS_BAR_LOGO;
            case "charging_animation": return ExtSettings.CHARGING_ANIMATION;
            case "charging_animation_percent": return ExtSettings.CHARGING_ANIMATION_PERCENT;
            case "charging_animation_dim": return ExtSettings.CHARGING_ANIMATION_DIM;
            case "battery_bar": return ExtSettings.BATTERY_BAR;
            case "edge_light": return ExtSettings.EDGE_LIGHT;
            case "recents_kill_app": return ExtSettings.RECENTS_KILL_APP;
            case "recents_ram_usage": return ExtSettings.RECENTS_RAM_USAGE;
            case "qs_hide_primary_label": return ExtSettings.QS_HIDE_PRIMARY_LABEL;
            case "qs_hide_secondary_label": return ExtSettings.QS_HIDE_SECONDARY_LABEL;
            case "smart_pixels_strong": return ExtSettings.SMART_PIXELS_STRONG;
            case "smart_pixels": return ExtSettings.SMART_PIXELS;
            case "brightness_hide_auto_button": return ExtSettings.BRIGHTNESS_HIDE_AUTO_BUTTON;
            case "nav_bar_compact": return ExtSettings.NAV_BAR_COMPACT;
            case "nav_bar_invert": return ExtSettings.NAV_BAR_INVERT;
            case "quick_pull_down": return ExtSettings.QUICK_PULL_DOWN;
            case "status_bar_brightness_swipe": return ExtSettings.STATUS_BAR_BRIGHTNESS_SWIPE;
            case "pocket_detection": return ExtSettings.POCKET_DETECTION;
            case "pocket_mode_always": return ExtSettings.POCKET_MODE_ALWAYS;
            case "screen_record_unlimited": return ExtSettings.SCREEN_RECORD_UNLIMITED;
            case "privacy_indicator_mic_camera": return ExtSettings.PRIVACY_INDICATOR_MIC_CAMERA;
            case "privacy_indicator_location": return ExtSettings.PRIVACY_INDICATOR_LOCATION;
            case "privacy_indicator_sensors": return ExtSettings.PRIVACY_INDICATOR_SENSORS;
            case "privacy_indicator_screen_projection":
                return ExtSettings.PRIVACY_INDICATOR_SCREEN_PROJECTION;
            default: throw new IllegalArgumentException("Unknown Graphium switch key: " + key);
        }
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    /** The invert switch also drives the stock "swap button order" setting. */
    private boolean isNavInvert() { return "nav_bar_invert".equals(getPreferenceKey()); }

    @Override public boolean isChecked() {
        if (isNavInvert()) {
            // The launcher's taskbar draws the 3-button bar on some builds and only reads this key.
            return Settings.Secure.getInt(mContext.getContentResolver(),
                    Settings.Secure.NAVIGATIONBAR_KEY_ORDER, 0) != 0;
        }
        return mSetting.get(mContext);
    }

    @Override public boolean setChecked(boolean isChecked) {
        boolean ok = mSetting.put(mContext, isChecked);
        if (isNavInvert()) {
            ok &= Settings.Secure.putInt(mContext.getContentResolver(),
                    Settings.Secure.NAVIGATIONBAR_KEY_ORDER, isChecked ? 1 : 0);
        }
        return ok;
    }

    @Override public int getSliceHighlightMenuRes() { return 0; }
}
