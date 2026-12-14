package com.android.settings.graphium;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;

import com.android.settings.core.TogglePreferenceController;

/**
 * An on/off switch for a stock Android setting that has no screen of its own in Settings. The
 * preference key picks the setting, so one class serves every row of Graphium > Extra features
 * that is not an {@link android.ext.settings.ExtSettings} setting.
 */
public class GraphiumStockTogglePreferenceController extends TogglePreferenceController {
    private final String mTable;
    private final String mName;
    private final int mDefault;

    public GraphiumStockTogglePreferenceController(Context context, String key) {
        super(context, key);
        switch (key) {
            case "heads_up_enabled":
                mTable = "global"; mName = Settings.Global.HEADS_UP_NOTIFICATIONS_ENABLED;
                mDefault = 1;
                break;
            case "show_battery_percent":
                mTable = "system"; mName = Settings.System.SHOW_BATTERY_PERCENT; mDefault = 0;
                break;
            case "clock_seconds":
                mTable = "secure"; mName = "clock_seconds"; mDefault = 0;
                break;
            case "lock_sounds":
                mTable = "system"; mName = Settings.System.LOCKSCREEN_SOUNDS_ENABLED;
                mDefault = 1;
                break;
            case "screen_off_udfps":
                mTable = "secure"; mName = Settings.Secure.SCREEN_OFF_UNLOCK_UDFPS_ENABLED;
                mDefault = 0;
                break;
            default: throw new IllegalArgumentException("Unknown Graphium stock key: " + key);
        }
    }

    @Override public int getAvailabilityStatus() {
        if ("screen_off_udfps".equals(getPreferenceKey()) && !hasUdfps()) {
            return UNSUPPORTED_ON_DEVICE;
        }
        return AVAILABLE;
    }

    /** Whether the phone has an under-display fingerprint sensor. */
    private boolean hasUdfps() {
        final android.hardware.fingerprint.FingerprintManager fpm =
                mContext.getSystemService(android.hardware.fingerprint.FingerprintManager.class);
        if (fpm == null) return false;
        for (android.hardware.fingerprint.FingerprintSensorPropertiesInternal props
                : fpm.getSensorPropertiesInternal()) {
            if (props.isAnyUdfpsType()) return true;
        }
        return false;
    }

    @Override public boolean isChecked() {
        ContentResolver cr = mContext.getContentResolver();
        switch (mTable) {
            case "global": return Settings.Global.getInt(cr, mName, mDefault) != 0;
            case "secure": return Settings.Secure.getInt(cr, mName, mDefault) != 0;
            default: return Settings.System.getInt(cr, mName, mDefault) != 0;
        }
    }

    @Override public boolean setChecked(boolean isChecked) {
        ContentResolver cr = mContext.getContentResolver();
        int value = isChecked ? 1 : 0;
        switch (mTable) {
            case "global": return Settings.Global.putInt(cr, mName, value);
            case "secure": return Settings.Secure.putInt(cr, mName, value);
            default: return Settings.System.putInt(cr, mName, value);
        }
    }

    @Override public int getSliceHighlightMenuRes() { return 0; }
}
