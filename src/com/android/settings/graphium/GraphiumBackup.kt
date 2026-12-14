package com.android.settings.graphium

import android.content.Context
import android.ext.settings.BoolSetting
import android.ext.settings.ExtSettings
import android.ext.settings.IntSetting
import android.ext.settings.Setting
import android.ext.settings.StringSetting
import android.ext.settings.UsbPortSecurity
import android.hardware.usb.UsbManager
import android.os.SystemProperties
import android.provider.Settings
import org.json.JSONObject
import java.lang.reflect.Modifier

/**
 * Saves the GraphiumOS settings to a small JSON file and puts them back, for example after a
 * reflash. Only values that were set explicitly are saved, and restoring only writes values that
 * are in the file, so a setting that is not in the file keeps its current value.
 */
object GraphiumBackup {
    private const val FORMAT = 1

    /** Global settings used directly (not through [ExtSettings]) by GraphiumOS features. */
    private val EXTRA_GLOBAL = listOf(
        Settings.Global.BATTERY_CHARGE_MODE,
        Settings.Global.BATTERY_CHARGE_SKIP_LEVEL,
        Settings.Global.USBC_PORT_AUTO_REVERT,
        Settings.Global.POWER_DOUBLE_PRESS_USER,
    )

    /** Secure settings (current user) used directly by GraphiumOS features. */
    private val EXTRA_SECURE = listOf(
        Settings.Secure.SHAKE_GESTURE_ACTION,
        Settings.Secure.SHAKE_GESTURE_SENSITIVITY,
        Settings.Secure.BACK_TAP_SINGLE_ACTION,
        Settings.Secure.BACK_TAP_DOUBLE_ACTION,
        Settings.Secure.BACK_TAP_SENSITIVITY,
        Settings.Secure.THREE_FINGER_SCREENSHOT,
        Settings.Secure.VOLUME_KEY_MUSIC_CONTROL,
        Settings.Secure.HIDDEN_APPS,
        Settings.Secure.APP_TIME_ZONES,
        Settings.Secure.DOUBLE_TAP_POWER_LOCKDOWN_ACTIONS,
        Settings.Secure.PRIVACY_INDICATOR_SENSORS,
        Settings.Secure.DYNAMIC_ISLAND_ENABLED,
        Settings.Secure.DYNAMIC_ISLAND_CALLS,
        Settings.Secure.DYNAMIC_ISLAND_MEDIA,
        Settings.Secure.DYNAMIC_ISLAND_TIMER_ALARM,
        Settings.Secure.DYNAMIC_ISLAND_CHARGING,
        Settings.Secure.DYNAMIC_ISLAND_PRIVACY_RECORDING,
        Settings.Secure.DYNAMIC_ISLAND_NOTIFICATIONS,
        Settings.Secure.DYNAMIC_ISLAND_CONNECTIVITY,
        Settings.Secure.DYNAMIC_ISLAND_ANIMATION,
        Settings.Secure.DYNAMIC_ISLAND_WIDTH,
        Settings.Secure.DYNAMIC_ISLAND_HEIGHT,
        Settings.Secure.DYNAMIC_ISLAND_OFFSET_X,
        Settings.Secure.DYNAMIC_ISLAND_OFFSET_Y,
    )

    data class Result(val applied: Int, val skipped: Int)

    private const val FULL_TYPE = "graphium-full-backup"

    /** One part of the full backup, kept by another app that Settings asks for it. */
    private class Part(val label: String, val authority: String, val field: String)

    private val PARTS = listOf(
        Part("Automation", "com.android.automation.backup", "automation"),
        Part("Dialer", "com.graphium.dialer.backup", "dialer"),
    )

    private fun callPart(ctx: Context, part: Part, method: String, arg: String?): android.os.Bundle? =
        try {
            ctx.contentResolver.call(
                android.net.Uri.parse("content://" + part.authority), method, arg, null)
        } catch (e: Exception) {
            null
        }

    /** The settings and the Automation and Dialer backups in one file. */
    fun exportAll(ctx: Context): String {
        val root = JSONObject()
            .put("format", FORMAT)
            .put("type", FULL_TYPE)
            .put("settings", JSONObject(export(ctx)))
        for (part in PARTS) {
            val json = callPart(ctx, part, "export", null)?.getString("json")
            if (json != null) root.put(part.field, JSONObject(json))
        }
        return root.toString(2)
    }

