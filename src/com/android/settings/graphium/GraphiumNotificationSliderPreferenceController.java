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

/** Sliders for the look of notifications. */
public class GraphiumNotificationSliderPreferenceController extends SliderPreferenceController {
    private final IntSetting mSetting;
    private final int mMax;
    private final int mStep;

    public GraphiumNotificationSliderPreferenceController(Context context, String key) {
        super(context, key);
        switch (key) {
            case "notification_row_alpha":
                mSetting = ExtSettings.NOTIFICATION_ROW_ALPHA; mMax = 100; mStep = 5;
                break;
            case "notification_border_width":
                mSetting = ExtSettings.NOTIFICATION_BORDER_WIDTH; mMax = 6; mStep = 1;
                break;
            case "notification_border_alpha":
                mSetting = ExtSettings.NOTIFICATION_BORDER_ALPHA; mMax = 100; mStep = 5;
                break;
            case "notification_tint":
                mSetting = ExtSettings.NOTIFICATION_TINT; mMax = 60; mStep = 5;
                break;
            default:
                throw new IllegalArgumentException("Unknown notification slider: " + key);
        }
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final SliderPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) {
            pref.setMin(0);
            pref.setMax(mMax);
            pref.setSliderIncrement(mStep);
            pref.setUpdatesContinuously(false);
        }
    }

    @Override public int getSliderPosition() {
        return Math.max(0, Math.min(mMax, mSetting.get(mContext)));
    }

    @Override public boolean setSliderPosition(int position) {
        if (position < 0 || position > mMax) return false;
        return mSetting.put(mContext, position);
    }

    @Override public int getMax() { return mMax; }

    @Override public int getMin() { return 0; }
}
