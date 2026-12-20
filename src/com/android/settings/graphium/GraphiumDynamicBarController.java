package com.android.settings.graphium;

import android.content.Context;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.MultiSelectListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.TwoStatePreference;

import com.android.settings.core.BasePreferenceController;

import org.json.JSONArray;

import java.util.HashSet;
import java.util.Set;

/**
 * The lock screen Dynamic Bar options. The preference key is the name of the secure setting.
 * The events setting holds a JSON array of the types that are turned off.
 */
public class GraphiumDynamicBarController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private static final String EVENTS = "dynamic_bar_lockscreen_events";
    private static final String BATTERY = "dynamic_bar_keyguard_battery_chip_mode";

    public GraphiumDynamicBarController(Context context, String key) {
        super(context, key);
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final Preference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) pref.setOnPreferenceChangeListener(this);
    }

    @Override public void updateState(Preference preference) {
        if (preference instanceof MultiSelectListPreference list) {
            final Set<String> off = disabledEvents();
            final Set<String> on = new HashSet<>();
            for (CharSequence value : list.getEntryValues()) {
                if (!off.contains(value.toString())) on.add(value.toString());
            }
            list.setValues(on);
        } else if (preference instanceof ListPreference list) {
            list.setValue(Integer.toString(Settings.Secure.getInt(
                    mContext.getContentResolver(), getPreferenceKey(), 1)));
        } else {
            // The bar, its music pill and the charging chip are all on by default.
            final int fallback = 1;
            ((TwoStatePreference) preference).setChecked(Settings.Secure.getInt(
                    mContext.getContentResolver(), getPreferenceKey(), fallback) != 0);
        }
    }

    @Override public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference instanceof MultiSelectListPreference list) {
            final Set<?> on = (Set<?>) newValue;
            final JSONArray off = new JSONArray();
            for (CharSequence value : list.getEntryValues()) {
                if (!on.contains(value.toString())) off.put(value.toString());
            }
            return Settings.Secure.putString(
                    mContext.getContentResolver(), EVENTS, off.toString());
        }
        if (preference instanceof ListPreference) {
            return Settings.Secure.putInt(mContext.getContentResolver(), getPreferenceKey(),
                    Integer.parseInt((String) newValue));
        }
        return Settings.Secure.putInt(mContext.getContentResolver(), getPreferenceKey(),
                (Boolean) newValue ? 1 : 0);
    }

    private Set<String> disabledEvents() {
        final String json = Settings.Secure.getString(mContext.getContentResolver(), EVENTS);
        final Set<String> result = new HashSet<>();
        if (json == null || json.isEmpty()) return result;
        try {
            final JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) result.add(array.getString(i));
        } catch (org.json.JSONException e) {
            // A damaged value means nothing is turned off.
        }
        return result;
    }
}
