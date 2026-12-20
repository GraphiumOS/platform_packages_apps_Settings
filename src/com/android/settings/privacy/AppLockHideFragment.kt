package com.android.settings.privacy

import android.app.KeyguardManager
import android.app.settings.SettingsEnums
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.ext.settings.ExtSettings
import android.os.Bundle
import android.os.UserHandle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreferenceCompat
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.core.AbstractPreferenceController
import com.android.settingslib.search.SearchIndexable

/**
 * Lock apps behind the screen lock (AOSP App Lock) and hide apps from the launcher and from other
 * apps. The page itself needs the screen lock when one is set, because it lists hidden apps.
 */
@SearchIndexable
open class AppLockHideFragment : DashboardFragment() {
    protected open val showLock = true
    protected open val showHide = true

    /** Names the page and the screen lock prompt after what the page shows. */
    protected open val titleRes = R.string.app_lock_hide_title

    private var authenticated = false

    private val confirm = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == android.app.Activity.RESULT_OK) {
            authenticated = true
            refresh()
        } else {
            finish()
        }
    }

    override fun onCreate(icicle: Bundle?) {
        super.onCreate(icicle)
        preferenceScreen?.setTitle(titleRes)
        requireActivity().setTitle(titleRes)
        val km = requireContext().getSystemService(KeyguardManager::class.java)
        if (km.isDeviceSecure) {
            val intent = km.createConfirmDeviceCredentialIntent(
                getString(titleRes), null)
            if (intent != null) {
                confirm.launch(intent)
                return
            }
        }
        authenticated = true
    }

    private var controller: AppLockHidePrefController? = null

    private fun refresh() {
        val container = preferenceScreen?.findPreference<Preference>(CONTAINER_KEY) ?: return
        controller?.updateState(container)
    }

    override fun getPreferenceScreenResId() = R.xml.app_lock_hide_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "AppLockHide"

    override fun createPreferenceControllers(context: Context): List<AbstractPreferenceController> =
        listOf(AppLockHidePrefController(context, CONTAINER_KEY, showLock, showHide) { authenticated }.also {
            controller = it
        })

    companion object {
        const val CONTAINER_KEY = "app_lock_hide_container"

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.app_lock_hide_settings)
    }
}

/** Fills the container with a "Lock apps" and a "Hide apps" category, one switch per app. */
class AppLockHidePrefController(
    context: Context,
    private val key: String,
    private val showLock: Boolean,
    private val showHide: Boolean,
    private val isAuthenticated: () -> Boolean,
) : AbstractPreferenceController(context) {

    override fun isAvailable() = true

    override fun getPreferenceKey() = key

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        screen.findPreference<PreferenceGroup>(key)?.let { populate(it) }
    }

    override fun updateState(preference: Preference) {
        (preference as? PreferenceGroup)?.let { populate(it) }
    }

    private fun hiddenSet(): Set<String> =
        ExtSettings.HIDDEN_APPS.get(mContext).split(";").filter { it.isNotEmpty() }.toSet()

    private fun setHidden(pkg: String, hidden: Boolean) {
        val set = hiddenSet().toMutableSet()
        if (hidden) set.add(pkg) else set.remove(pkg)
        ExtSettings.HIDDEN_APPS.put(mContext, set.joinToString(";"))
    }

    private fun populate(container: PreferenceGroup) {
        container.removeAll()
        if (!isAuthenticated()) return
        val pm = mContext.packageManager
        val userId = mContext.userId
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        // The launcher itself must never be locked or hidden.
        val homePackages = pm.queryIntentActivitiesAsUser(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong()), userId)
            .map { it.activityInfo.packageName }.toSet()
        // Settings runs as the system uid, so hidden apps are still listed here.
        val apps = pm.queryIntentActivitiesAsUser(launcherIntent, PackageManager.ResolveInfoFlags.of(0), userId)
            .map { it.activityInfo.packageName }
            .distinct()
            .mapNotNull {
                // GET_APP_LOCK_INFO is required, otherwise isAppLockSupported is always false.
                try {
                    pm.getApplicationInfoAsUser(it,
                        PackageManager.ApplicationInfoFlags.of(PackageManager.GET_APP_LOCK_INFO), userId)
                } catch (e: PackageManager.NameNotFoundException) { null }
            }
            .filter { it.packageName != mContext.packageName && it.packageName !in homePackages }
            .distinctBy { it.packageName }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

        val lockCat = PreferenceCategory(mContext).apply { setTitle(R.string.app_lock_category) }
        if (showLock) container.addPreference(lockCat)
        // Locked apps first; the sort is stable, so each group stays alphabetical.
        for (app in apps.filter { showLock }.sortedByDescending { it.isAppLockEnabled }) {
            lockCat.addPreference(SwitchPreferenceCompat(mContext).apply {
                title = pm.getApplicationLabel(app)
                icon = pm.getApplicationIcon(app)
                val supported = app.isAppLockSupported
                isEnabled = supported
                if (!supported) setSummary(R.string.app_lock_unsupported)
                isChecked = app.isAppLockEnabled
                setOnPreferenceChangeListener { _, newValue ->
                    // The system confirms with the screen lock, then flips the state itself.
                    val pi = pm.getEnableAppLockIntentForPackage(app.packageName, newValue as Boolean)
                    if (pi != null) {
                        mContext.startIntentSender(pi.intentSender, null, 0, 0, 0)
                    }
                    false // the switch updates when this page is shown again
                }
            })
        }

        val hideCat = PreferenceCategory(mContext).apply {
            setTitle(R.string.app_hide_category)
            setSummary(R.string.app_hide_summary)
        }
        if (showHide) container.addPreference(hideCat)
        val hidden = hiddenSet()
        // Hidden apps first, likewise.
        for (app in apps.filter { showHide }.sortedByDescending { it.packageName in hidden }) {
            hideCat.addPreference(SwitchPreferenceCompat(mContext).apply {
                title = pm.getApplicationLabel(app)
                icon = pm.getApplicationIcon(app)
                isChecked = app.packageName in hidden
                setOnPreferenceChangeListener { _, newValue ->
                    setHidden(app.packageName, newValue as Boolean)
                    true
                }
            })
        }
        // Hidden apps vanish from every launcher, so offer a way to start them from here.
        for (app in apps.filter { showHide && it.packageName in hidden }) {
            val launch = pm.getLaunchIntentForPackage(app.packageName) ?: continue
            hideCat.addPreference(Preference(mContext).apply {
                title = pm.getApplicationLabel(app)
                setSummary(R.string.app_hide_open)
                setOnPreferenceClickListener {
                    mContext.startActivityAsUser(launch, UserHandle.of(userId))
                    true
                }
            })
        }
    }
}

/** Only the App lock switches. */
class AppLockFragment : AppLockHideFragment() {
    override val showHide = false
    override val titleRes = R.string.app_lock_title
    override fun getLogTag() = "AppLock"

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.app_lock_hide_settings)
    }
}

/** Only the Hide app switches. */
class AppHideFragment : AppLockHideFragment() {
    override val showLock = false
    override val titleRes = R.string.app_hide_title
    override fun getLogTag() = "AppHide"

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.app_lock_hide_settings)
    }
}
