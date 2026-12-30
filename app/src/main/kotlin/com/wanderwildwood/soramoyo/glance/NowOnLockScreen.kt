package com.wanderwildwood.soramoyo.glance

import android.content.Context
import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import com.wanderwildwood.soramoyo.R
import com.wanderwildwood.soramoyo.almanac.Almanac
import com.wanderwildwood.soramoyo.forecast.Change
import com.wanderwildwood.soramoyo.forecast.Forecast
import com.wanderwildwood.soramoyo.forecast.clock
import com.wanderwildwood.soramoyo.forecast.instantOf
import com.wanderwildwood.soramoyo.forecast.upcoming
import com.wanderwildwood.soramoyo.location.LocationProvider
import com.wanderwildwood.soramoyo.location.Places
import com.wanderwildwood.soramoyo.station.Source
import com.wanderwildwood.soramoyo.station.Stations
import com.wanderwildwood.soramoyo.station.Units
import com.wanderwildwood.soramoyo.ui.MARKS
import com.wanderwildwood.soramoyo.ui.conditionFor
import com.wanderwildwood.soramoyo.ui.isNight
import com.wanderwildwood.soramoyo.ui.weatherFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The weather for the lock screen: what it is now, the day's high and low, and when rain or
 * snow is likely to start or stop.
 *
 * Nothing runs on a timer. When the lock screen asks, it gets the last answer at once; if that
 * is more than half an hour old, a new one is fetched and Glance is told when it is ready. So
 * the weather is only ever fetched when someone looks at the phone.
 *
 * Glance waits for the new one through [call] ("refresh"), and the wait is what makes it
 * work: an app nobody is talking to loses the network within seconds of the lock screen's
 * question being answered, before a forecast can arrive, so a fetch started from [lines]
 * alone ended with the old lines kept and nothing said.
 */
class NowOnLockScreen : GlanceProvider() {

    override fun enabled(context: Context): Boolean = LockScreen.on(context)

    override fun lines(context: Context): List<Line> = Weather.lines(context)

    /**
     * Glance asking for the weather to be brought up to date, and waiting until it is; or for the
     * drawing of the weather in the lines, for its sleep screen.
     */
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != Weather.REFRESH && method != Weather.DRAWING) return null
        // The same check as the lines: Glance's name AND its release certificate.
        if (!fromGlance(context ?: return null)) return null
        val context = context?.applicationContext ?: return null
        if (method == Weather.DRAWING) return if (enabled(context)) Weather.drawing(context) else null
        if (enabled(context)) Weather.refreshAndWait(context)
        return null
    }
}

/**
 * The weather lines, kept between looks, and the fetch that brings them up to date: shared by
 * the lock screen ([NowOnLockScreen]) and Clock's ringing screen ([ForTheAlarm]).
 */
internal object Weather {
    const val REFRESH = "refresh"
    const val DRAWING = "drawing"

    /** The last lines, at once; a new fetch is started if they are more than half an hour old. */
    fun lines(context: Context): List<GlanceProvider.Line> {
        val saved = cache(context)
        if (System.currentTimeMillis() - saved.getLong(AT, 0L) > FRESH_MS) refresh(context.applicationContext)
        val rows = JSONArray(saved.getString(LINES, "[]") ?: "[]")
        return (0 until rows.length()).map { i ->
            val o = rows.getJSONObject(i)
            GlanceProvider.Line(text = o.getString("text"), lead = o.optString("lead").takeIf { it.isNotEmpty() })
        }
    }

    /**
     * The sky of the last lines as this app draws it, on a grid of 48: `paths` is SVG path data in
     * drawing order, and where `filled` is true the inside is the colour of the page, to hide what
     * is behind it. Null when no weather is known.
     */
    fun drawing(context: Context): Bundle? {
        val c = cache(context)
        if (!c.contains(CODE)) return null
        val mark = MARKS.getValue(weatherFor(c.getInt(CODE, 0), c.getBoolean(NIGHT, false)))
        return Bundle().apply {
            putStringArray("paths", Array(mark.size) { mark[it].first })
            putBooleanArray("filled", BooleanArray(mark.size) { mark[it].second })
        }
    }

    /** When the lines were made, in milliseconds since 1970; 0 for never. */
    fun madeAt(context: Context): Long = cache(context).getLong(AT, 0L)

    /** A fetch if the lines are more than half an hour old, waited for up to twenty seconds. */
    fun refreshAndWait(context: Context) {
        if (System.currentTimeMillis() - madeAt(context) <= FRESH_MS) return
        val job = refresh(context)
        runBlocking { withTimeoutOrNull(WAIT_MS) { job.join() } }
    }

