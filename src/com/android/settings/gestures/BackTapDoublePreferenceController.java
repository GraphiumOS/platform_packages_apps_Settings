package com.android.settings.gestures;

import android.content.Context;
import android.ext.settings.ExtSettings;
import android.hardware.Sensor;
import android.hardware.SensorManager;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

/** Chooses what a double tap on the back of the phone does ({@link ExtSettings#BACK_TAP_DOUBLE_ACTION}). */
public class BackTapDoublePreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {

    public BackTapDoublePreferenceController(Context context, String key) {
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
        final ListPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) pref.setOnPreferenceChangeListener(this);
    }

    @Override
    public void updateState(Preference preference) {
        ((ListPreference) preference).setValue(
                Integer.toString(ExtSettings.BACK_TAP_DOUBLE_ACTION.get(mContext)));
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        return ExtSettings.BACK_TAP_DOUBLE_ACTION.put(mContext, Integer.parseInt((String) newValue));
    }
}
