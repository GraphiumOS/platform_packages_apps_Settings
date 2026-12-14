package com.android.settings.graphium

import android.app.settings.SettingsEnums
import android.net.Uri
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.preference.Preference
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

/** Graphium > Backup and restore: save the GraphiumOS settings to a file and load them again. */
@SearchIndexable
class GraphiumBackupFragment : DashboardFragment() {
    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) export(uri)
        }
    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) import(uri)
        }

    override fun getPreferenceScreenResId() = R.xml.graphium_backup_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "GraphiumBackup"

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        when (preference.key) {
            "graphium_backup_export" -> exportLauncher.launch("graphium-backup.json")
            "graphium_backup_import" -> importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            else -> return super.onPreferenceTreeClick(preference)
        }
        return true
    }

    private fun export(uri: Uri) {
        val ctx = requireContext()
        try {
            val text = GraphiumBackup.exportAll(ctx)
            ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
            Toast.makeText(ctx, R.string.graphium_backup_saved, Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(ctx, R.string.graphium_backup_save_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun import(uri: Uri) {
        val ctx = requireContext()
        try {
            val text = ctx.contentResolver.openInputStream(uri)!!.use { String(it.readBytes()) }
            val r = GraphiumBackup.importAll(ctx, text)
            Toast.makeText(ctx, getString(R.string.graphium_backup_restored, r.applied, r.skipped),
                Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(ctx, R.string.graphium_backup_bad_file, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.graphium_backup_settings)
    }
}
