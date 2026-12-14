package com.android.settings.privacy;

import android.content.Context;
import android.ext.settings.ExtSettings;

import com.android.settings.ext.BoolSettingPrefController;
import com.android.settings.ext.ExtSettingControllerHelper;

/** Global default for apps that have no choice of their own. */
public class CoarseLocationByDefaultPrefController extends BoolSettingPrefController {

    public CoarseLocationByDefaultPrefController(Context ctx, String key) {
        super(ctx, key, ExtSettings.FORCE_COARSE_LOCATION_BY_DEFAULT);
    }

    @Override
    public int getAvailabilityStatus() {
        return ExtSettingControllerHelper.getGlobalSettingAvailability(mContext);
    }
}
