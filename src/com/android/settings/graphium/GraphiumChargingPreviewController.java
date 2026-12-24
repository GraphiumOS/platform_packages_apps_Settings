package com.android.settings.graphium;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import androidx.preference.Preference;

import com.android.settings.core.BasePreferenceController;

/** Asks SystemUI to play the charging animation with the current options. */
public class GraphiumChargingPreviewController extends BasePreferenceController {
    private static final String ACTION = "com.android.systemui.action.PREVIEW_CHARGING_ANIMATION";

    public GraphiumChargingPreviewController(Context context, String key) {
        super(context, key);
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public boolean handlePreferenceTreeClick(Preference preference) {
        if (!TextUtils.equals(preference.getKey(), getPreferenceKey())) return false;
        mContext.sendBroadcast(new Intent(ACTION).setPackage("com.android.systemui"));
        return true;
    }
}
