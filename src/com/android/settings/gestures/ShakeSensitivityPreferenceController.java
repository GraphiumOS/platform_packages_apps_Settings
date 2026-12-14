package com.android.settings.gestures;

import android.content.Context;
import android.ext.settings.ExtSettings;

import androidx.preference.PreferenceScreen;

import com.android.settings.core.SliderPreferenceController;
import com.android.settingslib.widget.SliderPreference;

/** Slider for {@link android.provider.Settings.Secure#SHAKE_GESTURE_SENSITIVITY}, 1 to 10. */
public class ShakeSensitivityPreferenceController extends SliderPreferenceController {
    private static final int MIN = 1;
    private static final int MAX = 10;

    public ShakeSensitivityPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override public int getAvailabilityStatus() {
        return mContext.getSystemService(android.hardware.SensorManager.class)
                .getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER) != null
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final SliderPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) {
            pref.setMin(MIN);
            pref.setMax(MAX);
            pref.setSliderIncrement(1);
            pref.setTickVisible(true);
            pref.setUpdatesContinuously(false);
        }
    }

    @Override public int getSliderPosition() {
        return Math.max(MIN, Math.min(MAX, ExtSettings.SHAKE_GESTURE_SENSITIVITY.get(mContext)));
    }

    @Override public boolean setSliderPosition(int position) {
        if (position < MIN || position > MAX) return false;
        return ExtSettings.SHAKE_GESTURE_SENSITIVITY.put(mContext, position);
    }

    @Override public int getMax() { return MAX; }

    @Override public int getMin() { return MIN; }
}
