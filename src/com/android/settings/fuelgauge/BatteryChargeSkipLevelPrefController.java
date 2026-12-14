package com.android.settings.fuelgauge;

import android.content.Context;
import android.ext.power.BatteryChargeLimit;
import android.icu.text.NumberFormat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.ext.IntSettingPrefController;

/**
 * GraphiumOS: where "Charge now" on the "Charging until your first alarm" notification charges
 * to: 80% or 100%. Only shown while the charging mode is "Until first alarm", and updates live
 * when the charging mode changes.
 */
public class BatteryChargeSkipLevelPrefController extends IntSettingPrefController {

    @Nullable
    private Preference mPreference;
    @Nullable
    private Object mModeObserver;

    public BatteryChargeSkipLevelPrefController(Context ctx, String key) {
        super(ctx, key, BatteryChargeLimit.getSkipLevelSetting());
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    @Override
    public int getAvailabilityStatus() {
        int res = BatteryChargingOptimizationPrefController.getAvailabilityStatus(mContext);
        if (res == AVAILABLE && BatteryChargeLimit.getMode(mContext)
                != BatteryChargeLimit.MODE_UNTIL_ALARM) {
            return CONDITIONALLY_UNAVAILABLE;
        }
        return res;
    }

    @Override
    public void onResume(@NonNull LifecycleOwner owner) {
        super.onResume(owner);
        if (mModeObserver == null) {
            mModeObserver = BatteryChargeLimit.getModeSetting().registerObserver(
                    mContext, mContext.getMainThreadHandler(), setting -> refreshVisibility());
        }
        refreshVisibility();
    }

    @Override
    public void onPause(@NonNull LifecycleOwner owner) {
        super.onPause(owner);
        if (mModeObserver != null) {
            BatteryChargeLimit.getModeSetting().unregisterObserver(mContext, mModeObserver);
            mModeObserver = null;
        }
    }

    private void refreshVisibility() {
        if (mPreference != null) {
            boolean available = isAvailable();
            mPreference.setVisible(available);
            if (available) {
                updateState(mPreference);
            }
        }
    }

    @Override
    protected void getEntries(Entries entries) {
        NumberFormat pct = NumberFormat.getPercentInstance();
        entries.add(pct.format(0.8f), 80);
        entries.add(pct.format(1f), 100);
    }
}
