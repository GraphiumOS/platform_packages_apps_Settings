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
import android.ext.settings.IntSetting;

import androidx.preference.PreferenceScreen;

import com.android.settings.core.SliderPreferenceController;
import com.android.settingslib.widget.SliderPreference;

/** Percent sliders for the glass background of quick settings. */
public class GraphiumQsGlassSliderPreferenceController extends SliderPreferenceController {
    private static final int MAX = 100;
    private static final int STEP = 5;

    private final IntSetting mSetting;

    public GraphiumQsGlassSliderPreferenceController(Context context, String key) {
        super(context, key);
        switch (key) {
            case "qs_glass_transparency":
                mSetting = ExtSettings.QS_GLASS_TRANSPARENCY;
                break;
            case "qs_glass_blur":
                mSetting = ExtSettings.QS_GLASS_BLUR;
                break;
            default:
                throw new IllegalArgumentException("Unknown glass slider: " + key);
        }
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final SliderPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) {
            pref.setMin(0);
            pref.setMax(MAX);
            pref.setSliderIncrement(STEP);
            pref.setUpdatesContinuously(false);
        }
    }

    @Override public int getSliderPosition() {
        return Math.max(0, Math.min(MAX, mSetting.get(mContext)));
    }

    @Override public boolean setSliderPosition(int position) {
        if (position < 0 || position > MAX) return false;
        return mSetting.put(mContext, position);
    }

    @Override public int getMax() { return MAX; }

    @Override public int getMin() { return 0; }
}
