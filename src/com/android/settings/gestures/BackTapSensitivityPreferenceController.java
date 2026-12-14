package com.android.settings.gestures;

import android.content.Context;
import android.ext.settings.ExtSettings;
import android.hardware.Sensor;
import android.hardware.SensorManager;

import androidx.preference.PreferenceScreen;

import com.android.settings.core.SliderPreferenceController;
import com.android.settingslib.widget.SliderPreference;

/** Slider for {@link ExtSettings#BACK_TAP_SENSITIVITY}, 1 (firm) to 10 (light). */
public class BackTapSensitivityPreferenceController extends SliderPreferenceController {
    private static final int MIN = 1;
    private static final int MAX = 10;

    public BackTapSensitivityPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        final SensorManager sm = mContext.getSystemService(SensorManager.class);
        if (sm == null) return UNSUPPORTED_ON_DEVICE;
        final boolean hasSensor = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) != null
                || sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null;
        return hasSensor ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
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

    @Override
    public int getSliderPosition() {
        return Math.max(MIN, Math.min(MAX, ExtSettings.BACK_TAP_SENSITIVITY.get(mContext)));
    }

    @Override
    public boolean setSliderPosition(int position) {
        if (position < MIN || position > MAX) return false;
        return ExtSettings.BACK_TAP_SENSITIVITY.put(mContext, position);
    }

    @Override
    public int getMax() {
        return MAX;
    }

    @Override
    public int getMin() {
        return MIN;
    }
}
