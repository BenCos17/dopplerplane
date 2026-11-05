package com.jarvisdiscordbot.dopplerplane.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.jarvisdiscordbot.dopplerplane.physics.LocationSolverResult

@Composable
fun LocationResultCard(
    result: LocationSolverResult?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF121824))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ACOUSTIC GPS-LESS LOCATION RESULT",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.Cyan,
                    modifier = Modifier.weight(1f)
                )

                result?.let {
                    val badgeColor = when {
                        it.confidencePercent > 70 -> Color(0xFF2E7D32)
                        it.confidencePercent > 40 -> Color(0xFFF57F17)
                        else -> Color(0xFFC62828)
                    }

                    Text(
                        text = "${it.confidencePercent}% CONFIDENCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(badgeColor)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (result == null) {
                Text(
                    text = "Listening for aircraft engine audio & matching ADS-B vectors...\nStart mic recording and ensure ADS-B feed is loaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            } else {
                Text(
                    text = "ESTIMATED GROUND POSITION:",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.LightGray
                )
                Text(
                    text = "%.5f°, %.5f°".format(
                        result.estimatedLocation.lat,
                        result.estimatedLocation.lon
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.Green
                )

                Spacer(modifier = Modifier.height(8.dp))

                result.matchedAircraft?.let { ac ->
                    Text(
                        text = "Matched Aircraft: ${ac.flightCallsign} (${ac.hex.uppercase()})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                }

                Text(
                    text = "Rest Frequency (f₀): %.1f Hz | Error RMSE: %.2f Hz".format(
                        result.estimatedRestFreqHz,
                        result.residualRmseHz
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.LightGray
                )

                Text(
                    text = "Evaluated Grid Points: ${result.evaluatedGridPointsCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.DarkGray
                )
            }
        }
    }
}