    /** The fetch under way, or a new one; one at a time. */
    @Synchronized
    private fun refresh(context: Context): Job {
        running?.takeIf { it.isActive }?.let { return it }
        return scope.launch {
            try {
                val lines = fetch(context) ?: return@launch
                val rows = JSONArray()
                lines.forEach { rows.put(JSONObject().put("text", it.text).put("lead", it.lead ?: "")) }
                cache(context).edit()
                    .putString(LINES, rows.toString())
                    .putLong(AT, System.currentTimeMillis())
                    .apply()
                GlanceProvider.changed(context)
            } catch (e: Exception) {
                // No answer this time: the last lines stay, and the next look asks again.
                Log.i("soramoyo", "weather lines not refreshed: ${e.javaClass.simpleName}")
            }
        }.also { running = it }
    }

    private suspend fun fetch(context: Context): List<GlanceProvider.Line>? {
        // Never a new fix: out of sight, the phone would not give one (see LocationProvider.lastFound).
        val here = Places.chosen(context)?.at ?: LocationProvider.lastFound(context) ?: run {
            Log.i("soramoyo", "weather lines not refreshed: no place known yet")
            return null
        }
        val source = Source.load(context)
        // A station gets a few seconds and no more: a Tempest is listened for up to 75 s, far
        // longer than the lock screen or the alarm waits for this whole refresh. Left over, the
        // read finishes on its own and is not used.
        val reading = if (source == Source.None) null else {
            val pending = scope.async { runCatching { Stations.read(context, source) }.getOrNull() }
            withTimeoutOrNull(STATION_WAIT_MS) { pending.await() }
        }
        val metric = Units.chosen(context) ?: reading?.metric ?: Units.metricHere(context)
        val predicted = Forecast.fetch(here.lat, here.lon, metric)
        val now = reading?.temperature?.number ?: predicted.current?.temperature ?: return null
        val today = predicted.days.firstOrNull { it.date == LocalDateTime.now(predicted.clock).toLocalDate() }
            ?: predicted.days.firstOrNull()
        val code = predicted.current?.code ?: today?.code
        val condition = code?.let { context.getString(conditionFor(it)) }
        val first = listOfNotNull(
            condition,
            today?.let { context.getString(R.string.lock_high_low, it.high, it.low) },
        ).joinToString(" · ")
        val lines = mutableListOf(GlanceProvider.Line(text = first.ifEmpty { " " }, lead = "${now.roundToInt()}°"))
        val hours = upcoming(predicted.hours, predicted.clock)
        val change = Change.of(hours)
        // the same, in plain words, for ForTheWalk
        val sky = when (code) {
            null -> ""
            45, 48 -> "fog"
            in 51..67, in 80..82, in 95..99 -> "rain"
            in 71..77, 85, 86 -> "snow"
            else -> "clear"
        }
        val soon = upcoming(predicted.hours, predicted.clock, count = SOON_HOURS)
        val day = upcoming(predicted.hours, predicted.clock, count = 24)
        val minutesTo = { at: LocalDateTime -> java.time.Duration.between(Instant.now(), predicted.instantOf(at)).toMinutes() }
        cache(context).edit()
            .putString(SKY, sky)
            .apply { if (code == null) remove(CODE) else putInt(CODE, code) }
            .putBoolean(NIGHT, isNight(LocalDateTime.now(predicted.clock), predicted.days))
            .putString(CHANGE, when (change) { is Change.From -> "starts"; is Change.Until -> "stops"; else -> "" })
            .putLong(CHANGE_IN, when (change) { is Change.From -> minutesTo(change.at); is Change.Until -> minutesTo(change.at); else -> -1L })
            .putBoolean(CHANGE_SNOW, (change as? Change.From)?.snow ?: false)
            .putLong(CHANGE_AT, when (change) {
                is Change.From -> predicted.instantOf(change.at).toEpochMilli()
                is Change.Until -> predicted.instantOf(change.at).toEpochMilli()
                else -> -1L
            })
            // the wind, the snow and the place, for ForTheWalk too
            .putFloat(WIND, WalkFacts.metresPerSecond(predicted.current?.windSpeed, metric))
            .putFloat(GUST, WalkFacts.metresPerSecond(predicted.current?.windGust, metric))
            .putBoolean(HEAVY, WalkFacts.heavySnow(
                soon.map { WalkFacts.centimetres(it.snow, predicted.inches) },
                listOfNotNull(predicted.current?.code) + soon.map { it.code },
            ))
            .putFloat(SNOWFALL, day.sumOf { WalkFacts.centimetres(it.snow, predicted.inches) }.toFloat())
            // the pressure by the hour, for the fall ForTheWalk works out when it is asked
            .putString(PRESSURE, WalkFacts.pressureKept(predicted.hours.map { predicted.instantOf(it.time) to it.pressure }, Instant.now()))
            .putString(PLACE_LAT, (Math.round(here.lat * 100) / 100.0).toString())
            .putString(PLACE_LON, (Math.round(here.lon * 100) / 100.0).toString())
            .putString(PLACE_ZONE, predicted.clock.id)
            .apply()
        val clock = DateTimeFormatter.ofPattern(
            DateFormat.getBestDateTimePattern(Locale.getDefault(), if (DateFormat.is24HourFormat(context)) "Hm" else "hm"),
        )
        when (change) {
            Change.Dry -> Unit
            is Change.From -> lines += GlanceProvider.Line(context.getString(
                if (change.snow) R.string.sky_hours_snow_from else R.string.sky_hours_rain_from, clock.format(change.at)))
            is Change.Until -> lines += GlanceProvider.Line(context.getString(
                if (change.snow) R.string.sky_hours_snow_until else R.string.sky_hours_rain_until, clock.format(change.at)))
            is Change.Throughout -> lines += GlanceProvider.Line(context.getString(
                if (change.snow) R.string.sky_hours_snow_throughout else R.string.sky_hours_rain_throughout, hours.size))
        }
        return lines
    }

