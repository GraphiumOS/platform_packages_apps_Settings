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
import android.content.Intent
import android.os.Bundle

/**
 * The way in for the launcher and the wallpaper app: opens Graphium > Wallpaper & style, which
 * has the Lock screen and Home screen pages.
 */
class WallpaperStyleEntryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent()
                .setClassName(packageName, "com.android.settings.SubSettings")
                .putExtra(":settings:show_fragment", GraphiumWallpaperStyleFragment::class.java.name)
        )
        finish()
    }
}
