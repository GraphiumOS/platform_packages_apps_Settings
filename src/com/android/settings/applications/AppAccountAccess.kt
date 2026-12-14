/*
 * Copyright (C) 2026 GraphiumOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.applications

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.os.UserHandle
import androidx.appcompat.app.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreferenceCompat
import com.android.settings.R
import com.android.settings.applications.appinfo.AppInfoDashboardFragment
import com.android.settings.spa.app.appinfo.AppInfoSettingsProvider
import com.android.settingslib.spa.widget.preference.Preference
import com.android.settingslib.spa.widget.preference.PreferenceModel
import com.android.settingslib.spaprivileged.model.app.installed
import com.android.settingslib.spaprivileged.model.app.userId
import com.android.settingslib.widget.FooterPreference

/**
 * GraphiumOS Account Scopes (App info > Account access): choose which accounts on the device the
 * app can see. Uses the account visibility API of AccountManager: apps see only the accounts that
 * are visible to them, unless they get access through other means (e.g. being the authenticator
 * of the account, or the legacy GET_ACCOUNTS permission for old apps, which Contact Scopes can
 * replace).
 */
@Composable
fun AppAccountAccessPreference(app: ApplicationInfo) {
    if (!app.installed || app.isSystemApp) {
        return
    }
    val context = LocalContext.current
    val summary = remember(app) { getSummary(context, app) }
    Preference(object : PreferenceModel {
        override val title = context.getString(R.string.app_account_access_title)
        override val summary = { summary }
        override val onClick: () -> Unit = {
            AppInfoDashboardFragment.startAppInfoFragment(
                AppAccountAccessFragment::class.java,
                app, context, AppInfoSettingsProvider.METRICS_CATEGORY,
            )
        }
    })
}

private fun getAccounts(ctx: Context, userId: Int): Array<Account> =
    AccountManager.get(ctx).getAccountsAsUser(userId)

private fun isVisible(am: AccountManager, account: Account, pkg: String): Boolean {
    val v = am.getAccountVisibility(account, pkg)
    return v == AccountManager.VISIBILITY_VISIBLE
            || v == AccountManager.VISIBILITY_USER_MANAGED_VISIBLE
}

private fun getSummary(ctx: Context, app: ApplicationInfo): String {
    val accounts = getAccounts(ctx, app.userId)
    if (accounts.isEmpty()) {
        return ctx.getString(R.string.app_account_access_no_accounts)
    }
    val am = AccountManager.get(ctx)
    val visible = accounts.count { isVisible(am, it, app.packageName) }
    return ctx.resources.getQuantityString(R.plurals.app_account_access_summary,
            visible, visible, accounts.size)
}

class AppAccountAccessFragment : AppInfoWithHeader() {

    private lateinit var screen: PreferenceScreen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requireActivity().setTitle(R.string.app_account_access_title)
        screen = preferenceManager.createPreferenceScreen(prefContext)
        preferenceScreen = screen
    }

    override fun refreshUi(): Boolean {
        val ctx = requireContext()
        val am = AccountManager.get(ctx)
        val pkg = mPackageName
        screen.removeAll()

        val accounts = getAccounts(ctx, mUserId)
        for (account in accounts) {
            SwitchPreferenceCompat(prefContext).apply {
                key = "${account.type}/${account.name}"
                title = account.name
                summary = getAccountTypeLabel(ctx, account.type)
                isChecked = isVisible(am, account, pkg)
                setOnPreferenceChangeListener { _, value ->
                    val visibility = if (value as Boolean) {
                        AccountManager.VISIBILITY_USER_MANAGED_VISIBLE
                    } else {
                        AccountManager.VISIBILITY_USER_MANAGED_NOT_VISIBLE
                    }
                    am.setAccountVisibility(account, pkg, visibility)
                }
                screen.addPreference(this)
            }
        }

        FooterPreference(prefContext).apply {
            setTitle(if (accounts.isEmpty()) R.string.app_account_access_no_accounts
                    else R.string.app_account_access_footer)
            screen.addPreference(this)
        }
        return true
    }

    private fun getAccountTypeLabel(ctx: Context, type: String): CharSequence {
        val desc = AccountManager.get(ctx).authenticatorTypes.firstOrNull { it.type == type }
                ?: return type
        return try {
            val pkgCtx = ctx.createPackageContextAsUser(desc.packageName, 0,
                    UserHandle.of(mUserId))
            pkgCtx.getText(desc.labelId)
        } catch (e: Exception) {
            type
        }
    }

    override fun createDialog(id: Int, errorCode: Int): AlertDialog? = null

    override fun getMetricsCategory(): Int = METRICS_CATEGORY_UNKNOWN
}
