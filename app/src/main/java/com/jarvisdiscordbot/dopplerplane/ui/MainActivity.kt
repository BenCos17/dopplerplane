package com.jarvisdiscordbot.dopplerplane.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.jarvisdiscordbot.dopplerplane.ui.components.AircraftMatchList
import com.jarvisdiscordbot.dopplerplane.ui.components.ConfigPanel
import com.jarvisdiscordbot.dopplerplane.ui.components.LocationResultCard
import com.jarvisdiscordbot.dopplerplane.ui.components.SpectrogramView

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.checkForLatestRelease()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val preferences = getSharedPreferences("dopplerplane_settings", MODE_PRIVATE)
        setContent {
            var isDarkTheme by remember {
                mutableStateOf(preferences.getBoolean("dark_mode", false))
            }

            MaterialTheme(
                colorScheme = if (isDarkTheme) darkColorScheme() else lightColorScheme()
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        viewModel = viewModel,
                        isDarkTheme = isDarkTheme,
                        onDarkThemeToggle = { enabled ->
                            isDarkTheme = enabled
                            preferences.edit().putBoolean("dark_mode", enabled).apply()
                        }
                    )
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            val preferences = getSharedPreferences("dopplerplane_settings", MODE_PRIVATE)
            if (!preferences.getBoolean("notification_permission_requested", false)) {
                preferences.edit().putBoolean("notification_permission_requested", true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.checkForLatestRelease()
            }
        } else {
            viewModel.checkForLatestRelease()
        }
    }
}

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    isDarkTheme: Boolean,
    onDarkThemeToggle: (Boolean) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val spectrogramFrame by viewModel.spectrogramFrame.collectAsState()
    val observedSamples by viewModel.observedSamples.collectAsState()

    val context = LocalContext.current
    var isMenuExpanded by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var titleTapCount by remember { mutableStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.toggleAudioRecording()
        } else {
            Toast.makeText(context, "Microphone permission is required to listen for engine audio.", Toast.LENGTH_LONG).show()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) {
            viewModel.requestCurrentLocation()
        } else {
            viewModel.setLocationStatus("Location permission was denied.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DOPPLERPLANE",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        titleTapCount += 1
                        val easterEgg = when (titleTapCount % 15) {
                            5 -> "May the Doppler be with you."
                            10 -> "You found the flight recorder."
                            0 -> "Birds aren't the only things on radar."
                            else -> null
                        }
                        if (easterEgg != null) {
                            Toast.makeText(context, easterEgg, Toast.LENGTH_SHORT).show()
                        }
                    }
            )
            Box {
                OutlinedButton(onClick = { isMenuExpanded = true }) {
                    Text("Menu")
                }
                DropdownMenu(
                    expanded = isMenuExpanded,
                    onDismissRequest = { isMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        onClick = {
                            isMenuExpanded = false
                            showSettings = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isDarkTheme) "Light mode" else "Dark mode") },
                        onClick = {
                            isMenuExpanded = false
                            onDarkThemeToggle(!isDarkTheme)
                        }
                    )
                }
            }
        }
        Text(
            text = "Acoustic Aircraft Doppler Geolocation",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Location Solver Result Card
        LocationResultCard(result = uiState.solverResult)

        Spacer(modifier = Modifier.height(12.dp))

        // Spectrogram and Pitch Tracker
        SpectrogramView(
            frame = spectrogramFrame,
            observedSamples = observedSamples
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Audio Recording Controls
        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasPerm) {
                        viewModel.toggleAudioRecording()
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isRecordingAudio) Color(0xFFC62828) else Color(0xFF2E7D32)
                )
            ) {
                Text(if (uiState.isRecordingAudio) "Stop Recording" else "Start Mic Recording")
            }

            Spacer(modifier = Modifier.width(8.dp))

            OutlinedButton(
                onClick = { viewModel.clearAudioHistory() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear History (${observedSamples.size})")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Aircraft Match List from ADS-B feed
        AircraftMatchList(
            aircraftList = uiState.aircraftList,
            matchedHex = uiState.solverResult?.matchedAircraft?.hex
        )
    }

    if (showSettings) {
        Dialog(
            onDismissRequest = { showSettings = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.9f),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = { showSettings = false }) {
                            Text("Done")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    ConfigPanel(
                        uiState = uiState,
                        onServerUrlChange = { viewModel.updateServerUrl(it) },
                        onSeedLatChange = { viewModel.updateSeedLat(it) },
                        onSeedLonChange = { viewModel.updateSeedLon(it) },
                        onRadiusChange = { viewModel.updateSearchRadiusNm(it) },
                        onSaveSettingsClick = { viewModel.saveSettings() },
                        onUseCurrentLocationClick = {
                            val hasLocationPermission =
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED ||
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED

                            if (hasLocationPermission) {
                                viewModel.requestCurrentLocation()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        onFetchAdsbClick = { viewModel.fetchAdsbOnce() },
                        onTogglePollingClick = { viewModel.toggleAdsbPolling() }
                    )
                }
            }
        }
    }
}
