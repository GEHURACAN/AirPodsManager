package com.geo.airpodsmanager

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.bluetooth.le.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.*

object AirPodsStore {
    fun prefs(context: Context) =
        context.getSharedPreferences("airpods_prefs", Context.MODE_PRIVATE)

    // Devuelve false si no hay nada nuevo (así no se gasta batería redibujando)
    fun save(context: Context, s: AirPodsStatus): Boolean {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val key = "${s.leftBattery},${s.rightBattery},${s.caseBattery}," +
            "${s.isLeftCharging},${s.isRightCharging},${s.isCaseCharging}"
        if (key == p.getString("key", null) && now - p.getLong("time", 0) < 60_000) return false
        p.edit()
            .putString("key", key)
            .putString("model", s.modelName)
            .putInt("left", s.leftBattery)
            .putInt("right", s.rightBattery)
            .putInt("case", s.caseBattery)
            .putBoolean("leftChg", s.isLeftCharging)
            .putBoolean("rightChg", s.isRightCharging)
            .putBoolean("caseChg", s.isCaseCharging)
            .putLong("time", now)
            .apply()
        return true
    }

    suspend fun updateWidgets(context: Context) {
        val p = prefs(context)
        GlanceAppWidgetManager(context).getGlanceIds(AirPodsWidget::class.java).forEach { id ->
            updateAppWidgetState(context, id) { state ->
                listOf("left", "right", "case").forEach {
                    state[intPreferencesKey(it)] = p.getInt(it, -1)
                }
            }
            AirPodsWidget().update(context, id)
        }
    }
}

object AirPodsScanner {
    private const val MIN_RSSI = -65

    private fun leScanner(context: Context): BluetoothLeScanner? =
        context.getSystemService(BluetoothManager::class.java).adapter
            ?.takeIf { it.isEnabled }?.bluetoothLeScanner

    private val filters = listOf(
        ScanFilter.Builder().setManufacturerData(0x004C, byteArrayOf(0x07)).build()
    )

    private fun settings(mode: Int) = ScanSettings.Builder().setScanMode(mode).build()

    fun read(result: ScanResult): AirPodsStatus? {
        if (result.rssi < MIN_RSSI) return null
        val data = result.scanRecord?.getManufacturerSpecificData(0x004C) ?: return null
        return AirPodsParser.parse(data)
    }

    @SuppressLint("MissingPermission")
    fun startForeground(context: Context, callback: ScanCallback): Boolean {
        val scanner = leScanner(context) ?: return false
        return runCatching {
            scanner.startScan(filters, settings(ScanSettings.SCAN_MODE_LOW_LATENCY), callback)
        }.isSuccess
    }

    @SuppressLint("MissingPermission")
    fun stopForeground(context: Context, callback: ScanCallback) {
        runCatching { leScanner(context)?.stopScan(callback) }
    }

    // Escaneo de bajo consumo que Android mantiene aunque la app esté cerrada
    @SuppressLint("MissingPermission")
    fun startBackground(context: Context) {
        val scanner = leScanner(context) ?: return
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val intent = PendingIntent.getBroadcast(
            context, 1, Intent(context, ScanReceiver::class.java), flags
        )
        runCatching {
            scanner.stopScan(intent)
            scanner.startScan(filters, settings(ScanSettings.SCAN_MODE_LOW_POWER), intent)
        }
    }
}

class ScanReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            AirPodsScanner.startBackground(context)
            return
        }
        val status = intent
            .getParcelableArrayListExtra<ScanResult>(BluetoothLeScanner.EXTRA_LIST_SCAN_RESULT)
            ?.sortedByDescending { it.rssi }
            ?.firstNotNullOfOrNull { AirPodsScanner.read(it) } ?: return
        if (!AirPodsStore.save(context, status)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { AirPodsStore.updateWidgets(context) } finally { pending.finish() }
        }
    }
}
