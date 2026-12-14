/*
 * Copyright (C) 2026 GraphiumOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.graphium;

import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * A choice stored in the theme customization of SystemUI
 * ({@link Settings.Secure#THEME_CUSTOMIZATION_OVERLAY_PACKAGES}), which SystemUI applies at once:
 * "graphium_theme_style" is the wallpaper color style, "graphium_system_font" the font overlay.
 * The empty value removes the choice, so the system default applies.
 */
public class GraphiumThemeCustomizationPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private static final String TAG = "GraphiumTheme";
    private static final String KEY_TIMESTAMP = "_applied_timestamp";
    private static final String CATEGORY_SYSTEM_PALETTE = "android.theme.customization.system_palette";
    private static final String CATEGORY_ACCENT = "android.theme.customization.accent_color";
    private static final String CATEGORY_COLOR_SOURCE = "android.theme.customization.color_source";

    private final String mCategory;

    public GraphiumThemeCustomizationPreferenceController(Context context, String key) {
        super(context, key);
        switch (key) {
            case "graphium_theme_style":
                mCategory = "android.theme.customization.theme_style";
                break;
            case "graphium_system_font":
                mCategory = "android.theme.customization.font";
                break;
            case "graphium_icon_pack":
                mCategory = "android.theme.customization.icon_pack.systemui";
                break;
            case "graphium_accent_color":
                // A preset seed color, like the colors of Wallpaper & style.
                mCategory = CATEGORY_SYSTEM_PALETTE;
                break;
            default:
                throw new IllegalArgumentException("Unknown Graphium theme key: " + key);
        }
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final ListPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) pref.setOnPreferenceChangeListener(this);
    }

    private JSONObject read() {
        final String json = Settings.Secure.getStringForUser(mContext.getContentResolver(),
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES, UserHandle.myUserId());
        if (!TextUtils.isEmpty(json)) {
            try {
                return new JSONObject(json);
            } catch (JSONException e) {
                Log.w(TAG, "Unreadable theme customization, starting over", e);
            }
        }
        return new JSONObject();
    }

    @Override
    public void updateState(Preference preference) {
        ((ListPreference) preference).setValue(read().optString(mCategory, ""));
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final JSONObject json = read();
        try {
            final boolean palette = CATEGORY_SYSTEM_PALETTE.equals(mCategory);
            if (TextUtils.isEmpty((String) newValue)) {
                json.remove(mCategory);
                if (palette) {
                    // Back to the colors of the wallpaper.
                    json.remove(CATEGORY_ACCENT);
                    json.put(CATEGORY_COLOR_SOURCE, "home_wallpaper");
                }
            } else {
                json.put(mCategory, newValue);
                if (palette) {
                    json.put(CATEGORY_ACCENT, newValue);
                    json.put(CATEGORY_COLOR_SOURCE, "preset");
                }
            }
            json.put(KEY_TIMESTAMP, System.currentTimeMillis());
        } catch (JSONException e) {
            Log.w(TAG, "Could not store " + mCategory, e);
            return false;
        }
        return Settings.Secure.putStringForUser(mContext.getContentResolver(),
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES, json.toString(),
                UserHandle.myUserId());
    }
}
