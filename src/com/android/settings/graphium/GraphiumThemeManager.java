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

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;

import com.google.android.material.color.ColorResourcesOverride;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Manages the optional Graphium color-only theme for Settings.
 *
 * <p>When enabled, this replaces the dynamic system color tokens (package {@code android}) in an
 * activity-scoped {@link android.content.res.Resources} instance and applies a color-only
 * ThemeOverlay, leaving all Settings layouts, typography, and widgets unchanged. When disabled,
 * activities receive the untouched base context so System dynamic colors are restored immediately.
 */
public final class GraphiumThemeManager {

    private static final String TAG = "GraphiumThemeManager";
    private static final String PREFS_NAME = "graphium_settings_theme";
    private static final String KEY_USE_GRAPHIUM_THEME = "use_graphium_theme";

    /**
     * Maps framework {@code android.R.color.system_*} tokens (package {@code 0x01} only) to the
     * Graphium Oceanic Material 3 Expressive tonal palette (both Light and Dark semantic tokens).
     */
    private static final Map<Integer, Integer> GRAPHIUM_SYSTEM_COLOR_MAP = buildColorMap();

    private GraphiumThemeManager() {}

    /** Returns {@code true} if the user opted into the Graphium color theme for Settings. */
    public static boolean isGraphiumThemeEnabled(@Nullable Context context) {
        if (context == null) {
            return false;
        }
        try {
            final SharedPreferences prefs =
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            return prefs.getBoolean(KEY_USE_GRAPHIUM_THEME, false);
        } catch (RuntimeException e) {
            // Safe fallback (e.g. direct boot before credential-encrypted storage is available).
            return false;
        }
    }

