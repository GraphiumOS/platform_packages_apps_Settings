package com.android.settings.gestures;

import android.content.Context;
import android.ext.settings.ExtSettings;

import com.android.settings.core.TogglePreferenceController;

/** Switch for {@link android.provider.Settings.Secure#VOLUME_KEY_MUSIC_CONTROL}. */
public class VolumeKeyMusicControlPreferenceController extends TogglePreferenceController {
    public VolumeKeyMusicControlPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public boolean isChecked() {
        return ExtSettings.VOLUME_KEY_MUSIC_CONTROL.get(mContext);
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return ExtSettings.VOLUME_KEY_MUSIC_CONTROL.put(mContext, isChecked);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return 0;
    }
}
