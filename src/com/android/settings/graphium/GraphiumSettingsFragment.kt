package com.android.settings.graphium

import android.app.settings.SettingsEnums
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceScreen
import androidx.recyclerview.widget.RecyclerView
import com.android.settings.R
import com.android.settings.activityembedding.ActivityEmbeddingRulesController
import com.android.settings.core.RoundCornerPreferenceAdapter
import com.android.settings.core.SubSettingLauncher
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.homepage.SettingsHomepageActivity
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.core.instrumentation.Instrumentable
import com.android.settingslib.search.SearchIndexable

/**
 * The home of GraphiumOS settings. Hosted both directly inside SettingsHomepageActivity (when the
 * top-right System | Graphium segment switches to Graphium) and as a standalone SubSettings page.
 */
@SearchIndexable
class GraphiumSettingsFragment : DashboardFragment(),
    PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {

    override fun getPreferenceScreenResId() = R.xml.graphium_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "GraphiumSettings"

    override fun getCallbackFragment(): Fragment = this

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        if (activity is SettingsHomepageActivity) {
            ActivityEmbeddingRulesController.registerSubSettingsPairRule(
                context, /* clearTop= */ true
            )
        }
        return super.onPreferenceTreeClick(preference)
    }

    override fun onPreferenceStartFragment(
        caller: PreferenceFragmentCompat,
        pref: Preference,
    ): Boolean {
        SubSettingLauncher(requireActivity())
            .setDestination(pref.fragment)
            .setArguments(pref.extras)
            .setSourceMetricsCategory(
                if (caller is Instrumentable) caller.metricsCategory
                else Instrumentable.METRICS_CATEGORY_UNKNOWN
            )
            .setTitleText(pref.title)
            .setIsSecondLayerPage(true)
            .launch()
        return true
    }

    override fun onCreateRecyclerView(
        inflater: LayoutInflater,
        parent: ViewGroup,
        savedInstanceState: Bundle?,
    ): RecyclerView {
        val recyclerView = super.onCreateRecyclerView(inflater, parent, savedInstanceState)
        if (activity is SettingsHomepageActivity) {
            recyclerView.isVerticalScrollBarEnabled = false
            recyclerView.isHorizontalScrollBarEnabled = false
        }
        return recyclerView
    }

    override fun onCreateAdapter(preferenceScreen: PreferenceScreen): RecyclerView.Adapter<*> {
        if (activity is SettingsHomepageActivity) {
            return RoundCornerPreferenceAdapter(preferenceScreen)
        }
        return super.onCreateAdapter(preferenceScreen)
    }

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.graphium_settings)
    }
}
