package com.geo.airpodsmanager

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var scanner: AirPodsScanner? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            scanner?.start()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = btManager.adapter
        if (adapter != null) {
            scanner = AirPodsScanner(adapter)
        }

        requestNeededPermissions()

        setContent {
            val status by scanner?.status?.collectAsState() ?: remember { mutableStateOf(null) }
            val scope = rememberCoroutineScope()

            // Guardar en SharedPreferences y actualizar el widget cuando lleguen datos nuevos
            LaunchedEffect(status) {
                status?.let { s ->
                    getSharedPreferences("airpods_prefs", Context.MODE_PRIVATE).edit()
                        .putString("model", s.modelName)
                        .putInt("left", s.leftBattery)
                        .putInt("right", s.rightBattery)
                        .putInt("case", s.caseBattery)
                        .apply()
                    scope.launch {
                        AirPodsWidget().updateAll(this@MainActivity)
                    }
                }
            }

            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF121216)
                ) {
                    AirPodsScreen(status = status)
                }
            }
        }
    }

    private fun requestNeededPermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        perms.add(Manifest.permission.ACCESS_FINE_LOCATION)

        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            scanner?.start()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scanner?.stop()
    }
}

@Composable
fun AirPodsScreen(status: AirPodsStatus?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = status?.modelName ?: "Buscando AirPods...",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (status != null) "Conectado vía BLE" else "Abre la tapa del estuche cerca del teléfono",
            color = Color.Gray,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(28.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BatteryCard("Izquierdo (L)", status?.leftBattery ?: -1, status?.isLeftCharging == true, Modifier.weight(1f))
            BatteryCard("Derecho (R)", status?.rightBattery ?: -1, status?.isRightCharging == true, Modifier.weight(1f))
            BatteryCard("Estuche", status?.caseBattery ?: -1, status?.isCaseCharging == true, Modifier.weight(1f))
        }
    }
}

@Composable
fun BatteryCard(label: String, level: Int, charging: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color(0xFF1E1E24), RoundedCornerShape(16.dp))
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, color = Color.LightGray, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (level >= 0) "$level%" else "--",
            color = if (charging) Color(0xFF4ADE80) else Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        if (charging) {
            Text(text = "⚡ Cargando", color = Color(0xFF4ADE80), fontSize = 11.sp)
        }
    }
}
