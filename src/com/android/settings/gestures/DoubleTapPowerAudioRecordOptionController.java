/*
 * Copyright (C) 2026 GraphiumOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.gestures;

import android.content.Context;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

/**
 * One option of the audio recording that the double press of the power button starts: the folder,
 * the quality, the maximum size and the maximum length. The values are read by the audio
 * recording service of SystemUI (AudioRecordService).
 */
public class DoubleTapPowerAudioRecordOptionController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {

    private static final String KEY_FOLDER = "audio_record_folder";
    private static final String KEY_QUALITY = "audio_record_quality";
    private static final String KEY_MAX_SIZE_MB = "audio_record_max_size_mb";
    private static final String KEY_MAX_MINUTES = "audio_record_max_minutes";

    private final String mSettingKey;
    private final String mDefaultValue;

    private DoubleTapPowerAudioRecordOptionController(Context context, String preferenceKey,
            String settingKey, String defaultValue) {
        super(context, preferenceKey);
        mSettingKey = settingKey;
        mDefaultValue = defaultValue;
    }

    /** The preference keys of the XML decide which setting a controller edits. */
    public DoubleTapPowerAudioRecordOptionController(Context context, String preferenceKey) {
        this(context, preferenceKey, settingKeyFor(preferenceKey), defaultFor(preferenceKey));
    }

    private static String settingKeyFor(String preferenceKey) {
        switch (preferenceKey) {
            case "audio_record_option_folder":
                return KEY_FOLDER;
            case "audio_record_option_quality":
                return KEY_QUALITY;
            case "audio_record_option_max_size":
                return KEY_MAX_SIZE_MB;
            default:
                return KEY_MAX_MINUTES;
        }
    }

    private static String defaultFor(String preferenceKey) {
        switch (preferenceKey) {
            case "audio_record_option_folder":
                return "";
            case "audio_record_option_quality":
                return "1";
            default:
                return "0";
        }
    }

    @Override
    public int getAvailabilityStatus() {
        return DoubleTapPowerSettingsUtils
                .isMultiTargetDoubleTapPowerButtonGestureAvailable(mContext)
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public void displayPreference(@NonNull PreferenceScreen screen) {
        super.displayPreference(screen);
        Preference preference = screen.findPreference(getPreferenceKey());
        if (preference != null) {
            preference.setOnPreferenceChangeListener(this);
        }
    }

    private String currentValue() {
        String value = Settings.Secure.getString(mContext.getContentResolver(), mSettingKey);
        return value == null ? mDefaultValue : value;
    }

    @Override
    public void updateState(@NonNull Preference preference) {
        super.updateState(preference);
        String value = currentValue();
        if (preference instanceof ListPreference) {
            ((ListPreference) preference).setValue(value);
        } else if (preference instanceof EditTextPreference) {
            EditTextPreference edit = (EditTextPreference) preference;
            edit.setText(value);
            edit.setSummary(TextUtils.isEmpty(value) ? "Recordings" : "Recordings/" + value);
        }
    }

    @Override
    public boolean onPreferenceChange(@NonNull Preference preference, Object newValue) {
        String value = newValue == null ? "" : newValue.toString().trim();
        Settings.Secure.putString(mContext.getContentResolver(), mSettingKey, value);
        if (preference instanceof EditTextPreference) {
            preference.setSummary(TextUtils.isEmpty(value) ? "Recordings" : "Recordings/" + value);
        }
        return true;
    }
}
