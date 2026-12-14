package com.android.settings.gestures;

import android.content.Context;
import android.ext.settings.ExtSettings;

import com.android.settings.core.TogglePreferenceController;

/** Switch for {@link android.provider.Settings.Secure#THREE_FINGER_SCREENSHOT}. */
public class ThreeFingerScreenshotPreferenceController extends TogglePreferenceController {
    public ThreeFingerScreenshotPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public boolean isChecked() {
        return ExtSettings.THREE_FINGER_SCREENSHOT.get(mContext);
    }

    @Override public boolean setChecked(boolean isChecked) {
        return ExtSettings.THREE_FINGER_SCREENSHOT.put(mContext, isChecked);
    }

    @Override public int getSliceHighlightMenuRes() { return 0; }
}
