package com.android.settings.fuelgauge;

import android.content.Context;
import android.ext.power.BatteryChargeLimit;

import com.android.settings.R;
import com.android.settings.ext.IntSettingPrefController;

import vendor.google.google_battery.IGoogleBattery;

/** GraphiumOS: charge to 100%, stop at 80%, or finish charging when the first alarm is due. */
public class BatteryChargeModePrefController extends IntSettingPrefController {

    public BatteryChargeModePrefController(Context ctx, String key) {
        super(ctx, key, BatteryChargeLimit.getModeSetting());
    }

    @Override
    public int getAvailabilityStatus() {
        return BatteryChargingOptimizationPrefController.getAvailabilityStatus(mContext);
    }

    @Override
    protected void getEntries(Entries entries) {
        entries.add(R.string.charge_mode_full_title, R.string.charge_mode_full_summary,
                BatteryChargeLimit.MODE_FULL);
        entries.add(R.string.charge_mode_limit_title, R.string.charge_mode_limit_summary,
                BatteryChargeLimit.MODE_LIMIT);
        entries.add(R.string.charge_mode_alarm_title, R.string.charge_mode_alarm_summary,
                BatteryChargeLimit.MODE_UNTIL_ALARM);
    }

    static int policyFor(int mode) {
        switch (mode) {
            case BatteryChargeLimit.MODE_LIMIT:
                return IGoogleBattery.BatteryChargingPolicy.LONGLIFE;
            case BatteryChargeLimit.MODE_UNTIL_ALARM:
                return IGoogleBattery.BatteryChargingPolicy.ADAPTIVE;
            default:
                return IGoogleBattery.BatteryChargingPolicy.DEFAULT;
        }
    }

    @Override
    protected boolean setValue(int mode) {
        // don't change the setting if the charger could not be told
        if (!BatteryChargingOptimizationFragment.setChargingPolicy(policyFor(mode))) {
            return false;
        }
        boolean ok = super.setValue(mode);
        if (ok) {
            // Keep the legacy boolean setting in sync for any component still reading it.
            BatteryChargeLimit.getSetting().put(mContext, mode == BatteryChargeLimit.MODE_LIMIT);
        }
        return ok;
    }

    @Override
    public void addPrefsAfterList(
            com.android.settings.ext.RadioButtonPickerFragment2 fragment,
            androidx.preference.PreferenceScreen screen) {
        addFooterPreference(screen, R.string.charge_mode_footer);
    }
}
