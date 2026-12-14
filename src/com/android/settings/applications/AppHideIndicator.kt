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
 * Per-app switch to hide the camera, microphone and location indicator of an app (read by
 * SystemUI, see AppOpsPrivacyItemMonitor.HIDDEN_INDICATOR_APPS_SETTING).
 */
private const val SETTING_KEY = "hidden_indicator_apps"

private fun readHidden(context: Context): Set<String> =
    (Settings.Secure.getString(context.contentResolver, SETTING_KEY) ?: "")
        .split(',')
        .filter { it.isNotEmpty() }
        .toSet()

private fun writeHidden(context: Context, hidden: Set<String>) {
    Settings.Secure.putString(context.contentResolver, SETTING_KEY, hidden.sorted().joinToString(","))
}

@Composable
fun AppHideIndicatorPreference(app: ApplicationInfo) {
    if (app.isSystemApp) {
        return
    }
    val context = LocalContext.current
    var hidden by remember { mutableStateOf(app.packageName in readHidden(context)) }
    val title = stringResource(R.string.app_hide_indicator_title)
    val summary = stringResource(R.string.app_hide_indicator_summary)
    SwitchPreference(
        remember(hidden) {
            object : SwitchPreferenceModel {
                override val title = title
                override val summary = { summary }
                override val checked = { hidden }
                override val onCheckedChange = { newChecked: Boolean ->
                    val set = readHidden(context).toMutableSet()
                    if (newChecked) set.add(app.packageName) else set.remove(app.packageName)
                    writeHidden(context, set)
                    hidden = newChecked
                }
            }
        }
    )
}
