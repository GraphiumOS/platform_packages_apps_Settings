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

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settingslib.core.lifecycle.LifecycleObserver;
import com.android.settingslib.core.lifecycle.events.OnResume;

/**
 * Controls the top-level "What's new" preference styled identically to Network &amp; internet,
 * with one-tap dismissal and automatic reappear when a newer release updates {@code whats_new.txt}.
 */
public class TopLevelWhatsNewPreferenceController extends BasePreferenceController
        implements LifecycleObserver, OnResume {

    @Nullable private PreferenceScreen mScreen;
    @Nullable private Preference mPreference;

    public TopLevelWhatsNewPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return WhatsNewCard.shouldShowEntry(mContext)
                ? AVAILABLE
                : CONDITIONALLY_UNAVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mScreen = screen;
        mPreference = screen.findPreference(getPreferenceKey());
        if (mPreference instanceof WhatsNewHomepagePreference) {
            ((WhatsNewHomepagePreference) mPreference).setOnDismissListener(this::dismissNow);
        }
        refreshUi();
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        mPreference = preference;
        refreshUi();
    }

    @Override
    public void onResume() {
        refreshUi();
    }

    private void dismissNow() {
        final WhatsNewCard.ReleaseNotes notes = WhatsNewCard.readNotes();
        if (notes != null) {
            WhatsNewCard.dismiss(mContext, notes.id);
        }
        Toast.makeText(mContext, R.string.whats_new_dismissed_toast, Toast.LENGTH_SHORT).show();
        refreshUi();
    }

    private void refreshUi() {
        if (mPreference == null) return;
        final WhatsNewCard.ReleaseNotes notes = WhatsNewCard.readNotes();
        final boolean show = notes != null && !WhatsNewCard.isDismissed(mContext, notes.id);
        mPreference.setVisible(show);
        if (show) {
            mPreference.setSummary(mContext.getString(
                    R.string.whats_new_entry_summary, notes.id, notes.items.size()));
        }
        TopLevelUpdatesCategorySync.sync(mScreen);
    }
}
