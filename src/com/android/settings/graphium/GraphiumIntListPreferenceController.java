package com.android.settings.graphium;

import android.content.Context;
import android.ext.settings.ExtSettings;
import android.ext.settings.IntSetting;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

/**
 * A list of whole numbers for a GraphiumOS setting. The preference key is the name of the setting,
 * e.g. "qs_columns" for {@link ExtSettings#QS_COLUMNS}; the list's values are the numbers.
 */
public class GraphiumIntListPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private final IntSetting mSetting;

    public GraphiumIntListPreferenceController(Context context, String key) {
        super(context, key);
        mSetting = settingForKey(key);
    }

    private static IntSetting settingForKey(String key) {
        switch (key) {
            case "charging_animation_style": return ExtSettings.CHARGING_ANIMATION_STYLE;
            case "charging_animation_color": return ExtSettings.CHARGING_ANIMATION_COLOR;
            case "charging_animation_duration": return ExtSettings.CHARGING_ANIMATION_DURATION;
            case "charging_animation_opacity": return ExtSettings.CHARGING_ANIMATION_OPACITY;
            case "qs_panel_alpha": return ExtSettings.QS_PANEL_ALPHA;
            case "status_bar_logo_position": return ExtSettings.STATUS_BAR_LOGO_POSITION;
            case "qs_header_clock_style": return ExtSettings.QS_HEADER_CLOCK_STYLE;
            case "lockscreen_clock_font": return ExtSettings.LOCKSCREEN_CLOCK_FONT;
            case "screen_off_animation": return ExtSettings.SCREEN_OFF_ANIMATION;
            case "brightness_slider_style": return ExtSettings.BRIGHTNESS_SLIDER_STYLE;
            case "notification_style": return ExtSettings.NOTIFICATION_STYLE;
            case "power_menu_style": return ExtSettings.POWER_MENU_STYLE;
            case "wifi_icon_style": return ExtSettings.WIFI_ICON_STYLE;
            case "signal_icon_style": return ExtSettings.SIGNAL_ICON_STYLE;
            case "fingerprint_icon_color": return ExtSettings.FINGERPRINT_ICON_COLOR;
            case "lockscreen_media_art_filter": return ExtSettings.LOCKSCREEN_MEDIA_ART_FILTER;
            case "lockscreen_media_art_alpha": return ExtSettings.LOCKSCREEN_MEDIA_ART_ALPHA;
            case "lockscreen_clock_size": return ExtSettings.LOCKSCREEN_CLOCK_SIZE;
            case "lockscreen_media_art_blur": return ExtSettings.LOCKSCREEN_MEDIA_ART_BLUR;
            case "battery_style": return ExtSettings.BATTERY_STYLE;
            case "pocket_delay": return ExtSettings.POCKET_DELAY;
            case "qs_panel_style": return ExtSettings.QS_PANEL_STYLE;
            case "qs_media_style": return ExtSettings.QS_MEDIA_STYLE;
            case "heads_up_timeout": return ExtSettings.HEADS_UP_TIMEOUT;
            case "brightness_slider_position": return ExtSettings.BRIGHTNESS_SLIDER_POSITION;
            case "qs_label_size": return ExtSettings.QS_LABEL_SIZE;
            case "qs_tile_shape": return ExtSettings.QS_TILE_SHAPE;
            case "qs_tile_anim_duration": return ExtSettings.QS_TILE_ANIM_DURATION;
            case "qs_tile_anim_interpolator": return ExtSettings.QS_TILE_ANIM_INTERPOLATOR;
            case "clock_date": return ExtSettings.CLOCK_DATE;
            case "clock_am_pm_style": return ExtSettings.CLOCK_AM_PM_STYLE;
            case "status_bar_logo_style": return ExtSettings.STATUS_BAR_LOGO_STYLE;
            case "qs_columns": return ExtSettings.QS_COLUMNS;
            case "status_bar_max_notif_icons": return ExtSettings.STATUS_BAR_MAX_NOTIF_ICONS;
            default: throw new IllegalArgumentException("Unknown Graphium list key: " + key);
        }
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final ListPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) pref.setOnPreferenceChangeListener(this);
    }

    @Override public void updateState(Preference preference) {
        ((ListPreference) preference).setValue(Integer.toString(mSetting.get(mContext)));
    }

    @Override public boolean onPreferenceChange(Preference preference, Object newValue) {
        return mSetting.put(mContext, Integer.parseInt((String) newValue));
    }
}
