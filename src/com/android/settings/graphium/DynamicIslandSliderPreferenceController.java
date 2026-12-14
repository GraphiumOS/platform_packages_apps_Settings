package com.android.settings.graphium;

import android.content.Context;
import android.ext.settings.ExtSettings;
import android.ext.settings.IntSetting;

import androidx.preference.PreferenceScreen;

import com.android.settings.core.SliderPreferenceController;
import com.android.settingslib.widget.SliderPreference;

/**
 * One slider of the Dynamic Island appearance. The preference key is the name of the setting, for
 * example "dynamic_island_width" for {@link ExtSettings#DYNAMIC_ISLAND_WIDTH}.
 */
public class DynamicIslandSliderPreferenceController extends SliderPreferenceController {
    private final IntSetting mSetting;
    private final int mMin;
    private final int mMax;
    private final int mStep;

    public DynamicIslandSliderPreferenceController(Context context, String key) {
        super(context, key);
        switch (key) {
            case "dynamic_island_transient_sec":
                mSetting = ExtSettings.DYNAMIC_ISLAND_TRANSIENT_SEC; mMin = 2; mMax = 10; mStep = 1;
                break;
            case "dynamic_island_animation":
                mSetting = ExtSettings.DYNAMIC_ISLAND_ANIMATION; mMin = 0; mMax = 100; mStep = 5;
                break;
            case "dynamic_island_width":
                mSetting = ExtSettings.DYNAMIC_ISLAND_WIDTH; mMin = 70; mMax = 140; mStep = 5;
                break;
            case "dynamic_island_height":
                mSetting = ExtSettings.DYNAMIC_ISLAND_HEIGHT; mMin = 80; mMax = 140; mStep = 5;
                break;
            case "dynamic_island_offset_x":
                mSetting = ExtSettings.DYNAMIC_ISLAND_OFFSET_X; mMin = -30; mMax = 30; mStep = 1;
                break;
            case "dynamic_island_offset_y":
                mSetting = ExtSettings.DYNAMIC_ISLAND_OFFSET_Y; mMin = 0; mMax = 48; mStep = 2;
                break;
            default:
                throw new IllegalArgumentException("Unknown Dynamic Island slider: " + key);
        }
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final SliderPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) {
            pref.setMin(mMin);
            pref.setMax(mMax);
            pref.setSliderIncrement(mStep);
            pref.setUpdatesContinuously(false);
        }
    }

    @Override public int getSliderPosition() {
        return Math.max(mMin, Math.min(mMax, mSetting.get(mContext)));
    }

    @Override public boolean setSliderPosition(int position) {
        if (position < mMin || position > mMax) return false;
        return mSetting.put(mContext, position);
    }

    @Override public int getMax() { return mMax; }

    @Override public int getMin() { return mMin; }
}
