package com.android.settings.graphium

import android.app.settings.SettingsEnums
import android.content.Context
import android.hardware.display.AmbientDisplayConfiguration
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.gestures.DoubleTapScreenPreferenceController
import com.android.settings.gestures.PickupGesturePreferenceController
import com.android.settings.gestures.TapScreenGesturePreferenceController
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

/** Graphium Gestures hub: back tap, shake, screenshot, and all system gestures in one place. */
@SearchIndexable
class GraphiumGesturesSettingsFragment : DashboardFragment() {
    private var ambientDisplayConfig: AmbientDisplayConfiguration? = null

    override fun getPreferenceScreenResId() = R.xml.graphium_gestures_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "GraphiumGestures"

    override fun onAttach(context: Context) {
        super.onAttach(context)
        val config = ambientDisplayConfig ?: AmbientDisplayConfiguration(context).also {
            ambientDisplayConfig = it
        }
        use(PickupGesturePreferenceController::class.java)?.setConfig(config)
        use(DoubleTapScreenPreferenceController::class.java)?.setConfig(config)
        use(TapScreenGesturePreferenceController::class.java)?.setConfig(config)
    }

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = object : BaseSearchIndexProvider(R.xml.graphium_gestures_settings) {
            override fun getNonIndexableKeys(context: Context): MutableList<String> {
                val keys = super.getNonIndexableKeys(context)
                // Deduplicate stock gesture entries already indexed under System > Gestures
                keys.add("gesture_prevent_ringing_summary")
                keys.add("gesture_system_navigation_input_summary")
                keys.add("gesture_one_handed")
                keys.add("gesture_power_menu_summary")
                return keys
            }
        }
    }
}
