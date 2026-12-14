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
import android.ext.settings.ExtSettings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

/**
 * "Pull-down from the status bar": which side opens quick settings directly. Shows the older
 * quick pull-down switch, when it is on, as "right: quick settings", and turns it off on a choice.
 */
public class GraphiumQuickPullDownPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {

    public GraphiumQuickPullDownPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final ListPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) pref.setOnPreferenceChangeListener(this);
    }

    private int current() {
        final int mode = ExtSettings.QUICK_PULL_DOWN_MODE.get(mContext);
        if (mode != 0) return mode;
        return ExtSettings.QUICK_PULL_DOWN.get(mContext) ? 1 : 0;
    }

    @Override public void updateState(Preference preference) {
        ((ListPreference) preference).setValue(Integer.toString(current()));
    }

    @Override public boolean onPreferenceChange(Preference preference, Object newValue) {
        ExtSettings.QUICK_PULL_DOWN.put(mContext, false);
        return ExtSettings.QUICK_PULL_DOWN_MODE.put(mContext, Integer.parseInt((String) newValue));
    }
}
