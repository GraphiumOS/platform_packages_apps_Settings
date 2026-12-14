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
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settingslib.core.lifecycle.LifecycleObserver;
import com.android.settingslib.core.lifecycle.events.OnStart;
import com.android.settingslib.core.lifecycle.events.OnStop;

/**
 * Displays a top-level "System update available" (or ready to install / restart) entry at the top
 * of Settings whenever the Updater discovers a newer build (including automatic Wi-Fi checks),
 * styled like Network &amp; internet. Tapping opens the animated System Update Center directly.
 */
public class TopLevelUpdateAvailablePreferenceController extends BasePreferenceController
        implements LifecycleObserver, OnStart, OnStop {

    private static final String TAG = "TopLevelUpdateAvail";
    private static final Uri STATUS_URI =
            Uri.parse("content://app.seamlessupdate.client.status/status");
    private static final String UPDATER_PKG = "app.seamlessupdate.client";
    private static final String ACTION_UPDATE_CENTER = "app.seamlessupdate.client.UPDATE_CENTER";

    private static final int STATE_NONE = 0;
    private static final int STATE_AVAILABLE = 1;
    private static final int STATE_DOWNLOADED = 2;
    private static final int STATE_WAITING_FOR_REBOOT = 3;

    private static final class UpdateSnapshot {
        final int state;
        final String build;
        final long size;
        final String source;

        UpdateSnapshot(int state, String build, long size, String source) {
            this.state = state;
            this.build = build != null ? build : "";
            this.size = size;
            this.source = source != null ? source : "";
        }
    }

    @Nullable private PreferenceScreen mScreen;
    @Nullable private Preference mPreference;
    private boolean mObserverRegistered = false;

    private final ContentObserver mObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            refreshUi();
        }
    };

    public TopLevelUpdateAvailablePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return queryStatus().state != STATE_NONE
                ? AVAILABLE
                : CONDITIONALLY_UNAVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mScreen = screen;
        mPreference = screen.findPreference(getPreferenceKey());
        refreshUi();
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        mPreference = preference;
        refreshUi();
    }

    @Override
    public void onStart() {
        if (!mObserverRegistered) {
            try {
                mContext.getContentResolver().registerContentObserver(STATUS_URI, true, mObserver);
                mObserverRegistered = true;
            } catch (Exception e) {
                Log.w(TAG, "Unable to observe Updater status", e);
            }
        }
        refreshUi();
    }

    @Override
    public void onStop() {
        if (mObserverRegistered) {
            try {
                mContext.getContentResolver().unregisterContentObserver(mObserver);
            } catch (Exception ignored) {}
            mObserverRegistered = false;
        }
    }

    @Override
    public boolean handlePreferenceTreeClick(Preference preference) {
        if (!TextUtils.equals(preference.getKey(), getPreferenceKey())) {
            return super.handlePreferenceTreeClick(preference);
        }
        Intent intent = new Intent(ACTION_UPDATE_CENTER).setPackage(UPDATER_PKG);
        if (intent.resolveActivity(mContext.getPackageManager()) == null) {
            intent = new Intent("android.settings.SYSTEM_UPDATE_SETTINGS");
        }
        try {
            mContext.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Failed to launch Update Center", e);
            return false;
        }
    }

    private void refreshUi() {
        if (mPreference == null) return;
        final UpdateSnapshot snap = queryStatus();
        final boolean visible = snap.state != STATE_NONE;
        mPreference.setVisible(visible);
        if (visible) {
            final String sizePart = snap.size > 0
                    ? " · " + Formatter.formatShortFileSize(mContext, snap.size)
                    : "";
            if (snap.state == STATE_WAITING_FOR_REBOOT) {
                mPreference.setTitle(R.string.top_level_update_reboot_title);
                mPreference.setSummary(!snap.build.isEmpty()
                        ? "GraphiumOS " + snap.build + " · "
                                + mContext.getString(R.string.top_level_update_reboot_summary)
                        : mContext.getString(R.string.top_level_update_reboot_summary));
            } else if (snap.state == STATE_DOWNLOADED) {
                mPreference.setTitle(R.string.top_level_update_downloaded_title);
                mPreference.setSummary(!snap.build.isEmpty()
                        ? "GraphiumOS " + snap.build + sizePart + " · Tap to install"
                        : mContext.getString(R.string.top_level_update_downloaded_summary));
            } else {
                mPreference.setTitle(R.string.top_level_update_available_title);
                mPreference.setSummary(!snap.build.isEmpty()
                        ? "GraphiumOS " + snap.build + sizePart
                        : mContext.getString(R.string.top_level_update_available_summary));
            }
        }
        TopLevelUpdatesCategorySync.sync(mScreen);
    }

    private UpdateSnapshot queryStatus() {
        try (Cursor c = mContext.getContentResolver().query(STATUS_URI, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                final int state = c.getInt(c.getColumnIndexOrThrow("state"));
                final String build = c.getString(c.getColumnIndexOrThrow("build"));
                final long size = c.getLong(c.getColumnIndexOrThrow("size"));
                final String source = c.getString(c.getColumnIndexOrThrow("source"));
                return new UpdateSnapshot(state, build, size, source);
            }
        } catch (Exception e) {
            Log.d(TAG, "Updater status unavailable: " + e.getMessage());
        }
        return new UpdateSnapshot(STATE_NONE, "", 0L, "");
    }
}
