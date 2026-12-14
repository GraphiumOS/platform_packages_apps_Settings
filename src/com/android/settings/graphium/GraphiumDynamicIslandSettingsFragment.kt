package com.android.settings.graphium

import android.app.settings.SettingsEnums
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

/** Graphium page: the Dynamic Island master switch and what it shows. */
@SearchIndexable
class GraphiumDynamicIslandSettingsFragment : DashboardFragment() {
    override fun getPreferenceScreenResId() = R.xml.graphium_dynamic_island_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "GraphiumDynamicIsland"

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER =
            BaseSearchIndexProvider(R.xml.graphium_dynamic_island_settings)
    }
}
