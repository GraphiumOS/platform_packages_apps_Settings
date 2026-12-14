package com.android.settings.graphium

import android.app.AlarmManager
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.net.wifi.SoftApConfiguration
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.SystemClock
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistent store, live sync, and timer-based auto-delete manager for Bluetooth, Wi-Fi, and
 * Hotspot history in GraphiumOS Settings.
 */
object WirelessHistoryStore {

    private const val TAG = "WirelessHistoryStore"
    private const val PREFS = "graphium_wireless_history"
    private const val KEY_ENTRIES = "entries_json"
    private const val KEY_AUTO_DELETE = "auto_delete_enabled"
    private const val KEY_DELETE_HOURS = "delete_after_hours"
    private const val KEY_AUTO_BT = "auto_delete_bluetooth"
    private const val KEY_AUTO_WIFI = "auto_delete_wifi"
    private const val KEY_AUTO_HOTSPOT = "auto_delete_hotspot"
    private const val KEY_FORGET_SAVED = "forget_saved_on_delete"
    private const val KEY_LAST_PRUNE = "last_prune_ms"

    const val ACTION_PRUNE = "com.android.settings.graphium.ACTION_PRUNE_WIRELESS_HISTORY"
    private const val ALARM_REQ_CODE = 7421
    private const val MAX_ENTRIES = 300
    private const val DEDUP_WINDOW_MS = 60_000L
    private const val DEFAULT_HOURS = 168 // 1 week (7 days)

    enum class Type(val key: String) {
        BLUETOOTH("bluetooth"),
        WIFI("wifi"),
        HOTSPOT("hotspot");

        companion object {
            fun fromKey(key: String?): Type? = values().firstOrNull { it.key == key }
        }
    }

    data class Entry(
        val id: String,
        val type: Type,
        val title: String,
        val identifier: String,
        val detail: String,
        val timestampMs: Long,
        val networkId: Int = -1,
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---- Timer & Switch Preferences ----

    fun isAutoDeleteEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_DELETE, false)

