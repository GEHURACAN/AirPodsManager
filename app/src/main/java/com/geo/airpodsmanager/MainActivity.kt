package com.geo.airpodsmanager

import android.Manifest
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

private val Green = Color(0xFF4ADE80)
private val Red = Color(0xFFF87171)
private val CardColor = Color(0xFF1C1C23)

class MainActivity : ComponentActivity() {

    private var message by mutableStateOf("")
    private var needsBackground by mutableStateOf(false)
    private var version by mutableStateOf(0)

    private val handler = Handler(Looper.getMainLooper())
    private val stopScan = Runnable { finishScan("Toca Actualizar para buscar de nuevo") }

    private val listener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> version++ }

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val status = AirPodsScanner.read(result) ?: return
            message = "En vivo"
            if (AirPodsStore.save(this@MainActivity, status)) {
                lifecycleScope.launch { AirPodsStore.updateWidgets(applicationContext) }
            }
        }
    }

    private val permissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    private val askMain = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh() }

    private val askBackground = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh() }

    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { Screen() }
        }
        if (!permissions.all(::granted)) askMain.launch(permissions)
    }

    override fun onStart() {
        super.onStart()
        AirPodsStore.prefs(this).registerOnSharedPreferenceChangeListener(listener)
        version++
        refresh()
    }

    override fun onStop() {
        super.onStop()
        finishScan("")
        AirPodsStore.prefs(this).unregisterOnSharedPreferenceChangeListener(listener)
    }

    private fun refresh() {
        finishScan("")
        if (!permissions.all(::granted)) {
            message = "Faltan permisos"
            return
        }
        needsBackground = Build.VERSION.SDK_INT >= 29 &&
            !granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        if (!AirPodsScanner.startForeground(this, callback)) {
            message = "Enciende el Bluetooth"
            return
        }
        AirPodsScanner.startBackground(this)
        message = "Buscando... abre el estuche"
        handler.postDelayed(stopScan, 30_000)
    }

    private fun finishScan(text: String) {
        handler.removeCallbacks(stopScan)
        AirPodsScanner.stopForeground(this, callback)
        message = text
    }

    @Composable
    private fun Screen() {
        val p = AirPodsStore.prefs(this)
        version // se vuelve a dibujar cuando cambian los datos
        val time = p.getLong("time", 0)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF1A1A24), Color(0xFF0C0C10))))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                p.getString("model", null) ?: "AirPods Manager",
                color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold
            )
            Text(message, color = Color.Gray, fontSize = 14.sp)
            if (time > 0) {
                Text(
                    "Actualizado ${DateFormat.getTimeFormat(this@MainActivity).format(time)}",
                    color = Color.Gray, fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Ring("Izquierdo", p.getInt("left", -1), p.getBoolean("leftChg", false), Modifier.weight(1f))
                Ring("Derecho", p.getInt("right", -1), p.getBoolean("rightChg", false), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Ring("Estuche", p.getInt("case", -1), p.getBoolean("caseChg", false), Modifier.fillMaxWidth())
            Spacer(Modifier.height(24.dp))
            Button(onClick = { refresh() }) { Text("Actualizar") }
            if (needsBackground) {
                TextButton(onClick = {
                    askBackground.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }) { Text("Activar widget en segundo plano") }
            }
        }
    }

    @Composable
    private fun Ring(label: String, level: Int, charging: Boolean, modifier: Modifier) {
        Column(
            modifier = modifier
                .background(CardColor, RoundedCornerShape(24.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { level.coerceAtLeast(0) / 100f },
                    modifier = Modifier.size(96.dp),
                    color = if (level in 0..20) Red else Green,
                    trackColor = Color(0xFF2C2C36),
                    strokeWidth = 8.dp
                )
                Text(
                    if (level >= 0) "$level%" else "--",
                    color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (charging) "⚡ $label" else label,
                color = if (charging) Green else Color.LightGray, fontSize = 13.sp
            )
        }
    }
}
