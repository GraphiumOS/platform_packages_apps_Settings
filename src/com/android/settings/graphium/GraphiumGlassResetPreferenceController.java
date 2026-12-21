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

import androidx.preference.Preference;

import com.android.settings.core.BasePreferenceController;

/** Puts the glass values of the look that is on back to their defaults. */
public class GraphiumGlassResetPreferenceController extends BasePreferenceController {
    private static final String[] KEYS = {
        "tint_override_enabled",
        "tint_override_mode",
        "tint_override_color",
        "tint_override_alpha",
        "radius_override_enabled",
        "radius_override_dp",
        "rim_enabled",
        "rim_style",
        "rim_color",
        "rim_strength",
        "rim_top_alpha",
        "rim_bottom_alpha",
        "rim_side_alpha",
        "rim_edge_width",
        "rim_glow_depth",
        "rim_glow_alpha",
        "rim_corner_width_scale",
        "rim_corner_alpha_scale",
        "rim_corner_taper_power",
        "rim_light_angle",
        "rim_light_intensity",
        "rim_opposite_intensity",
        "rim_light_angle_range",
        "rim_glass_edge_width",
        "rim_glass_edge_pow",
    };

    public GraphiumGlassResetPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public boolean handlePreferenceTreeClick(Preference preference) {
        if (!getPreferenceKey().equals(preference.getKey())) return false;
        for (String key : KEYS) {
            // An empty value is the default again.
            Settings.Global.putString(mContext.getContentResolver(),
                    GraphiumGlassSliderPreferenceController.lookKey(mContext,
                            "graphium_glass_" + key), null);
        }
        return true;
    }
}
