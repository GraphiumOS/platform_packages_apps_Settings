package com.android.settings.graphium;

import android.app.WallpaperManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.ext.settings.ExtSettings;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Log;
import android.view.WindowManager;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;
import com.android.settingslib.utils.ThreadUtils;

import java.io.IOException;

/**
 * Sets one of the GraphiumOS depth wallpapers on the lock screen. SystemUI draws the depth effect
 * only while that wallpaper stays set, so choosing another wallpaper turns it off by itself.
 */
public class GraphiumDepthWallpaperController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private static final String TAG = "DepthWallpaper";
    private static final String WALLPAPERS = "com.graphium.wallpapers";
    /** Indexed by the scene number minus one. */
    private static final String[] SCENES = {"wall_peaks", "wall_planet", "wall_monolith"};

    public GraphiumDepthWallpaperController(Context context, String key) {
        super(context, key);
    }

    @Override public int getAvailabilityStatus() { return AVAILABLE; }

    @Override public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        final ListPreference pref = screen.findPreference(getPreferenceKey());
        if (pref != null) pref.setOnPreferenceChangeListener(this);
    }

    @Override public void updateState(Preference preference) {
        ((ListPreference) preference).setValue(
                Integer.toString(ExtSettings.LOCKSCREEN_DEPTH_SCENE.get(mContext)));
    }

    @Override public boolean onPreferenceChange(Preference preference, Object newValue) {
        final int scene = Integer.parseInt((String) newValue);
        if (scene == 0) {
            return ExtSettings.LOCKSCREEN_DEPTH_SCENE.put(mContext, 0);
        }
        final Rect screen = mContext.getSystemService(WindowManager.class)
                .getMaximumWindowMetrics().getBounds();
        final int width = Math.min(screen.width(), screen.height());
        final int height = Math.max(screen.width(), screen.height());
        ThreadUtils.postOnBackgroundThread(() -> apply(scene, width, height));
        return true;
    }

    private void apply(int scene, int width, int height) {
        try {
            final Resources resources =
                    mContext.getPackageManager().getResourcesForApplication(WALLPAPERS);
            final Bitmap source = BitmapFactory.decodeResource(resources,
                    resources.getIdentifier(SCENES[scene - 1], "drawable", WALLPAPERS));
            // Crop to the screen here, so the system shows exactly what SystemUI's mask expects.
            final float scale = Math.max(width / (float) source.getWidth(),
                    height / (float) source.getHeight());
            final int w = Math.round(source.getWidth() * scale);
            final int h = Math.round(source.getHeight() * scale);
            final Bitmap cropped = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            new Canvas(cropped).drawBitmap(source, null,
                    new Rect((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            final int id = mContext.getSystemService(WallpaperManager.class)
                    .setBitmap(cropped, null, false, WallpaperManager.FLAG_LOCK);
            ExtSettings.LOCKSCREEN_DEPTH_WALLPAPER_ID.put(mContext, id);
            ExtSettings.LOCKSCREEN_DEPTH_SCENE.put(mContext, scene);
        } catch (PackageManager.NameNotFoundException | IOException
                | Resources.NotFoundException e) {
            Log.e(TAG, "Unable to set the depth wallpaper", e);
        }
    }
}
