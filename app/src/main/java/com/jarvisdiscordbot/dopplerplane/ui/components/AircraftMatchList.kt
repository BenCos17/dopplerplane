package com.jarvisdiscordbot.dopplerplane.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jarvisdiscordbot.dopplerplane.data.Aircraft

@Composable
fun AircraftMatchList(
    aircraftList: List<Aircraft>,
    matchedHex: String?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "NEARBY AIRCRAFT (ADS-B FEED: ${aircraftList.size})",
                style = MaterialTheme.typography.labelMedium
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (aircraftList.isEmpty()) {
                Text(
                    text = "No aircraft detected in endpoint radius yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(aircraftList) { ac ->
                        val isMatched = ac.hex.equals(matchedHex, ignoreCase = true)
                        val bgColor = if (isMatched) Color(0xFF2E7D32) else MaterialTheme.colorScheme.surfaceVariant

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(bgColor)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${ac.flightCallsign} (${ac.hex.uppercase()})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMatched) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Alt: %d ft | Speed: %.0f kts | Heading: %.0f°".format(
                                        ac.altGeomFeet ?: ac.altBaroFeet ?: 0,
                                        ac.groundSpeedKnots ?: 0.0,
                                        ac.trackHeadingDeg ?: 0.0
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isMatched) Color.LightGray else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (isMatched) {
                                Text(
                                    text = "MATCHED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Yellow
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
