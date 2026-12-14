package com.android.settings.graphium

import android.app.settings.SettingsEnums
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

/** Graphium page: a copy of the settings with its own screen, so everything is in one place. */
@SearchIndexable
class GraphiumPrivacySettingsFragment : DashboardFragment() {
    override fun getPreferenceScreenResId() = R.xml.graphium_privacy_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "GraphiumPrivacy"

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.graphium_privacy_settings)
    }
}
