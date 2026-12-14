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
import android.content.om.IOverlayManager;
import android.content.om.OverlayInfo;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.UserHandle;
import android.text.TextUtils;
import android.util.Log;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

import java.util.List;

/**
 * One framework overlay out of a GraphiumOS category, such as the progress bar styles. The list's
 * values are overlay package names; the empty value turns them all off.
 */
public class GraphiumOverlayCategoryPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private static final String TAG = "GraphiumOverlay";
    private static final String TARGET = "android";

    private final String mCategory;
    private final IOverlayManager mOverlayManager;

    public GraphiumOverlayCategoryPreferenceController(Context context, String key) {
        super(context, key);
        switch (key) {
            case "progress_bar_style":
                mCategory = "org.graphium.overlay.progress_bar";
                break;
            default:
                throw new IllegalArgumentException("Unknown Graphium overlay key: " + key);
        }
        mOverlayManager = IOverlayManager.Stub.asInterface(
                ServiceManager.getService(Context.OVERLAY_SERVICE));
    }

    @Override
    public int getAvailabilityStatus() {
        return mOverlayManager != null ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final ListPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) pref.setOnPreferenceChangeListener(this);
    }

    @SuppressWarnings("unchecked")
    private List<OverlayInfo> overlays() throws RemoteException {
        return mOverlayManager.getOverlayInfosForTarget(TARGET, UserHandle.myUserId());
    }

    @Override
    public void updateState(Preference preference) {
        String enabled = "";
        try {
            for (OverlayInfo info : overlays()) {
                if (mCategory.equals(info.category) && info.isEnabled()) {
                    enabled = info.packageName;
                }
            }
        } catch (RemoteException e) {
            Log.w(TAG, "Could not read the overlays", e);
        }
        ((ListPreference) preference).setValue(enabled);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final String pkg = (String) newValue;
        final int user = UserHandle.myUserId();
        try {
            if (TextUtils.isEmpty(pkg)) {
                for (OverlayInfo info : overlays()) {
                    if (mCategory.equals(info.category) && info.isEnabled()) {
                        mOverlayManager.setEnabled(info.packageName, false, user);
                    }
                }
                return true;
            }
            return mOverlayManager.setEnabledExclusiveInCategory(pkg, user);
        } catch (RemoteException | SecurityException | IllegalStateException e) {
            Log.w(TAG, "Could not switch " + mCategory + " to " + pkg, e);
            return false;
        }
    }
}
