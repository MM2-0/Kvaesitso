package de.mm20.launcher2.weather

import android.Manifest
import android.content.Context
import android.location.LocationManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.getSystemService
import androidx.core.location.LocationManagerCompat
import androidx.work.*
import de.mm20.launcher2.database.AppDatabase
import de.mm20.launcher2.devicepose.DevicePoseProvider
import de.mm20.launcher2.ktx.checkPermission
import de.mm20.launcher2.ktx.or
import de.mm20.launcher2.permissions.PermissionGroup
import de.mm20.launcher2.permissions.PermissionsManager
import de.mm20.launcher2.plugin.PluginApi
import de.mm20.launcher2.plugin.PluginRepository
import de.mm20.launcher2.plugin.PluginType
import de.mm20.launcher2.preferences.LatLon
import de.mm20.launcher2.preferences.weather.WeatherLocation
import de.mm20.launcher2.preferences.weather.WeatherSettings
import de.mm20.launcher2.preferences.weather.WeatherSettingsData
import de.mm20.launcher2.weather.breezy.BreezyWeatherProvider
import de.mm20.launcher2.weather.brightsky.BrightSkyProvider
import de.mm20.launcher2.weather.metno.MetNoProvider
import de.mm20.launcher2.weather.openweathermap.OpenWeatherMapProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.Duration
import java.util.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

interface WeatherRepository {
    fun getActiveProvider(): Flow<WeatherProviderInfo?>
    fun getProviders(): Flow<List<WeatherProviderInfo>>
    fun searchLocations(query: String): Flow<List<WeatherLocation>>

    fun getForecasts(limit: Int? = null): Flow<List<Forecast>>
    fun getDailyForecasts(): Flow<List<DailyForecast>>

    fun deleteForecasts()
}

