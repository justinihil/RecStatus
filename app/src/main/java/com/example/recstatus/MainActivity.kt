package com.example.recstatus

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.recstatus.ui.theme.RecStatusTheme

class MainActivity : ComponentActivity() {
    private var notificationsAllowed by mutableStateOf(false)
    private var batteryUnrestricted by mutableStateOf(false)

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshSetup() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshSetup()
        if (savedInstanceState == null && !notificationsAllowed) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            RecStatusTheme {
                MonitorScreen(
                    notificationsAllowed = notificationsAllowed,
                    batteryUnrestricted = batteryUnrestricted,
                    onStart = { startForegroundService(Intent(this, MonitorService::class.java)) },
                    onStop = { stopService(Intent(this, MonitorService::class.java)) },
                    onNotifications = {
                        startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                        )
                    },
                    onBattery = {
                        startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", packageName, null),
                            )
                        )
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSetup()
    }

    private fun refreshSetup() {
        notificationsAllowed = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        batteryUnrestricted = getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(packageName)
    }
}

@Composable
private fun MonitorScreen(
    notificationsAllowed: Boolean,
    batteryUnrestricted: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onNotifications: () -> Unit,
    onBattery: () -> Unit,
) {
    val running by Monitor.running.collectAsState()
    val status by Monitor.status.collectAsState()
    val log by Monitor.log.collectAsState()

    val (label, color) = when (status) {
        RecStatus.REC -> "REC" to Color(0xFFC62828)
        RecStatus.NOT_REC -> "NOT REC" to Color(0xFF37474F)
        RecStatus.UNKNOWN -> "UNKNOWN" to Color(0xFF8A5A00)
    }

    Scaffold { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height(160.dp).background(color),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Bold)
            }
            Button(onClick = if (running) onStop else onStart, Modifier.fillMaxWidth()) {
                Text(if (running) "Stop monitoring" else "Start monitoring")
            }
            if (!notificationsAllowed) {
                OutlinedButton(onNotifications, Modifier.fillMaxWidth()) {
                    Text("Allow notifications")
                }
            }
            if (!batteryUnrestricted) {
                OutlinedButton(onBattery, Modifier.fillMaxWidth()) {
                    Text("Set Battery to Unrestricted")
                }
            }
            Text("Event log (newest first)", style = MaterialTheme.typography.titleSmall)
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(log) { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
            }
        }
    }
}
