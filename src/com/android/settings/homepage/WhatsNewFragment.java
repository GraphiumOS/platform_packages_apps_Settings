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

import android.app.Activity;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.core.InstrumentedFragment;

/**
 * Full "What's new" screen opened from the top-level Settings entry, presenting the current
 * GraphiumOS release details, changelog highlights, a shortcut to System Update Center, and
 * a button to dismiss the top-level What's new entry.
 */
public class WhatsNewFragment extends InstrumentedFragment {

    private static final String UPDATER_PKG = "app.seamlessupdate.client";
    private static final String ACTION_UPDATE_CENTER = "app.seamlessupdate.client.UPDATE_CENTER";

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.DASHBOARD_SUMMARY;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        final View root = inflater.inflate(R.layout.fragment_whats_new, container, false);
        final Activity activity = getActivity();
        if (activity != null) {
            activity.setTitle(R.string.whats_new_title);
        }

        final Context ctx = requireContext();
        final WhatsNewCard.ReleaseNotes notes = WhatsNewCard.readNotes();

        final TextView releaseMeta = root.findViewById(R.id.whats_new_release_meta);
        final TextView buildMeta = root.findViewById(R.id.whats_new_build_meta);
        final LinearLayout itemsContainer = root.findViewById(R.id.whats_new_items_container);
        final View checkUpdatesBtn = root.findViewById(R.id.btn_whats_new_check_updates);
        final View dismissBtn = root.findViewById(R.id.btn_whats_new_dismiss_home);

        final String osLine = "Android " + Build.VERSION.RELEASE
                + (notes != null ? "  •  Release " + notes.id : "");
        releaseMeta.setText(osLine);

        final String buildDisplay = !TextUtils.isEmpty(Build.DISPLAY)
                ? Build.DISPLAY
                : Build.VERSION.INCREMENTAL;
        final String patch = !TextUtils.isEmpty(Build.VERSION.SECURITY_PATCH)
                ? "  •  Patch " + Build.VERSION.SECURITY_PATCH
                : "";
        buildMeta.setText("Build " + buildDisplay + patch);

        if (notes != null) {
            populateItems(ctx, itemsContainer, notes);
            if (WhatsNewCard.isDismissed(ctx, notes.id)) {
                dismissBtn.setVisibility(View.GONE);
            } else {
                dismissBtn.setOnClickListener(v -> {
                    WhatsNewCard.dismiss(ctx, notes.id);
                    Toast.makeText(ctx, R.string.whats_new_dismissed_toast,
                            Toast.LENGTH_SHORT).show();
                    if (activity != null) {
                        activity.finish();
                    }
                });
            }
        } else {
            dismissBtn.setVisibility(View.GONE);
        }

        checkUpdatesBtn.setOnClickListener(v -> {
            Intent intent = new Intent(ACTION_UPDATE_CENTER).setPackage(UPDATER_PKG);
            if (intent.resolveActivity(ctx.getPackageManager()) == null) {
                intent = new Intent("android.settings.SYSTEM_UPDATE_SETTINGS");
            }
            try {
                startActivity(intent);
            } catch (Exception ignored) {}
        });

        return root;
    }

    private void populateItems(Context ctx, LinearLayout container,
            WhatsNewCard.ReleaseNotes notes) {
        container.removeAllViews();
        final float density = ctx.getResources().getDisplayMetrics().density;

        TypedValue tvPrimary = new TypedValue();
        ctx.getTheme().resolveAttribute(android.R.attr.textColorPrimary, tvPrimary, true);
        final int primaryColor = tvPrimary.resourceId != 0
                ? ctx.getColor(tvPrimary.resourceId)
                : tvPrimary.data;

        TypedValue tvAccent = new TypedValue();
        ctx.getTheme().resolveAttribute(android.R.attr.colorAccent, tvAccent, true);
        final int accentColor = tvAccent.resourceId != 0
                ? ctx.getColor(tvAccent.resourceId)
                : tvAccent.data;

        for (String item : notes.items) {
            final LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.TOP);
            row.setPadding(0, (int) (6 * density), 0, (int) (6 * density));

            final TextView bullet = new TextView(ctx);
            bullet.setText("•");
            bullet.setTextColor(accentColor);
            bullet.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            bullet.setPadding(0, 0, (int) (12 * density), 0);
            row.addView(bullet);

            final TextView text = new TextView(ctx);
            text.setText(item);
            text.setTextColor(primaryColor);
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            text.setLineSpacing(3 * density, 1f);
            row.addView(text, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            container.addView(row);
        }
    }
}
