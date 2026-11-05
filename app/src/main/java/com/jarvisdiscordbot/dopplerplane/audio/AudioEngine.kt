package com.jarvisdiscordbot.dopplerplane.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Observed frequency sample recorded at timestamp [timestampMs].
 */
data class ObservedFrequencySample(
    val timestampMs: Long,
    val peakFrequencyHz: Double,
    val peakMagnitude: Double
)

/**
 * Real-time audio spectrum state passed to UI for spectrogram rendering.
 */
data class AudioSpectrogramFrame(
    val timestampMs: Long,
    val magnitudes: FloatArray, // Normalized magnitude per frequency bin
    val minFreqHz: Float,
    val maxFreqHz: Float,
    val trackedPeakHz: Double?
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as AudioSpectrogramFrame
        return timestampMs == other.timestampMs
    }

    override fun hashCode(): Int {
        return timestampMs.hashCode()
    }
}

class AudioEngine(
    val sampleRateHz: Int = 44100,
    val fftSize: Int = 4096
) {
    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default)

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _spectrogramFrame = MutableStateFlow<AudioSpectrogramFrame?>(null)
    val spectrogramFrame: StateFlow<AudioSpectrogramFrame?> = _spectrogramFrame.asStateFlow()

    private val _observedSamples = MutableStateFlow<List<ObservedFrequencySample>>(emptyList())
    val observedSamples: StateFlow<List<ObservedFrequencySample>> = _observedSamples.asStateFlow()

    // Precomputed Hann window
    private val hannWindow = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }

    @SuppressLint("MissingPermission")
    fun startRecording() {
        if (_isRecording.value) return

        val minBufferSize = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        val bufferSize = maxOf(minBufferSize, fftSize * 4)

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                audioRecord?.release()
                audioRecord = null
                return
            }

            audioRecord?.startRecording()
            _isRecording.value = true

            recordingJob = scope.launch {
                processAudioLoop()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            _isRecording.value = false
        }
    }

    fun stopRecording() {
        recordingJob?.cancel()
        recordingJob = null
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        audioRecord = null
        _isRecording.value = false
    }

    fun clearSamples() {
        _observedSamples.value = emptyList()
    }

    private suspend fun CoroutineScope.processAudioLoop() {
        val pcmBuffer = ShortArray(fftSize)
        val real = FloatArray(fftSize)
        val imag = FloatArray(fftSize)
        val numBins = fftSize / 2
        val binWidth = sampleRateHz.toDouble() / fftSize

        // Target engine noise frequency range: 80 Hz to 2000 Hz
        val minBin = (80.0 / binWidth).toInt().coerceIn(1, numBins - 1)
        val maxBin = (2000.0 / binWidth).toInt().coerceIn(minBin + 1, numBins - 1)

        val sampleHistory = mutableListOf<ObservedFrequencySample>()

        while (isActive && _isRecording.value) {
            val record = audioRecord ?: break
            var readCount = 0
            while (readCount < fftSize && isActive) {
                val read = record.read(pcmBuffer, readCount, fftSize - readCount)
                if (read <= 0) break
                readCount += read
            }

            if (readCount < fftSize) continue

            val now = System.currentTimeMillis()

            // Apply Hann Window
            for (i in 0 until fftSize) {
                real[i] = pcmBuffer[i] * hannWindow[i]
                imag[i] = 0f
            }

            // Compute In-place Radix-2 FFT
            computeFFT(real, imag)

            // Calculate Magnitudes in target frequency band
            val magnitudes = FloatArray(maxBin - minBin)
            var maxMag = 0.0
            var peakBin = -1

            for (b in minBin until maxBin) {
                val r = real[b]
                val im = imag[b]
                val mag = sqrt((r * r + im * im).toDouble())
                magnitudes[b - minBin] = mag.toFloat()

                if (mag > maxMag) {
                    maxMag = mag
                    peakBin = b
                }
            }

            // Quadratic interpolation for peak frequency estimation
            val peakFreqHz = if (peakBin in (minBin + 1) until (maxBin - 1)) {
                val alpha = magnitudes[peakBin - 1 - minBin].toDouble()
                val beta = magnitudes[peakBin - minBin].toDouble()
                val gamma = magnitudes[peakBin + 1 - minBin].toDouble()
                val delta = (gamma - alpha) / (2.0 * (2.0 * beta - alpha - gamma) + 1e-6)
                (peakBin + delta) * binWidth
            } else if (peakBin >= 0) {
                peakBin * binWidth
            } else {
                null
            }

            if (peakFreqHz != null && maxMag > 500.0) { // Threshold for valid engine tone
                val sample = ObservedFrequencySample(
                    timestampMs = now,
                    peakFrequencyHz = peakFreqHz,
                    peakMagnitude = maxMag
                )
                sampleHistory.add(sample)
                // Keep last 2 minutes of audio history
                val cutoff = now - 120_000
                sampleHistory.removeAll { it.timestampMs < cutoff }
                _observedSamples.value = sampleHistory.toList()
            }

            // Normalize magnitudes for UI canvas spectrogram
            val normalizedMags = FloatArray(magnitudes.size)
            if (maxMag > 0.0) {
                for (i in magnitudes.indices) {
                    normalizedMags[i] = (ln(1.0 + magnitudes[i]) / ln(1.0 + maxMag)).toFloat()
                }
            }

            _spectrogramFrame.value = AudioSpectrogramFrame(
                timestampMs = now,
                magnitudes = normalizedMags,
                minFreqHz = (minBin * binWidth).toFloat(),
                maxFreqHz = (maxBin * binWidth).toFloat(),
                trackedPeakHz = peakFreqHz
            )
        }
    }

    /**
     * In-place Radix-2 Cooley-Tukey FFT implementation.
     */
    private fun computeFFT(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 0 until n - 1) {
            if (i < j) {
                val tempR = real[i]; real[i] = real[j]; real[j] = tempR
                val tempI = imag[i]; imag[i] = imag[j]; imag[j] = tempI
            }
            var k = n shr 1
            while (k <= j) {
                j -= k
                k = k shr 1
            }
            j += k
        }

        var len = 2
        while (len <= n) {
            val halfLen = len shr 1
            val angle = -2.0 * PI / len
            val wStepR = cos(angle).toFloat()
            val wStepI = sin(angle).toFloat()

            var i = 0
            while (i < n) {
                var wR = 1.0f
                var wI = 0.0f
                for (k in 0 until halfLen) {
                    val pos = i + k
                    val matchPos = pos + halfLen
                    val uR = real[pos]
                    val uI = imag[pos]
                    val vR = real[matchPos] * wR - imag[matchPos] * wI
                    val vI = real[matchPos] * wI + imag[matchPos] * wR

                    real[pos] = uR + vR
                    imag[pos] = uI + vI
                    real[matchPos] = uR - vR
                    imag[matchPos] = uI - vI

                    val nextWR = wR * wStepR - wI * wStepI
                    val nextWI = wR * wStepI + wI * wStepR
                    wR = nextWR
                    wI = nextWI
                }
                i += len
            }
            len = len shl 1
        }
    }
}
