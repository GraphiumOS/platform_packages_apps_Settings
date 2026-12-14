package com.android.settings.graphium

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.NetworkInfo
import android.net.wifi.WifiManager
import android.util.Log

/**
 * Listens for Bluetooth, Wi-Fi, and Hotspot connection events to log them in
 * [WirelessHistoryStore], and handles boot & timer alarms for automatic history deletion.
 */
class WirelessHistoryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        try {
            when (action) {
                Intent.ACTION_BOOT_COMPLETED -> {
                    WirelessHistoryStore.pruneExpired(context)
                    WirelessHistoryStore.scheduleNextPrune(context)
                }
                WirelessHistoryStore.ACTION_PRUNE -> {
                    WirelessHistoryStore.pruneExpired(context)
                    WirelessHistoryStore.scheduleNextPrune(context)
                }
                WifiManager.NETWORK_STATE_CHANGED_ACTION -> handleWifiState(context, intent)
                WifiManager.WIFI_AP_STATE_CHANGED_ACTION -> handleHotspotState(context, intent)
                BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetooth(context, intent, "Connected")
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleBluetooth(context, intent, "Disconnected")
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> handleBondState(context, intent)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error handling wireless history event: $action", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun handleWifiState(context: Context, intent: Intent) {
        val info = intent.getParcelableExtra<NetworkInfo>(WifiManager.EXTRA_NETWORK_INFO) ?: return
        if (!info.isConnected) return
        val wm = context.getSystemService(WifiManager::class.java) ?: return
        val wifiInfo = wm.connectionInfo ?: return
        val ssid = WirelessHistoryStore.cleanSsid(wifiInfo.ssid ?: "")
        if (ssid.isEmpty()) return
        WirelessHistoryStore.recordEvent(
            context = context,
            type = WirelessHistoryStore.Type.WIFI,
            title = ssid,
            identifier = wifiInfo.bssid ?: "",
            detail = "Connected",
            networkId = wifiInfo.networkId,
        )
    }

    private fun handleHotspotState(context: Context, intent: Intent) {
        val state = intent.getIntExtra(WifiManager.EXTRA_WIFI_AP_STATE, -1)
        val detail = when (state) {
            WifiManager.WIFI_AP_STATE_ENABLED -> "Hotspot started"
            WifiManager.WIFI_AP_STATE_DISABLED -> "Hotspot stopped"
            else -> return
        }
        val wm = context.getSystemService(WifiManager::class.java)
        val apCfg = wm?.softApConfiguration
        @Suppress("DEPRECATION")
        val rawSsid = apCfg?.wifiSsid?.toString() ?: apCfg?.ssid ?: "Hotspot"
        val ssid = WirelessHistoryStore.cleanSsid(rawSsid).ifEmpty { "Hotspot" }
        WirelessHistoryStore.recordEvent(
            context = context,
            type = WirelessHistoryStore.Type.HOTSPOT,
            title = ssid,
            identifier = "",
            detail = detail,
        )
    }

    @Suppress("DEPRECATION")
    private fun handleBluetooth(context: Context, intent: Intent, detail: String) {
        val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
        val address = device.address ?: return
        val name = try {
            device.name?.takeIf { it.isNotBlank() } ?: address
        } catch (_: SecurityException) {
            address
        }
        WirelessHistoryStore.recordEvent(
            context = context,
            type = WirelessHistoryStore.Type.BLUETOOTH,
            title = name,
            identifier = address,
            detail = detail,
        )
    }

    @Suppress("DEPRECATION")
    private fun handleBondState(context: Context, intent: Intent) {
        val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
        if (bondState != BluetoothDevice.BOND_BONDED) return
        handleBluetooth(context, intent, "Paired")
    }

    companion object {
        private const val TAG = "WirelessHistoryReceiver"
    }
}
