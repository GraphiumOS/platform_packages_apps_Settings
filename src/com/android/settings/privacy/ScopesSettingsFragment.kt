package com.android.settings.privacy

import android.app.StorageScope
import android.app.settings.SettingsEnums
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.content.pm.PackageManager
import android.ext.callscopes.CallLogScopesApi
import android.ext.calscopes.CalendarScopesApi
import android.ext.cscopes.ContactScopesApi
import android.ext.locscopes.LocationScope
import android.ext.smsscopes.SmsScopesApi
import android.os.UserHandle
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.core.AbstractPreferenceController
import com.android.settingslib.search.SearchIndexable

/**
 * One page for all Scopes: for each kind of Scope (Storage, Contact, Call Log, Calendar, SMS and
 * Location), the apps that use it. Tapping an app opens that Scope's settings for it.
 */
@SearchIndexable
class ScopesSettingsFragment : DashboardFragment() {
    override fun getPreferenceScreenResId() = R.xml.scopes_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "ScopesSettings"

    override fun createPreferenceControllers(context: Context): List<AbstractPreferenceController> =
        listOf(ScopesPrefController(context, CONTAINER_KEY))

    companion object {
        const val CONTAINER_KEY = "scopes_container"

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.scopes_settings)
    }
}

/** Fills the container with a category per Scope, listing the apps that use it. */
class ScopesPrefController(context: Context, private val key: String) :
    AbstractPreferenceController(context) {

    private class Scope(val title: Int, val flag: Int, val configIntent: (String) -> Intent)

    private val scopes = listOf(
        Scope(R.string.storage_scopes, GosPackageStateFlag.STORAGE_SCOPES_ENABLED) {
            StorageScope.createConfigActivityIntent(it)
        },
        Scope(R.string.contact_scopes, GosPackageStateFlag.CONTACT_SCOPES_ENABLED) {
            ContactScopesApi.createConfigActivityIntent(it)
        },
        Scope(R.string.call_log_scopes, GosPackageStateFlag.CALL_LOG_SCOPES_ENABLED) {
            CallLogScopesApi.createConfigActivityIntent(it)
        },
        Scope(R.string.calendar_scopes, GosPackageStateFlag.CALENDAR_SCOPES_ENABLED) {
            CalendarScopesApi.createConfigActivityIntent(it)
        },
        Scope(R.string.sms_scopes, GosPackageStateFlag.SMS_SCOPES_ENABLED) {
            SmsScopesApi.createConfigActivityIntent(it)
        },
        Scope(R.string.location_scopes, GosPackageStateFlag.LOCATION_SCOPES_ENABLED) {
            LocationScope.createConfigActivityIntent(it)
        },
    )

    override fun isAvailable() = true

    override fun getPreferenceKey() = key

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        screen.findPreference<PreferenceGroup>(key)?.let { populate(it) }
    }

    // Called each time the page is shown again, e.g. after changing a Scope of an app.
    override fun updateState(preference: Preference) {
        (preference as? PreferenceGroup)?.let { populate(it) }
    }

    private fun populate(container: PreferenceGroup) {
        container.removeAll()
        val pm = mContext.packageManager
        val userId = mContext.userId
        val user = UserHandle.of(userId)

        val apps = pm.getInstalledApplicationsAsUser(PackageManager.ApplicationInfoFlags.of(0), userId)
        // One lookup per app; each app's state says which of the Scopes it uses.
        val states = apps.mapNotNull { app ->
            GosPackageState.get(app.packageName, userId)?.let { app to it }
        }

        for (scope in scopes) {
            val category = PreferenceCategory(mContext).apply { setTitle(scope.title) }
            container.addPreference(category)

            val users: List<ApplicationInfo> = states
                .filter { (_, state) -> state.hasFlag(scope.flag) }
                .map { it.first }
                .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

            if (users.isEmpty()) {
                category.addPreference(Preference(mContext).apply {
                    setSummary(R.string.scopes_none)
                    isSelectable = false
                })
                continue
            }
            for (app in users) {
                category.addPreference(Preference(mContext).apply {
                    title = pm.getApplicationLabel(app)
                    icon = pm.getApplicationIcon(app)
                    setOnPreferenceClickListener {
                        mContext.startActivityAsUser(scope.configIntent(app.packageName), user)
                        true
                    }
                })
            }
        }
    }
}
