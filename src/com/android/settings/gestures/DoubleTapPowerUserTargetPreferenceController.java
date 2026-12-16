package com.android.settings.gestures;

import android.content.Context;
import android.content.pm.UserInfo;
import android.database.ContentObserver;
import android.ext.settings.ExtSettings;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.UserManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settings.ext.ExtSettingControllerHelper;
import com.android.settingslib.core.lifecycle.LifecycleObserver;
import com.android.settingslib.core.lifecycle.events.OnStart;
import com.android.settingslib.core.lifecycle.events.OnStop;

import java.util.ArrayList;
import java.util.List;

/**
 * Which user a double press of the power button switches to, when the double press action is the
 * profile selector. "Ask" keeps showing the selector. Only shown for that action, to the owner,
 * and when there is another user to switch to.
 */
public class DoubleTapPowerUserTargetPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener, LifecycleObserver, OnStart, OnStop {

    @Nullable private ListPreference mPreference;
    private final ContentObserver mObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean selfChange, @Nullable Uri uri) {
                    if (mPreference != null) {
                        mPreference.setVisible(getAvailabilityStatus() == AVAILABLE);
                    }
                }
            };

    public DoubleTapPowerUserTargetPreferenceController(@NonNull Context context,
            @NonNull String key) {
        super(context, key);
    }

    private List<UserInfo> switchableUsers() {
        List<UserInfo> out = new ArrayList<>();
        UserManager um = mContext.getSystemService(UserManager.class);
        if (um == null) return out;
        for (UserInfo u : um.getAliveUsers()) {
            if (u.isFull() && !com.android.settings.graphium.SystemClonerHelper.isHiddenFromUserLists(u)) {
                out.add(u);
            }
        }
        return out;
    }

    @Override
    public int getAvailabilityStatus() {
        if (ExtSettingControllerHelper.getGlobalSettingAvailability(mContext) != AVAILABLE) {
            return ExtSettingControllerHelper.getGlobalSettingAvailability(mContext);
        }
        if (!DoubleTapPowerSettingsUtils.isMultiTargetDoubleTapPowerButtonGestureAvailable(mContext)
                || !DoubleTapPowerSettingsUtils
                        .isDoubleTapPowerButtonGestureForUserSwitcherEnabled(mContext)) {
            return CONDITIONALLY_UNAVAILABLE;
        }
        return switchableUsers().size() > 1 ? AVAILABLE : CONDITIONALLY_UNAVAILABLE;
    }

    @Override
    public void displayPreference(@NonNull PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
        if (mPreference == null) return;
        List<UserInfo> users = switchableUsers();
        List<CharSequence> names = new ArrayList<>();
        List<CharSequence> values = new ArrayList<>();
        names.add(mContext.getString(R.string.double_tap_power_user_target_ask));
        values.add("-1");
        for (UserInfo u : users) {
            names.add(u.name != null && !u.name.isEmpty() ? u.name
                    : mContext.getString(R.string.double_tap_power_user_target_unnamed, u.id));
            values.add(Integer.toString(u.id));
        }
        mPreference.setEntries(names.toArray(new CharSequence[0]));
        mPreference.setEntryValues(values.toArray(new CharSequence[0]));
        mPreference.setOnPreferenceChangeListener(this);
        mPreference.setVisible(getAvailabilityStatus() == AVAILABLE);
    }

    @Override
    public void updateState(@NonNull Preference preference) {
        super.updateState(preference);
        ListPreference list = (ListPreference) preference;
        int target = ExtSettings.POWER_DOUBLE_PRESS_USER.get(mContext);
        String value = Integer.toString(target);
        // A user that was deleted since: back to asking.
        if (list.findIndexOfValue(value) < 0) value = "-1";
        list.setValue(value);
        list.setSummary(list.getEntry());
        list.setVisible(getAvailabilityStatus() == AVAILABLE);
    }

    @Override
    public boolean onPreferenceChange(@NonNull Preference preference, Object newValue) {
        boolean ok = ExtSettings.POWER_DOUBLE_PRESS_USER.put(mContext,
                Integer.parseInt((String) newValue));
        if (ok) {
            ListPreference list = (ListPreference) preference;
            list.setValue((String) newValue);
            list.setSummary(list.getEntry());
        }
        return false;   // the value and summary are set above
    }

    @Override
    public void onStart() {
        DoubleTapPowerSettingsUtils.registerObserver(mContext, mObserver);
    }

    @Override
    public void onStop() {
        DoubleTapPowerSettingsUtils.unregisterObserver(mContext, mObserver);
    }
}
