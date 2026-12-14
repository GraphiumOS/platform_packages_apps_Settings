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
import android.database.ContentObserver;
import android.provider.Settings;

/**
 * Keeps the USB-C port mode and its "turn off automatically" time in step on screen: a change of
 * either one, also by the auto-revert timer of the system, refreshes both preferences.
 */
final class UsbPortLinkedPrefs {
    private final Context mContext;
    private final Runnable mRefresh;
    private ContentObserver mObserver;

    UsbPortLinkedPrefs(Context context, Runnable refresh) {
        mContext = context;
        mRefresh = refresh;
    }

    void start() {
        if (mObserver != null) return;
        mObserver = new ContentObserver(mContext.getMainThreadHandler()) {
            @Override
            public void onChange(boolean selfChange) {
                mRefresh.run();
            }
        };
        for (String key : new String[] {Settings.Global.USBC_PORT_MODE_MIRROR,
                Settings.Global.USBC_PORT_AUTO_REVERT}) {
            mContext.getContentResolver().registerContentObserver(
                    Settings.Global.getUriFor(key), false, mObserver);
        }
    }

    void stop() {
        if (mObserver == null) return;
        mContext.getContentResolver().unregisterContentObserver(mObserver);
        mObserver = null;
    }
}
