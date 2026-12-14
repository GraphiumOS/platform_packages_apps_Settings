package com.android.settings.graphium;

import android.content.Context;
import android.ext.settings.ExtSettings;

import androidx.preference.Preference;

import com.android.settings.core.BasePreferenceController;

/**
 * The two buttons of the Dynamic Island appearance: "Preview" asks SystemUI to show a sample, and
 * "Reset appearance" puts the animation, size and position back to the defaults.
 */
public class DynamicIslandActionPreferenceController extends BasePreferenceController {
    public DynamicIslandActionPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public boolean handlePreferenceTreeClick(Preference preference) {
        if (!getPreferenceKey().equals(preference.getKey())) return false;
        if ("dynamic_island_preview".equals(getPreferenceKey())) {
            // SystemUI shows the sample whenever this number changes
            ExtSettings.DYNAMIC_ISLAND_PREVIEW.put(
                    mContext, ExtSettings.DYNAMIC_ISLAND_PREVIEW.get(mContext) + 1);
        } else {
            ExtSettings.DYNAMIC_ISLAND_TRANSIENT_SEC.put(mContext, 4);
            ExtSettings.DYNAMIC_ISLAND_ANIMATION.put(mContext, 70);
            ExtSettings.DYNAMIC_ISLAND_WIDTH.put(mContext, 100);
            ExtSettings.DYNAMIC_ISLAND_HEIGHT.put(mContext, 100);
            ExtSettings.DYNAMIC_ISLAND_OFFSET_X.put(mContext, 0);
            ExtSettings.DYNAMIC_ISLAND_OFFSET_Y.put(mContext, 0);
        }
        return true;
    }
}
