package de.mm20.launcher2.weather

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import de.mm20.launcher2.database.AppDatabase
import de.mm20.launcher2.preferences.MeasurementSystem
import de.mm20.launcher2.preferences.weather.WeatherSettings
import de.mm20.launcher2.weather.breezy.BreezyWeatherProvider
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import de.mm20.launcher2.base.R as BaseR
import de.mm20.launcher2.i18n.R as I18nR

/** Schedules an Android background job near the selected local time, without an exact alarm. */
object DailyWeatherNotification {
    private const val TAG = "daily-weather-notification"
    internal const val MINUTE = "minute"
    internal const val DAY = "day"
    internal const val ID = 6151
    internal const val CHANNEL = "weather_daily_forecast"

    fun schedule(context: Context, minute: Int?, now: ZonedDateTime = ZonedDateTime.now()) {
        val manager = WorkManager.getInstance(context)
        if (minute == null) {
            manager.cancelAllWorkByTag(TAG)
            context.getSystemService(NotificationManager::class.java)?.cancel(ID)
            return
        }
        val next = nextDailyForecast(now, minute)
        val day = next.toLocalDate().toEpochDay()
        val work = OneTimeWorkRequestBuilder<DailyWeatherNotificationWorker>()
            .setInputData(workDataOf(MINUTE to minute, DAY to day))
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .addTag(TAG)
            .build()
        manager.enqueueUniqueWork("$TAG-$minute-$day", ExistingWorkPolicy.KEEP, work)
    }
}

internal fun nextDailyForecast(now: ZonedDateTime, minute: Int): ZonedDateTime {
    val time = LocalTime.of(minute / 60, minute % 60)
    val date = now.toLocalDate()
    val today = date.atTime(time).atZone(now.zone)
    return if (today.isAfter(now)) today else date.plusDays(1).atTime(time).atZone(now.zone)
}

class DailyWeatherNotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val settings: WeatherSettings by inject()
    private val database: AppDatabase by inject()

    override suspend fun doWork(): Result {
        val minute = inputData.getInt(DailyWeatherNotification.MINUTE, -1)
        if (settings.dailyNotificationMinute.first() != minute) return Result.success()
        val now = ZonedDateTime.now()
        val day = now.toLocalDate().toEpochDay()
        val scheduledDay = inputData.getLong(DailyWeatherNotification.DAY, Long.MIN_VALUE)
        if (day < scheduledDay || day == scheduledDay && now.hour * 60 + now.minute < minute) return Result.retry()
        DailyWeatherNotification.schedule(applicationContext, minute, now)
        if (day != scheduledDay || settings.dailyNotificationLastDay.first() == day) return Result.success()

        val context = applicationContext
        val manager = context.getSystemService(NotificationManager::class.java) ?: return Result.success()
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return Result.success()
        val config = settings.first()
        if (config.provider != BreezyWeatherProvider.Id && config.lastUpdate <= 0L) return Result.success()
        val forecast = database.weatherDao().getForecasts().first().map(::Forecast).filter {
            val date = Instant.ofEpochMilli(it.timestamp).atZone(now.zone).toLocalDate()
            val age = now.toInstant().toEpochMilli() - it.updateTime
            val fixed = config.forecastTarget.location
            date == now.toLocalDate() && age in 0..Duration.ofHours(24).toMillis() &&
                (fixed !is de.mm20.launcher2.preferences.weather.WeatherLocation.LatLon || fixed.name == it.location)
        }
        if (forecast.isEmpty()) return Result.success()
        val current = forecast.firstOrNull { it.timestamp >= now.toInstant().toEpochMilli() } ?: forecast.last()
        val imperial = settings.measurementSystem.first() == MeasurementSystem.UnitedStates
        fun temperature(kelvin: Double): String {
            val c = kelvin - 273.15
            return if (imperial) "${(c * 1.8 + 32).roundToInt()}°F" else "${c.roundToInt()}°C"
        }
        val low = temperature(forecast.minOf { it.minTemp ?: it.temperature })
        val high = temperature(forecast.maxOf { it.maxTemp ?: it.temperature })
        val nowTemp = temperature(current.temperature)
        val label = context.getString(I18nR.string.weather_dashboard_daily)
        val title = "$nowTemp - ${current.condition} | $high / $low"
        val details = buildList {
            if (current.location.isNotBlank()) add(current.location)
            current.windSpeed?.let { ws ->
                val wind = if (imperial) "${(ws * 2.23694).roundToInt()} mph" else "${(ws * 3.6).roundToInt()} km/h"
                add("💨 $wind")
            }
            forecast.mapNotNull { it.precipProbability }.maxOrNull()?.let { pop ->
                add("💧 $pop%")
            }
        }
        val text = details.joinToString(" · ").ifBlank { "${current.condition} · $high / $low" }
        manager.createNotificationChannel(NotificationChannel(DailyWeatherNotification.CHANNEL, label, NotificationManager.IMPORTANCE_DEFAULT))
        if (
            settings.dailyNotificationMinute.first() != minute ||
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()
        manager.notify(
            DailyWeatherNotification.ID,
            NotificationCompat.Builder(context, DailyWeatherNotification.CHANNEL)
                .setSmallIcon(BaseR.drawable.ic_glyph_weather)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(weatherNotificationIntent(context, DailyWeatherNotification.ID))
                .setAutoCancel(true)
                .build(),
        )
        settings.recordDailyNotification(day)
        return Result.success()
    }
}
