/*
 * Copyright (C) 2026 GraphiumOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.applications

import android.content.Context
import android.content.pm.ApplicationInfo
import android.ext.settings.app.AppSwitch
import android.ext.settings.app.AswSpoofBatteryState
import android.ext.settings.app.AppTimeZones
import android.ext.settings.app.AswUseUtcTimeZone
import android.app.AlertDialog
import android.os.UserHandle
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.android.settings.R
import com.android.settings.spa.app.appinfo.AswPreference
import com.android.settings.applications.appinfo.RadioButtonAppInfoFragment
import com.android.settingslib.datetime.ZoneGetter
import com.android.settingslib.widget.FooterPreference

/** Per-app anti-fingerprinting switches: battery state and time zone. */
object AswAdapterSpoofBatteryState : AswAdapter<AswSpoofBatteryState>() {
    override fun getAppSwitch() = AswSpoofBatteryState.I

    override fun getAswTitle(ctx: Context) = ctx.getText(R.string.app_spoof_battery_title)
    override fun getOnTitle(ctx: Context) = ctx.getText(R.string.app_spoof_battery_on)
    override fun getOffTitle(ctx: Context) = ctx.getText(R.string.app_spoof_battery_off)

    override fun getDetailFragmentClass() = AppSpoofBatteryStateFragment::class

    override fun shouldIncludeInAppListPage(
        app: ApplicationInfo,
        gosPs: android.content.pm.GosPackageState,
    ) = !app.isSystemApp
}

object AswAdapterUseUtcTimeZone : AswAdapter<AswUseUtcTimeZone>() {
    override fun getAppSwitch() = AswUseUtcTimeZone.I

    override fun getAswTitle(ctx: Context) = ctx.getText(R.string.app_utc_time_zone_title)
    override fun getOnTitle(ctx: Context) = ctx.getText(R.string.app_utc_time_zone_on)
    override fun getOffTitle(ctx: Context) = ctx.getText(R.string.app_utc_time_zone_off)

    override fun getDetailFragmentClass() = AppUseUtcTimeZoneFragment::class

    override fun shouldIncludeInAppListPage(
        app: ApplicationInfo,
        gosPs: android.content.pm.GosPackageState,
    ) = !app.isSystemApp
}

@Composable
fun AppFingerprintingPreferences(app: ApplicationInfo) {
    if (app.isSystemApp) {
        return
    }
    val context = LocalContext.current
    AswPreference(context, app, AswAdapterSpoofBatteryState)
    AswPreference(context, app, AswAdapterUseUtcTimeZone)
}

class AppSpoofBatteryStateFragment : AswAppInfoFragment<AswSpoofBatteryState>() {
    override fun getAswAdapter() = AswAdapterSpoofBatteryState

    override fun getOnSummary() = getText(R.string.app_spoof_battery_on_summary)

    override fun getOffSummary() = getText(R.string.app_spoof_battery_off_summary)

    override fun getSummaryForImmutabilityReason(ir: Int): CharSequence? {
        return if (ir == AppSwitch.IR_IS_SYSTEM_APP) {
            getText(R.string.app_fingerprinting_ir_is_system_app)
        } else null
    }

    override fun updateFooter(fp: FooterPreference) {
        fp.setTitle(R.string.app_spoof_battery_footer)
    }
}

class AppUseUtcTimeZoneFragment : AswAppInfoFragment<AswUseUtcTimeZone>() {
    override fun getAswAdapter() = AswAdapterUseUtcTimeZone

    override fun getOnSummary() = getText(R.string.app_utc_time_zone_on_summary)

    override fun getOffSummary() = getText(R.string.app_utc_time_zone_off_summary)

    override fun getSummaryForImmutabilityReason(ir: Int): CharSequence? {
        return if (ir == AppSwitch.IR_IS_SYSTEM_APP) {
            getText(R.string.app_fingerprinting_ir_is_system_app)
        } else null
    }

    override fun updateFooter(fp: FooterPreference) {
        fp.setTitle(R.string.app_utc_time_zone_footer)
    }

    // The time zone the app uses when the switch is on: UTC unless another one is chosen.
    override fun getExtraPrefModels(): MutableList<RadioButtonAppInfoFragment.PrefModel> {
        val ctx = requireContext()
        val link = RadioButtonAppInfoFragment.LinkPrefModel().apply {
            title = getText(R.string.app_time_zone_choose_title)
            summary = zoneLabel(ctx, currentZoneId(ctx))
            onClick = Runnable { chooseZone(ctx) }
        }
        return (super.getExtraPrefModels() + link).toMutableList()
    }

    private fun ctxForUser(ctx: Context): Context =
        ctx.createContextAsUser(UserHandle.of(mUserId), 0)

    private fun currentZoneId(ctx: Context): String =
        AppTimeZones.get(ctxForUser(ctx), mUserId, mPackageName) ?: AppTimeZones.DEFAULT

    private fun zoneLabel(ctx: Context, id: String): CharSequence {
        val zone = ZoneGetter.getZonesList(ctx).firstOrNull { it[ZoneGetter.KEY_ID] == id }
        return zone?.let { "${it[ZoneGetter.KEY_GMT]} ${it[ZoneGetter.KEY_DISPLAYNAME]}" } ?: id
    }

    private fun chooseZone(ctx: Context) {
        val ids = ArrayList<String>()
        val labels = ArrayList<CharSequence>()
        ids.add(AppTimeZones.DEFAULT)
        labels.add(AppTimeZones.DEFAULT)
        for (zone in ZoneGetter.getZonesList(ctx)) {
            val id = zone[ZoneGetter.KEY_ID] as String
            if (id == AppTimeZones.DEFAULT) continue
            ids.add(id)
            labels.add("${zone[ZoneGetter.KEY_GMT]} ${zone[ZoneGetter.KEY_DISPLAYNAME]}")
        }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.app_time_zone_choose_title)
            .setSingleChoiceItems(labels.toTypedArray(), ids.indexOf(currentZoneId(ctx))) { dialog, i ->
                AppTimeZones.put(ctxForUser(ctx), mPackageName, ids[i])
                dialog.dismiss()
                refreshUi()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
