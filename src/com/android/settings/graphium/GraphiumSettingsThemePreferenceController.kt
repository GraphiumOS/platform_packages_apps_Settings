package com.android.settings.graphium

import android.app.Activity
import android.content.Context
import com.android.settings.core.TogglePreferenceController

/**
 * Switch inside Graphium > Themes & Appearance to toggle the optional Graphium Oceanic
 * color-only palette for Settings (previously bound to the homepage segment button).
 */
class GraphiumSettingsThemePreferenceController(
    context: Context,
    preferenceKey: String,
) : TogglePreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus(): Int = AVAILABLE

    override fun isChecked(): Boolean = GraphiumThemeManager.isGraphiumThemeEnabled(mContext)

    override fun setChecked(isChecked: Boolean): Boolean {
        GraphiumThemeManager.setGraphiumThemeEnabled(mContext, isChecked)
        (mContext as? Activity)?.recreate()
        return true
    }

    override fun getSliceHighlightMenuRes(): Int = 0
}
