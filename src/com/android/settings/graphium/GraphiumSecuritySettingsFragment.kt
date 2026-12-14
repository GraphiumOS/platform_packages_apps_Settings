package com.android.settings.graphium

import android.app.settings.SettingsEnums
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

/** Graphium > Security: only the GraphiumOS security features, grouped by topic. */
@SearchIndexable
class GraphiumSecuritySettingsFragment : DashboardFragment() {
    override fun getPreferenceScreenResId() = R.xml.graphium_security_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "GraphiumSecuritySettings"

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.graphium_security_settings)
    }
}
