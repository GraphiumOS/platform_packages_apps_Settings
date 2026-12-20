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
import android.app.StatusBarManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.android.settings.R
import org.json.JSONObject

/**
 * Colors, shape and text of the quick settings panel. Every change is saved at once as JSON in
 * Settings.Secure.QS_LOOK, which SystemUI reads live; only what was changed is stored.
 */
class QsLookActivity : Activity() {

    private var look = JSONObject()
    private lateinit var fields: LinearLayout
    private lateinit var preview: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        look =
            Settings.Secure.getString(contentResolver, Settings.Secure.QS_LOOK)
                ?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
        root.addView(
            text(getString(R.string.qs_look_title), 22f).apply {
                setPadding(dp(20), dp(16), dp(20), dp(4))
            }
        )
        preview = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(
            preview,
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(dp(12), dp(8), dp(12), dp(8))
            },
        )
        fields =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), 0, dp(20), dp(24))
            }
        root.addView(
            ScrollView(this).apply { addView(fields) },
            LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f),
        )
        // The picture above is only an impression, so offer the real thing, with reset beside it
        val actions =
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(12), 0, dp(12), dp(4))
            }
        // Equal halves, and equal heights should one label wrap
        fun action(label: Int, onClick: () -> Unit) =
            actions.addView(
                Button(this).apply {
                    setText(label)
                    setOnClickListener { onClick() }
                },
                LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                },
            )
        action(R.string.qs_look_show_panel) {
            getSystemService(StatusBarManager::class.java).expandSettingsPanel()
        }
        action(R.string.qs_look_reset) {
            look = JSONObject()
            save()
            build()
        }
        root.addView(actions)
        setContentView(root)
        build()
    }

    private fun save() {
        Settings.Secure.putString(
            contentResolver,
            Settings.Secure.QS_LOOK,
            if (look.length() == 0) null else look.toString(),
        )
        drawPreview()
    }

    private fun set(key: String, value: Any?) {
        if (value == null) look.remove(key) else look.put(key, value)
        save()
    }

    private fun build() {
        fields.removeAllViews()
        section("Theme")
        choice("Theme", "theme", THEMES) {
            // Picking a theme drops chosen colors so the theme is visible
            COLOR_KEYS.forEach { key -> look.remove(key) }
        }

        section("Colors")
        color("Panel background", "background")
        color("Tile", "tile")
        color("Selected tile and slider fill", "selected")
        color("Icon and label on selected", "selectedContent")
        color("Text and icons", "text")
        color("Secondary text", "secondaryText")
        color("Media player", "media")
        color("Power, settings, user and edit buttons", "button")
        color("Button icons", "buttonIcon")
        color("Header clock, date and status", "headerText")
        add(
            Switch(this).apply {
                text = "Keep text readable"
                textSize = 15f
                isChecked = look.optBoolean("keepReadable", true)
                setOnCheckedChangeListener { _, checked ->
                    set("keepReadable", if (checked) null else false)
                }
            }
        )

        section("Transparency")
        slider("Panel background opacity (%)", "backgroundOpacity", 100, 0, 100)
        slider("Content opacity (%)", "contentOpacity", 100, 20, 100)
        slider("Tile opacity (%)", "tileOpacity", 100, 0, 100)
        slider("Selected fill opacity (%)", "selectedOpacity", 100, 20, 100)

        section("Shape")
        optionalSlider("Tile, folder and player corner radius", "radius", 24, 0, 48)
        optionalSlider("Button corner radius", "buttonRadius", 12, 0, 24)
        toggle("Border", "border")
        if (look.optBoolean("border")) {
            slider("Border width (dp)", "borderWidth", 1, 1, 4)
            color("Border color", "borderColor")
        }
        slider("Shadow", "shadow", 0, 0, 16)

        section("Text")
        slider("Text size (%)", "textScale", 100, 70, 130)
        choice("Font", "font", FONTS)
        toggle("Text shadow", "textShadow")
        drawPreview()
    }

    private fun add(view: View, bottom: Int = 6) {
        fields.addView(
            view,
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                bottomMargin = dp(bottom)
            },
        )
    }

    private fun text(value: String, size: Float = 15f) =
        TextView(this).apply {
            text = value
            textSize = size
        }

    private fun section(title: String) =
        add(
            text(title, 14f).apply {
                setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(16), 0, dp(4))
            }
        )

    private fun choice(
        title: String,
        key: String,
        options: List<Pair<String, String>>,
        onPick: () -> Unit = {},
    ) {
        val current = options.indexOfFirst { it.first == look.optString(key) }.coerceAtLeast(0)
        add(
            text("$title: ${options[current].second}").apply {
                setPadding(0, dp(12), 0, dp(12))
                setOnClickListener {
                    AlertDialog.Builder(this@QsLookActivity)
                        .setTitle(title)
                        .setSingleChoiceItems(
                            options.map { it.second }.toTypedArray(),
                            current,
                        ) { dialog, which ->
                            onPick()
                            set(key, options[which].first.ifEmpty { null })
                            dialog.dismiss()
                            build()
                        }
                        .show()
                }
            }
        )
    }

    private fun toggle(title: String, key: String) =
        add(
            Switch(this).apply {
                text = title
                textSize = 15f
                isChecked = look.optBoolean(key)
                setOnCheckedChangeListener { _, checked ->
                    set(key, if (checked) true else null)
                    // The border has settings of its own
                    if (key == "border") fields.post { build() }
                }
            }
        )

    private fun slider(title: String, key: String, fallback: Int, min: Int, max: Int) {
        val value = look.optInt(key, fallback)
        val label = text("$title: $value")
        add(label, 0)
        add(
            SeekBar(this).apply {
                this.min = min
                this.max = max
                progress = value
                contentDescription = title
                setOnSeekBarChangeListener(
                    object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(bar: SeekBar, progress: Int, user: Boolean) {
                            label.text = "$title: $progress"
                            // Only the value which differs from the panel's own is stored
                            if (user) set(key, progress.takeIf { it != fallback })
                        }

                        override fun onStartTrackingTouch(bar: SeekBar) {}

                        override fun onStopTrackingTouch(bar: SeekBar) {}
                    }
                )
            }
        )
    }

    /** A slider behind a switch, for values the panel chooses itself by default. */
    private fun optionalSlider(title: String, key: String, start: Int, min: Int, max: Int) {
        val on = look.has(key)
        add(
            Switch(this).apply {
                text = "Custom ${title.lowercase()}"
                textSize = 15f
                isChecked = on
                setOnCheckedChangeListener { _, checked ->
                    set(key, if (checked) start else null)
                    fields.post { build() }
                }
            }
        )
        if (on) {
            val label = text("$title: ${look.optInt(key)} dp")
            add(label, 0)
            add(
                SeekBar(this).apply {
                    this.min = min
                    this.max = max
                    progress = look.optInt(key)
                    contentDescription = title
                    setOnSeekBarChangeListener(
                        object : SeekBar.OnSeekBarChangeListener {
                            override fun onProgressChanged(bar: SeekBar, p: Int, user: Boolean) {
                                label.text = "$title: $p dp"
                                if (user) set(key, p)
                            }

                            override fun onStartTrackingTouch(bar: SeekBar) {}

                            override fun onStopTrackingTouch(bar: SeekBar) {}
                        }
                    )
                }
            )
        }
    }

    /** A row of swatches: the theme's color, presets, and a custom hex entry. */
    private fun color(title: String, key: String) {
        add(text(title), 2)
        val row = LinearLayout(this)
        fun fill() {
            row.removeAllViews()
            val current = if (look.has(key)) look.optInt(key) else null
            fun swatch(label: String, color: Int?, checked: Boolean, onClick: () -> Unit) {
                val view =
                    TextView(this).apply {
                        text = if (checked) "✓ $label".trim() else label
                        gravity = Gravity.CENTER
                        minWidth = dp(40)
                        setPadding(dp(8), 0, dp(8), 0)
                        if (color != null) {
                            setTextColor(if (Color.luminance(color) > .4f) Color.BLACK else Color.WHITE)
                        }
                        background =
                            GradientDrawable().apply {
                                cornerRadius = dp(20).toFloat()
                                setColor(color ?: Color.TRANSPARENT)
                                setStroke(dp(1), Color.GRAY)
                            }
                        setOnClickListener { onClick() }
                    }
                row.addView(
                    view,
                    LinearLayout.LayoutParams(WRAP_CONTENT, dp(40)).apply { marginEnd = dp(8) },
                )
            }
            fun pick(color: Int?) {
                set(key, color)
                fill()
            }
            swatch("Theme", null, current == null) { pick(null) }
            SWATCHES.forEach { preset ->
                swatch("", preset, current == preset) { pick(preset) }
                row.getChildAt(row.childCount - 1).contentDescription =
                    "$title ${String.format("#%06X", preset and 0xFFFFFF)}"
            }
            val custom = current?.takeIf { it !in SWATCHES }
            swatch("Custom…", custom, custom != null) { askHex(title, current) { pick(it) } }
        }
        fill()
        add(HorizontalScrollView(this).apply { addView(row) })
    }

    private fun askHex(title: String, current: Int?, onPick: (Int) -> Unit) {
        val input =
            EditText(this).apply {
                hint = "#RRGGBB or #AARRGGBB"
                isSingleLine = true
                filters = arrayOf(InputFilter.LengthFilter(9))
                current?.let { setText(String.format("#%08X", it)) }
            }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val hex = input.text.toString().trim().removePrefix("#")
                if (hex.matches(Regex("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?"))) {
                    onPick(Color.parseColor("#$hex"))
                } else {
                    Toast.makeText(this, "Not a hex color", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    /** A small picture of the panel. Only an impression: pull down the shade for the real one. */
    private fun drawPreview() {
        val theme = PALETTES[look.optString("theme")] ?: PALETTES.getValue("")
        fun pick(key: String, fallback: Int) = if (look.has(key)) look.optInt(key) else fallback
        fun faded(color: Int, key: String): Int {
            val alpha = Color.alpha(color) * look.optInt(key, 100) / 100
            return (color and 0x00FFFFFF) or (alpha shl 24)
        }
        val text = faded(pick("text", theme[4]), "contentOpacity")
        val tile = faded(pick("tile", theme[1]), "tileOpacity")
        val selected = faded(pick("selected", theme[2]), "selectedOpacity")
        val onSelected =
            pick(
                "selectedContent",
                if (look.has("selected")) {
                    if (Color.luminance(selected) > .179f) Color.BLACK else Color.WHITE
                } else {
                    theme[3]
                },
            )
        val family = look.optString("font").ifEmpty { "sans-serif" }

        fun box(label: String, fill: Int, content: Int, radiusKey: String, fallback: Int) =
            TextView(this).apply {
                this.text = label
                gravity = Gravity.CENTER
                textSize = 13f * look.optInt("textScale", 100) / 100f
                typeface = Typeface.create(family, Typeface.NORMAL)
                setTextColor(content)
                if (look.optBoolean("textShadow")) setShadowLayer(4f, 1f, 2f, 0x99000000.toInt())
                background =
                    GradientDrawable().apply {
                        cornerRadius = dp(look.optInt(radiusKey, fallback)).toFloat()
                        setColor(fill)
                        if (look.optBoolean("border")) {
                            setStroke(
                                dp(look.optInt("borderWidth", 1)),
                                pick("borderColor", (text and 0x00FFFFFF) or 0x59000000),
                            )
                        }
                    }
                elevation = dp(look.optInt("shadow")).toFloat()
            }

        fun row(vararg views: View, height: Int) =
            LinearLayout(this).apply {
                clipToPadding = false
                views.forEach {
                    addView(
                        it,
                        LinearLayout.LayoutParams(0, dp(height), 1f).apply {
                            setMargins(dp(4), dp(4), dp(4), dp(4))
                        },
                    )
                }
            }

        preview.removeAllViews()
        preview.setPadding(dp(8), dp(8), dp(8), dp(8))
        preview.background =
            GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(faded(pick("background", theme[0]), "backgroundOpacity"))
                setStroke(dp(1), Color.GRAY)
            }
        preview.addView(
            row(
                box("Wi-Fi", selected, onSelected, "radius", 24),
                box("Bluetooth", tile, text, "radius", 24),
                height = 52,
            )
        )
        preview.addView(
            row(
                box("♫  Media player", pick("media", tile), text, "radius", 24),
                height = 56,
            )
        )
        val button = pick("button", tile)
        val icon = pick("buttonIcon", text)
        preview.addView(
            row(
                box("✎", button, icon, "buttonRadius", 20),
                box("☺", button, icon, "buttonRadius", 20),
                box("⚙", button, icon, "buttonRadius", 20),
                box("⏻", selected, onSelected, "buttonRadius", 20),
                height = 40,
            )
        )
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        val THEMES =
            listOf(
                "" to "Default",
                "GRAPHITE" to "Graphite",
                "LIGHT" to "Light",
                "AMOLED" to "AMOLED Black",
                "MATERIAL_YOU" to "Material You",
                "FROSTED" to "Frosted Glass",
                "MIDNIGHT" to "Midnight Blue",
            )

        val FONTS =
            listOf(
                "" to "Default",
                "sans-serif" to "Sans",
                "sans-serif-medium" to "Sans Medium",
                "sans-serif-light" to "Sans Light",
                "sans-serif-condensed" to "Condensed",
                "serif" to "Serif",
                "monospace" to "Monospace",
                "casual" to "Casual",
            )

        val COLOR_KEYS =
            listOf(
                "background", "tile", "selected", "selectedContent", "text", "secondaryText",
                "media", "button", "buttonIcon", "borderColor", "headerText",
            )

        val SWATCHES =
            listOf(
                0xFFFFFFFF, 0xFF000000, 0xFF1C1C1E, 0xFF8E8E93, 0xFFE5372D, 0xFFFF9500,
                0xFFFFCC00, 0xFF34C759, 0xFF00A39B, 0xFF0B57D0, 0xFF64B5F6, 0xFF7E57C2,
                0xFFEC407A,
            ).map { it.toInt() }

        /** Background, tile, selected, on selected, text: as in SystemUI's QsLook. */
        val PALETTES =
            mapOf(
                "" to palette(0xF2202024, 0x33FFFFFF, 0xFFFFFFFF, 0xFF1C1C1E, 0xFFFFFFFF),
                "GRAPHITE" to palette(0xFF1C1C1E, 0xFF2C2C2E, 0xFFE5372D, 0xFFFFFFFF, 0xFFFFFFFF),
                "LIGHT" to palette(0xFFFFFFFF, 0xFFECECEF, 0xFFE5372D, 0xFFFFFFFF, 0xFF1C1C1E),
                "AMOLED" to palette(0xFF000000, 0xFF1C1C1E, 0xFFE5372D, 0xFFFFFFFF, 0xFFFFFFFF),
                "MATERIAL_YOU" to
                    palette(0xFF1B1B1F, 0xFF303034, 0xFFB0C6FF, 0xFF002D6F, 0xFFF2F0F4),
                "FROSTED" to palette(0x66000000, 0x33FFFFFF, 0xFFFFFFFF, 0xFF1C1C1E, 0xFFFFFFFF),
                "MIDNIGHT" to palette(0xFF0F1B33, 0xFF1B2B4D, 0xFF64B5F6, 0xFF0F1B33, 0xFFEAF2FF),
            )

        private fun palette(vararg colors: Long) = colors.map { it.toInt() }
    }
}
