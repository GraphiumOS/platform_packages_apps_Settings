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

package com.android.settings.privacy

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.ext.settings.ExtSettings
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Bundle
import android.os.CancellationSignal
import android.widget.Toast
import com.android.settings.R

/**
 * Hides one app from the launcher's long-press menu without opening Settings: it asks for the
 * screen lock (or a confirmation when there is none), stores the choice like Settings > App lock
 * and hide, and closes. Only callers with MANAGE_ACTIVITY_TASKS (the launcher) may start it.
 */
class AppHideToggleActivity : Activity() {

    private lateinit var packageNameToHide: String
    private var label: CharSequence = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PACKAGE)
        if (pkg.isNullOrEmpty() || isHome(pkg) || pkg == packageName) {
            finish()
            return
        }
        packageNameToHide = pkg
        label =
            try {
                packageManager.getApplicationInfo(pkg, 0).loadLabel(packageManager)
            } catch (e: PackageManager.NameNotFoundException) {
                finish()
                return
            }
        val km = getSystemService(KeyguardManager::class.java)
        if (km != null && km.isDeviceSecure) {
            authenticate()
        } else {
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(getString(R.string.app_hide_confirm_title, label))
                .setMessage(R.string.app_hide_confirm_message)
                .setPositiveButton(R.string.app_hide_confirm_button) { _, _ -> hide() }
                .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
                .setOnCancelListener { finish() }
                .show()
        }
    }

    private fun authenticate() {
        BiometricPrompt.Builder(this)
            .setTitle(getString(R.string.app_hide_confirm_title, label))
            .setSubtitle(getString(R.string.app_hide_confirm_message))
            .setAllowedAuthenticators(
                Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL
            )
            .build()
            .authenticate(
                CancellationSignal(),
                mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult?
                    ) = hide()

                    override fun onAuthenticationError(code: Int, message: CharSequence?) =
                        finish()
                },
            )
    }

    private fun hide() {
        val hidden =
            ExtSettings.HIDDEN_APPS.get(this).split(";").filter { it.isNotEmpty() }.toMutableSet()
        hidden.add(packageNameToHide)
        ExtSettings.HIDDEN_APPS.put(this, hidden.joinToString(";"))
        Toast.makeText(this, getString(R.string.app_hide_done, label), Toast.LENGTH_LONG).show()
        finish()
    }

    /** The launcher itself must never be hidden. */
    private fun isHome(pkg: String): Boolean =
        packageManager
            .queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DISABLED_COMPONENTS,
            )
            .any { it.activityInfo.packageName == pkg }

    companion object {
        const val EXTRA_PACKAGE = "package"
    }
}
