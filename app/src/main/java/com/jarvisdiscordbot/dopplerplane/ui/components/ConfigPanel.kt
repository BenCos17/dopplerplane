package com.jarvisdiscordbot.dopplerplane.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jarvisdiscordbot.dopplerplane.ui.UiState

@Composable
fun ConfigPanel(
    uiState: UiState,
    onServerUrlChange: (String) -> Unit,
    onSeedLatChange: (String) -> Unit,
    onSeedLonChange: (String) -> Unit,
    onRadiusChange: (String) -> Unit,
    onSaveSettingsClick: () -> Unit,
    onUseCurrentLocationClick: () -> Unit,
    onFetchAdsbClick: () -> Unit,
    onTogglePollingClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "ADS-B DOCKER ENDPOINT CONFIGURATION",
                style = MaterialTheme.typography.labelMedium
            )

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = uiState.serverUrl,
                onValueChange = onServerUrlChange,
                label = { Text("Docker Server Base URL") },
                placeholder = { Text("http://10.0.2.2:8000/") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = uiState.seedLat,
                    onValueChange = onSeedLatChange,
                    label = { Text("Seed Lat") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))

                OutlinedTextField(
                    value = uiState.seedLon,
                    onValueChange = onSeedLonChange,
                    label = { Text("Seed Lon") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))

                OutlinedTextField(
                    value = uiState.searchRadiusNm,
                    onValueChange = onRadiusChange,
                    label = { Text("Radius (NM)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onUseCurrentLocationClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Use Current Location")
            }
            if (uiState.locationStatusMessage.isNotEmpty()) {
                Text(
                    text = uiState.locationStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Button(
                onClick = onSaveSettingsClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Endpoint & Settings")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onFetchAdsbClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Fetch ADS-B Now")
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = onTogglePollingClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (uiState.isPollingAdsb) "Stop Auto-Poll" else "Auto-Poll ADS-B")
                }
            }

            Text(
                text = "Status: ${uiState.adsbStatusMessage}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (uiState.settingsStatusMessage.isNotEmpty()) {
                Text(
                    text = uiState.settingsStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (uiState.releaseStatusMessage.isNotEmpty()) {
                Text(
                    text = "Updates: ${uiState.releaseStatusMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