    /** Persists whether Settings should use the Graphium color theme. */
    public static void setGraphiumThemeEnabled(@NonNull Context context, boolean enabled) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_USE_GRAPHIUM_THEME, enabled)
                    .apply();
        } catch (RuntimeException e) {
            Log.w(TAG, "Failed to persist Graphium Settings theme preference", e);
        }
    }

    /**
     * Wraps {@code base} in an isolated {@link android.view.ContextThemeWrapper} with a
     * {@link android.content.res.loader.ResourcesLoader} overriding system palette tokens when
     * Graphium color theming is enabled. Call from {@link Activity#attachBaseContext(Context)}.
     */
    @NonNull
    public static Context wrapContext(@NonNull Context base) {
        if (!isGraphiumThemeEnabled(base)) {
            return base;
        }
        try {
            final ColorResourcesOverride override = ColorResourcesOverride.getInstance();
            if (override != null) {
                return override.wrapContextIfPossible(base, GRAPHIUM_SYSTEM_COLOR_MAP);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to wrap context with Graphium color resources", t);
        }
        return base;
    }

    /**
     * Applies the color-only {@link R.style#ThemeOverlay_Settings_Graphium} overlay to
     * {@code activity} if Graphium theming is enabled. Call right after {@code setTheme(...)}.
     */
    public static void applyThemeOverlayIfEnabled(@NonNull Activity activity) {
        if (!isGraphiumThemeEnabled(activity)) {
            return;
        }
        activity.getTheme().applyStyle(R.style.ThemeOverlay_Settings_Graphium, /* force= */ true);
    }

    private static Map<Integer, Integer> buildColorMap() {
        final Map<Integer, Integer> map = new HashMap<>();

        // Primary tonal palette (Graphium Oceanic Blue/Cyan)
        map.put(android.R.color.system_accent1_0, 0xFFFFFFFF);
        map.put(android.R.color.system_accent1_10, 0xFFF6FAFE);
        map.put(android.R.color.system_accent1_50, 0xFFE5F3FF);
        map.put(android.R.color.system_accent1_100, 0xFFCAE6FF);
        map.put(android.R.color.system_accent1_200, 0xFF8FD0FF);
        map.put(android.R.color.system_accent1_300, 0xFF5FB8F5);
        map.put(android.R.color.system_accent1_400, 0xFF2B9BD9);
        map.put(android.R.color.system_accent1_500, 0xFF007EB6);
        map.put(android.R.color.system_accent1_600, 0xFF006493);
        map.put(android.R.color.system_accent1_700, 0xFF004B6F);
        map.put(android.R.color.system_accent1_800, 0xFF00344E);
        map.put(android.R.color.system_accent1_900, 0xFF001E30);
        map.put(android.R.color.system_accent1_1000, 0xFF000000);

        // Secondary tonal palette (Cool Slate Blue)
        map.put(android.R.color.system_accent2_0, 0xFFFFFFFF);
        map.put(android.R.color.system_accent2_10, 0xFFF6FAFE);
        map.put(android.R.color.system_accent2_50, 0xFFE9F2FA);
        map.put(android.R.color.system_accent2_100, 0xFFD2E5F5);
        map.put(android.R.color.system_accent2_200, 0xFFB5C9D8);
        map.put(android.R.color.system_accent2_300, 0xFF99AEBD);
        map.put(android.R.color.system_accent2_400, 0xFF7D92A1);
        map.put(android.R.color.system_accent2_500, 0xFF657987);
        map.put(android.R.color.system_accent2_600, 0xFF4F616E);
        map.put(android.R.color.system_accent2_700, 0xFF364955);
        map.put(android.R.color.system_accent2_800, 0xFF20333E);
        map.put(android.R.color.system_accent2_900, 0xFF0B1E29);
        map.put(android.R.color.system_accent2_1000, 0xFF000000);

        // Tertiary tonal palette (Soft Indigo Accent)
        map.put(android.R.color.system_accent3_0, 0xFFFFFFFF);
        map.put(android.R.color.system_accent3_10, 0xFFFCF8FF);
        map.put(android.R.color.system_accent3_50, 0xFFF4EEFF);
        map.put(android.R.color.system_accent3_100, 0xFFE8DDFF);
        map.put(android.R.color.system_accent3_200, 0xFFCCC0EA);
        map.put(android.R.color.system_accent3_300, 0xFFB0A4CE);
        map.put(android.R.color.system_accent3_400, 0xFF9489B2);
        map.put(android.R.color.system_accent3_500, 0xFF7B7098);
        map.put(android.R.color.system_accent3_600, 0xFF62597E);
        map.put(android.R.color.system_accent3_700, 0xFF4A4164);
        map.put(android.R.color.system_accent3_800, 0xFF332B4C);
        map.put(android.R.color.system_accent3_900, 0xFF1E1637);
        map.put(android.R.color.system_accent3_1000, 0xFF000000);

        // Neutral tonal palette (Graphium Cool Slate Surfaces)
        map.put(android.R.color.system_neutral1_0, 0xFFFFFFFF);
        map.put(android.R.color.system_neutral1_10, 0xFFF6FAFE);
        map.put(android.R.color.system_neutral1_50, 0xFFEAEFF4);
        map.put(android.R.color.system_neutral1_100, 0xFFDFE3E8);
        map.put(android.R.color.system_neutral1_200, 0xFFC5CCD3);
        map.put(android.R.color.system_neutral1_300, 0xFFA9B1B8);
        map.put(android.R.color.system_neutral1_400, 0xFF8D969D);
        map.put(android.R.color.system_neutral1_500, 0xFF727B82);
        map.put(android.R.color.system_neutral1_600, 0xFF576067);
        map.put(android.R.color.system_neutral1_700, 0xFF3E474E);
        map.put(android.R.color.system_neutral1_800, 0xFF242B31);
        map.put(android.R.color.system_neutral1_900, 0xFF171C20);
        map.put(android.R.color.system_neutral1_1000, 0xFF090F13);

        // Neutral Variant tonal palette
        map.put(android.R.color.system_neutral2_0, 0xFFFFFFFF);
        map.put(android.R.color.system_neutral2_10, 0xFFF6FAFE);
        map.put(android.R.color.system_neutral2_50, 0xFFEAEFF4);
        map.put(android.R.color.system_neutral2_100, 0xFFDCE3EA);
        map.put(android.R.color.system_neutral2_200, 0xFFC0C7CE);
        map.put(android.R.color.system_neutral2_300, 0xFFA4ACB3);
        map.put(android.R.color.system_neutral2_400, 0xFF88929A);
        map.put(android.R.color.system_neutral2_500, 0xFF70787F);
        map.put(android.R.color.system_neutral2_600, 0xFF565F67);
        map.put(android.R.color.system_neutral2_700, 0xFF40484F);
        map.put(android.R.color.system_neutral2_800, 0xFF293138);
        map.put(android.R.color.system_neutral2_900, 0xFF141C22);
        map.put(android.R.color.system_neutral2_1000, 0xFF090F13);

        // Semantic Light tokens (API 34+ SettingsLib & Material3 dynamic colors)
        map.put(android.R.color.system_primary_light, 0xFF006493);
        map.put(android.R.color.system_on_primary_light, 0xFFFFFFFF);
        map.put(android.R.color.system_primary_container_light, 0xFFCAE6FF);
        map.put(android.R.color.system_on_primary_container_light, 0xFF001E30);
        map.put(android.R.color.system_inverse_primary_light, 0xFF8FD0FF);
        map.put(android.R.color.system_secondary_light, 0xFF4F616E);
        map.put(android.R.color.system_on_secondary_light, 0xFFFFFFFF);
        map.put(android.R.color.system_secondary_container_light, 0xFFD2E5F5);
        map.put(android.R.color.system_on_secondary_container_light, 0xFF0B1E29);
        map.put(android.R.color.system_tertiary_light, 0xFF62597E);
        map.put(android.R.color.system_on_tertiary_light, 0xFFFFFFFF);
        map.put(android.R.color.system_tertiary_container_light, 0xFFE8DDFF);
        map.put(android.R.color.system_on_tertiary_container_light, 0xFF1E1637);
        map.put(android.R.color.system_error_light, 0xFFBA1A1A);
        map.put(android.R.color.system_on_error_light, 0xFFFFFFFF);
        map.put(android.R.color.system_error_container_light, 0xFFFFDAD6);
        map.put(android.R.color.system_on_error_container_light, 0xFF410002);
        map.put(android.R.color.system_background_light, 0xFFF6FAFE);
        map.put(android.R.color.system_on_background_light, 0xFF171C20);
        map.put(android.R.color.system_surface_light, 0xFFF6FAFE);
        map.put(android.R.color.system_on_surface_light, 0xFF171C20);
        map.put(android.R.color.system_surface_variant_light, 0xFFDCE3EA);
        map.put(android.R.color.system_on_surface_variant_light, 0xFF40484F);
        map.put(android.R.color.system_surface_bright_light, 0xFFFFFFFF);
        map.put(android.R.color.system_surface_dim_light, 0xFFD6DCE2);
        map.put(android.R.color.system_surface_container_lowest_light, 0xFFFFFFFF);
        map.put(android.R.color.system_surface_container_low_light, 0xFFF0F4F8);
        map.put(android.R.color.system_surface_container_light, 0xFFEAEFF4);
        map.put(android.R.color.system_surface_container_high_light, 0xFFE4E9EE);
        map.put(android.R.color.system_surface_container_highest_light, 0xFFDFE3E8);
        map.put(android.R.color.system_inverse_surface_light, 0xFF2C3135);
        map.put(android.R.color.system_inverse_on_surface_light, 0xFFEDF1F6);
        map.put(android.R.color.system_outline_light, 0xFF70787F);
        map.put(android.R.color.system_outline_variant_light, 0xFFC0C7CE);
        map.put(android.R.color.system_surface_tint_light, 0xFF006493);
        map.put(android.R.color.system_control_activated_light, 0xFF006493);
        map.put(android.R.color.system_control_normal_light, 0xFF40484F);

        // Semantic Dark tokens (API 34+ SettingsLib & Material3 dynamic colors)
        map.put(android.R.color.system_primary_dark, 0xFF8FD0FF);
        map.put(android.R.color.system_on_primary_dark, 0xFF00344E);
        map.put(android.R.color.system_primary_container_dark, 0xFF004B6F);
        map.put(android.R.color.system_on_primary_container_dark, 0xFFCAE6FF);
        map.put(android.R.color.system_inverse_primary_dark, 0xFF006493);
        map.put(android.R.color.system_secondary_dark, 0xFFB5C9D8);
        map.put(android.R.color.system_on_secondary_dark, 0xFF20333E);
        map.put(android.R.color.system_secondary_container_dark, 0xFF364955);
        map.put(android.R.color.system_on_secondary_container_dark, 0xFFD1E5F5);
        map.put(android.R.color.system_tertiary_dark, 0xFFCCC0EA);
        map.put(android.R.color.system_on_tertiary_dark, 0xFF332B4C);
        map.put(android.R.color.system_tertiary_container_dark, 0xFF4A4164);
        map.put(android.R.color.system_on_tertiary_container_dark, 0xFFE8DDFF);
        map.put(android.R.color.system_error_dark, 0xFFFFB4AB);
        map.put(android.R.color.system_on_error_dark, 0xFF690005);
        map.put(android.R.color.system_error_container_dark, 0xFF93000A);
        map.put(android.R.color.system_on_error_container_dark, 0xFFFFDAD6);
        map.put(android.R.color.system_background_dark, 0xFF0E1419);
        map.put(android.R.color.system_on_background_dark, 0xFFDEE3E8);
        map.put(android.R.color.system_surface_dark, 0xFF0E1419);
        map.put(android.R.color.system_on_surface_dark, 0xFFDEE3E8);
        map.put(android.R.color.system_surface_variant_dark, 0xFF3E4850);
        map.put(android.R.color.system_on_surface_variant_dark, 0xFFBEC8D0);
        map.put(android.R.color.system_surface_bright_dark, 0xFF242B31);
        map.put(android.R.color.system_surface_dim_dark, 0xFF0E1419);
        map.put(android.R.color.system_surface_container_lowest_dark, 0xFF090F13);
        map.put(android.R.color.system_surface_container_low_dark, 0xFF161C21);
        map.put(android.R.color.system_surface_container_dark, 0xFF1A2026);
        map.put(android.R.color.system_surface_container_high_dark, 0xFF242B31);
        map.put(android.R.color.system_surface_container_highest_dark, 0xFF2F363C);
        map.put(android.R.color.system_inverse_surface_dark, 0xFFDEE3E8);
        map.put(android.R.color.system_inverse_on_surface_dark, 0xFF2C3135);
        map.put(android.R.color.system_outline_dark, 0xFF88929A);
        map.put(android.R.color.system_outline_variant_dark, 0xFF3E4850);
        map.put(android.R.color.system_surface_tint_dark, 0xFF8FD0FF);
        map.put(android.R.color.system_control_activated_dark, 0xFF8FD0FF);
        map.put(android.R.color.system_control_normal_dark, 0xFFBEC8D0);

        // Fixed accent tokens
        map.put(android.R.color.system_primary_fixed, 0xFFCAE6FF);
        map.put(android.R.color.system_primary_fixed_dim, 0xFF8FD0FF);
        map.put(android.R.color.system_on_primary_fixed, 0xFF001E30);
        map.put(android.R.color.system_on_primary_fixed_variant, 0xFF004B6F);
        map.put(android.R.color.system_secondary_fixed, 0xFFD2E5F5);
        map.put(android.R.color.system_secondary_fixed_dim, 0xFFB5C9D8);
        map.put(android.R.color.system_on_secondary_fixed, 0xFF0B1E29);
        map.put(android.R.color.system_on_secondary_fixed_variant, 0xFF364955);
        map.put(android.R.color.system_tertiary_fixed, 0xFFE8DDFF);
        map.put(android.R.color.system_tertiary_fixed_dim, 0xFFCCC0EA);
        map.put(android.R.color.system_on_tertiary_fixed, 0xFF1E1637);
        map.put(android.R.color.system_on_tertiary_fixed_variant, 0xFF4A4164);

        return Collections.unmodifiableMap(map);
    }
}
