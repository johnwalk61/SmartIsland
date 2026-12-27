/*
 * Smarter Island — Walker Climate weather bridge
 * Licensed under the GNU GPL v3 License (see LICENSE).
 * Reads Walker Climate's exported weather provider
 * (content://com.walker.walkerclimate.weather) instead of fetching a
 * forecast over the network. See Walker Climate's docs/WEATHER_API.md.
 */

package com.walker.smarterisland.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import com.walker.smarterisland.model.HourPoint
import com.walker.smarterisland.model.WeatherExtras
import com.walker.smarterisland.model.WeatherSnapshot
import java.util.TimeZone

/** Weather from Walker Climate's shared provider (`current`/`hourly`/`daily` tables, always metric). */
object WalkerClimateWeather {
    const val PACKAGE = "com.walker.walkerclimate"
    const val PERMISSION = "com.walker.walkerclimate.permission.READ_WEATHER"
    const val UPDATED_ACTION = "com.walker.walkerclimate.action.WEATHER_UPDATED"

    private val BASE: Uri = Uri.parse("content://com.walker.walkerclimate.weather")

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Blocking provider reads; call from a background dispatcher. Null when unavailable or unreadable. */
    fun fetch(context: Context, readouts: List<String>): WeatherSnapshot? = runCatching {
        if (!isInstalled(context) || !hasPermission(context)) return@runCatching null
        val resolver = context.contentResolver
        fun rows(table: String): List<Map<String, Any?>> =
            resolver.query(BASE.buildUpon().appendPath(table).build(), null, null, null, null)?.use { cursor ->
                val out = ArrayList<Map<String, Any?>>()
                while (cursor.moveToNext()) {
                    val row = HashMap<String, Any?>()
                    for (i in 0 until cursor.columnCount) {
                        row[cursor.getColumnName(i)] = when (cursor.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> null
                            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i)
                            else -> cursor.getString(i)
                        }
                    }
                    out += row
                }
                out
            } ?: emptyList()

        val current = rows("current").firstOrNull() ?: return@runCatching null
        val temperature = current.dbl("temperature_c") ?: return@runCatching null
        val daily = rows("daily")
        val today = daily.firstOrNull()
        val now = System.currentTimeMillis()
        WeatherSnapshot(
            temperatureC = temperature.toFloat(),
            weatherCode = wmoCode(current.str("condition")),
            isDay = (current.lng("is_day") ?: 1L) != 0L,
            // The provider's fetch time, so freshness matches Walker Climate's own refresh schedule.
            fetchedAtMs = current.lng("updated_at")?.takeIf { it > 0L } ?: now,
            windKmh = current.dbl("wind_kph")?.toFloat() ?: -1f,
            windDirectionDeg = current.dbl("wind_direction")?.toInt() ?: -1,
            feelsLikeC = current.dbl("feels_like_c")?.toFloat() ?: Float.NaN,
            detailed = true,
            extras = buildExtras(current, today, rows("hourly"), readouts, now)
        )
    }.getOrNull()

    private fun buildExtras(
        current: Map<String, Any?>,
        today: Map<String, Any?>?,
        hourly: List<Map<String, Any?>>,
        readouts: List<String>,
        nowMs: Long
    ): WeatherExtras {
        val hours = hourly.mapNotNull { row ->
            val at = row.lng("time") ?: return@mapNotNull null
            val temp = row.dbl("temperature_c") ?: return@mapNotNull null
            HourPoint(at / 1000L, temp.toFloat(), wmoCode(row.str("condition")))
        }.filter { it.epochSec >= nowMs / 1000L - 3600L }.take(24)
        return WeatherExtras(
            highC = (current.dbl("high_c") ?: today?.dbl("high_c") ?: Double.NaN).toFloat(),
            lowC = (current.dbl("low_c") ?: today?.dbl("low_c") ?: Double.NaN).toFloat(),
            rainChancePct = (current.lng("precipitation_chance") ?: today?.lng("precipitation_chance"))?.toInt() ?: -1,
            humidityPct = current.lng("humidity")?.toInt() ?: -1,
            uvIndex = (current.dbl("uv_index") ?: today?.dbl("uv_index") ?: -1.0).toFloat(),
            sunriseSec = ((current.lng("sunrise") ?: today?.lng("sunrise") ?: 0L) / 1000L),
            sunsetSec = ((current.lng("sunset") ?: today?.lng("sunset") ?: 0L) / 1000L),
            utcOffsetSec = utcOffsetSeconds(current.str("time_zone"), nowMs),
            aqi = -1,
            hourly = hours,
            asked = readouts.toSet()
        )
    }

    private fun utcOffsetSeconds(timeZoneId: String?, atMs: Long): Int {
        val tz = timeZoneId?.takeIf { it.isNotBlank() }?.let { TimeZone.getTimeZone(it) }
            ?: TimeZone.getDefault()
        return tz.getOffset(atMs) / 1000
    }

    /** Walker Climate conditions mapped onto the WMO codes the island glyphs understand. */
    internal fun wmoCode(condition: String?): Int = when (condition) {
        "clear" -> 0
        "partly_cloudy" -> 2
        "fog" -> 45
        "drizzle" -> 53
        "rain", "heavy_rain" -> 65
        "sleet" -> 66
        "snow" -> 71
        "hail" -> 96
        "thunderstorm" -> 95
        else -> 3 // cloudy / unknown
    }

    private fun Map<String, Any?>.str(key: String): String? = this[key] as? String
    private fun Map<String, Any?>.dbl(key: String): Double? = (this[key] as? Number)?.toDouble()
    private fun Map<String, Any?>.lng(key: String): Long? = (this[key] as? Number)?.toLong()
}

/** Walker Climate broadcasts this (no payload) after its weather refreshes; re-read on the next UI pass. */
class WalkerClimateUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == WalkerClimateWeather.UPDATED_ACTION) IdleWeather.notifyRefreshed()
    }
}
