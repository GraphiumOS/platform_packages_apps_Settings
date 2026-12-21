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

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

/** Choice lists for Graphium Glass (tint source, colors, rim style). */
public class GraphiumGlassListPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private final String mSettingKey;
    private final int mDefault;

    public GraphiumGlassListPreferenceController(Context context, String key) {
        super(context, key);
        mSettingKey = "graphium_glass_" + key;
        switch (key) {
            case "tint_override_mode": mDefault = 0; break;
            case "tint_override_color": mDefault = -12285185; break;
            case "rim_style": mDefault = 0; break;
            case "rim_color": mDefault = -1; break;
            default:
                throw new IllegalArgumentException("Unknown glass list: " + key);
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
        final ListPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) pref.setOnPreferenceChangeListener(this);
    }

    @Override public void updateState(Preference preference) {
        ((ListPreference) preference).setValue(Integer.toString(
                Settings.Global.getInt(mContext.getContentResolver(), lookKey(mContext, mSettingKey), mDefault)));
    }

    @Override public boolean onPreferenceChange(Preference preference, Object newValue) {
        return Settings.Global.putInt(mContext.getContentResolver(), lookKey(mContext, mSettingKey),
                Integer.parseInt((String) newValue));
    }
}
