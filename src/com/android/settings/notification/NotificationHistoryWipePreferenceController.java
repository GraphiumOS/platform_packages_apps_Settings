/*
 * Copyright (C) 2026 GraphiumOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.notification;

import android.content.Context;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

/**
 * When the notification history is deleted: never, in lockdown mode, after a reboot or both. The
 * value is a bit mask that NotificationHistoryManager reads (1 lockdown, 2 reboot).
 */
public class NotificationHistoryWipePreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {

    /** Must match NotificationHistoryManager.WIPE_SETTING. */
    private static final String SETTING_KEY = "notification_history_wipe";

    public NotificationHistoryWipePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(@NonNull PreferenceScreen screen) {
        super.displayPreference(screen);
        Preference preference = screen.findPreference(getPreferenceKey());
        if (preference != null) {
            preference.setOnPreferenceChangeListener(this);
        }
    }

    @Override
    public void updateState(@NonNull Preference preference) {
        super.updateState(preference);
        if (preference instanceof ListPreference) {
            ((ListPreference) preference).setValue(String.valueOf(
                    Settings.Secure.getInt(mContext.getContentResolver(), SETTING_KEY, 0)));
        }
    }

    @Override
    public boolean onPreferenceChange(@NonNull Preference preference, Object newValue) {
        int value;
        try {
            value = Integer.parseInt(String.valueOf(newValue));
        } catch (NumberFormatException e) {
            return false;
        }
        return Settings.Secure.putInt(mContext.getContentResolver(), SETTING_KEY, value);
    }
}
