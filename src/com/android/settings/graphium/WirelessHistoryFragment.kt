package com.android.settings.graphium

import android.app.AlertDialog
import android.app.settings.SettingsEnums
import android.content.Context
import android.os.Bundle
import android.text.format.DateUtils
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

/**
 * Displays Bluetooth, Wi-Fi, and Hotspot connection history with a configurable
 * auto-delete timer switch (hours / days / weeks) and manual cleanup actions.
 */
@SearchIndexable
class WirelessHistoryFragment : DashboardFragment() {

    private var autoDeleteSwitch: SwitchPreferenceCompat? = null
    private var timerList: ListPreference? = null
    private var autoBtSwitch: SwitchPreferenceCompat? = null
    private var autoWifiSwitch: SwitchPreferenceCompat? = null
    private var autoHotspotSwitch: SwitchPreferenceCompat? = null
    private var forgetSavedSwitch: SwitchPreferenceCompat? = null
    private var deleteNowPref: Preference? = null

    private var btCategory: PreferenceCategory? = null
    private var wifiCategory: PreferenceCategory? = null
    private var hotspotCategory: PreferenceCategory? = null

    /** Keys of the history cards that are open. All start closed. */
    private val expandedCards = HashSet<String>()

    override fun getPreferenceScreenResId() = R.xml.graphium_wireless_history_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "WirelessHistory"

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        savedInstanceState?.getStringArrayList(STATE_EXPANDED)?.let { expandedCards.addAll(it) }

        autoDeleteSwitch = findPreference(KEY_AUTO_DELETE)
        timerList = findPreference(KEY_DELETE_TIMER)
        autoBtSwitch = findPreference(KEY_AUTO_BT)
        autoWifiSwitch = findPreference(KEY_AUTO_WIFI)
        autoHotspotSwitch = findPreference(KEY_AUTO_HOTSPOT)
        forgetSavedSwitch = findPreference(KEY_FORGET_SAVED)
        deleteNowPref = findPreference(KEY_DELETE_NOW)

        btCategory = findPreference(KEY_CAT_BT)
        wifiCategory = findPreference(KEY_CAT_WIFI)
        hotspotCategory = findPreference(KEY_CAT_HOTSPOT)

        autoDeleteSwitch?.setOnPreferenceChangeListener { _, newValue ->
            val ctx = context ?: return@setOnPreferenceChangeListener false
            val enabled = newValue as Boolean
            WirelessHistoryStore.setAutoDeleteEnabled(ctx, enabled)
            refreshAll()
            true
        }

        timerList?.setOnPreferenceChangeListener { _, newValue ->
            val ctx = context ?: return@setOnPreferenceChangeListener false
            val hours = (newValue as? String)?.toIntOrNull() ?: return@setOnPreferenceChangeListener false
            WirelessHistoryStore.setDeleteAfterHours(ctx, hours)
            refreshAll()
            true
        }

        autoBtSwitch?.setOnPreferenceChangeListener { _, newValue ->
            val ctx = context ?: return@setOnPreferenceChangeListener false
            WirelessHistoryStore.setTypeAutoDeleteEnabled(ctx, WirelessHistoryStore.Type.BLUETOOTH, newValue as Boolean)
            refreshAll()
            true
        }

        autoWifiSwitch?.setOnPreferenceChangeListener { _, newValue ->
            val ctx = context ?: return@setOnPreferenceChangeListener false
            WirelessHistoryStore.setTypeAutoDeleteEnabled(ctx, WirelessHistoryStore.Type.WIFI, newValue as Boolean)
            refreshAll()
            true
        }

        autoHotspotSwitch?.setOnPreferenceChangeListener { _, newValue ->
            val ctx = context ?: return@setOnPreferenceChangeListener false
            WirelessHistoryStore.setTypeAutoDeleteEnabled(ctx, WirelessHistoryStore.Type.HOTSPOT, newValue as Boolean)
            refreshAll()
            true
        }

        forgetSavedSwitch?.setOnPreferenceChangeListener { _, newValue ->
            val ctx = context ?: return@setOnPreferenceChangeListener false
            WirelessHistoryStore.setForgetSavedOnDelete(ctx, newValue as Boolean)
            true
        }

