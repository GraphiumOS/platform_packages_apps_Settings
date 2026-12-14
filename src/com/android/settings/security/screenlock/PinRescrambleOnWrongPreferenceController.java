/*
 * Copyright (C) 2026 GraphiumOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.security.screenlock;

import android.content.Context;
import android.provider.Settings;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/**
 * Switch: shuffle the PIN keypad again after each wrong PIN. Only has an effect when "Scramble PIN
 * input layout" is on. Read by the keyguard in SystemUI (KeyguardPinBasedInputViewController).
 */
public class PinRescrambleOnWrongPreferenceController extends TogglePreferenceController {

    /** Must match KeyguardPinBasedInputViewController.RESCRAMBLE_ON_WRONG_SETTING. */
    private static final String SETTING_KEY = "scramble_pin_layout_on_wrong";

    public PinRescrambleOnWrongPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public boolean isChecked() {
        return Settings.Secure.getInt(mContext.getContentResolver(), SETTING_KEY, 0) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return Settings.Secure.putInt(mContext.getContentResolver(), SETTING_KEY,
                isChecked ? 1 : 0);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_security;
    }
}
