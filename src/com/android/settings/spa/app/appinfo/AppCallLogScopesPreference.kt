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

package com.android.settings.spa.app.appinfo

import android.content.pm.ApplicationInfo
import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.ext.callscopes.CallLogScopesApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.settings.R
import com.android.settingslib.spa.widget.preference.Preference
import com.android.settingslib.spa.widget.preference.PreferenceModel
import com.android.settingslib.spaprivileged.model.app.userHandle
import com.android.settingslib.spaprivileged.model.app.userId


@Composable
fun AppCallLogScopesPreference(
    app: ApplicationInfo
) {

    val pkgName = app.packageName

    if (
        !GosPackageState
            .get(pkgName, app.userId)
            .hasFlag(
                GosPackageStateFlag
                    .CALL_LOG_SCOPES_ENABLED
            )
    ) {
        return
    }

    val context =
        LocalContext.current

    Preference(
        object : PreferenceModel {

            override val title =
                stringResource(
                    R.string.call_log_scopes
                )

            override val onClick = {
                val intent = CallLogScopesApi.createConfigActivityIntent(pkgName)
                context.startActivityAsUser(intent, app.userHandle)
            }
        }
    )
}