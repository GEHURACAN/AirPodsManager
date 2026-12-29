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

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val data = result.scanRecord?.getManufacturerSpecificData(0x004C) ?: return
            val parsed = AirPodsParser.parse(data)
            if (parsed != null) {
                _status.value = parsed
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        val scanner = bluetoothAdapter.bluetoothLeScanner ?: return
        val filter = ScanFilter.Builder()
            .setManufacturerData(0x004C, byteArrayOf(0x07))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(listOf(filter), settings, callback)
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        bluetoothAdapter.bluetoothLeScanner?.stopScan(callback)
    }
}