internal class WeatherRepositoryImpl(
    private val context: Context,
    private val database: AppDatabase,
    private val settings: WeatherSettings,
    private val pluginRepository: PluginRepository
) : WeatherRepository, KoinComponent {

    private val scope = CoroutineScope(Job() + Dispatchers.Default)

    private val permissionsManager: PermissionsManager by inject()

    private val hasLocationPermission = permissionsManager.hasPermission(PermissionGroup.Location)

    override fun getForecasts(limit: Int?): Flow<List<Forecast>> {
        return database.weatherDao().getForecasts(limit ?: 99999)
            .map { it.map { Forecast(it) } }
    }

    override fun getDailyForecasts(): Flow<List<DailyForecast>> {
        return database.weatherDao().getForecasts()
            .map { it.map { Forecast(it) } }
            .map {
                groupForecastsPerDay(it)
            }
    }

    override fun searchLocations(query: String): Flow<List<WeatherLocation>> {
        return settings.map {
            val provider = WeatherProvider.getInstance(it.provider)
            provider.findLocation(query)
        }
    }

    init {

        scope.launch {
            hasLocationPermission.collectLatest {
                if (it) requestUpdate()
            }
        }
        scope.launch {
            // The worker itself writes lastLocation and lastUpdate. Ignore those here, so a finished
            // update doesn't immediately schedule another one (lastUpdate resets are handled below).
            settings.distinctUntilChanged { old, new ->
                old.withoutUpdateState() == new.withoutUpdateState()
            }.collectLatest {
                val provider =  WeatherProvider.getInstance(it.provider)
                val weatherRequest =
                    PeriodicWorkRequestBuilder<WeatherUpdateWorker>(Duration.ofMillis(provider.getUpdateInterval()))
                        .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    "weather",
                    ExistingPeriodicWorkPolicy.UPDATE, weatherRequest
                )
                requestUpdate()
            }
        }
        scope.launch {
            // Settings changes and "Clear weather data" reset lastUpdate to 0 to force an update, even
            // when nothing else changed (e.g. the same location picked again). The worker only writes
            // real timestamps, so this doesn't re-trigger itself. drop(1): startup is handled above.
            settings.lastUpdate.drop(1).filter { it == 0L }.collect {
                requestUpdate()
            }
        }
    }

    private fun groupForecastsPerDay(forecasts: List<Forecast>): List<DailyForecast> {
        val dailyForecasts = mutableListOf<DailyForecast>()
        val calendar = Calendar.getInstance()
        var currentDay = 0
        var currentDayForecasts: MutableList<Forecast> = mutableListOf()
        for (fc in forecasts) {
            calendar.timeInMillis = fc.timestamp
            if (currentDay != calendar.get(Calendar.DAY_OF_YEAR)) {
                if (currentDayForecasts.isNotEmpty()) {
                    dailyForecasts.add(
                        DailyForecast(
                            timestamp = currentDayForecasts.first().timestamp,
                            minTemp = currentDayForecasts.minByOrNull { it.temperature }?.temperature
                                ?: 0.0,
                            maxTemp = currentDayForecasts.maxByOrNull { it.temperature }?.temperature
                                ?: 0.0,
                            hourlyForecasts = currentDayForecasts
                        )
                    )
                    currentDayForecasts = mutableListOf()
                }
                currentDay = calendar.get(Calendar.DAY_OF_YEAR)
            }
            currentDayForecasts.add(fc)
        }
        if (currentDayForecasts.isNotEmpty()) {
            dailyForecasts.add(
                DailyForecast(
                    timestamp = currentDayForecasts.first().timestamp,
                    minTemp = currentDayForecasts.minByOrNull { it.temperature }?.temperature
                        ?: 0.0,
                    maxTemp = currentDayForecasts.maxByOrNull { it.temperature }?.temperature
                        ?: 0.0,
                    hourlyForecasts = currentDayForecasts
                )
            )
        }
        return dailyForecasts
    }


    private fun requestUpdate() {
        val weatherRequest = OneTimeWorkRequestBuilder<WeatherUpdateWorker>()
            .addTag("weather")
            .build()
        // Unique, so requests made close together (e.g. permission and settings at startup) don't run
        // in parallel. REPLACE, so an update started with old settings is restarted with the new ones.
        WorkManager.getInstance(context).enqueueUniqueWork(
            "weather_update",
            ExistingWorkPolicy.REPLACE, weatherRequest
        )
    }

    override fun deleteForecasts() {
        scope.launch {
            withContext(Dispatchers.IO) {
                database.weatherDao().deleteAll()
                settings.setLastUpdate(0L)
            }
        }
    }

    override fun getActiveProvider(): Flow<WeatherProviderInfo?> {
        return settings.providerId.flatMapLatest { id ->
            getProviders().map {
                it.find { it.id == id }
            }
        }
    }

    override fun getProviders(): Flow<List<WeatherProviderInfo>> {
        val providers = mutableListOf<WeatherProviderInfo>()
        providers.add(
            WeatherProviderInfo(
                BrightSkyProvider.Id,
                context.getString(R.string.provider_brightsky)
            )
        )
        if (OpenWeatherMapProvider.isAvailable(context)) {
            providers.add(
                WeatherProviderInfo(
                    OpenWeatherMapProvider.Id,
                    context.getString(R.string.provider_openweathermap)
                )
            )
        }
        if (MetNoProvider.isAvailable(context)) {
            providers.add(
                WeatherProviderInfo(
                    MetNoProvider.Id,
                    context.getString(R.string.provider_metno)
                )
            )
        }
        if (BreezyWeatherProvider.isAvailable(context)) {
            providers.add(
                WeatherProviderInfo(
                    BreezyWeatherProvider.Id,
                    context.getString(R.string.provider_breezy),
                    managedLocation = true
                )
            )
        }
        val pluginProviders = pluginRepository.findMany(type = PluginType.Weather, enabled = true)
        return pluginProviders.map {
            providers + it.mapNotNull {
                val config = PluginApi(it.authority, context.contentResolver).getWeatherPluginConfig() ?: return@mapNotNull null
                WeatherProviderInfo(it.authority, it.label, config.managedLocation)
            }
        }
    }
}

// The settings that decide what weather is fetched, without the values the update worker writes.
private fun WeatherSettingsData.withoutUpdateState() = copy(lastLocation = null, lastUpdate = 0L)