    /**
     * Loads a full backup, or a file saved by an older version that only holds the settings.
     * [Result.applied] and [Result.skipped] count the items of all parts together.
     */
    fun importAll(ctx: Context, json: String): Result {
        val root = JSONObject(json)
        if (root.optString("type") != FULL_TYPE) return import(ctx, json)
        require(root.optInt("format", -1) == FORMAT) { "Not a GraphiumOS backup" }
        var applied = 0
        var skipped = 0
        root.optJSONObject("settings")?.let {
            val r = import(ctx, it.toString())
            applied += r.applied; skipped += r.skipped
        }
        for (part in PARTS) {
            val data = root.optJSONObject(part.field) ?: continue
            val res = callPart(ctx, part, "import", data.toString())
            if (res == null || res.getString("error") != null) {
                skipped++
            } else {
                applied += res.getInt("applied")
                skipped += res.getInt("skipped") + res.getInt("failed")
            }
        }
        return Result(applied, skipped)
    }

    private fun extSettings(): List<Setting<*>> =
        listOf(ExtSettings::class.java, UsbPortSecurity::class.java).flatMap { it.fields.asList() }
            .filter { Modifier.isStatic(it.modifiers) && Setting::class.java.isAssignableFrom(it.type) }
            .mapNotNull { it.get(null) as? Setting<*> }
            // Never leak System Cloner identifiers, fingerprint tags, or stealth dialer codes in plaintext backups.
            .filterNot { it.key.startsWith("system_clone_") }
            .distinctBy { it.scope to it.key }

    private fun readRaw(ctx: Context, scope: Setting.Scope, key: String): String? = try {
        when (scope) {
            Setting.Scope.GLOBAL -> Settings.Global.getString(ctx.contentResolver, key)
            Setting.Scope.PER_USER -> Settings.Secure.getString(ctx.contentResolver, key)
            Setting.Scope.SYSTEM_PROPERTY -> SystemProperties.get(key).ifEmpty { null }
        }
    } catch (e: Exception) {
        null
    }

    fun export(ctx: Context): String {
        val global = JSONObject()
        val secure = JSONObject()
        val props = JSONObject()
        val seen = HashSet<String>()

        for (s in extSettings()) {
            val v = readRaw(ctx, s.scope, s.key) ?: continue
            when (s.scope) {
                Setting.Scope.GLOBAL -> global.put(s.key, v)
                Setting.Scope.PER_USER -> secure.put(s.key, v)
                Setting.Scope.SYSTEM_PROPERTY -> props.put(s.key, v)
            }
            seen.add(s.scope.name + ":" + s.key)
        }
        for (k in EXTRA_GLOBAL) {
            if (seen.contains("GLOBAL:$k")) continue
            readRaw(ctx, Setting.Scope.GLOBAL, k)?.let { global.put(k, it) }
        }
        for (k in EXTRA_SECURE) {
            if (seen.contains("PER_USER:$k")) continue
            readRaw(ctx, Setting.Scope.PER_USER, k)?.let { secure.put(k, it) }
        }

        return JSONObject()
            .put("format", FORMAT)
            .put("device", android.os.Build.DEVICE)
            .put("global", global)
            .put("secure", secure)
            .put("properties", props)
            .toString(2)
    }

    fun import(ctx: Context, json: String): Result {
        val root = JSONObject(json)
        require(root.optInt("format", -1) == FORMAT) { "Not a GraphiumOS settings backup" }
        var applied = 0
        var skipped = 0

        val known = extSettings().associateBy { it.scope to it.key }
        val groups = listOf(
            Setting.Scope.GLOBAL to root.optJSONObject("global"),
            Setting.Scope.PER_USER to root.optJSONObject("secure"),
            Setting.Scope.SYSTEM_PROPERTY to root.optJSONObject("properties"),
        )
        for ((scope, obj) in groups) {
            if (obj == null) continue
            for (key in obj.keys()) {
                val value = obj.optString(key, "")
                if (put(ctx, known[scope to key], scope, key, value)) applied++ else skipped++
            }
        }
        return Result(applied, skipped)
    }

    private fun put(ctx: Context, s: Setting<*>?, scope: Setting.Scope, key: String, v: String): Boolean {
        return try {
            when (s) {
                // typed settings validate the value, so a bad value in the file is skipped
                is BoolSetting -> s.put(ctx, v == "1" || v == "true")
                // the USB-C port mode goes through the port service, which also applies it
                UsbPortSecurity.MODE_SETTING -> {
                    ctx.getSystemService(UsbManager::class.java).updatePortSecuritySetting(v.toInt())
                    true
                }
                is IntSetting -> s.put(ctx, v.toInt())
                is StringSetting -> s.put(ctx, v)
                else -> when (scope) {
                    Setting.Scope.GLOBAL ->
                        key in EXTRA_GLOBAL && Settings.Global.putString(ctx.contentResolver, key, v)
                    Setting.Scope.PER_USER ->
                        key in EXTRA_SECURE && Settings.Secure.putString(ctx.contentResolver, key, v)
                    Setting.Scope.SYSTEM_PROPERTY -> false
                }
            }
        } catch (e: Exception) {
            false
        }
    }
}