    private fun cache(context: Context) = context.getSharedPreferences("lock_screen", Context.MODE_PRIVATE)

    /** The sky in a word (clear, fog, rain, snow), and whether rain or snow starts or stops soon, and in how
     *  many minutes; from the last fetch. */
    fun walk(context: Context, nowMs: Long = System.currentTimeMillis()): Triple<String, String, Long>? {
        val c = cache(context)
        val sky = c.getString(SKY, null)?.takeIf { it.isNotEmpty() } ?: return null
        val change = c.getString(CHANGE, "") ?: ""
        val at = c.getLong(CHANGE_AT, -1L)
        // A cache from before the change's time was kept: its minutes as they were.
        if (change.isEmpty() || at < 0) return Triple(sky, change, c.getLong(CHANGE_IN, -1L))
        return WalkFacts.changeNow(sky, change, at, nowMs, snow = c.getBoolean(CHANGE_SNOW, false))
    }

    /** The rest of what [ForTheWalk] hands over, from the last fetch and the sky worked out now. */
    data class More(
        val wind: Float,
        val gust: Float,
        val moonPhase: Float,
        val moonrise: Long,
        val moonset: Long,
        val heavy: Int,
        val snowfall: Float,
        val hemisphere: String?,
        /** hPa fallen over the last three hours (a rise is negative); null where not known. */
        val pressureFall: Float? = null,
    )

    fun walkMore(context: Context, now: Instant = Instant.now()): More {
        val c = cache(context)
        val lat = c.getString(PLACE_LAT, null)?.toDoubleOrNull()
        val lon = c.getString(PLACE_LON, null)?.toDoubleOrNull()
        val zone = c.getString(PLACE_ZONE, null)?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
        val moon = if (lat != null && lon != null) {
            runCatching { Almanac.moon(now.atZone(zone).toLocalDate(), zone, lat, lon) }.getOrNull()
        } else null
        val epoch = { t: LocalDateTime? -> t?.atZone(zone)?.toInstant()?.toEpochMilli() ?: -1L }
        return More(
            wind = c.getFloat(WIND, -1f),
            gust = c.getFloat(GUST, -1f),
            moonPhase = WalkFacts.moonPhase(Almanac.phase(now).angle),
            moonrise = epoch(moon?.rise),
            moonset = epoch(moon?.set),
            heavy = if (c.getBoolean(HEAVY, false)) 1 else 0,
            snowfall = c.getFloat(SNOWFALL, 0f),
            hemisphere = lat?.let(WalkFacts::hemisphere),
            pressureFall = runCatching { WalkFacts.pressureFall(WalkFacts.pressureRead(c.getString(PRESSURE, null)), now, zone) }.getOrNull(),
        )
    }

    private const val SKY = "sky"
    private const val CODE = "code"
    private const val NIGHT = "night"
    private const val CHANGE = "change"
    private const val CHANGE_IN = "change_in"
    private const val CHANGE_AT = "change_at"
    private const val CHANGE_SNOW = "change_snow"
    private const val STATION_WAIT_MS = 5_000L
    private const val WIND = "wind"
    private const val GUST = "gust"
    private const val HEAVY = "heavy"
    private const val SNOWFALL = "snowfall"
    private const val PRESSURE = "pressure"
    private const val PLACE_LAT = "place_lat"
    private const val PLACE_LON = "place_lon"
    private const val PLACE_ZONE = "place_zone"
    /** Now and the next few hours, for heavy snow. */
    private const val SOON_HOURS = 3

    private const val LINES = "lines"
    private const val AT = "at"
    private const val FRESH_MS = 30 * 60 * 1000L
    private const val WAIT_MS = 20_000L
    private var running: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
}

/** Sky's own switch for the lock screen. */
object LockScreen {
    private const val ON = "on"
    /** Whether Glance, the only thing that can show these lines, is on this phone. */
    fun glanceInstalled(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage(GlanceProvider.READER) != null

    /** Off until chosen, unless Glance is there to show it: a switch nobody asked for stays off. */
    fun on(context: Context): Boolean =
        context.getSharedPreferences("lock_screen", Context.MODE_PRIVATE).getBoolean(ON, glanceInstalled(context))

    fun set(context: Context, on: Boolean) {
        context.getSharedPreferences("lock_screen", Context.MODE_PRIVATE).edit().putBoolean(ON, on).apply()
        GlanceProvider.changed(context)
    }
}
