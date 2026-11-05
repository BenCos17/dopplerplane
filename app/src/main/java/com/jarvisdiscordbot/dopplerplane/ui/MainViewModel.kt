package com.jarvisdiscordbot.dopplerplane.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisdiscordbot.dopplerplane.audio.AudioEngine
import com.jarvisdiscordbot.dopplerplane.audio.AudioSpectrogramFrame
import com.jarvisdiscordbot.dopplerplane.audio.ObservedFrequencySample
import com.jarvisdiscordbot.dopplerplane.data.AdsbRepository
import com.jarvisdiscordbot.dopplerplane.data.Aircraft
import com.jarvisdiscordbot.dopplerplane.physics.DopplerPositionSolver
import com.jarvisdiscordbot.dopplerplane.physics.GeoPoint
import com.jarvisdiscordbot.dopplerplane.physics.LocationSolverResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class UiState(
    val serverUrl: String = "http://10.0.2.2:8000/",
    val seedLat: String = "37.7749",
    val seedLon: String = "-122.4194",
    val searchRadiusNm: String = "50.0",
    val isRecordingAudio: Boolean = false,
    val isPollingAdsb: Boolean = false,
    val aircraftList: List<Aircraft> = emptyList(),
    val adsbStatusMessage: String = "Idle",
    val solverResult: LocationSolverResult? = null
)

class MainViewModel(
    val adsbRepository: AdsbRepository = AdsbRepository(),
    val audioEngine: AudioEngine = AudioEngine()
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val spectrogramFrame: StateFlow<AudioSpectrogramFrame?> = audioEngine.spectrogramFrame
    val observedSamples: StateFlow<List<ObservedFrequencySample>> = audioEngine.observedSamples

    private val positionSolver = DopplerPositionSolver()
    private var pollingJob: Job? = null

    init {
        // Collect observed audio samples to trigger solver updates
        viewModelScope.launch(Dispatchers.Default) {
            observedSamples.collect { samples ->
                solvePositionIfPossible(samples, uiState.value.aircraftList)
            }
        }
    }

    fun updateServerUrl(url: String) {
        _uiState.value = _uiState.value.copy(serverUrl = url)
        adsbRepository.updateBaseUrl(url)
    }

    fun updateSeedLat(lat: String) {
        _uiState.value = _uiState.value.copy(seedLat = lat)
    }

    fun updateSeedLon(lon: String) {
        _uiState.value = _uiState.value.copy(seedLon = lon)
    }

    fun updateSearchRadiusNm(radius: String) {
        _uiState.value = _uiState.value.copy(searchRadiusNm = radius)
    }

    fun toggleAudioRecording() {
        if (audioEngine.isRecording.value) {
            audioEngine.stopRecording()
            _uiState.value = _uiState.value.copy(isRecordingAudio = false)
        } else {
            audioEngine.startRecording()
            _uiState.value = _uiState.value.copy(isRecordingAudio = true)
        }
    }

    fun clearAudioHistory() {
        audioEngine.clearSamples()
        _uiState.value = _uiState.value.copy(solverResult = null)
    }

    fun toggleAdsbPolling() {
        if (_uiState.value.isPollingAdsb) {
            stopAdsbPolling()
        } else {
            startAdsbPolling()
        }
    }

    fun fetchAdsbOnce() {
        viewModelScope.launch {
            performAdsbFetch()
        }
    }

    private fun startAdsbPolling() {
        _uiState.value = _uiState.value.copy(isPollingAdsb = true)
        pollingJob = viewModelScope.launch {
            while (isActive && _uiState.value.isPollingAdsb) {
                performAdsbFetch()
                delay(5000) // Poll every 5 seconds
            }
        }
    }

    private fun stopAdsbPolling() {
        pollingJob?.cancel()
        pollingJob = null
        _uiState.value = _uiState.value.copy(isPollingAdsb = false)
    }

    private suspend fun performAdsbFetch() {
        val state = uiState.value
        val lat = state.seedLat.toDoubleOrNull() ?: 37.7749
        val lon = state.seedLon.toDoubleOrNull() ?: -122.4194
        val radius = state.searchRadiusNm.toDoubleOrNull() ?: 50.0

        _uiState.value = _uiState.value.copy(adsbStatusMessage = "Fetching ADS-B...")

        val result = adsbRepository.fetchAircraft(lat, lon, radius)
        result.onSuccess { list ->
            _uiState.value = _uiState.value.copy(
                aircraftList = list,
                adsbStatusMessage = "Loaded ${list.size} aircraft"
            )
            solvePositionIfPossible(observedSamples.value, list)
        }.onFailure { err ->
            _uiState.value = _uiState.value.copy(
                adsbStatusMessage = "Error: ${err.message ?: "Failed to connect"}"
            )
        }
    }

    private fun solvePositionIfPossible(
        samples: List<ObservedFrequencySample>,
        aircraft: List<Aircraft>
    ) {
        val lat = uiState.value.seedLat.toDoubleOrNull() ?: return
        val lon = uiState.value.seedLon.toDoubleOrNull() ?: return
        val radius = uiState.value.searchRadiusNm.toDoubleOrNull() ?: 50.0

        val solverResult = positionSolver.solvePosition(
            seedCenter = GeoPoint(lat, lon, 0.0),
            radiusNm = radius,
            aircraftList = aircraft,
            observedSamples = samples
        )

        _uiState.value = _uiState.value.copy(solverResult = solverResult)
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stopRecording()
        stopAdsbPolling()
    }
}
