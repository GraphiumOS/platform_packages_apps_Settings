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

package com.android.settings.security;

import android.content.Context;
import android.ext.settings.UsbPortSecurity;

import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.ext.AutoOffSetting;
import com.android.settings.ext.IntSettingPrefController;
import com.android.settings.ext.RadioButtonPickerFragment2;

/** Timeout after which a USB-C port that was turned fully on goes back to its previous mode. */
public class UsbPortAutoRevertPrefController extends IntSettingPrefController {

    public UsbPortAutoRevertPrefController(Context ctx, String key) {
        super(ctx, key, UsbPortSecurity.AUTO_REVERT_TIMEOUT);
    }

    private final UsbPortLinkedPrefs mLinked = new UsbPortLinkedPrefs(mContext, this::updatePreference);

    @Override
    public void onResume(@androidx.annotation.NonNull androidx.lifecycle.LifecycleOwner owner) {
        super.onResume(owner);
        mLinked.start();
    }

    @Override
    public void onPause(@androidx.annotation.NonNull androidx.lifecycle.LifecycleOwner owner) {
        mLinked.stop();
        super.onPause(owner);
    }

    @Override
    public int getAvailabilityStatus() {
        int res = super.getAvailabilityStatus();
        if (res == AVAILABLE && !mContext.getResources().getBoolean(
                com.android.internal.R.bool.config_usbPortSecuritySupported)) {
            res = UNSUPPORTED_ON_DEVICE;
        }
        return res;
    }

    @Override
    public void addPrefsBeforeList(RadioButtonPickerFragment2 fragment, PreferenceScreen screen) {
        addFooterPreference(screen, R.string.usbc_port_auto_revert_footer);
    }

    @Override
    protected void getEntries(Entries entries) {
        AutoOffSetting.getEntries(entries);
    }
}
