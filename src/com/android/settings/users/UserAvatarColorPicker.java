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

package com.android.settings.users;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.UserManager;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.internal.util.UserIcons;
import com.android.settings.R;
import com.android.settingslib.utils.ThreadUtils;

/**
 * A dialog to pick a preset or custom color for a profile's avatar.
 *
 * <p>The choice is stored as the profile's picture: the default user icon drawn in the chosen
 * color, set with {@link UserManager#setUserIcon}. Everything that shows the picture (lock screen,
 * Quick Settings, the user list, and the User Details header) updates immediately.
 */
final class UserAvatarColorPicker {

    private static final int COLUMNS = 4;

    private UserAvatarColorPicker() {}

    static void show(Activity activity, UserManager userManager, int userId) {
        show(activity, userManager, userId, null);
    }

    static void show(Activity activity, UserManager userManager, int userId,
            @Nullable Runnable onApplied) {
        final Resources res = activity.getResources();
        final int[] colors = UserIcons.getUserIconColors(res);
        final float density = res.getDisplayMetrics().density;
        final int swatchSize = (int) (48 * density);
        final int margin = (int) (7 * density);
        final int pad = (int) (18 * density);

        final ScrollView scroll = new ScrollView(activity);
        final LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, (int) (10 * density), pad, (int) (8 * density));
        scroll.addView(root);

        // ---- Preset colors grid ----
        final GridLayout grid = new GridLayout(activity);
        grid.setColumnCount(COLUMNS);
        final LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(grid, gridLp);

        // ---- Custom color section ----
        final TextView customHeader = new TextView(activity);
        customHeader.setText(R.string.user_avatar_custom_color_title);
        customHeader.setTextSize(14f);
        customHeader.setPadding(0, (int) (14 * density), 0, (int) (8 * density));
        root.addView(customHeader);

        final float[] hsv = new float[]{200f, 0.78f, 0.92f};
        final int[] selectedCustom = new int[]{Color.HSVToColor(hsv)};
        final boolean[] updatingHex = new boolean[]{false};

        final LinearLayout previewRow = new LinearLayout(activity);
        previewRow.setOrientation(LinearLayout.HORIZONTAL);
        previewRow.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(previewRow);

        final ImageView previewIcon = new ImageView(activity);
        final int previewSize = (int) (46 * density);
        final LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(previewSize, previewSize);
        prevLp.setMarginEnd((int) (12 * density));
        previewRow.addView(previewIcon, prevLp);

        final EditText etHex = new EditText(activity);
        etHex.setSingleLine(true);
        etHex.setHint("#38BDF8");
        etHex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        etHex.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        previewRow.addView(etHex);

        final Runnable updatePreview = () -> {
            final int c = Color.HSVToColor(hsv);
            selectedCustom[0] = c;
            final Drawable icon = UserIcons.getBaseDefaultUserIcon(res).mutate();
            icon.setColorFilter(c, PorterDuff.Mode.SRC_IN);
            previewIcon.setImageDrawable(icon);
            if (!updatingHex[0]) {
                updatingHex[0] = true;
                etHex.setText(String.format("#%06X", (0xFFFFFF & c)));
                etHex.setSelection(etHex.getText().length());
                updatingHex[0] = false;
            }
        };

        final SeekBar sbHue = addSlider(activity, root, R.string.user_avatar_color_hue, 360, (int) hsv[0], density);
        final SeekBar sbSat = addSlider(activity, root, R.string.user_avatar_color_saturation, 100, (int) (hsv[1] * 100), density);
        final SeekBar sbVal = addSlider(activity, root, R.string.user_avatar_color_brightness, 100, (int) (hsv[2] * 100), density);

        final SeekBar.OnSeekBarChangeListener sliderListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                hsv[0] = sbHue.getProgress();
                hsv[1] = sbSat.getProgress() / 100f;
                hsv[2] = Math.max(0.15f, sbVal.getProgress() / 100f);
                updatePreview.run();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        sbHue.setOnSeekBarChangeListener(sliderListener);
        sbSat.setOnSeekBarChangeListener(sliderListener);
        sbVal.setOnSeekBarChangeListener(sliderListener);

        etHex.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (updatingHex[0]) return;
                String txt = s.toString().trim();
                if (!txt.startsWith("#")) txt = "#" + txt;
                if (txt.length() == 7) {
                    try {
                        int parsed = Color.parseColor(txt);
                        Color.colorToHSV(parsed, hsv);
                        updatingHex[0] = true;
                        sbHue.setProgress((int) hsv[0]);
                        sbSat.setProgress((int) (hsv[1] * 100));
                        sbVal.setProgress((int) (hsv[2] * 100));
                        selectedCustom[0] = parsed;
                        final Drawable icon = UserIcons.getBaseDefaultUserIcon(res).mutate();
                        icon.setColorFilter(parsed, PorterDuff.Mode.SRC_IN);
                        previewIcon.setImageDrawable(icon);
                        updatingHex[0] = false;
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
        });
        updatePreview.run();

        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.user_avatar_color_title)
                .setView(scroll)
                .setPositiveButton(R.string.user_avatar_apply_custom_color, (d, w) ->
                        apply(activity, userManager, userId, selectedCustom[0], onApplied))
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        for (int i = 0; i < colors.length; i++) {
            final int color = colors[i];
            final View swatch = new View(activity);
            final GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(color);
            swatch.setBackground(circle);
            swatch.setContentDescription(
                    activity.getString(R.string.user_avatar_color_option, i + 1));
            swatch.setOnClickListener(v -> {
                dialog.dismiss();
                apply(activity, userManager, userId, color, onApplied);
            });
            final GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = swatchSize;
            lp.height = swatchSize;
            lp.setMargins(margin, margin, margin, margin);
            lp.setGravity(Gravity.CENTER);
            grid.addView(swatch, lp);
        }
        dialog.show();
    }

    private static SeekBar addSlider(Activity activity, LinearLayout parent, int labelRes,
            int max, int initial, float density) {
        final TextView label = new TextView(activity);
        label.setText(labelRes);
        label.setTextSize(12f);
        label.setPadding(0, (int) (8 * density), 0, 0);
        parent.addView(label);

        final SeekBar sb = new SeekBar(activity);
        sb.setMax(max);
        sb.setProgress(initial);
        parent.addView(sb);
        return sb;
    }

    private static void apply(Activity activity, UserManager userManager, int userId, int color,
            @Nullable Runnable onApplied) {
        final Resources res = activity.getResources();
        ThreadUtils.postOnBackgroundThread(() -> {
            // Always tint the plain icon: an overlay may style the default icon in a way that
            // ignores the color.
            final Drawable icon = UserIcons.getBaseDefaultUserIcon(res).mutate();
            icon.setColorFilter(color, PorterDuff.Mode.SRC_IN);
            final Bitmap bitmap = UserIcons.convertToBitmapAtUserIconSize(res, icon);
            userManager.setUserIcon(userId, bitmap);
            if (onApplied != null) {
                ThreadUtils.postOnMainThread(onApplied);
            }
        });
    }
}
