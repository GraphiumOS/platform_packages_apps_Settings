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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.ext.power.BatteryChargeLimit;
import android.os.BatteryManager;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Displays live battery and charging telemetry (power in watts, current, voltage, temperature,
 * battery health, and charge cycle count) in Settings > Battery and Settings > Graphium.
 */
public class BatteryLiveInfoPreferenceController extends BasePreferenceController
        implements DefaultLifecycleObserver {

    @Nullable
    private Preference mPreference;
    private boolean mRegistered;

    private final BroadcastReceiver mBatteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (mPreference != null) {
                mPreference.setSummary(buildSummary(intent));
            }
        }
    };

    public BatteryLiveInfoPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    @Override
    public void onResume(@NonNull LifecycleOwner owner) {
        if (!mRegistered) {
            Intent sticky = mContext.registerReceiver(mBatteryReceiver,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            mRegistered = true;
            if (mPreference != null && sticky != null) {
                mPreference.setSummary(buildSummary(sticky));
            }
        }
    }

    @Override
    public void onPause(@NonNull LifecycleOwner owner) {
        if (mRegistered) {
            mContext.unregisterReceiver(mBatteryReceiver);
            mRegistered = false;
        }
    }

    @Override
    public CharSequence getSummary() {
        Intent sticky = mContext.registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return sticky != null ? buildSummary(sticky) : "";
    }

    @Override
    public boolean handlePreferenceTreeClick(Preference preference) {
        if (!TextUtils.equals(preference.getKey(), getPreferenceKey())) {
            return super.handlePreferenceTreeClick(preference);
        }
        // In Settings > Graphium, tapping opens the full Battery page.
        if ("graphium_battery_live_info".equals(getPreferenceKey())) {
            mContext.startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY));
            return true;
        }
        return false;
    }

    private CharSequence buildSummary(Intent battery) {
        final int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        final int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        final int pct = (level >= 0 && scale > 0) ? (level * 100 / scale) : -1;
        final int status = battery.getIntExtra(BatteryManager.EXTRA_STATUS,
                BatteryManager.BATTERY_STATUS_UNKNOWN);
        final int plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        final int voltageMv = battery.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
        final int tempTenths = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
        final int health = battery.getIntExtra(BatteryManager.EXTRA_HEALTH,
                BatteryManager.BATTERY_HEALTH_UNKNOWN);
        final int cycles = battery.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1);

        final BatteryManager bm = mContext.getSystemService(BatteryManager.class);
        final int currentUa = bm != null
                ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                : Integer.MIN_VALUE;

        final List<String> parts = new ArrayList<>();

        // Status & charge optimization state
        final boolean isHoldingAtLimit = plugged != 0
                && status == BatteryManager.BATTERY_STATUS_NOT_CHARGING
                && BatteryChargeLimit.isOptimizationEnabled(mContext)
                && pct >= BatteryChargeLimit.CHARGE_LEVEL;
        if (isHoldingAtLimit) {
            parts.add(mContext.getString(R.string.battery_live_info_holding_limit,
                    BatteryChargeLimit.CHARGE_LEVEL));
        } else if (status == BatteryManager.BATTERY_STATUS_FULL) {
            parts.add(mContext.getString(R.string.battery_live_info_full));
        } else if (plugged != 0) {
            parts.add(mContext.getString(R.string.battery_live_info_charging, pct));
        } else if (pct >= 0) {
            parts.add(mContext.getString(R.string.battery_live_info_discharging, pct));
        }

        // Power / current / voltage
        if (voltageMv > 0 && currentUa != Integer.MIN_VALUE) {
            final float ma = Math.abs(currentUa / 1000f);
            final float volts = voltageMv / 1000f;
            final float watts = (ma / 1000f) * volts;
            if (watts >= 0.1f) {
                parts.add(String.format(Locale.getDefault(), "%.1f W (%.0f mA · %.2f V)",
                        watts, ma, volts));
            } else {
                parts.add(String.format(Locale.getDefault(), "%.2f V", volts));
            }
        } else if (voltageMv > 0) {
            parts.add(String.format(Locale.getDefault(), "%.2f V", voltageMv / 1000f));
        }

        // Temperature
        if (tempTenths != Integer.MIN_VALUE) {
            parts.add(String.format(Locale.getDefault(), "%.1f °C", tempTenths / 10f));
        }

        // Health (if notable) & cycle count
        String healthLabel = healthLabel(health);
        if (healthLabel != null) {
            parts.add(healthLabel);
        }
        if (cycles >= 0) {
            parts.add(mContext.getString(R.string.battery_live_info_cycles, cycles));
        }

        return TextUtils.join(" · ", parts);
    }

    @Nullable
    private String healthLabel(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                return mContext.getString(R.string.battery_live_info_health_good);
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                return mContext.getString(R.string.battery_live_info_health_overheat);
            case BatteryManager.BATTERY_HEALTH_COLD:
                return mContext.getString(R.string.battery_live_info_health_cold);
            case BatteryManager.BATTERY_HEALTH_DEAD:
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                return mContext.getString(R.string.battery_live_info_health_degraded);
            default:
                return null;
        }
    }
}