class WeatherUpdateWorker(
    val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params), KoinComponent {

    private val appDatabase: AppDatabase by inject()
    private val settings: WeatherSettings by inject()
    private val locationProvider: DevicePoseProvider by inject()

    private companion object {
        val updateLock = Mutex()
    }

    // The periodic and the one-time update can start at the same time. Run them one after the other,
    // so the second one sees the first one's lastUpdate and skips.
    override suspend fun doWork(): Result = updateLock.withLock { update() }

    private suspend fun update(): Result {
        Log.d("WeatherUpdateWorker", "Requesting weather data")
        val settingsData = settings.first()
        val provider = WeatherProvider.getInstance(settingsData.provider)

        val updateInterval = provider.getUpdateInterval()
        val lastUpdate = settingsData.lastUpdate

        val now = System.currentTimeMillis()
        // A lastUpdate in the future means the clock was set back since: treat the data as stale,
        // otherwise updates would stop until the clock catches up.
        if (lastUpdate <= now && lastUpdate + updateInterval > now) {
            Log.d("WeatherUpdateWorker", "No weather update required")
            // Nothing went wrong: the data is still current.
            return Result.success()
        }

        val weatherData = if (settingsData.autoLocation) {
            val latLon = getLastKnownLocation() ?: settingsData.lastLocation
            if (latLon == null) {
                Log.e("WeatherUpdateWorker", "Could not get location")
                return Result.failure()
            }
            settings.setLastLocation(latLon)
            provider.getWeatherData(latLon.lat, latLon.lon)
        } else {
            val location = settings.location.first()
            if (location == null) {
                Log.e("WeatherUpdateWorker", "Location not set")
                return Result.failure()
            }
            provider.getWeatherData(location)
        }

        return if (weatherData == null) {
            Log.w("WeatherUpdateWorker", "Weather update failed")
            Result.retry()
        } else {
            // If the weather settings changed or "Clear weather data" was used while this update ran,
            // its result is for the old settings. Don't save it: the update requested for the new
            // settings is waiting for the lock and would otherwise see a fresh lastUpdate and skip.
            val currentSettings = settings.first()
            if (currentSettings.withoutUpdateState() != settingsData.withoutUpdateState() ||
                currentSettings.lastUpdate != settingsData.lastUpdate
            ) {
                Log.i("WeatherUpdateWorker", "Weather settings changed during the update, discarding the result")
                return Result.success()
            }
            Log.i("WeatherUpdateWorker", "Weather update succeeded")
            val in7Days = System.currentTimeMillis() + Duration.ofDays(7).toMillis()
            appDatabase.weatherDao()
                .replaceAll(weatherData.takeWhile { it.timestamp < in7Days  }.map { it.toDatabaseEntity() })
            val updateTime = System.currentTimeMillis()
            settings.setLastUpdate(updateTime)
            // setLastUpdate writes asynchronously. Wait until it's stored (while still holding the
            // lock), or a parallel update would see the old value and update again.
            withTimeoutOrNull(5_000L) { settings.lastUpdate.first { it == updateTime } }
            Result.success()
        }
    }

    // withTimeoutOrNull returns null on timeout, so the fallbacks below (and lastLocation in doWork) are used.
    // Flow.timeout would throw instead. Stay well under WorkManager's 10 minute execution limit.
    private suspend fun getLastKnownLocation(): LatLon? {
        // With location turned off or without location permission (e.g. an update that started
        // before the permission was granted) no location will arrive, so don't wait for one.
        val locationManager = context.getSystemService<LocationManager>()
        val hasLocationPermission =
            context.checkPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ||
                    context.checkPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        if (!hasLocationPermission ||
            (locationManager != null && !LocationManagerCompat.isLocationEnabled(locationManager))
        ) {
            return locationProvider.lastCachedLocation?.let { LatLon(it.latitude, it.longitude) }
        }
        // A recent cached location is good enough for weather: only wait briefly for a better one,
        // so GPS isn't kept searching (e.g. indoors) when we already know roughly where we are.
        val cached = locationProvider.lastCachedLocation
        val cacheIsRecent = cached != null &&
                (SystemClock.elapsedRealtimeNanos() - cached.elapsedRealtimeNanos).nanoseconds < 30.minutes
        val location = withTimeoutOrNull(if (cacheIsRecent) 10.seconds else 2.minutes) {
            locationProvider.getLocation(skipCache = true).firstOrNull()
        }.or { locationProvider.lastCachedLocation }
        return location?.let { LatLon(it.latitude, it.longitude) }
    }
}