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

package com.android.settings.homepage;

import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Keeps the top-level Update / What's new category hidden whenever neither entry is visible,
 * avoiding empty padding above Network &amp; internet.
 */
final class TopLevelUpdatesCategorySync {
    static final String CATEGORY_KEY = "top_level_updates_whats_new_category";
    static final String KEY_UPDATE_AVAILABLE = "top_level_update_available";
    static final String KEY_WHATS_NEW = "top_level_whats_new";

    private TopLevelUpdatesCategorySync() {}

    static void sync(@Nullable PreferenceScreen screen) {
        if (screen == null) return;
        final PreferenceCategory category = screen.findPreference(CATEGORY_KEY);
        if (category == null) return;
        final Preference updatePref = screen.findPreference(KEY_UPDATE_AVAILABLE);
        final Preference whatsNewPref = screen.findPreference(KEY_WHATS_NEW);
        final boolean anyVisible = (updatePref != null && updatePref.isVisible())
                || (whatsNewPref != null && whatsNewPref.isVisible());
        category.setVisible(anyVisible);
    }
}
