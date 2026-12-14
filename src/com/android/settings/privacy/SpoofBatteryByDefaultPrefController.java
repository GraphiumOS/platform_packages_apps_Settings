package com.android.settings.privacy;

import android.content.Context;
import android.ext.settings.ExtSettings;

import com.android.settings.ext.BoolSettingPrefController;
import com.android.settings.ext.ExtSettingControllerHelper;

/** Global default for apps that have no choice of their own. */
public class SpoofBatteryByDefaultPrefController extends BoolSettingPrefController {

    public SpoofBatteryByDefaultPrefController(Context ctx, String key) {
        super(ctx, key, ExtSettings.SPOOF_BATTERY_STATE_BY_DEFAULT);
    }

    @Override
    public int getAvailabilityStatus() {
        return ExtSettingControllerHelper.getGlobalSettingAvailability(mContext);
    }
}
