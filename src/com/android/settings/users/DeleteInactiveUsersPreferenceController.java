/*
 * Copyright (C) 2026 GraphiumOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.users;

import android.content.Context;
import android.os.UserManager;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

/**
 * Delete the users that weren't used for a number of days. Only the owner (an admin user) sees it.
 * UserManagerService reads the value (DELETE_INACTIVE_USERS_DAYS_SETTING).
 */
public class DeleteInactiveUsersPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {

    /** Must match UserManagerService.DELETE_INACTIVE_USERS_DAYS_SETTING. */
    private static final String SETTING_KEY = "delete_inactive_profiles_days";

    public DeleteInactiveUsersPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        final UserManager um = mContext.getSystemService(UserManager.class);
        return um != null && um.isAdminUser() ? AVAILABLE : DISABLED_FOR_USER;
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
                    Settings.Global.getInt(mContext.getContentResolver(), SETTING_KEY, 0)));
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
        return Settings.Global.putInt(mContext.getContentResolver(), SETTING_KEY, value);
    }
}
