/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.settings.gestures

import android.Manifest.permission.WRITE_SECURE_SETTINGS
import android.provider.Settings
import android.service.quickaccesswallet.Flags.launchWalletOptionOnPowerDoubleTap
import android.service.quickaccesswallet.QuickAccessWalletClient
import com.android.settings.R
import com.android.settings.flags.Flags
import com.android.settingslib.metadata.IntroducedVersion.API_CINNAMON_BUN
import com.android.settingslib.metadata.ProvidePreferenceScreen
import com.android.settingslib.metadata.SensitivityLevel
import com.android.settingslib.metadata.preferencesapi.PreferencesApiScreen
import com.android.settingslib.metadata.preferencesapi.Stability
import com.android.settingslib.metadata.preferencesapi.category.Category
import com.android.settingslib.metadata.preferencesapi.preconditions.Allowed
import com.android.settingslib.metadata.preferencesapi.preconditions.Custom
import com.android.settingslib.metadata.preferencesapi.preconditions.HardwareUnsupported
import com.android.settingslib.metadata.preferencesapi.types.CustomEnum
import com.android.settingslib.metadata.preferencesapi.types.EnumApiWithRes

// LINT.IfChange
@ProvidePreferenceScreen(DoubleTapPowerApiFirstScreen.KEY)
class DoubleTapPowerApiFirstScreen :
    PreferencesApiScreen(
        key = KEY,
        topLevelSettingsCategory = Category.SYSTEM,
        fragment = DoubleTapPowerSettings::class,
        purpose = R.string.gesture_double_tap_power_input_summary_purpose_api,
        alreadyPartiallyMigrated = DoubleTapPowerScreen::class,
    ) {
    init {
        flag { Flags.catalystMigration26q2() }
        precondition(R.string.wallet_feature_precondition) {
            if (launchWalletOptionOnPowerDoubleTap()) {
                Allowed
            } else {
                HardwareUnsupported(R.string.api_double_tap_power_screen_wallet_feature_unsupported)
            }
        }

        precondition(R.string.double_press_power_gesture_precondition) {
            if (
                DoubleTapPowerSettingsUtils.isMultiTargetDoubleTapPowerButtonGestureAvailable(
                    context
                )
            ) {
                Allowed
            } else {
                HardwareUnsupported(R.string.api_double_tap_power_screen_gesture_unsupported)
            }
        }
        preference(
            key = RADIO_PREFERENCE_KEY,
            purpose = R.string.gesture_double_power_tap_app_purpose,
            type =
                CustomEnum(
                    PowerButtonLaunchApp::class,
                    R.string.gesture_double_power_tap_app_custom_enum_description,
                ),
            introducedVersion = API_CINNAMON_BUN,
        ) {
            sensitivityLevel(SensitivityLevel.NO_SENSITIVITY)
            get {
                execute {
                    val launchApp =
                        Settings.Secure.getInt(
                            context.contentResolver,
                            Settings.Secure.DOUBLE_TAP_POWER_BUTTON_GESTURE,
                            context.resources.getInteger(
                                com.android.internal.R.integer
                                    .config_doubleTapPowerGestureMultiTargetDefaultAction
                            ),
                        )
                    if (launchApp == CAMERA_LAUNCH_VALUE) {
                        PowerButtonLaunchApp.CAMERA
                    } else if (launchApp == FLASHLIGHT_LAUNCH_VALUE) {
                        PowerButtonLaunchApp.FLASHLIGHT
                    } else if (launchApp == LOCKDOWN_LAUNCH_VALUE) {
                        PowerButtonLaunchApp.LOCKDOWN
                    } else if (launchApp == USER_SWITCHER_LAUNCH_VALUE) {
                        PowerButtonLaunchApp.USER_SWITCHER
                    } else if (launchApp == SHUTDOWN_LAUNCH_VALUE) {
                        PowerButtonLaunchApp.SHUTDOWN
                    } else if (launchApp == AUDIO_RECORD_LAUNCH_VALUE) {
                        PowerButtonLaunchApp.AUDIO_RECORD
                    } else {
                        PowerButtonLaunchApp.WALLET
                    }
                }
            }
            set {
                permissions(WRITE_SECURE_SETTINGS)
                precondition(R.string.double_press_power_action_enabled_precondition) {
                    if (DoubleTapPowerSettingsUtils.isDoubleTapPowerButtonGestureEnabled(context)) {
                        Allowed
                    } else {
                        Custom(
                            R.string.gesture_double_power_tap_app_set_gesture_disabled,
                            stability = Stability.UNSTABLE,
                        )
                    }
                }
                valuePrecondition(R.string.wallet_service_available_precondition) { value ->
                    if (
                        value != PowerButtonLaunchApp.WALLET.asApiValue ||
                            QuickAccessWalletClient.create(context).isWalletServiceAvailable
                    ) {
                        Allowed
                    } else {
                        Custom(
                            R.string.gesture_double_power_tap_app_set_wallet_service_not_available,
                            stability = Stability.UNSTABLE,
                        )
                    }
                }
                execute { value ->
                    val launchApp =
                        when (value) {
                            PowerButtonLaunchApp.CAMERA -> CAMERA_LAUNCH_VALUE
                            PowerButtonLaunchApp.FLASHLIGHT -> FLASHLIGHT_LAUNCH_VALUE
                            PowerButtonLaunchApp.LOCKDOWN -> LOCKDOWN_LAUNCH_VALUE
                            PowerButtonLaunchApp.USER_SWITCHER -> USER_SWITCHER_LAUNCH_VALUE
                            PowerButtonLaunchApp.SHUTDOWN -> SHUTDOWN_LAUNCH_VALUE
                            PowerButtonLaunchApp.AUDIO_RECORD -> AUDIO_RECORD_LAUNCH_VALUE
                            else -> WALLET_LAUNCH_VALUE
                        }
                    Settings.Secure.putInt(
                        context.contentResolver,
                        Settings.Secure.DOUBLE_TAP_POWER_BUTTON_GESTURE,
                        launchApp,
                    )
                }
            }
        }
    }

    companion object {
        const val KEY = "api_double_tap_power_screen"
        internal const val RADIO_PREFERENCE_KEY = "prf_double_power_tap_app"

        internal const val CAMERA_LAUNCH_VALUE = 0
        internal const val WALLET_LAUNCH_VALUE = 1
        internal const val FLASHLIGHT_LAUNCH_VALUE = 2
        internal const val LOCKDOWN_LAUNCH_VALUE = 3
        internal const val USER_SWITCHER_LAUNCH_VALUE = 4
        internal const val AUDIO_RECORD_LAUNCH_VALUE = 5
        internal const val SHUTDOWN_LAUNCH_VALUE = 6
    }
}

