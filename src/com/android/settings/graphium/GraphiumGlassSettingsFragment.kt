package com.android.settings.graphium

import android.app.settings.SettingsEnums
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

/** Graphium > Graphium Glass: the Frosted and Clear switches and the glass controls. */
@SearchIndexable
class GraphiumGlassSettingsFragment : DashboardFragment() {
    override fun getPreferenceScreenResId() = R.xml.graphium_glass_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "GraphiumGlassSettings"

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.graphium_glass_settings)
    }
}
