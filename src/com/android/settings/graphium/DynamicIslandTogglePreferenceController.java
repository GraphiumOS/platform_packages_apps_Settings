package com.android.settings.graphium;

import android.content.Context;
import android.ext.settings.BoolSetting;
import android.ext.settings.ExtSettings;

import com.android.settings.core.TogglePreferenceController;

/**
 * One switch of the Dynamic Island page. The preference key is the name of the setting, e.g.
 * "dynamic_island_calls" for {@link ExtSettings#DYNAMIC_ISLAND_CALLS}.
 */
public class DynamicIslandTogglePreferenceController extends TogglePreferenceController {
    private final BoolSetting mSetting;

    public DynamicIslandTogglePreferenceController(Context context, String key) {
        super(context, key);
        mSetting = settingForKey(key);
    }

    private static BoolSetting settingForKey(String key) {
        switch (key) {
            case "dynamic_island_enabled": return ExtSettings.DYNAMIC_ISLAND_ENABLED;
            case "dynamic_island_calls": return ExtSettings.DYNAMIC_ISLAND_CALLS;
            case "dynamic_island_media": return ExtSettings.DYNAMIC_ISLAND_MEDIA;
            case "dynamic_island_timer_alarm": return ExtSettings.DYNAMIC_ISLAND_TIMER_ALARM;
            case "dynamic_island_charging": return ExtSettings.DYNAMIC_ISLAND_CHARGING;
            case "dynamic_island_privacy_recording":
                return ExtSettings.DYNAMIC_ISLAND_PRIVACY_RECORDING;
            case "dynamic_island_notifications": return ExtSettings.DYNAMIC_ISLAND_NOTIFICATIONS;
            case "dynamic_island_connectivity": return ExtSettings.DYNAMIC_ISLAND_CONNECTIVITY;
            case "dynamic_island_hotspot": return ExtSettings.DYNAMIC_ISLAND_HOTSPOT;
            case "dynamic_island_vpn": return ExtSettings.DYNAMIC_ISLAND_VPN;
            case "dynamic_island_bluetooth": return ExtSettings.DYNAMIC_ISLAND_BLUETOOTH;
            case "dynamic_island_wifi": return ExtSettings.DYNAMIC_ISLAND_WIFI;
            case "dynamic_island_flashlight": return ExtSettings.DYNAMIC_ISLAND_FLASHLIGHT;
            case "dynamic_island_dnd": return ExtSettings.DYNAMIC_ISLAND_DND;
            case "dynamic_island_low_battery": return ExtSettings.DYNAMIC_ISLAND_LOW_BATTERY;
            case "dynamic_island_ringer": return ExtSettings.DYNAMIC_ISLAND_RINGER;
            case "dynamic_island_airplane": return ExtSettings.DYNAMIC_ISLAND_AIRPLANE;
            case "dynamic_island_battery_saver": return ExtSettings.DYNAMIC_ISLAND_BATTERY_SAVER;
            case "dynamic_island_nfc": return ExtSettings.DYNAMIC_ISLAND_NFC;
            case "dynamic_island_lockdown": return ExtSettings.DYNAMIC_ISLAND_LOCKDOWN;
            case "dynamic_island_recorder": return ExtSettings.DYNAMIC_ISLAND_RECORDER;
            case "dynamic_island_updates": return ExtSettings.DYNAMIC_ISLAND_UPDATES;
            case "dynamic_island_automation": return ExtSettings.DYNAMIC_ISLAND_AUTOMATION;
            case "dynamic_island_firewall": return ExtSettings.DYNAMIC_ISLAND_FIREWALL;
            default: throw new IllegalArgumentException("Unknown Dynamic Island key: " + key);
        }
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public boolean isChecked() { return mSetting.get(mContext); }

    @Override public boolean setChecked(boolean isChecked) {
        return mSetting.put(mContext, isChecked);
    }

    @Override public int getSliceHighlightMenuRes() { return 0; }
}
