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

package com.android.settings.fuelgauge;

import android.content.Context;
import android.content.Intent;
import android.ext.power.BatteryChargeLimit;
import android.os.UserHandle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

import vendor.google.google_battery.IGoogleBattery;

/**
 * One-tap "Charge to 100% once" action available in Settings > Battery and Settings > Graphium
 * whenever a charge optimization mode (Stop at 80% or Until first alarm) is active. Automatically
 * restores the configured charging mode when the charger is unplugged.
 */
public class BatteryChargeOncePrefController extends BasePreferenceController
        implements DefaultLifecycleObserver {

    private static final String ACTION_CHARGE_FULL_ONCE =
            "com.android.systemui.power.ACTION_CHARGE_FULL_ONCE";

    @Nullable
    private Preference mPreference;
    @Nullable
    private Object mModeObserver;

    public BatteryChargeOncePrefController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        int res = BatteryChargingOptimizationPrefController.getAvailabilityStatus(mContext);
        if (res != AVAILABLE) {
            return res;
        }
        return BatteryChargeLimit.isOptimizationEnabled(mContext)
                ? AVAILABLE
                : CONDITIONALLY_UNAVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    @Override
    public void onResume(@NonNull LifecycleOwner owner) {
        if (mModeObserver == null) {
            mModeObserver = BatteryChargeLimit.getModeSetting().registerObserver(
                    mContext, mContext.getMainThreadHandler(), setting -> refreshVisibility());
        }
        refreshVisibility();
    }

    @Override
    public void onPause(@NonNull LifecycleOwner owner) {
        if (mModeObserver != null) {
            BatteryChargeLimit.getModeSetting().unregisterObserver(mContext, mModeObserver);
            mModeObserver = null;
        }
    }

    private void refreshVisibility() {
        if (mPreference != null) {
            mPreference.setVisible(isAvailable());
        }
    }

    @Override
    public boolean handlePreferenceTreeClick(Preference preference) {
        if (!TextUtils.equals(preference.getKey(), getPreferenceKey())) {
            return super.handlePreferenceTreeClick(preference);
        }
        boolean applied = BatteryChargingOptimizationFragment.setChargingPolicy(
                IGoogleBattery.BatteryChargingPolicy.DEFAULT);
        if (applied) {
            Intent notifySysUi = new Intent(ACTION_CHARGE_FULL_ONCE)
                    .setPackage("com.android.systemui");
            mContext.sendBroadcastAsUser(notifySysUi, UserHandle.SYSTEM);
            Toast.makeText(mContext, R.string.charge_full_once_toast, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(mContext, R.string.charge_full_once_failed, Toast.LENGTH_SHORT).show();
        }
        return true;
    }
}