// LINT.ThenChange(
//     DoubleTapPowerPreferenceController.java,
//     DoubleTapPowerSettings.java,
//     DoubleTapPowerForCameraPreferenceController.java,
//     DoubleTapPowerForWalletPreferenceController.java,
// )

internal enum class PowerButtonLaunchApp(override val asApiValue: Int, override val purpose: Int) :
    EnumApiWithRes<Int> {
    CAMERA(
        DoubleTapPowerApiFirstScreen.CAMERA_LAUNCH_VALUE,
        R.string.double_tap_power_camera_action_title,
    ),
    FLASHLIGHT(
        DoubleTapPowerApiFirstScreen.FLASHLIGHT_LAUNCH_VALUE,
        R.string.double_tap_power_flashlight_action_title,
    ),
    LOCKDOWN(
        DoubleTapPowerApiFirstScreen.LOCKDOWN_LAUNCH_VALUE,
        R.string.double_tap_power_lockdown_action_title,
    ),
    USER_SWITCHER(
        DoubleTapPowerApiFirstScreen.USER_SWITCHER_LAUNCH_VALUE,
        R.string.double_tap_power_user_switcher_action_title,
    ),
    AUDIO_RECORD(
        DoubleTapPowerApiFirstScreen.AUDIO_RECORD_LAUNCH_VALUE,
        R.string.double_tap_power_audio_record_action_title,
    ),
    SHUTDOWN(
        DoubleTapPowerApiFirstScreen.SHUTDOWN_LAUNCH_VALUE,
        R.string.double_tap_power_shutdown_action_title,
    ),
    WALLET(
        DoubleTapPowerApiFirstScreen.WALLET_LAUNCH_VALUE,
        R.string.double_tap_power_wallet_action_title,
    ),
}
