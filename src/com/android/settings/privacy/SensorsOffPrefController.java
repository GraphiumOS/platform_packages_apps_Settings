package com.android.settings.privacy;

import android.content.Context;
import android.ext.settings.ExtSettings;

import com.android.settings.ext.BoolSettingPrefController;
import com.android.settings.ext.ExtSettingControllerHelper;

/** Global "Sensors off" switch, also available as a Quick Settings tile. */
public class SensorsOffPrefController extends BoolSettingPrefController {

    public SensorsOffPrefController(Context ctx, String key) {
        super(ctx, key, ExtSettings.OTHER_SENSORS_OFF);
    }

    @Override
    public int getAvailabilityStatus() {
        return ExtSettingControllerHelper.getGlobalSettingAvailability(mContext);
    }
}
