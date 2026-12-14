/*
 * Copyright (C) 2026 GraphiumOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.applications

import android.content.Context
import android.content.pm.ApplicationInfo
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.settings.R
import com.android.settingslib.spa.widget.preference.SwitchPreference
import com.android.settingslib.spa.widget.preference.SwitchPreferenceModel

/**
 * Per-app switch: tell the app that Advanced Protection is on. Off hides it from the app (read by
 * AdvancedProtectionService, see HIDDEN_FROM_APPS_SETTING).
 */
private const val SETTING_KEY = "advanced_protection_hidden_apps"

private fun readHidden(context: Context): Set<String> =
    (Settings.Secure.getString(context.contentResolver, SETTING_KEY) ?: "")
        .split(',')
        .filter { it.isNotEmpty() }
        .toSet()

private fun writeHidden(context: Context, hidden: Set<String>) {
    Settings.Secure.putString(context.contentResolver, SETTING_KEY, hidden.sorted().joinToString(","))
}

@Composable
fun AppAdvancedProtectionPreference(app: ApplicationInfo) {
    if (app.isSystemApp) {
        return
    }
    val context = LocalContext.current
    var told by remember { mutableStateOf(app.packageName !in readHidden(context)) }
    val title = stringResource(R.string.app_advanced_protection_title)
    val summary = stringResource(R.string.app_advanced_protection_summary)
    SwitchPreference(
        remember(told) {
            object : SwitchPreferenceModel {
                override val title = title
                override val summary = { summary }
                override val checked = { told }
                override val onCheckedChange = { newChecked: Boolean ->
                    val set = readHidden(context).toMutableSet()
                    if (newChecked) set.remove(app.packageName) else set.add(app.packageName)
                    writeHidden(context, set)
                    told = newChecked
                }
            }
        }
    )
}
