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
import android.ext.settings.ExtSettings;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/**
 * Controls visibility and summary of the System Cloner entry in Settings.
 * Hides the entry (and excludes it from Settings search) in the Main space when stealth mode is
 * enabled, while always keeping it accessible inside the Clone space.
 */
public class SystemClonerEntryPreferenceController extends BasePreferenceController {

    public SystemClonerEntryPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        if (SystemClonerHelper.isInCloneSpace(mContext)) {
            return AVAILABLE;
        }
        if (!SystemClonerHelper.isMainSpace()) {
            return DISABLED_FOR_USER;
        }
        if (SystemClonerHelper.hasCloneSpace(mContext)
                && ExtSettings.SYSTEM_CLONE_HIDE_ENTRY.get(mContext)) {
            return CONDITIONALLY_UNAVAILABLE;
        }
        return AVAILABLE;
    }

    @Override
    public CharSequence getSummary() {
        if (SystemClonerHelper.isInCloneSpace(mContext)) {
            return mContext.getString(R.string.graphium_system_cloner_summary_in_clone);
        }
        if (SystemClonerHelper.hasCloneSpace(mContext)) {
            return mContext.getString(R.string.graphium_system_cloner_summary_active);
        }
        return mContext.getString(R.string.graphium_system_cloner_summary);
    }
}
