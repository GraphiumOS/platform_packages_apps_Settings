/*
 * Copyright (C) 2026 GraphiumOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.security;

import android.app.Activity;
import android.app.settings.SettingsEnums;
import android.os.Bundle;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settings.core.SubSettingLauncher;
import com.android.settings.ext.RadioButtonPickerFragment2;

/**
 * Opens the USB-C port setting (the list of port modes) directly. Used by the "USB-C port is fully
 * enabled" reminder, through the
 * android.settings.USB_PORT_SECURITY action.
 */
public class UsbPortSecurityActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // The same setting is called "USB-C port and pogo pins" on devices with pogo pins
        String key = "usbc_port";
        int titleRes = R.string.usbc_port_title;
        UsbPortSecurityPrefController usbOnly = new UsbPortSecurityPrefController(this, key);
        if (usbOnly.getAvailabilityStatus() != BasePreferenceController.AVAILABLE) {
            key = "usbc_port_and_pogo_pins";
            titleRes = R.string.usbc_port_and_pogo_pins_title;
        }
        new SubSettingLauncher(this)
                .setDestination(RadioButtonPickerFragment2.class.getName())
                .setArguments(RadioButtonPickerFragment2.makeArgs(
                        UsbPortSecurityPrefController.class.getName(), key))
                .setTitleRes(titleRes)
                .setSourceMetricsCategory(SettingsEnums.PAGE_UNKNOWN)
                .launch();
        finish();
    }
}
