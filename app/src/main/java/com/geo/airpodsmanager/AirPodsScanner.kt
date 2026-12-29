package com.geo.airpodsmanager

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AirPodsScanner(private val bluetoothAdapter: BluetoothAdapter) {

    private val _status = MutableStateFlow<AirPodsStatus?>(null)
    val status: StateFlow<AirPodsStatus?> = _status

    private val _debug = MutableStateFlow("Sin iniciar")
    val debug: StateFlow<String> = _debug

    private var scanning = false
    private var packets = 0
    private val samples = sortedMapOf<Int, String>()

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val data = result.scanRecord?.getManufacturerSpecificData(0x004C) ?: return
            packets++
            // Solo muestras de dispositivos muy cercanos
            if (result.rssi > -55) {
                samples[data.size] = data.joinToString(" ") { "%02X".format(it) }
            }
            val dump = samples.entries.joinToString("\n\n") { "${it.key} bytes:\n${it.value}" }
            _debug.value = "Paquetes: $packets\n\n$dump"
            AirPodsParser.parse(data)?.let { _status.value = it }
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            _debug.value = "Falló el escaneo, código $errorCode"
        }
    }

    fun report(message: String) {
        _debug.value = message
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (scanning) return
        val scanner = bluetoothAdapter.bluetoothLeScanner
        if (!bluetoothAdapter.isEnabled || scanner == null) {
            report("Bluetooth apagado")
            return
        }
        val filter = ScanFilter.Builder()
            .setManufacturerData(0x004C, byteArrayOf(0x07))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        report("Escaneando, 0 paquetes")
        scanning = true
        scanner.startScan(listOf(filter), settings, callback)
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        if (!scanning) return
        scanning = false
        if (bluetoothAdapter.isEnabled) {
            bluetoothAdapter.bluetoothLeScanner?.stopScan(callback)
        }
    }
}
