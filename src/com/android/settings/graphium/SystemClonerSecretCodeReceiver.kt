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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.ext.settings.ExtSettings
import android.telephony.TelephonyManager
import com.android.settings.Settings

/**
 * Opens System Cloner Settings when the user dials *#*#<code>#*#* matching their configured
 * secret dialer code, allowing quick access even when the Settings entry is hidden.
 */
class SystemClonerSecretCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null || intent.action != TelephonyManager.ACTION_SECRET_CODE) return
        val dialed = intent.data?.host?.trim().orEmpty()
        if (dialed.isEmpty()) return
        val configured = ExtSettings.SYSTEM_CLONE_SECRET_CODE.get(context)?.trim().orEmpty()
        if (configured.isEmpty() || dialed != configured) return
        if (!SystemClonerHelper.isMainSpace() && !SystemClonerHelper.isInCloneSpace(context)) return

        val launch =
            Intent(Intent.ACTION_MAIN)
                .setClass(context, Settings.SystemClonerActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
    }
}
