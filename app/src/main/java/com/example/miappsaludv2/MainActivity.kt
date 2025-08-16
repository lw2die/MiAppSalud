package com.example.miappsaludv2

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var healthConnectClient: HealthConnectClient? = null
    private val permissions = setOf(HealthPermission.getReadPermission(StepsRecord::class))
    private var pendingPermissionRequest = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val isHealthConnectAvailable = HealthConnectClient.isProviderAvailable(this)

        if (isHealthConnectAvailable) {
            healthConnectClient = HealthConnectClient.getOrCreate(this)
        }

        setContent {
            MaterialTheme {
                Ui(
                    isAvailable = isHealthConnectAvailable,
                    onAskPerms = { askPermissions() },
                    onOpenHC = { openHCSettings() },
                    onShowStatus = { showPermStatus() },
                    onInstallHC = { openPlayStoreForHC() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (pendingPermissionRequest) {
            pendingPermissionRequest = false
            showPermStatus()
        }
    }

    private fun askPermissions() {
        val client = healthConnectClient ?: return
        lifecycleScope.launch {
            val granted = client.permissionController.getGrantedPermissions()
            if (granted.containsAll(permissions)) {
                Toast.makeText(this@MainActivity, "Ya tienes todos los permisos.", Toast.LENGTH_SHORT).show()
            } else {
                val intent = client.permissionController.createRequestPermissionsIntent(permissions)
                pendingPermissionRequest = true
                startActivity(intent)
            }
        }
    }

    private fun showPermStatus() {
        val client = healthConnectClient ?: return
        lifecycleScope.launch {
            val granted = client.permissionController.getGrantedPermissions()
            val missing = permissions - granted
            Toast.makeText(
                this@MainActivity,
                "Permisos concedidos: ${granted.size}\nPermisos faltantes: ${missing.size}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openHCSettings() {
        try {
            startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "No se pudo abrir la configuración.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openPlayStoreForHC() {
        val packageName = "com.google.android.apps.healthdata"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
        }
    }
}

@Composable
private fun Ui(
    isAvailable: Boolean,
    onAskPerms: () -> Unit,
    onOpenHC: () -> Unit,
    onShowStatus: () -> Unit,
    onInstallHC: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isAvailable) {
            Text("Health Connect está disponible.")
            Button(onClick = onAskPerms) { Text("1. Pedir permisos") }
            Button(onClick = onOpenHC) { Text("Abrir ajustes de Health Connect") }
            Button(onClick = onShowStatus) { Text("Ver estado de permisos") }
        } else {
            Text("Health Connect no está instalado o no está disponible.")
            Button(onClick = onInstallHC) { Text("Instalar Health Connect") }
        }
    }
}