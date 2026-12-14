package com.android.settings.graphium

import android.app.settings.SettingsEnums
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

/** Graphium > Extra features: the EvolutionX switches (lock screen, indicators, sounds, ...). */
@SearchIndexable
class GraphiumLockScreenSettingsFragment : DashboardFragment() {
    override fun getPreferenceScreenResId() = R.xml.graphium_lockscreen_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "GraphiumLockScreenSettings"

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.graphium_lockscreen_settings)
    }
}
