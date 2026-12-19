package com.jarvisdiscordbot.dopplerplane.ui

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Criteria
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisdiscordbot.dopplerplane.BuildConfig
import com.jarvisdiscordbot.dopplerplane.audio.AudioEngine
import com.jarvisdiscordbot.dopplerplane.audio.AudioSpectrogramFrame
import com.jarvisdiscordbot.dopplerplane.audio.ObservedFrequencySample
import com.jarvisdiscordbot.dopplerplane.data.AdsbRepository
import com.jarvisdiscordbot.dopplerplane.data.Aircraft
import com.jarvisdiscordbot.dopplerplane.data.GitHubRelease
import com.jarvisdiscordbot.dopplerplane.data.GitHubReleaseRepository
import com.jarvisdiscordbot.dopplerplane.data.isVersionNewer
import com.jarvisdiscordbot.dopplerplane.physics.DopplerPositionSolver
import com.jarvisdiscordbot.dopplerplane.physics.GeoPoint
import com.jarvisdiscordbot.dopplerplane.physics.LocationSolverResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class UiState(
    val serverUrl: String = "http://10.0.2.2:8000/",
    val seedLat: String = "37.7749",
    val seedLon: String = "-122.4194",
    val searchRadiusNm: String = "50.0",
    val isRecordingAudio: Boolean = false,
    val isPollingAdsb: Boolean = false,
    val aircraftList: List<Aircraft> = emptyList(),
    val adsbStatusMessage: String = "Idle",
    val settingsStatusMessage: String = "",
    val locationStatusMessage: String = "",
    val releaseStatusMessage: String = "",
    val solverResult: LocationSolverResult? = null
)

