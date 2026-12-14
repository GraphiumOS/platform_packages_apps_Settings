package com.android.settings.graphium;

import android.content.Context;
import android.ext.settings.BoolSetting;
import android.ext.settings.ExtSettings;

import com.android.settings.core.TogglePreferenceController;

/**
 * Toggle preference controller backed by a GraphiumOS {@link BoolSetting} in {@link ExtSettings}.
 */
public class GraphiumBoolTogglePreferenceController extends TogglePreferenceController {
    private final BoolSetting mSetting;

    public GraphiumBoolTogglePreferenceController(Context context, String key) {
        super(context, key);
        mSetting = settingForKey(key);
    }

    private static BoolSetting settingForKey(String key) {
        switch (key) {
            case "privacy_indicator_sensors":
                return ExtSettings.PRIVACY_INDICATOR_SENSORS;
            case "volume_key_music_control":
                return ExtSettings.VOLUME_KEY_MUSIC_CONTROL;
            default:
                throw new IllegalArgumentException("Unknown Graphium bool toggle key: " + key);
        }
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public boolean isChecked() {
        return mSetting.get(mContext);
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return mSetting.put(mContext, isChecked);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return 0;
    }
}