        deleteNowPref?.setOnPreferenceClickListener {
            showDeleteNowDialog()
            true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_EXPANDED, ArrayList(expandedCards))
    }

    override fun onResume() {
        super.onResume()
        val ctx = context ?: return
        WirelessHistoryStore.syncLiveSnapshot(ctx)
        WirelessHistoryStore.pruneExpired(ctx)
        refreshAll()
    }

    private fun refreshAll() {
        val ctx = context ?: return
        val autoOn = WirelessHistoryStore.isAutoDeleteEnabled(ctx)
        val hours = WirelessHistoryStore.getDeleteAfterHours(ctx)

        autoDeleteSwitch?.isChecked = autoOn
        timerList?.value = hours.toString()
        timerList?.isEnabled = autoOn

        autoBtSwitch?.isChecked = WirelessHistoryStore.isTypeAutoDeleteEnabled(ctx, WirelessHistoryStore.Type.BLUETOOTH)
        autoBtSwitch?.isEnabled = autoOn

        autoWifiSwitch?.isChecked = WirelessHistoryStore.isTypeAutoDeleteEnabled(ctx, WirelessHistoryStore.Type.WIFI)
        autoWifiSwitch?.isEnabled = autoOn

        autoHotspotSwitch?.isChecked = WirelessHistoryStore.isTypeAutoDeleteEnabled(ctx, WirelessHistoryStore.Type.HOTSPOT)
        autoHotspotSwitch?.isEnabled = autoOn

        forgetSavedSwitch?.isChecked = WirelessHistoryStore.isForgetSavedOnDelete(ctx)
        forgetSavedSwitch?.isEnabled = autoOn

        val entries = WirelessHistoryStore.getEntries(ctx)
        val btEntries = entries.filter { it.type == WirelessHistoryStore.Type.BLUETOOTH }
        val wifiEntries = entries.filter { it.type == WirelessHistoryStore.Type.WIFI }
        val apEntries = entries.filter { it.type == WirelessHistoryStore.Type.HOTSPOT }

        deleteNowPref?.summary = getString(
            R.string.wireless_history_counts_summary,
            btEntries.size,
            wifiEntries.size,
            apEntries.size,
        )

        populateCategory(
            ctx,
            btCategory,
            getString(R.string.wireless_history_bt_category),
            btEntries,
            R.string.wireless_history_empty_bt,
        )
        populateCategory(
            ctx,
            wifiCategory,
            getString(R.string.wireless_history_wifi_category),
            wifiEntries,
            R.string.wireless_history_empty_wifi,
        )
        populateCategory(
            ctx,
            hotspotCategory,
            getString(R.string.wireless_history_hotspot_category),
            apEntries,
            R.string.wireless_history_empty_hotspot,
        )
    }

    private fun populateCategory(
        ctx: Context,
        category: PreferenceCategory?,
        baseTitle: String,
        entries: List<WirelessHistoryStore.Entry>,
        emptyRes: Int,
    ) {
        if (category == null) return
        category.removeAll()
        // The first row is the card's header; tapping it opens or closes the list below it.
        val key = category.key
        val expanded = key in expandedCards
        category.addPreference(Preference(ctx).apply {
            title = baseTitle
            summary = resources.getQuantityString(
                R.plurals.wireless_history_card_summary, entries.size, entries.size)
            setIcon(
                if (expanded) R.drawable.ic_settings_expand_less
                else R.drawable.ic_settings_expand_more
            )
            isPersistent = false
            setOnPreferenceClickListener {
                if (!expandedCards.remove(key)) expandedCards.add(key)
                refreshAll()
                true
            }
        })
        if (!expanded) return
        if (entries.isEmpty()) {
            category.addPreference(Preference(ctx).apply {
                title = getString(emptyRes)
                isSelectable = false
                isEnabled = false
            })
            return
        }
        val now = System.currentTimeMillis()
        for (entry in entries.take(MAX_SHOWN_PER_TYPE)) {
            val timeStr = if (entry.timestampMs > 0L) {
                DateUtils.getRelativeTimeSpanString(
                    entry.timestampMs,
                    now,
                    DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE,
                ).toString()
            } else {
                ""
            }
            val summaryParts = buildList {
                if (entry.detail.isNotBlank()) add(entry.detail)
                if (entry.identifier.isNotBlank()) add(entry.identifier)
                if (timeStr.isNotBlank()) add(timeStr)
            }
            category.addPreference(Preference(ctx).apply {
                title = entry.title
                summary = summaryParts.joinToString(" · ")
                setOnPreferenceClickListener {
                    showEntryActionDialog(entry)
                    true
                }
            })
        }
    }

    private fun showEntryActionDialog(entry: WirelessHistoryStore.Entry) {
        val ctx = context ?: return
        val builder = AlertDialog.Builder(ctx)
            .setTitle(entry.title)
            .setMessage(
                buildString {
                    append(entry.detail)
                    if (entry.identifier.isNotBlank()) append("\n").append(entry.identifier)
                    if (entry.timestampMs > 0L) {
                        append("\n").append(
                            DateUtils.formatDateTime(
                                ctx,
                                entry.timestampMs,
                                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR,
                            )
                        )
                    }
                }
            )
            .setPositiveButton(R.string.wireless_history_delete_entry) { _, _ ->
                WirelessHistoryStore.deleteEntry(ctx, entry, alsoForgetSaved = false)
                refreshAll()
            }
            .setNegativeButton(android.R.string.cancel, null)

        when (entry.type) {
            WirelessHistoryStore.Type.BLUETOOTH -> {
                builder.setNeutralButton(R.string.wireless_history_delete_and_unpair) { _, _ ->
                    WirelessHistoryStore.deleteEntry(ctx, entry, alsoForgetSaved = true)
                    Toast.makeText(ctx, R.string.wireless_history_entry_deleted, Toast.LENGTH_SHORT).show()
                    refreshAll()
                }
            }
            WirelessHistoryStore.Type.WIFI -> {
                builder.setNeutralButton(R.string.wireless_history_delete_and_forget) { _, _ ->
                    WirelessHistoryStore.deleteEntry(ctx, entry, alsoForgetSaved = true)
                    Toast.makeText(ctx, R.string.wireless_history_entry_deleted, Toast.LENGTH_SHORT).show()
                    refreshAll()
                }
            }
            WirelessHistoryStore.Type.HOTSPOT -> Unit
        }
        builder.show()
    }

    private fun showDeleteNowDialog() {
        val ctx = context ?: return
        val pad = (20 * resources.displayMetrics.density).toInt()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
        }
        val group = RadioGroup(ctx)
        val rbAll = RadioButton(ctx).apply { text = getString(R.string.wireless_history_clear_all); id = 1 }
        val rbBt = RadioButton(ctx).apply { text = getString(R.string.wireless_history_bt_category); id = 2 }
        val rbWifi = RadioButton(ctx).apply { text = getString(R.string.wireless_history_wifi_category); id = 3 }
        val rbAp = RadioButton(ctx).apply { text = getString(R.string.wireless_history_hotspot_category); id = 4 }
        group.addView(rbAll)
        group.addView(rbBt)
        group.addView(rbWifi)
        group.addView(rbAp)
        group.check(rbAll.id)
        container.addView(group)

        val cbForget = CheckBox(ctx).apply {
            text = getString(R.string.wireless_history_forget_saved_title)
            isChecked = WirelessHistoryStore.isForgetSavedOnDelete(ctx)
            setPadding(0, pad / 2, 0, 0)
        }
        container.addView(cbForget)

        AlertDialog.Builder(ctx)
            .setTitle(R.string.wireless_history_delete_now_title)
            .setView(container)
            .setPositiveButton(R.string.wireless_history_delete_confirm) { _, _ ->
                val types = when (group.checkedRadioButtonId) {
                    rbBt.id -> setOf(WirelessHistoryStore.Type.BLUETOOTH)
                    rbWifi.id -> setOf(WirelessHistoryStore.Type.WIFI)
                    rbAp.id -> setOf(WirelessHistoryStore.Type.HOTSPOT)
                    else -> setOf(
                        WirelessHistoryStore.Type.BLUETOOTH,
                        WirelessHistoryStore.Type.WIFI,
                        WirelessHistoryStore.Type.HOTSPOT,
                    )
                }
                val count = WirelessHistoryStore.clearHistory(ctx, types, cbForget.isChecked)
                Toast.makeText(
                    ctx,
                    getString(R.string.wireless_history_deleted_toast, count),
                    Toast.LENGTH_SHORT,
                ).show()
                refreshAll()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    companion object {
        private const val KEY_AUTO_DELETE = "wireless_history_auto_delete"
        private const val KEY_DELETE_TIMER = "wireless_history_delete_timer"
        private const val KEY_AUTO_BT = "wireless_history_auto_bt"
        private const val KEY_AUTO_WIFI = "wireless_history_auto_wifi"
        private const val KEY_AUTO_HOTSPOT = "wireless_history_auto_hotspot"
        private const val KEY_FORGET_SAVED = "wireless_history_forget_saved"
        private const val KEY_DELETE_NOW = "wireless_history_delete_now"
        private const val STATE_EXPANDED = "expanded_history_cards"
        private const val KEY_CAT_BT = "wireless_history_bt_category"
        private const val KEY_CAT_WIFI = "wireless_history_wifi_category"
        private const val KEY_CAT_HOTSPOT = "wireless_history_hotspot_category"
        private const val MAX_SHOWN_PER_TYPE = 40

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER =
            BaseSearchIndexProvider(R.xml.graphium_wireless_history_settings)
    }
}
