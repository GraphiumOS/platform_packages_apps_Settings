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

package com.android.settings.graphium

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.app.settings.SettingsEnums
import android.content.Context
import android.content.Intent
import android.ext.settings.ExtSettings
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import com.android.internal.widget.LockPatternUtils
import com.android.internal.widget.LockPatternView
import com.android.internal.widget.LockscreenCredential
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import java.util.concurrent.Executors

/**
 * GraphiumOS System Cloner management and setup screen. Protected behind the current space's
 * screen lock on entry. Accessible from Graphium settings, from inside the Clone space, or via
 * the customizable secret dialer code (*#*#<code>#*#*) when hidden.
 */
@SearchIndexable
class GraphiumSystemClonerFragment : DashboardFragment() {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var authenticated = false
    private var pendingMoveFiles = false

    private val confirmCredential =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                authenticated = true
                rebuildScreen()
            } else {
                finish()
            }
        }

    private val pickFilesLauncher =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNullOrEmpty()) return@registerForActivityResult
            val ctx = requireContext().applicationContext
            val move = pendingMoveFiles
            Toast.makeText(ctx, R.string.graphium_system_cloner_transfer_in_progress, Toast.LENGTH_SHORT).show()
            executor.execute {
                val count = SystemClonerHelper.transferUrisToOtherSpace(ctx, uris, move)
                mainHandler.post {
                    if (!isAdded) return@post
                    val msg =
                        if (count > 0) {
                            getString(R.string.graphium_system_cloner_transfer_done, count)
                        } else {
                            getString(R.string.graphium_system_cloner_transfer_failed)
                        }
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                }
            }
        }

    override fun onCreate(icicle: Bundle?) {
        super.onCreate(icicle)
        val ctx = requireContext()
        if (!SystemClonerHelper.isMainSpace() && !SystemClonerHelper.isInCloneSpace(ctx)) {
            finish()
            return
        }
        val km = ctx.getSystemService(KeyguardManager::class.java)
        if (km != null && km.isDeviceSecure) {
            val intent =
                km.createConfirmDeviceCredentialIntent(
                    getString(R.string.graphium_system_cloner_title),
                    getString(R.string.graphium_system_cloner_auth_prompt),
                )
            if (intent != null) {
                confirmCredential.launch(intent)
                return
            }
        }
        authenticated = true
        rebuildScreen()
    }

    override fun onResume() {
        super.onResume()
        if (authenticated) {
            rebuildScreen()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
    }

    override fun getPreferenceScreenResId() = R.xml.graphium_system_cloner_settings

    override fun getMetricsCategory() = SettingsEnums.PAGE_UNKNOWN

    override fun getLogTag() = "GraphiumSystemCloner"

    private fun rebuildScreen() {
        val screen = preferenceScreen ?: return
        val ctx = context ?: return
        screen.removeAll()

        val hasClone = SystemClonerHelper.hasCloneSpace(ctx)
        val inClone = SystemClonerHelper.isInCloneSpace(ctx)

        if (!hasClone) {
            screen.addPreference(
                Preference(ctx).apply {
                    title = getString(R.string.graphium_system_cloner_intro_title)
                    summary = getString(R.string.graphium_system_cloner_intro_summary)
                    isSelectable = false
                }
            )
            screen.addPreference(
                Preference(ctx).apply {
                    key = "create_system_clone"
                    title = getString(R.string.graphium_system_cloner_create_title)
                    summary = getString(R.string.graphium_system_cloner_create_summary)
                    setOnPreferenceClickListener {
                        startCreateCloneFlow()
                        true
                    }
                }
            )
            return
        }

        // 1. Space actions
        val spaceCat =
            PreferenceCategory(ctx).apply {
                title = getString(R.string.graphium_system_cloner_cat_space)
            }
        screen.addPreference(spaceCat)

        spaceCat.addPreference(
            Preference(ctx).apply {
                key = "switch_space"
                title =
                    getString(
                        if (inClone) R.string.graphium_system_cloner_enter_main
                        else R.string.graphium_system_cloner_enter_clone
                    )
                summary =
                    getString(
                        if (inClone) R.string.graphium_system_cloner_enter_main_summary
                        else R.string.graphium_system_cloner_enter_clone_summary
                    )
                setOnPreferenceClickListener {
                    if (!SystemClonerHelper.switchSpace(ctx)) {
                        Toast.makeText(
                            ctx,
                            R.string.graphium_system_cloner_switch_failed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    true
                }
            }
        )

        if (!inClone) {
            spaceCat.addPreference(
                Preference(ctx).apply {
                    key = "clone_apps"
                    title = getString(R.string.graphium_system_cloner_clone_apps_title)
                    summary = getString(R.string.graphium_system_cloner_clone_apps_summary)
                    setOnPreferenceClickListener {
                        showCloneAppsDialog()
                        true
                    }
                }
            )
        }

        spaceCat.addPreference(
            Preference(ctx).apply {
                key = "transfer_files"
                title =
                    getString(
                        if (inClone) R.string.graphium_system_cloner_export_files_title
                        else R.string.graphium_system_cloner_import_files_title
                    )
                summary = getString(R.string.graphium_system_cloner_transfer_files_summary)
                setOnPreferenceClickListener {
                    showTransferFilesDialog()
                    true
                }
            }
        )

        // 2. Lock screen & biometrics
        val authCat =
            PreferenceCategory(ctx).apply {
                title = getString(R.string.graphium_system_cloner_cat_auth)
            }
        screen.addPreference(authCat)

        authCat.addPreference(
            Preference(ctx).apply {
                key = "change_clone_credential"
                title = getString(R.string.graphium_system_cloner_change_cred_title)
                summary = getString(R.string.graphium_system_cloner_change_cred_summary)
                setOnPreferenceClickListener {
                    showChangeCloneCredentialDialog()
                    true
                }
            }
        )

        val fingerprints = SystemClonerHelper.getCurrentUserFingerprints(ctx)
        val taggedFpId = SystemClonerHelper.getCurrentSpaceSwitchFingerId(ctx)
        val taggedName = fingerprints.firstOrNull { it.biometricId == taggedFpId }?.name?.toString()
        authCat.addPreference(
            Preference(ctx).apply {
                key = "switch_fingerprint"
                title =
                    getString(
                        if (inClone) R.string.graphium_system_cloner_return_fp_title
                        else R.string.graphium_system_cloner_clone_fp_title
                    )
                summary =
                    if (taggedName != null) {
                        getString(R.string.graphium_system_cloner_fp_selected, taggedName)
                    } else {
                        getString(R.string.graphium_system_cloner_fp_none)
                    }
                setOnPreferenceClickListener {
                    showFingerprintPickerDialog()
                    true
                }
            }
        )

        // 3. Privacy, stealth & behavior
        val privacyCat =
            PreferenceCategory(ctx).apply {
                title = getString(R.string.graphium_system_cloner_cat_privacy)
            }
        screen.addPreference(privacyCat)

        val secretCode = ExtSettings.SYSTEM_CLONE_SECRET_CODE.get(ctx)?.ifBlank { "25663" } ?: "25663"

        privacyCat.addPreference(
            SwitchPreferenceCompat(ctx).apply {
                key = "hide_entry"
                title = getString(R.string.graphium_system_cloner_hide_entry_title)
                summary = getString(R.string.graphium_system_cloner_hide_entry_summary, secretCode)
                isChecked = ExtSettings.SYSTEM_CLONE_HIDE_ENTRY.get(ctx)
                setOnPreferenceChangeListener { _, newValue ->
                    ExtSettings.SYSTEM_CLONE_HIDE_ENTRY.put(ctx, newValue as Boolean)
                    true
                }
            }
        )

        privacyCat.addPreference(
            Preference(ctx).apply {
                key = "secret_code"
                title = getString(R.string.graphium_system_cloner_secret_code_title)
                summary = getString(R.string.graphium_system_cloner_secret_code_summary, secretCode)
                setOnPreferenceClickListener {
                    showSecretCodeDialog()
                    true
                }
            }
        )

        privacyCat.addPreference(
            SwitchPreferenceCompat(ctx).apply {
                key = "stop_on_exit"
                title = getString(R.string.graphium_system_cloner_stop_on_exit_title)
                summary = getString(R.string.graphium_system_cloner_stop_on_exit_summary)
                isChecked = ExtSettings.SYSTEM_CLONE_STOP_ON_EXIT.get(ctx)
                setOnPreferenceChangeListener { _, newValue ->
                    ExtSettings.SYSTEM_CLONE_STOP_ON_EXIT.put(ctx, newValue as Boolean)
                    true
                }
            }
        )

        privacyCat.addPreference(
            SwitchPreferenceCompat(ctx).apply {
                key = "show_qs_tile"
                title = getString(R.string.graphium_system_cloner_qs_tile_title)
                summary = getString(R.string.graphium_system_cloner_qs_tile_summary)
                isChecked = ExtSettings.SYSTEM_CLONE_SHOW_QS_TILE.get(ctx)
                setOnPreferenceChangeListener { _, newValue ->
                    ExtSettings.SYSTEM_CLONE_SHOW_QS_TILE.put(ctx, newValue as Boolean)
                    true
                }
            }
        )

        privacyCat.addPreference(
            SwitchPreferenceCompat(ctx).apply {
                key = "bridge_notifications"
                title = getString(R.string.graphium_system_cloner_bridge_notif_title)
                summary = getString(R.string.graphium_system_cloner_bridge_notif_summary)
                isChecked = ExtSettings.SYSTEM_CLONE_BRIDGE_NOTIFICATIONS.get(ctx)
                setOnPreferenceChangeListener { _, newValue ->
                    ExtSettings.SYSTEM_CLONE_BRIDGE_NOTIFICATIONS.put(ctx, newValue as Boolean)
                    true
                }
            }
        )

        privacyCat.addPreference(
            SwitchPreferenceCompat(ctx).apply {
                key = "allow_calls_sms"
                title = getString(R.string.graphium_system_cloner_calls_sms_title)
                summary = getString(R.string.graphium_system_cloner_calls_sms_summary)
                isChecked = ExtSettings.SYSTEM_CLONE_ALLOW_CALLS_SMS.get(ctx)
                setOnPreferenceChangeListener { _, newValue ->
                    SystemClonerHelper.applyCallsSmsPolicy(ctx, newValue as Boolean)
                    true
                }
            }
        )

        // 4. Danger zone
        val dangerCat =
            PreferenceCategory(ctx).apply {
                title = getString(R.string.graphium_system_cloner_cat_danger)
            }
        screen.addPreference(dangerCat)

        dangerCat.addPreference(
            Preference(ctx).apply {
                key = "delete_clone"
                title = getString(R.string.graphium_system_cloner_delete_title)
                summary = getString(R.string.graphium_system_cloner_delete_summary)
                setOnPreferenceClickListener {
                    showDeleteCloneDialog()
                    true
                }
            }
        )
    }

    private fun startCreateCloneFlow() {
        val ctx = requireContext()
        val lpu = LockPatternUtils(ctx)
        if (!lpu.isSecure(UserHandle.USER_SYSTEM)) {
            AlertDialog.Builder(ctx)
                .setTitle(R.string.graphium_system_cloner_need_main_lock_title)
                .setMessage(R.string.graphium_system_cloner_need_main_lock_message)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
            return
        }
        showCredentialSetupDialog(
            titleRes = R.string.graphium_system_cloner_set_cred_title,
            requireCurrentCloneCred = false,
        ) { _, newCred ->
            val progress =
                AlertDialog.Builder(ctx)
                    .setTitle(R.string.graphium_system_cloner_creating_title)
                    .setMessage(R.string.graphium_system_cloner_creating_message)
                    .setCancelable(false)
                    .show()
            val appCtx = ctx.applicationContext
            val cloneName = getString(R.string.graphium_system_cloner_default_user_name)
            executor.execute {
                val createdId = SystemClonerHelper.createCloneSpace(appCtx, cloneName, newCred)
                newCred.zeroize()
                mainHandler.post {
                    progress.dismiss()
                    if (!isAdded) return@post
                    if (createdId > UserHandle.USER_SYSTEM) {
                        rebuildScreen()
                        AlertDialog.Builder(requireContext())
                            .setTitle(R.string.graphium_system_cloner_created_title)
                            .setMessage(R.string.graphium_system_cloner_created_message)
                            .setPositiveButton(R.string.graphium_system_cloner_enter_clone) { _, _ ->
                                SystemClonerHelper.switchSpace(requireContext())
                            }
                            .setNegativeButton(android.R.string.ok, null)
                            .show()
                    } else {
                        Toast.makeText(
                            requireContext(),
                            R.string.graphium_system_cloner_create_failed,
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            }
        }
    }

    private fun showChangeCloneCredentialDialog() {
        showCredentialSetupDialog(
            titleRes = R.string.graphium_system_cloner_change_cred_title,
            requireCurrentCloneCred = true,
        ) { currentCred, newCred ->
            val appCtx = requireContext().applicationContext
            executor.execute {
                val ok =
                    SystemClonerHelper.updateCloneCredential(
                        appCtx,
                        currentCred ?: LockscreenCredential.createNone(),
                        newCred,
                    )
                currentCred?.zeroize()
                newCred.zeroize()
                mainHandler.post {
                    if (!isAdded) return@post
                    Toast.makeText(
                        requireContext(),
                        if (ok) R.string.graphium_system_cloner_cred_updated
                        else R.string.graphium_system_cloner_cred_update_failed,
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    private fun showCredentialSetupDialog(
        titleRes: Int,
        requireCurrentCloneCred: Boolean,
        onConfirmed: (currentCred: LockscreenCredential?, newCred: LockscreenCredential) -> Unit,
    ) {
        val ctx = requireContext()
        val oldType =
            if (requireCurrentCloneCred) {
                LockPatternUtils(ctx)
                    .getCredentialTypeForUser(SystemClonerHelper.getCloneUserId(ctx))
            } else {
                null
            }
        if (oldType == LockPatternUtils.CREDENTIAL_TYPE_PATTERN) {
            showPatternDialog(titleRes, R.string.graphium_system_cloner_draw_current) { cells ->
                showTypedCredentialDialog(
                    titleRes,
                    null,
                    LockscreenCredential.createPattern(cells),
                    onConfirmed,
                )
            }
        } else {
            showTypedCredentialDialog(titleRes, oldType, null, onConfirmed)
        }
    }

    /**
     * Asks for a new PIN or password, with a button to draw a pattern instead. [oldTypedType] is
     * set if the current PIN or password must be typed too; [drawnCurrent] is the current
     * pattern, if it was already drawn.
     */
    private fun showTypedCredentialDialog(
        titleRes: Int,
        oldTypedType: Int?,
        drawnCurrent: LockscreenCredential?,
        onConfirmed: (currentCred: LockscreenCredential?, newCred: LockscreenCredential) -> Unit,
    ) {
        val ctx = requireContext()
        val pad = (20 * resources.displayMetrics.density).toInt()
        val container =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad / 2, pad, 0)
            }

        val currentInput =
            if (oldTypedType != null) {
                EditText(ctx).apply {
                    hint = getString(R.string.graphium_system_cloner_current_cred_hint)
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }.also { container.addView(it) }
            } else {
                null
            }

        val usePasswordCheck =
            CheckBox(ctx).apply {
                text = getString(R.string.graphium_system_cloner_use_password_checkbox)
            }
        val firstInput =
            EditText(ctx).apply {
                hint = getString(R.string.graphium_system_cloner_new_pin_hint)
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            }
        val confirmInput =
            EditText(ctx).apply {
                hint = getString(R.string.graphium_system_cloner_confirm_cred_hint)
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            }

        usePasswordCheck.setOnCheckedChangeListener { _, isPassword ->
            val type =
                if (isPassword) {
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                } else {
                    InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
                }
            firstInput.inputType = type
            confirmInput.inputType = type
            firstInput.hint =
                getString(
                    if (isPassword) R.string.graphium_system_cloner_new_password_hint
                    else R.string.graphium_system_cloner_new_pin_hint
                )
            firstInput.setText("")
            confirmInput.setText("")
        }

        container.addView(usePasswordCheck)
        container.addView(firstInput)
        container.addView(confirmInput)

        val dialog =
            AlertDialog.Builder(ctx)
                .setTitle(titleRes)
                .setMessage(R.string.graphium_system_cloner_cred_requirements)
                .setView(container)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.graphium_system_cloner_use_pattern, null)
                .create()

        /** The current credential, or null with a message if it still has to be typed. */
        fun readCurrent(): Pair<Boolean, LockscreenCredential?> {
            if (currentInput == null) return true to drawnCurrent?.duplicate()
            val text = currentInput.text.toString()
            if (text.isEmpty()) {
                Toast.makeText(
                    ctx,
                    R.string.graphium_system_cloner_current_cred_hint,
                    Toast.LENGTH_SHORT,
                ).show()
                return false to null
            }
            return true to
                if (oldTypedType == LockPatternUtils.CREDENTIAL_TYPE_PIN) {
                    LockscreenCredential.createPin(text)
                } else {
                    LockscreenCredential.createPassword(text)
                }
        }

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val (ok, current) = readCurrent()
                if (!ok) return@setOnClickListener
                dialog.dismiss()
                drawNewPattern(titleRes, current, onConfirmed)
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val first = firstInput.text.toString()
                val second = confirmInput.text.toString()
                if (first.length < 4) {
                    Toast.makeText(
                        ctx,
                        R.string.graphium_system_cloner_cred_too_short,
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@setOnClickListener
                }
                if (first != second) {
                    Toast.makeText(
                        ctx,
                        R.string.graphium_system_cloner_cred_mismatch,
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@setOnClickListener
                }
                val (ok, current) = readCurrent()
                if (!ok) return@setOnClickListener
                val newCred =
                    if (usePasswordCheck.isChecked) {
                        LockscreenCredential.createPassword(first)
                    } else {
                        LockscreenCredential.createPin(first)
                    }
                dialog.dismiss()
                submitCredential(current, newCred, onConfirmed)
            }
        }
        dialog.show()
    }

    /** Draws the new pattern twice. */
    private fun drawNewPattern(
        titleRes: Int,
        current: LockscreenCredential?,
        onConfirmed: (currentCred: LockscreenCredential?, newCred: LockscreenCredential) -> Unit,
    ) {
        showPatternDialog(titleRes, R.string.graphium_system_cloner_draw_new) { first ->
            showPatternDialog(titleRes, R.string.graphium_system_cloner_draw_again) { second ->
                if (first == second) {
                    submitCredential(
                        current,
                        LockscreenCredential.createPattern(first),
                        onConfirmed,
                    )
                } else {
                    Toast.makeText(
                        requireContext(),
                        R.string.graphium_system_cloner_pattern_mismatch,
                        Toast.LENGTH_SHORT,
                    ).show()
                    drawNewPattern(titleRes, current, onConfirmed)
                }
            }
        }
    }

    /** A dialog that closes and calls [onDrawn] once a pattern of 4 dots or more is drawn. */
    private fun showPatternDialog(
        titleRes: Int,
        messageRes: Int,
        onDrawn: (List<LockPatternView.Cell>) -> Unit,
    ) {
        val ctx = requireContext()
        val size = (280 * resources.displayMetrics.density).toInt()
        val patternView = LockPatternView(ctx)
        val container =
            FrameLayout(ctx).apply {
                addView(patternView, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
            }
        val dialog =
            AlertDialog.Builder(ctx)
                .setTitle(titleRes)
                .setMessage(messageRes)
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .create()
        patternView.setOnPatternListener(
            object : LockPatternView.OnPatternListener {
                override fun onPatternStart() {}

                override fun onPatternCleared() {}

                override fun onPatternCellAdded(pattern: MutableList<LockPatternView.Cell>) {}

                override fun onPatternDetected(pattern: MutableList<LockPatternView.Cell>) {
                    if (pattern.size < LockPatternUtils.MIN_LOCK_PATTERN_SIZE) {
                        Toast.makeText(
                            ctx,
                            R.string.graphium_system_cloner_pattern_too_short,
                            Toast.LENGTH_SHORT,
                        ).show()
                        patternView.clearPattern()
                        return
                    }
                    val drawn = ArrayList(pattern)
                    dialog.dismiss()
                    onDrawn(drawn)
                }
            }
        )
        dialog.show()
    }

    /** Refuses the owner's own lock, and warns if the owner's lock screen can't take this one. */
    private fun submitCredential(
        currentCred: LockscreenCredential?,
        newCred: LockscreenCredential,
        onConfirmed: (currentCred: LockscreenCredential?, newCred: LockscreenCredential) -> Unit,
    ) {
        val appCtx = requireContext().applicationContext
        executor.execute {
            val cloneTarget =
                SystemClonerHelper.getCloneUserId(appCtx)
                    .takeIf { it > UserHandle.USER_SYSTEM } ?: 10
            val sameAsMain =
                SystemClonerHelper.matchesOtherSpaceCredential(appCtx, newCred, cloneTarget)
            val mainType =
                LockPatternUtils(appCtx).getCredentialTypeForUser(UserHandle.USER_SYSTEM)
            val typeable =
                when (mainType) {
                    LockPatternUtils.CREDENTIAL_TYPE_PIN -> newCred.isPin
                    LockPatternUtils.CREDENTIAL_TYPE_PASSWORD -> newCred.isPin || newCred.isPassword
                    LockPatternUtils.CREDENTIAL_TYPE_PATTERN -> newCred.isPattern
                    else -> true
                }
            mainHandler.post {
                if (!isAdded || sameAsMain) {
                    newCred.zeroize()
                    currentCred?.zeroize()
                    if (isAdded) {
                        Toast.makeText(
                            requireContext(),
                            R.string.graphium_system_cloner_cred_same_as_main,
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                    return@post
                }
                if (!typeable) {
                    AlertDialog.Builder(requireContext())
                        .setMessage(R.string.graphium_system_cloner_lock_type_warning)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                }
                onConfirmed(currentCred, newCred)
            }
        }
    }

    private fun showFingerprintPickerDialog() {
        val ctx = requireContext()
        val fingerprints = SystemClonerHelper.getCurrentUserFingerprints(ctx)
        if (fingerprints.isEmpty()) {
            AlertDialog.Builder(ctx)
                .setTitle(R.string.graphium_system_cloner_fp_no_enrolled_title)
                .setMessage(R.string.graphium_system_cloner_fp_no_enrolled_message)
                .setPositiveButton(R.string.graphium_system_cloner_fp_open_settings) { _, _ ->
                    startActivity(Intent(Settings.ACTION_FINGERPRINT_ENROLL))
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
            return
        }
        val currentTagged = SystemClonerHelper.getCurrentSpaceSwitchFingerId(ctx)
        val labels =
            Array(fingerprints.size + 1) { idx ->
                if (idx == 0) getString(R.string.graphium_system_cloner_fp_disable_option)
                else fingerprints[idx - 1].name.toString()
            }
        val checkedIdx =
            (fingerprints.indexOfFirst { it.biometricId == currentTagged } + 1).coerceAtLeast(0)

        AlertDialog.Builder(ctx)
            .setTitle(
                if (SystemClonerHelper.isInCloneSpace(ctx))
                    R.string.graphium_system_cloner_return_fp_title
                else R.string.graphium_system_cloner_clone_fp_title
            )
            .setSingleChoiceItems(labels, checkedIdx) { dlg, which ->
                val fpId = if (which == 0) 0 else fingerprints[which - 1].biometricId
                SystemClonerHelper.setCurrentSpaceSwitchFingerId(ctx, fpId)
                dlg.dismiss()
                rebuildScreen()
            }
            .setNeutralButton(R.string.graphium_system_cloner_fp_add_new) { _, _ ->
                startActivity(Intent(Settings.ACTION_FINGERPRINT_ENROLL))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showSecretCodeDialog() {
        val ctx = requireContext()
        val pad = (20 * resources.displayMetrics.density).toInt()
        val current = ExtSettings.SYSTEM_CLONE_SECRET_CODE.get(ctx)?.ifBlank { "25663" } ?: "25663"
        val input =
            EditText(ctx).apply {
                setText(current)
                inputType = InputType.TYPE_CLASS_NUMBER
                filters = arrayOf(InputFilter.LengthFilter(12))
                setSelection(text.length)
            }
        val container =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad / 2, pad, 0)
                addView(input)
            }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.graphium_system_cloner_secret_code_title)
            .setMessage(R.string.graphium_system_cloner_secret_code_dialog_msg)
            .setView(container)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val code = input.text.toString().trim()
                if (code.length < 4 || !code.all { it.isDigit() }) {
                    Toast.makeText(
                        ctx,
                        R.string.graphium_system_cloner_secret_code_invalid,
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    ExtSettings.SYSTEM_CLONE_SECRET_CODE.put(ctx, code)
                    rebuildScreen()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showCloneAppsDialog() {
        val ctx = requireContext()
        val appCtx = ctx.applicationContext
        executor.execute {
            val apps = SystemClonerHelper.getCloneableApps(appCtx)
            mainHandler.post {
                if (!isAdded) return@post
                if (apps.isEmpty()) {
                    Toast.makeText(
                        requireContext(),
                        R.string.graphium_system_cloner_no_apps,
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@post
                }
                val labels = apps.map { it.label }.toTypedArray()
                val checked = BooleanArray(apps.size) { apps[it].cloned }
                val initial = checked.copyOf()
                AlertDialog.Builder(requireContext())
                    .setTitle(R.string.graphium_system_cloner_clone_apps_title)
                    .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                        checked[which] = isChecked
                    }
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        executor.execute {
                            var changed = 0
                            for (i in apps.indices) {
                                if (checked[i] != initial[i]) {
                                    if (SystemClonerHelper.setAppCloned(
                                            appCtx,
                                            apps[i].packageName,
                                            checked[i],
                                        )
                                    ) {
                                        changed++
                                    }
                                }
                            }
                            mainHandler.post {
                                if (!isAdded) return@post
                                Toast.makeText(
                                    requireContext(),
                                    getString(R.string.graphium_system_cloner_apps_updated, changed),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }

    private fun showTransferFilesDialog() {
        val ctx = requireContext()
        val options =
            arrayOf(
                getString(R.string.graphium_system_cloner_transfer_copy),
                getString(R.string.graphium_system_cloner_transfer_move),
            )
        AlertDialog.Builder(ctx)
            .setTitle(R.string.graphium_system_cloner_transfer_mode_title)
            .setItems(options) { _, which ->
                pendingMoveFiles = (which == 1)
                pickFilesLauncher.launch(arrayOf("*/*"))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showDeleteCloneDialog() {
        val ctx = requireContext()
        AlertDialog.Builder(ctx)
            .setTitle(R.string.graphium_system_cloner_delete_confirm_title)
            .setMessage(R.string.graphium_system_cloner_delete_confirm_message)
            .setPositiveButton(R.string.graphium_system_cloner_delete_action) { _, _ ->
                val appCtx = ctx.applicationContext
                executor.execute {
                    val ok = SystemClonerHelper.deleteCloneSpace(appCtx)
                    mainHandler.post {
                        if (!isAdded) return@post
                        Toast.makeText(
                            requireContext(),
                            if (ok) R.string.graphium_system_cloner_deleted
                            else R.string.graphium_system_cloner_delete_failed,
                            Toast.LENGTH_LONG,
                        ).show()
                        rebuildScreen()
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER =
            object : BaseSearchIndexProvider(R.xml.graphium_system_cloner_settings) {
                override fun isPageSearchEnabled(context: Context): Boolean {
                    if (SystemClonerHelper.isInCloneSpace(context)) return true
                    if (!SystemClonerHelper.isMainSpace()) return false
                    return !(SystemClonerHelper.hasCloneSpace(context) &&
                        ExtSettings.SYSTEM_CLONE_HIDE_ENTRY.get(context))
                }
            }
    }
}