    fun setAutoDeleteEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_DELETE, enabled).apply()
        if (enabled) {
            pruneExpired(context)
            scheduleNextPrune(context)
        } else {
            cancelScheduledPrune(context)
        }
    }

    /** Auto-delete timer in hours (supports hours, days, weeks: 1, 3, 6, 12, 24, 72, 168, 336, 720). */
    fun getDeleteAfterHours(context: Context): Int =
        prefs(context).getInt(KEY_DELETE_HOURS, DEFAULT_HOURS)

    fun setDeleteAfterHours(context: Context, hours: Int) {
        prefs(context).edit().putInt(KEY_DELETE_HOURS, hours.coerceAtLeast(1)).apply()
        if (isAutoDeleteEnabled(context)) {
            pruneExpired(context)
            scheduleNextPrune(context)
        }
    }

    fun isTypeAutoDeleteEnabled(context: Context, type: Type): Boolean =
        prefs(context).getBoolean(typePrefKey(type), true)

    fun setTypeAutoDeleteEnabled(context: Context, type: Type, enabled: Boolean) {
        prefs(context).edit().putBoolean(typePrefKey(type), enabled).apply()
        if (enabled && isAutoDeleteEnabled(context)) {
            pruneExpired(context)
        }
    }

    fun isForgetSavedOnDelete(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FORGET_SAVED, false)

    fun setForgetSavedOnDelete(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_FORGET_SAVED, enabled).apply()
    }

    fun getLastPruneMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_PRUNE, 0L)

    private fun typePrefKey(type: Type): String = when (type) {
        Type.BLUETOOTH -> KEY_AUTO_BT
        Type.WIFI -> KEY_AUTO_WIFI
        Type.HOTSPOT -> KEY_AUTO_HOTSPOT
    }

    // ---- Entry Persistence ----

    @Synchronized
    fun getEntries(context: Context): List<Entry> {
        val raw = prefs(context).getString(KEY_ENTRIES, null) ?: return emptyList()
        val out = mutableListOf<Entry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val type = Type.fromKey(o.optString("type")) ?: continue
                out += Entry(
                    id = o.optString("id"),
                    type = type,
                    title = o.optString("title"),
                    identifier = o.optString("identifier"),
                    detail = o.optString("detail"),
                    timestampMs = o.optLong("ts", 0L),
                    networkId = o.optInt("netId", -1),
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse wireless history", e)
        }
        return out.sortedByDescending { it.timestampMs }
    }

    @Synchronized
    private fun saveEntries(context: Context, entries: List<Entry>) {
        val trimmed = entries.sortedByDescending { it.timestampMs }.take(MAX_ENTRIES)
        val arr = JSONArray()
        for (e in trimmed) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("type", e.type.key)
                    .put("title", e.title)
                    .put("identifier", e.identifier)
                    .put("detail", e.detail)
                    .put("ts", e.timestampMs)
                    .put("netId", e.networkId)
            )
        }
        prefs(context).edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }

    @Synchronized
    fun recordEvent(
        context: Context,
        type: Type,
        title: String,
        identifier: String,
        detail: String,
        timestampMs: Long = System.currentTimeMillis(),
        networkId: Int = -1,
    ) {
        val cleanTitle = cleanSsid(title)
        if (cleanTitle.isEmpty()) return
        val list = getEntries(context).toMutableList()
        // Coalesce identical rapid events within DEDUP_WINDOW_MS
        val dupIdx = list.indexOfFirst {
            it.type == type &&
                it.title.equals(cleanTitle, ignoreCase = true) &&
                it.identifier.equals(identifier, ignoreCase = true) &&
                it.detail == detail &&
                kotlin.math.abs(timestampMs - it.timestampMs) < DEDUP_WINDOW_MS
        }
        val entry = Entry(
            id = "${type.key}:${System.nanoTime()}",
            type = type,
            title = cleanTitle,
            identifier = identifier,
            detail = detail,
            timestampMs = timestampMs,
            networkId = networkId,
        )
        if (dupIdx >= 0) {
            list[dupIdx] = entry
        } else {
            list.add(0, entry)
        }
        saveEntries(context, list)
    }

    /**
     * Snapshots currently saved Wi-Fi networks, paired Bluetooth devices, and active Hotspot
     * configuration into the history store if they are not already represented.
     */
    @Synchronized
    fun syncLiveSnapshot(context: Context) {
        val now = System.currentTimeMillis()
        val list = getEntries(context).toMutableList()
        var changed = false

        // 1. Saved & currently connected Wi-Fi networks
        try {
            val wm = context.getSystemService(WifiManager::class.java)
            if (wm != null) {
                @Suppress("DEPRECATION")
                val conn = wm.connectionInfo
                val activeSsid = cleanSsid(conn?.ssid ?: "")
                if (activeSsid.isNotEmpty() && conn != null && conn.networkId != -1) {
                    val exists = list.any {
                        it.type == Type.WIFI && it.title == activeSsid && (now - it.timestampMs) < 300_000L
                    }
                    if (!exists) {
                        list.add(
                            0,
                            Entry(
                                id = "wifi_live:${System.nanoTime()}",
                                type = Type.WIFI,
                                title = activeSsid,
                                identifier = conn.bssid ?: "",
                                detail = "Connected",
                                timestampMs = now,
                                networkId = conn.networkId,
                            ),
                        )
                        changed = true
                    }
                }
                val saved: List<WifiConfiguration> = wm.privilegedConfiguredNetworks ?: emptyList()
                for (cfg in saved) {
                    val ssid = cleanSsid(cfg.SSID ?: "")
                    if (ssid.isEmpty()) continue
                    if (list.none { it.type == Type.WIFI && it.title == ssid }) {
                        val ts = if (cfg.lastConnected > 0L) cfg.lastConnected else now
                        list.add(
                            Entry(
                                id = "wifi_cfg:${cfg.networkId}:$ts",
                                type = Type.WIFI,
                                title = ssid,
                                identifier = cfg.BSSID ?: "",
                                detail = "Saved network",
                                timestampMs = ts,
                                networkId = cfg.networkId,
                            ),
                        )
                        changed = true
                    }
                }

                // 3. Active Hotspot snapshot
                if (wm.isWifiApEnabled) {
                    val apCfg: SoftApConfiguration? = wm.softApConfiguration
                    val apSsid = cleanSsid(apCfg?.wifiSsid?.toString() ?: apCfg?.ssid ?: "Hotspot")
                    val exists = list.any {
                        it.type == Type.HOTSPOT && it.title == apSsid && (now - it.timestampMs) < 300_000L
                    }
                    if (!exists) {
                        list.add(
                            0,
                            Entry(
                                id = "ap_live:${System.nanoTime()}",
                                type = Type.HOTSPOT,
                                title = apSsid,
                                identifier = "",
                                detail = "Hotspot active",
                                timestampMs = now,
                            ),
                        )
                        changed = true
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Wi-Fi/Hotspot snapshot failed", e)
        }

        // 2. Paired Bluetooth devices
        try {
            val bm = context.getSystemService(BluetoothManager::class.java)
            val bonded: Set<BluetoothDevice> = bm?.adapter?.bondedDevices ?: emptySet()
            for (dev in bonded) {
                val addr = dev.address ?: continue
                val name = dev.name?.takeIf { it.isNotBlank() } ?: addr
                if (list.none { it.type == Type.BLUETOOTH && it.identifier.equals(addr, ignoreCase = true) }) {
                    val status = if (dev.isConnected) "Connected" else "Paired device"
                    list.add(
                        Entry(
                            id = "bt_bond:$addr:$now",
                            type = Type.BLUETOOTH,
                            title = name,
                            identifier = addr,
                            detail = status,
                            timestampMs = now,
                        ),
                    )
                    changed = true
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Bluetooth snapshot failed", e)
        }

        if (changed) saveEntries(context, list)
    }

    // ---- Deletion & Auto-Prune ----

    @Synchronized
    fun deleteEntry(context: Context, entry: Entry, alsoForgetSaved: Boolean) {
        val list = getEntries(context).filterNot { it.id == entry.id }
        saveEntries(context, list)
        if (alsoForgetSaved) {
            when (entry.type) {
                Type.WIFI -> forgetWifiByTitle(context, entry.title, skipActive = false)
                Type.BLUETOOTH -> unpairBluetoothByAddress(context, entry.identifier, skipConnected = false)
                Type.HOTSPOT -> clearHotspotClientLists(context)
            }
        }
    }

    @Synchronized
    fun clearHistory(context: Context, types: Set<Type>, alsoForgetSaved: Boolean): Int {
        val current = getEntries(context)
        val removed = current.filter { it.type in types }
        val kept = current.filterNot { it.type in types }
        saveEntries(context, kept)

        if (alsoForgetSaved) {
            if (Type.WIFI in types) forgetAllSavedWifi(context, skipActive = true)
            if (Type.BLUETOOTH in types) unpairAllBluetooth(context, skipConnected = true)
            if (Type.HOTSPOT in types) clearHotspotClientLists(context)
        }
        return removed.size
    }

    /**
     * Deletes entries older than [getDeleteAfterHours] for every enabled wireless type.
     * Returns the number of entries removed.
     */
    @Synchronized
    fun pruneExpired(context: Context): Int {
        if (!isAutoDeleteEnabled(context)) return 0
        val now = System.currentTimeMillis()
        val hours = getDeleteAfterHours(context)
        val cutoff = now - hours * 3_600_000L
        val forgetSaved = isForgetSavedOnDelete(context)

        val current = getEntries(context)
        val kept = mutableListOf<Entry>()
        val expired = mutableListOf<Entry>()

        for (e in current) {
            if (isTypeAutoDeleteEnabled(context, e.type) && e.timestampMs < cutoff) {
                expired += e
            } else {
                kept += e
            }
        }

        if (expired.isNotEmpty()) {
            saveEntries(context, kept)
            if (forgetSaved) {
                val keptWifi = kept.filter { it.type == Type.WIFI }.map { it.title }.toSet()
                val keptBt = kept.filter { it.type == Type.BLUETOOTH }.map { it.identifier.uppercase() }.toSet()
                var clearedAp = false
                for (e in expired) {
                    when (e.type) {
                        Type.WIFI -> if (e.title !in keptWifi) {
                            forgetWifiByTitle(context, e.title, skipActive = true)
                        }
                        Type.BLUETOOTH -> if (e.identifier.uppercase() !in keptBt) {
                            unpairBluetoothByAddress(context, e.identifier, skipConnected = true)
                        }
                        Type.HOTSPOT -> if (!clearedAp) {
                            clearHotspotClientLists(context)
                            clearedAp = true
                        }
                    }
                }
            }
        }
        prefs(context).edit().putLong(KEY_LAST_PRUNE, now).apply()
        return expired.size
    }

    // ---- Saved Network / Paired Device / Hotspot Cleanup Helpers ----

    private fun forgetWifiByTitle(context: Context, ssid: String, skipActive: Boolean) {
        try {
            val wm = context.getSystemService(WifiManager::class.java) ?: return
            @Suppress("DEPRECATION")
            val activeSsid = if (skipActive) cleanSsid(wm.connectionInfo?.ssid ?: "") else ""
            if (skipActive && activeSsid.isNotEmpty() && activeSsid == ssid) return
            val configs = wm.privilegedConfiguredNetworks ?: return
            for (cfg in configs) {
                if (cleanSsid(cfg.SSID ?: "") == ssid) {
                    wm.forget(cfg.networkId, null)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to forget Wi-Fi $ssid", e)
        }
    }

    private fun forgetAllSavedWifi(context: Context, skipActive: Boolean) {
        try {
            val wm = context.getSystemService(WifiManager::class.java) ?: return
            @Suppress("DEPRECATION")
            val activeSsid = if (skipActive) cleanSsid(wm.connectionInfo?.ssid ?: "") else ""
            val configs = wm.privilegedConfiguredNetworks ?: return
            for (cfg in configs) {
                val ssid = cleanSsid(cfg.SSID ?: "")
                if (skipActive && activeSsid.isNotEmpty() && ssid == activeSsid) continue
                wm.forget(cfg.networkId, null)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to forget saved Wi-Fi networks", e)
        }
    }

    private fun unpairBluetoothByAddress(context: Context, address: String, skipConnected: Boolean) {
        if (address.isBlank()) return
        try {
            val bm = context.getSystemService(BluetoothManager::class.java) ?: return
            val bonded = bm.adapter?.bondedDevices ?: return
            for (dev in bonded) {
                if (dev.address.equals(address, ignoreCase = true)) {
                    if (skipConnected && dev.isConnected) continue
                    dev.removeBond()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to unpair Bluetooth device $address", e)
        }
    }

    private fun unpairAllBluetooth(context: Context, skipConnected: Boolean) {
        try {
            val bm = context.getSystemService(BluetoothManager::class.java) ?: return
            val bonded = bm.adapter?.bondedDevices ?: return
            for (dev in bonded) {
                if (skipConnected && dev.isConnected) continue
                dev.removeBond()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to unpair Bluetooth devices", e)
        }
    }

    private fun clearHotspotClientLists(context: Context) {
        try {
            val wm = context.getSystemService(WifiManager::class.java) ?: return
            val cfg = wm.softApConfiguration ?: return
            val updated = SoftApConfiguration.Builder(cfg)
                .setAllowedClientList(emptyList())
                .setBlockedClientList(emptyList())
                .build()
            wm.setSoftApConfiguration(updated)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to clear hotspot client lists", e)
        }
    }

    // ---- AlarmManager Scheduling ----

    fun scheduleNextPrune(context: Context) {
        if (!isAutoDeleteEnabled(context)) {
            cancelScheduledPrune(context)
            return
        }
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val hours = getDeleteAfterHours(context)
        // Check hourly for hour-scale timers, every 6 hours for multi-day/week timers
        val intervalMs = if (hours <= 24) 3_600_000L else 6 * 3_600_000L
        val triggerAt = SystemClock.elapsedRealtime() + intervalMs
        am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, prunePendingIntent(context))
    }

    fun cancelScheduledPrune(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(prunePendingIntent(context))
    }

    private fun prunePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context.applicationContext, WirelessHistoryReceiver::class.java)
            .setAction(ACTION_PRUNE)
        return PendingIntent.getBroadcast(
            context.applicationContext,
            ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun cleanSsid(raw: String): String {
        val s = raw.trim().removeSurrounding("\"")
        if (s.isEmpty() || s.equals("<unknown ssid>", ignoreCase = true) || s == "0x") return ""
        return s
    }
}