@OptIn(FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = application.getSharedPreferences(PREFERENCES_NAME, 0)
    private val adsbRepository = AdsbRepository()
    private val audioEngine = AudioEngine()
    private val releaseRepository = GitHubReleaseRepository()
    private val _uiState = MutableStateFlow(loadSavedSettings())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val spectrogramFrame: StateFlow<AudioSpectrogramFrame?> = audioEngine.spectrogramFrame
    val observedSamples: StateFlow<List<ObservedFrequencySample>> = audioEngine.observedSamples

    private val positionSolver = DopplerPositionSolver()
    private var pollingJob: Job? = null

    init {
        adsbRepository.updateBaseUrl(_uiState.value.serverUrl)
        viewModelScope.launch {
            val solverSettings = uiState
                .map { state ->
                    SolverSettings(
                        aircraftList = state.aircraftList,
                        seedLat = state.seedLat,
                        seedLon = state.seedLon,
                        searchRadiusNm = state.searchRadiusNm
                    )
                }
                .distinctUntilChanged()

            combine(observedSamples, solverSettings) { samples, settings ->
                samples to settings
            }
                .sample(5_000)
                .collect { (samples, settings) ->
                    solvePositionIfPossible(samples, settings)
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

    fun setLocationStatus(message: String) {
        _uiState.value = _uiState.value.copy(locationStatusMessage = message)
    }

    fun requestCurrentLocation() {
        val context = getApplication<Application>()
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFineLocation && !hasCoarseLocation) {
            setLocationStatus("Location permission is required.")
            return
        }

        val locationManager = context.getSystemService(LocationManager::class.java)
        val criteria = Criteria().apply {
            accuracy = if (hasFineLocation) Criteria.ACCURACY_FINE else Criteria.ACCURACY_COARSE
        }
        val provider = locationManager.getBestProvider(criteria, true)
            ?: locationManager.getProviders(true).firstOrNull()
        if (provider == null) {
            setLocationStatus("No location provider is enabled.")
            return
        }

        setLocationStatus("Getting current location...")
        val handler = Handler(Looper.getMainLooper())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cancellationSignal = CancellationSignal()
            val requestActive = AtomicBoolean(true)
            val timeout = Runnable {
                if (requestActive.compareAndSet(true, false)) {
                    cancellationSignal.cancel()
                    setLocationStatus("Location request timed out. Check that location is enabled.")
                }
            }
            handler.postDelayed(timeout, LOCATION_TIMEOUT_MS)
            try {
                locationManager.getCurrentLocation(
                    provider,
                    cancellationSignal,
                    ContextCompat.getMainExecutor(context)
                ) { location ->
                    handler.removeCallbacks(timeout)
                    if (requestActive.compareAndSet(true, false)) {
                        applyCurrentLocation(location)
                    }
                }
            } catch (error: SecurityException) {
                handler.removeCallbacks(timeout)
                requestActive.set(false)
                setLocationStatus("Location permission was denied.")
            } catch (error: IllegalArgumentException) {
                handler.removeCallbacks(timeout)
                requestActive.set(false)
                setLocationStatus("Unable to use the selected location provider.")
            }
        } else {
            lateinit var listener: LocationListener
            val requestActive = AtomicBoolean(true)
            val timeout = Runnable {
                if (requestActive.compareAndSet(true, false)) {
                    locationManager.removeUpdates(listener)
                    setLocationStatus("Location request timed out. Check that location is enabled.")
                }
            }
            listener = LocationListener { location ->
                handler.removeCallbacks(timeout)
                locationManager.removeUpdates(listener)
                if (requestActive.compareAndSet(true, false)) {
                    applyCurrentLocation(location)
                }
            }
            try {
                locationManager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                handler.postDelayed(timeout, LOCATION_TIMEOUT_MS)
            } catch (error: SecurityException) {
                requestActive.set(false)
                setLocationStatus("Location permission was denied.")
            } catch (error: IllegalArgumentException) {
                requestActive.set(false)
                setLocationStatus("Unable to use the selected location provider.")
            }
        }
    }

    private fun applyCurrentLocation(location: Location?) {
        if (location == null) {
            setLocationStatus("Could not determine your location. Try again.")
            return
        }

        _uiState.value = _uiState.value.copy(
            seedLat = String.format(Locale.US, "%.6f", location.latitude),
            seedLon = String.format(Locale.US, "%.6f", location.longitude),
            locationStatusMessage = "Location found. Save settings to keep these coordinates."
        )
    }

    fun saveSettings() {
        val state = _uiState.value
        val latitude = state.seedLat.toDoubleOrNull()
        val longitude = state.seedLon.toDoubleOrNull()
        val radius = state.searchRadiusNm.toDoubleOrNull()
        if (latitude == null || latitude !in -90.0..90.0 ||
            longitude == null || longitude !in -180.0..180.0 ||
            radius == null || !radius.isFinite() || radius <= 0.0
        ) {
            _uiState.value = state.copy(
                settingsStatusMessage = "Enter valid coordinates and a radius greater than zero."
            )
            return
        }

        if (!adsbRepository.updateBaseUrl(state.serverUrl)) {
            _uiState.value = state.copy(settingsStatusMessage = "Enter a valid server URL.")
            return
        }

        preferences.edit()
            .putString(KEY_SERVER_URL, state.serverUrl.trim())
            .putString(KEY_SEED_LAT, state.seedLat)
            .putString(KEY_SEED_LON, state.seedLon)
            .putString(KEY_SEARCH_RADIUS, state.searchRadiusNm)
            .apply()
        _uiState.value = state.copy(settingsStatusMessage = "Endpoint and settings saved.")
    }

    fun checkForLatestRelease() {
        viewModelScope.launch {
            try {
                val release = withContext(Dispatchers.IO) { releaseRepository.getLatestRelease() }
                val context = getApplication<Application>()
                val installedVersion = BuildConfig.VERSION_NAME
                val updateAvailable = isVersionNewer(installedVersion, release.tagName)
                if (updateAvailable == null) {
                    _uiState.value = _uiState.value.copy(
                        releaseStatusMessage = "Could not compare installed and latest release versions."
                    )
                    return@launch
                }
                val previousTag = preferences.getString(KEY_LATEST_RELEASE, null)
                when {
                    !updateAvailable -> {
                        NotificationManagerCompat.from(context).cancel(RELEASE_NOTIFICATION_ID)
                        preferences.edit().putString(KEY_LATEST_RELEASE, release.tagName).apply()
                        _uiState.value = _uiState.value.copy(releaseStatusMessage = "")
                    }
                    previousTag != release.tagName -> {
                        val notified = postReleaseNotification(release)
                        if (notified) {
                            preferences.edit().putString(KEY_LATEST_RELEASE, release.tagName).apply()
                        }
                        _uiState.value = _uiState.value.copy(
                            releaseStatusMessage = if (notified) {
                                "New release ${release.tagName} announced."
                            } else {
                                "New release ${release.tagName} is available; notifications are disabled."
                            }
                        )
                    }
                    else -> _uiState.value = _uiState.value.copy(releaseStatusMessage = "")
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(
                    releaseStatusMessage = "Release check failed: ${error.message ?: "connection error"}"
                )
            }
        }
    }

    private fun loadSavedSettings(): UiState = UiState(
        serverUrl = preferences.getString(KEY_SERVER_URL, null) ?: UiState().serverUrl,
        seedLat = preferences.getString(KEY_SEED_LAT, null) ?: UiState().seedLat,
        seedLon = preferences.getString(KEY_SEED_LON, null) ?: UiState().seedLon,
        searchRadiusNm = preferences.getString(KEY_SEARCH_RADIUS, null) ?: UiState().searchRadiusNm
    )

    private fun postReleaseNotification(release: GitHubRelease): Boolean {
        val context = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    RELEASE_CHANNEL_ID,
                    "App updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }

        val openRelease = PendingIntent.getActivity(
            context,
            0,
            Intent(Intent.ACTION_VIEW, Uri.parse(release.pageUrl)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, RELEASE_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("DopplerPlane update available")
            .setContentText("Release ${release.tagName} is available.")
            .setContentIntent(openRelease)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(RELEASE_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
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
        }.onFailure { err ->
            _uiState.value = _uiState.value.copy(
                adsbStatusMessage = "Error: ${err.message ?: "Failed to connect"}"
            )
        }
    }

    private suspend fun solvePositionIfPossible(
        samples: List<ObservedFrequencySample>,
        settings: SolverSettings
    ) {
        val lat = settings.seedLat.toDoubleOrNull() ?: return
        val lon = settings.seedLon.toDoubleOrNull() ?: return
        val radius = settings.searchRadiusNm.toDoubleOrNull() ?: 50.0

        val solverResult = withContext(Dispatchers.Default) {
            positionSolver.solvePosition(
                seedCenter = GeoPoint(lat, lon, 0.0),
                radiusNm = radius,
                aircraftList = settings.aircraftList,
                observedSamples = samples
            )
        }

        _uiState.value = _uiState.value.copy(solverResult = solverResult)
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stopRecording()
        stopAdsbPolling()
    }

    private companion object {
        const val PREFERENCES_NAME = "dopplerplane_settings"
        const val KEY_SERVER_URL = "server_url"
        const val KEY_SEED_LAT = "seed_lat"
        const val KEY_SEED_LON = "seed_lon"
        const val KEY_SEARCH_RADIUS = "search_radius_nm"
        const val KEY_LATEST_RELEASE = "latest_release_tag"
        const val RELEASE_CHANNEL_ID = "app_updates"
        const val RELEASE_NOTIFICATION_ID = 1001
        const val LOCATION_TIMEOUT_MS = 20_000L
    }

    private data class SolverSettings(
        val aircraftList: List<Aircraft>,
        val seedLat: String,
        val seedLon: String,
        val searchRadiusNm: String
    )
}
