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
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settings.widget.HomepagePreference;

/**
 * Standard {@link HomepagePreference} (identical styling to Network &amp; internet) with a
 * trailing dismiss button so the user can hide the "What's new" row directly from the top of
 * Settings.
 */
public class WhatsNewHomepagePreference extends HomepagePreference {

    @Nullable private Runnable mOnDismissListener;

    public WhatsNewHomepagePreference(Context context, AttributeSet attrs, int defStyleAttr,
            int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public WhatsNewHomepagePreference(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public WhatsNewHomepagePreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public WhatsNewHomepagePreference(Context context) {
        super(context);
    }

    void setOnDismissListener(@Nullable Runnable listener) {
        mOnDismissListener = listener;
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final View dismissBtn = holder.findViewById(R.id.whats_new_row_dismiss);
        if (dismissBtn != null) {
            dismissBtn.setOnClickListener(v -> {
                if (mOnDismissListener != null) {
                    mOnDismissListener.run();
                }
            });
        }
    }
}
