package com.android.settings.graphium;

import android.content.Context;
import android.provider.Settings;

import com.android.settings.core.TogglePreferenceController;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Status bar tuner: one switch per system icon, on while the status bar hides that icon. The
 * preference key is "hide_icon_" and the slot name, for example "hide_icon_wifi". It edits the
 * list SystemUI already reads from the "icon_blacklist" setting and keeps the other entries.
 */
public class GraphiumHiddenIconPreferenceController extends TogglePreferenceController {
    private static final String ICON_BLACKLIST = "icon_blacklist";
    private static final String KEY_PREFIX = "hide_icon_";

    private final String mSlot;

    public GraphiumHiddenIconPreferenceController(Context context, String key) {
        super(context, key);
        if (!key.startsWith(KEY_PREFIX)) {
            throw new IllegalArgumentException("Unknown hidden icon key: " + key);
        }
        mSlot = key.substring(KEY_PREFIX.length());
    }

    private Set<String> readHidden() {
        final String stored = Settings.Secure.getString(mContext.getContentResolver(),
                ICON_BLACKLIST);
        final Set<String> hidden = new LinkedHashSet<>();
        if (stored != null && !stored.isEmpty()) {
            hidden.addAll(Arrays.asList(stored.split(",")));
        }
        return hidden;
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public boolean isChecked() { return readHidden().contains(mSlot); }

    @Override public boolean setChecked(boolean isChecked) {
        final Set<String> hidden = readHidden();
        if (isChecked) {
            hidden.add(mSlot);
        } else {
            hidden.remove(mSlot);
        }
        return Settings.Secure.putString(mContext.getContentResolver(), ICON_BLACKLIST,
                String.join(",", hidden));
    }

    @Override public int getSliceHighlightMenuRes() { return 0; }
}
