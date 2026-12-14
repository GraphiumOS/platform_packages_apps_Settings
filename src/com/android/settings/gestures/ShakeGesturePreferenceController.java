package com.android.settings.gestures;

import android.content.Context;
import android.ext.settings.ExtSettings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

/** Chooses what shaking the phone does ({@link android.provider.Settings.Secure#SHAKE_GESTURE_ACTION}). */
public class ShakeGesturePreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    public ShakeGesturePreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override public int getAvailabilityStatus() {
        return mContext.getSystemService(android.hardware.SensorManager.class)
                .getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER) != null
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final ListPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) pref.setOnPreferenceChangeListener(this);
    }

    @Override public void updateState(Preference preference) {
        ((ListPreference) preference).setValue(
                Integer.toString(ExtSettings.SHAKE_GESTURE_ACTION.get(mContext)));
    }

    @Override public boolean onPreferenceChange(Preference preference, Object newValue) {
        return ExtSettings.SHAKE_GESTURE_ACTION.put(mContext, Integer.parseInt((String) newValue));
    }
}
