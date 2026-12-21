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

package com.android.settings.graphium;

import android.content.Context;
import android.provider.Settings;

import com.android.settings.core.TogglePreferenceController;

/**
 * The Frosted and Clear switches plus the plain on/off options of Graphium Glass. Frosted and Clear
 * share one stored value, so only one can be on and both off is the normal look.
 */
public class GraphiumGlassTogglePreferenceController extends TogglePreferenceController {
    static final String STYLE_KEY = "graphium_glass_style";
    private static final int OFF = 0;
    private static final int CLEAR = 1;
    private static final int FROSTED = 2;

    private final String mSettingKey;
    private final int mStyle;
    private final int mDefault;

    public GraphiumGlassTogglePreferenceController(Context context, String key) {
        super(context, key);
        switch (key) {
            case "glass_frosted":
                mStyle = FROSTED; mSettingKey = STYLE_KEY; mDefault = FROSTED; break;
            case "glass_system_surfaces":
                mStyle = 0; mSettingKey = "graphium_glass_system_surfaces"; mDefault = 1; break;
            case "glass_launcher":
                mStyle = 0; mSettingKey = "graphium_glass_launcher_enabled"; mDefault = 1; break;
            case "glass_rows":
                mStyle = 0; mSettingKey = "graphium_glass_rows_enabled"; mDefault = 1; break;
            case "glass_rows_blur":
                mStyle = 0; mSettingKey = "graphium_glass_rows_blur"; mDefault = 0; break;
            case "glass_sysui_dialogs":
                mStyle = 0; mSettingKey = "graphium_glass_sysui_dialogs"; mDefault = 0; break;
            case "glass_clear":
                mStyle = CLEAR; mSettingKey = STYLE_KEY; mDefault = FROSTED; break;
            case "dialog_enabled": mStyle = 0; mSettingKey = "graphium_glass_dialog_enabled"; mDefault = 1; break;
            case "tint_override_enabled": mStyle = 0; mSettingKey = "graphium_glass_tint_override_enabled"; mDefault = 0; break;
            case "radius_override_enabled": mStyle = 0; mSettingKey = "graphium_glass_radius_override_enabled"; mDefault = 0; break;
            case "rim_enabled": mStyle = 0; mSettingKey = "graphium_glass_rim_enabled"; mDefault = 0; break;
            default:
                throw new IllegalArgumentException("Unknown glass switch: " + key);
        }
    }

    /** Frosted and Clear each keep their own values: Clear's keys have the extra word. */
    static String lookKey(Context context, String key) {
        final boolean clear = Settings.Global.getInt(context.getContentResolver(),
                "graphium_glass_style", 2) == 1;
        return clear ? key.replaceFirst("^graphium_glass_", "graphium_glass_clear_") : key;
    }

    private String settingKey() {
        return mSettingKey.equals(STYLE_KEY) || mSettingKey.endsWith("dialog_enabled")
                || mSettingKey.endsWith("system_surfaces") || mSettingKey.endsWith("launcher_enabled")
                || mSettingKey.endsWith("rows_enabled") || mSettingKey.endsWith("rows_blur")
                || mSettingKey.endsWith("sysui_dialogs")
                ? mSettingKey : lookKey(mContext, mSettingKey);
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public boolean isChecked() {
        final int value = Settings.Global.getInt(mContext.getContentResolver(), settingKey(),
                mDefault);
        return mStyle != 0 ? value == mStyle : value != 0;
    }

    @Override public boolean setChecked(boolean isChecked) {
        final int value = mStyle != 0 ? (isChecked ? mStyle : OFF) : (isChecked ? 1 : 0);
        return Settings.Global.putInt(mContext.getContentResolver(), settingKey(), value);
    }

    @Override public int getSliceHighlightMenuRes() { return 0; }
}
