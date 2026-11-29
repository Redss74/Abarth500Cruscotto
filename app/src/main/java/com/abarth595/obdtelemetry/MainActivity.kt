package com.abarth595.obdtelemetry

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.abarth595.obdtelemetry.bluetooth.ObdBluetoothManager
import com.abarth595.obdtelemetry.ui.AbarthDashboardScreen

class MainActivity : ComponentActivity() {

    private lateinit var obdManager: ObdBluetoothManager
    private var pairedDevices by mutableStateOf<List<BluetoothDevice>>(emptyList())
    private var tankCapacity by mutableFloatStateOf(35f)
    private val prefs by lazy { getSharedPreferences("abarth_prefs", MODE_PRIVATE) }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Appena i permessi sono concessi, ricarica la lista dei dispositivi associati
        pairedDevices = obdManager.getPairedDevices()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        tankCapacity = prefs.getFloat("tank_liters", 35f)
        obdManager = ObdBluetoothManager(applicationContext)
        pairedDevices = obdManager.getPairedDevices()
        if (!hasBluetoothPermissions()) requestBluetoothPermissions()

        setContent {
            val telemetryData by obdManager.telemetryState.collectAsState()

            AbarthDashboardScreen(
                data = telemetryData,
                pairedDevices = pairedDevices,
                tankCapacityLiters = tankCapacity,
                onTankCapacityChange = {
                    tankCapacity = it
                    prefs.edit().putFloat("tank_liters", it).apply()
                },
                onMenuOpened = {
                    // Ricarica la lista ogni volta che si apre il menu
                    if (hasBluetoothPermissions()) {
                        pairedDevices = obdManager.getPairedDevices()
                    } else {
                        requestBluetoothPermissions()
                    }
                },
                onConnectDevice = { device -> obdManager.connect(device) },
                onDisconnect = { obdManager.disconnect() }
            )
        }
    }

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            // Android 11 e precedenti: BLUETOOTH/BLUETOOTH_ADMIN sono permessi normali (nel manifest)
            emptyArray()
        }

    private fun hasBluetoothPermissions(): Boolean =
        requiredPermissions().all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    private fun requestBluetoothPermissions() {
        val perms = requiredPermissions()
        if (perms.isNotEmpty()) permissionLauncher.launch(perms)
    }

    override fun onDestroy() {
        super.onDestroy()
        obdManager.disconnect()
    }
}
