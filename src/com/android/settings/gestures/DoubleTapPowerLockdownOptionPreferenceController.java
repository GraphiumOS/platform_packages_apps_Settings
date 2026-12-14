/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.settings.gestures;

import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;
import com.android.settingslib.core.lifecycle.LifecycleObserver;
import com.android.settingslib.core.lifecycle.events.OnStart;
import com.android.settingslib.core.lifecycle.events.OnStop;

import java.util.Map;

/**
 * One switch in "Lockdown options": what the double tap power lockdown action turns off or
 * blocks besides locking the device. The switch's preference key selects the
 * Settings.Secure.LOCKDOWN_ACTION_* flag. Shown only while lockdown is the selected action.
 */
public class DoubleTapPowerLockdownOptionPreferenceController extends TogglePreferenceController
        implements LifecycleObserver, OnStart, OnStop {

    private static final Map<String, Integer> FLAGS = Map.of(
            "gesture_double_power_tap_lockdown_bluetooth",
            Settings.Secure.LOCKDOWN_ACTION_BLUETOOTH,
            "gesture_double_power_tap_lockdown_wifi", Settings.Secure.LOCKDOWN_ACTION_WIFI,
            "gesture_double_power_tap_lockdown_hotspot", Settings.Secure.LOCKDOWN_ACTION_HOTSPOT,
            "gesture_double_power_tap_lockdown_airplane",
            Settings.Secure.LOCKDOWN_ACTION_AIRPLANE_MODE,
            "gesture_double_power_tap_lockdown_microphone",
            Settings.Secure.LOCKDOWN_ACTION_MICROPHONE,
            "gesture_double_power_tap_lockdown_camera", Settings.Secure.LOCKDOWN_ACTION_CAMERA,
            "gesture_double_power_tap_lockdown_radios", Settings.Secure.LOCKDOWN_ACTION_RADIOS,
            "gesture_double_power_tap_lockdown_location",
            Settings.Secure.LOCKDOWN_ACTION_LOCATION);

    private final int mFlag;
    @Nullable private Preference mPreference;

    private final ContentObserver mSettingsObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean selfChange, @Nullable Uri uri) {
                    if (mPreference == null) return;
                    mPreference.setVisible(isAvailable());
                    updateState(mPreference);
                }
            };

    public DoubleTapPowerLockdownOptionPreferenceController(
            @NonNull Context context, @NonNull String preferenceKey) {
        super(context, preferenceKey);
        Integer flag = FLAGS.get(preferenceKey);
        if (flag == null) {
            throw new IllegalArgumentException("Unknown lockdown option key: " + preferenceKey);
        }
        mFlag = flag;
    }

    /** Visible only when the gesture is on and set to lockdown. */
    static int lockdownOptionsAvailability(@NonNull Context context) {
        if (!DoubleTapPowerSettingsUtils.isMultiTargetDoubleTapPowerButtonGestureAvailable(
                context)) {
            return UNSUPPORTED_ON_DEVICE;
        }
        return DoubleTapPowerSettingsUtils.isDoubleTapPowerButtonGestureEnabled(context)
                && DoubleTapPowerSettingsUtils
                        .isDoubleTapPowerButtonGestureForLockdownEnabled(context)
                ? AVAILABLE
                : CONDITIONALLY_UNAVAILABLE;
    }

    @Override
    public int getAvailabilityStatus() {
        return lockdownOptionsAvailability(mContext);
    }

    @Override
    public void displayPreference(@NonNull PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    @Override
    public boolean isChecked() {
        return (DoubleTapPowerSettingsUtils.getLockdownActions(mContext) & mFlag) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return DoubleTapPowerSettingsUtils.setLockdownAction(mContext, mFlag, isChecked);
    }

    @Override
    public void onStart() {
        DoubleTapPowerSettingsUtils.registerObserver(mContext, mSettingsObserver);
    }

    @Override
    public void onStop() {
        DoubleTapPowerSettingsUtils.unregisterObserver(mContext, mSettingsObserver);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }
}
