package com.jarvisdiscordbot.dopplerplane.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jarvisdiscordbot.dopplerplane.audio.AudioSpectrogramFrame
import com.jarvisdiscordbot.dopplerplane.audio.ObservedFrequencySample

@Composable
fun SpectrogramView(
    frame: AudioSpectrogramFrame?,
    observedSamples: List<ObservedFrequencySample>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1E1E2C))
            .padding(12.dp)
    ) {
        Text(
            text = "AUDIO SPECTROGRAM & TONE TRACKER (80Hz - 2000Hz)",
            style = MaterialTheme.typography.labelMedium,
            color = Color.LightGray
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(top = 8.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val width = size.width
                val height = size.height

                // Draw background grid lines
                val numGridLines = 4
                for (i in 1..numGridLines) {
                    val y = height * i / (numGridLines + 1)
                    drawLine(
                        color = Color.DarkGray.copy(alpha = 0.4f),
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1f
                    )
                }

                // Render current FFT bar magnitudes
                if (frame != null && frame.magnitudes.isNotEmpty()) {
                    val numBins = frame.magnitudes.size
                    val barWidth = width / numBins

                    for (i in frame.magnitudes.indices) {
                        val mag = frame.magnitudes[i].coerceIn(0f, 1f)
                        val barHeight = height * mag
                        val x = i * barWidth

                        // Color gradient based on intensity
                        val color = Color(
                            red = (mag * 255).toInt().coerceIn(0, 255) / 255f,
                            green = ((1f - mag) * 180).toInt().coerceIn(0, 255) / 255f,
                            blue = 220 / 255f,
                            alpha = 0.85f
                        )

                        drawRect(
                            color = color,
                            topLeft = Offset(x, height - barHeight),
                            size = Size(barWidth + 1f, barHeight)
                        )
                    }
                }

                // Render pitch tracking trajectory line over time
                if (observedSamples.size >= 2) {
                    val now = observedSamples.last().timestampMs
                    val timeWindowMs = 60_000L // 60 seconds history
                    val minFreq = 80.0
                    val maxFreq = 2000.0

                    var prevPoint: Offset? = null

                    for (sample in observedSamples) {
                        val dt = (now - sample.timestampMs).coerceIn(0, timeWindowMs)
                        val normX = width * (1.0 - (dt.toDouble() / timeWindowMs)).toFloat()

                        val normFreq = ((sample.peakFrequencyHz - minFreq) / (maxFreq - minFreq)).coerceIn(0.0, 1.0)
                        val normY = (height * (1.0 - normFreq)).toFloat()

                        val currentPoint = Offset(normX, normY)

                        prevPoint?.let { prev ->
                            drawLine(
                                color = Color.Yellow,
                                start = prev,
                                end = currentPoint,
                                strokeWidth = 3f
                            )
                        }

                        drawCircle(
                            color = Color.Cyan,
                            radius = 3f,
                            center = currentPoint
                        )

                        prevPoint = currentPoint
                    }
                }
            }
        }

        frame?.trackedPeakHz?.let { peak ->
            Text(
                text = "Tracked Dominant Pitch: %.1f Hz".format(peak),
                style = MaterialTheme.typography.bodySmall,
                color = Color.Yellow,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
