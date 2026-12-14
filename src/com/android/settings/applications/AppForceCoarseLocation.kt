/*
 * Copyright (C) 2026 GraphiumOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.applications

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.ext.settings.app.AppSwitch
import android.ext.settings.app.AswForceCoarseLocation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.android.settings.R
import com.android.settings.spa.app.appinfo.AswPreference
import com.android.settingslib.widget.FooterPreference

/** Per-app switch: give the app only approximate location, even with precise location granted. */
object AswAdapterForceCoarseLocation : AswAdapter<AswForceCoarseLocation>() {

    override fun getAppSwitch() = AswForceCoarseLocation.I

    override fun getAswTitle(ctx: Context) = ctx.getText(R.string.app_force_coarse_location_title)
    override fun getOnTitle(ctx: Context) = ctx.getText(R.string.app_force_coarse_location_on)
    override fun getOffTitle(ctx: Context) = ctx.getText(R.string.app_force_coarse_location_off)

    override fun getDetailFragmentClass() = AppForceCoarseLocationFragment::class

    override fun shouldIncludeInAppListPage(
        app: ApplicationInfo,
        gosPs: android.content.pm.GosPackageState,
    ) = !app.isSystemApp
}

@Composable
fun AppForceCoarseLocationPreference(app: ApplicationInfo) {
    val context = LocalContext.current
    // only relevant for apps that can ask for location
    val requestsLocation = remember(app) { requestsLocation(context, app) }
    if (requestsLocation && !app.isSystemApp) {
        AswPreference(context, app, AswAdapterForceCoarseLocation)
    }
}

private fun requestsLocation(context: Context, app: ApplicationInfo): Boolean {
    return try {
        context.packageManager.getPackageInfoAsUser(
            app.packageName, PackageManager.GET_PERMISSIONS, android.os.UserHandle.getUserId(app.uid)
        ).requestedPermissions?.any {
            it == Manifest.permission.ACCESS_FINE_LOCATION
                || it == Manifest.permission.ACCESS_COARSE_LOCATION
        } ?: false
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }
}

class AppForceCoarseLocationFragment : AswAppInfoFragment<AswForceCoarseLocation>() {

    override fun getAswAdapter() = AswAdapterForceCoarseLocation

    // location requests check the setting on each call, no need to restart the app
    override fun shouldKillUidAfterChange() = false

    override fun getOnSummary() = getText(R.string.app_force_coarse_location_on_summary)

    override fun getOffSummary() = getText(R.string.app_force_coarse_location_off_summary)

    override fun getSummaryForImmutabilityReason(ir: Int): CharSequence? {
        val id = when (ir) {
            AppSwitch.IR_IS_SYSTEM_APP -> R.string.app_force_coarse_location_ir_is_system_app
            else -> return null
        }
        return getText(id)
    }

    override fun updateFooter(fp: FooterPreference) {
        fp.setTitle(R.string.app_force_coarse_location_footer)
    }
}
