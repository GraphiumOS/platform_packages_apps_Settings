package com.android.settings.privacy;

import android.content.Context;
import android.ext.settings.ExtSettings;

import com.android.settings.ext.BoolSettingPrefController;
import com.android.settings.ext.ExtSettingControllerHelper;

/** Global switch: hide other apps' install times and installer from regular apps. */
public class HideInstallDetailsPrefController extends BoolSettingPrefController {

    public HideInstallDetailsPrefController(Context ctx, String key) {
        super(ctx, key, ExtSettings.HIDE_OTHER_APPS_INSTALL_DETAILS);
    }

    @Override
    public int getAvailabilityStatus() {
        return ExtSettingControllerHelper.getGlobalSettingAvailability(mContext);
    }
}
