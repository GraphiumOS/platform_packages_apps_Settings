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
import android.provider.Settings;

import androidx.preference.PreferenceScreen;

import com.android.settings.core.SliderPreferenceController;
import com.android.settingslib.widget.SliderPreference;

/** Sliders for the Graphium Glass values. Same ranges and defaults as the original blur settings. */
public class GraphiumGlassSliderPreferenceController extends SliderPreferenceController {
    private final String mSettingKey;
    private final int mMin;
    private final int mMax;
    private final int mDefault;
    private final boolean mFloat;

    public GraphiumGlassSliderPreferenceController(Context context, String key) {
        super(context, key);
        mSettingKey = "graphium_glass_" + key;
        switch (key) {
            case "tint_override_alpha": mMin = 0; mMax = 100; mDefault = 50; mFloat = false; break;
            case "radius_override_dp": mMin = 0; mMax = 60; mDefault = 34; mFloat = true; break;
            case "rim_strength": mMin = 0; mMax = 100; mDefault = 100; mFloat = false; break;
            case "rim_top_alpha": mMin = 0; mMax = 100; mDefault = 14; mFloat = false; break;
            case "rim_bottom_alpha": mMin = 0; mMax = 100; mDefault = 50; mFloat = false; break;
            case "rim_side_alpha": mMin = 0; mMax = 100; mDefault = 0; mFloat = false; break;
            case "rim_edge_width": mMin = 0; mMax = 200; mDefault = 8; mFloat = false; break;
            case "rim_glow_depth": mMin = 0; mMax = 300; mDefault = 125; mFloat = false; break;
            case "rim_glow_alpha": mMin = 0; mMax = 100; mDefault = 30; mFloat = false; break;
            case "rim_corner_width_scale": mMin = 0; mMax = 100; mDefault = 100; mFloat = false; break;
            case "rim_corner_alpha_scale": mMin = 0; mMax = 100; mDefault = 80; mFloat = false; break;
            case "rim_corner_taper_power": mMin = 1; mMax = 80; mDefault = 68; mFloat = false; break;
            case "rim_light_angle": mMin = 0; mMax = 360; mDefault = 131; mFloat = false; break;
            case "rim_light_intensity": mMin = 0; mMax = 250; mDefault = 180; mFloat = false; break;
            case "rim_opposite_intensity": mMin = 0; mMax = 250; mDefault = 120; mFloat = false; break;
            case "rim_light_angle_range": mMin = 15; mMax = 100; mDefault = 70; mFloat = false; break;
            case "rim_glass_edge_width": mMin = 10; mMax = 240; mDefault = 80; mFloat = false; break;
            case "rim_glass_edge_pow": mMin = 5; mMax = 80; mDefault = 30; mFloat = false; break;
            default:
                throw new IllegalArgumentException("Unknown glass slider: " + key);
        }
    }

    /** Frosted and Clear each keep their own values: Clear's keys have the extra word. */
    static String lookKey(Context context, String key) {
        final boolean clear = Settings.Global.getInt(context.getContentResolver(),
                "graphium_glass_style", 2) == 1;
        return clear ? key.replaceFirst("^graphium_glass_", "graphium_glass_clear_") : key;
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final SliderPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) {
            pref.setMin(mMin);
            pref.setMax(mMax);
            pref.setSliderIncrement(1);
            pref.setUpdatesContinuously(false);
        }
    }

    private int defaultValue() {
        // Clear starts with a lighter tint.
        return mSettingKey.endsWith("tint_override_alpha")
                && lookKey(mContext, mSettingKey).contains("_clear_") ? 30 : mDefault;
    }

    @Override public int getSliderPosition() {
        final int value = mFloat
                ? Math.round(Settings.Global.getFloat(mContext.getContentResolver(), lookKey(mContext, mSettingKey),
                        defaultValue()))
                : Settings.Global.getInt(mContext.getContentResolver(), lookKey(mContext, mSettingKey), defaultValue());
        return Math.max(mMin, Math.min(mMax, value));
    }

    @Override public boolean setSliderPosition(int position) {
        if (position < mMin || position > mMax) return false;
        return mFloat
                ? Settings.Global.putFloat(mContext.getContentResolver(), lookKey(mContext, mSettingKey), position)
                : Settings.Global.putInt(mContext.getContentResolver(), lookKey(mContext, mSettingKey), position);
    }

    @Override public int getMax() { return mMax; }

    @Override public int getMin() { return mMin; }
}
