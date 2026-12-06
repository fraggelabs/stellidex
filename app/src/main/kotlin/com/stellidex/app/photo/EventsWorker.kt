package com.stellidex.app.photo

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.stellidex.app.MainActivity
import com.stellidex.app.R
import com.stellidex.app.StellidexApp
import com.stellidex.astro.Aurora
import com.stellidex.astro.AuroraChance
import com.stellidex.astro.MeteorShowers
import com.stellidex.astro.NightPlanner
import com.stellidex.astro.SatellitePasses
import com.stellidex.astro.Sgp4
import com.stellidex.data.CloudForecast
import com.stellidex.data.EventAlert
import com.stellidex.data.SatelliteGroup
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Händelsenotiser. Ett jobb i bakgrunden tittar var tredje timme:
 *  - Norrsken (kväll, 14–23): Kp-prognosen för nattens mörka timmar når det som behövs här, och
 *    molnprognosen lovar inte mulet hela tiden. Högst en per natt.
 *  - Meteorsvärmar (eftermiddag, 14–21): i natt är toppnatten för en stor svärm som syns härifrån.
 *  - ISS: passager som når minst [ISS_MIN_ALTITUDE_DEG] de närmaste sex timmarna får var sitt
 *    alarm tio minuter före. Alarmen är inte exakta (ingen särskild behörighet), så de kan komma
 *    några minuter fel när telefonen sover.
 *
 * Inget räknas eller hämtas när alla tre är avslagna. Platsen är den appen redan har sparat.
 */
class EventsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as StellidexApp
        val on = app.eventAlerts.current()
        if (on.isEmpty()) return Result.success()
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val hour = Instant.ofEpochMilli(now).atZone(zone).hour
        val location = app.locations.current().geo
        val tonight = NightPlanner.tonight(now, location)

        if (EventAlert.ISS in on) runCatching { scheduleIssAlarms(app, now) }

        if (EventAlert.AURORA in on && hour in 14..23 && app.eventAlerts.lastNotified(EventAlert.AURORA) != tonight.toString()) {
            val kp = app.spaceWeather.kp()
            val night = kp?.let { Aurora.nights(it.periods, location, tonight, count = 1).firstOrNull() }
            val dark = night?.dark
            val good = night?.chance == AuroraChance.GOOD || night?.chance == AuroraChance.POSSIBLE
            if (night != null && dark != null && good && dark.endMillis > now && !overcast(app, location.latitudeDeg, location.longitudeDeg, maxOf(dark.startMillis, now), dark.endMillis)) {
                val format = android.text.format.DateFormat.getTimeFormat(applicationContext)
                notify(
                    applicationContext, AURORA_ID,
                    applicationContext.getString(R.string.events_notify_aurora_title),
                    applicationContext.getString(
                        R.string.events_notify_aurora_text,
                        kpText(night.maxKp!!), format.format(java.util.Date(night.peakMillis!!)), kpText(Aurora.kpNeeded(location)),
                    ),
                )
                app.eventAlerts.markNotified(EventAlert.AURORA, tonight.toString())
            }
        }

        if (EventAlert.METEORS in on && hour in 14..21) {
            val peak = MeteorShowers.upcoming(now, location, zone)
                .firstOrNull { it.shower.major && it.night == tonight && it.ratePerHour >= MIN_RATE }
            val key = peak?.let { "${it.shower.code}-${it.night.year}" }
            if (peak != null && app.eventAlerts.lastNotified(EventAlert.METEORS) != key) {
                val format = android.text.format.DateFormat.getTimeFormat(applicationContext)
                val name = applicationContext.getString(showerName(peak.shower.code))
                notify(
                    applicationContext, METEOR_ID,
                    applicationContext.getString(R.string.events_notify_meteor_title, name),
                    applicationContext.getString(R.string.events_notify_meteor_text, peak.ratePerHour, format.format(java.util.Date(peak.bestMillis!!))),
                )
                app.eventAlerts.markNotified(EventAlert.METEORS, key!!)
            }
        }
        return Result.success()
    }

    /** Mulet (sju åttondelar eller mer) varje timme prognosen har för den tiden. Utan prognos: inte mulet. */
    private suspend fun overcast(app: StellidexApp, lat: Double, lon: Double, from: Long, to: Long): Boolean {
        val hours = (app.clouds.forecast(lat, lon) as? CloudForecast.Hours)?.hours ?: return false
        val during = hours.filter { it.timeMillis in from..to }
        return during.isNotEmpty() && during.all { it.total >= 7 }
    }

    private suspend fun scheduleIssAlarms(app: StellidexApp, now: Long) {
        val elements = app.satellites.load(SatelliteGroup.ISS).firstOrNull() ?: return
        val location = app.locations.current().geo
        val passes = SatellitePasses.visible(Sgp4(elements), location, now, now + ISS_LOOKAHEAD)
            .filter { it.peakAltitudeDeg >= ISS_MIN_ALTITUDE_DEG && it.startMillis - ISS_LEAD > now }
            .take(ISS_SLOTS)
        val alarms = applicationContext.getSystemService(AlarmManager::class.java)
        val directions = applicationContext.resources.getStringArray(R.array.compass_directions)
        fun direction(az: Double) = directions[((az / 45.0).roundToInt() % 8 + 8) % 8]
        for (slot in 0 until ISS_SLOTS) {
            val pass = passes.getOrNull(slot)
            val intent = Intent(applicationContext, IssPassReceiver::class.java)
            if (pass == null) {
                PendingIntent.getBroadcast(applicationContext, ISS_REQUEST + slot, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
                    ?.let { alarms.cancel(it) }
                continue
            }
            intent.putExtra(IssPassReceiver.EXTRA_START, pass.startMillis)
                .putExtra(IssPassReceiver.EXTRA_FROM, direction(pass.startAzimuthDeg))
                .putExtra(IssPassReceiver.EXTRA_TO, direction(pass.endAzimuthDeg))
                .putExtra(IssPassReceiver.EXTRA_ALTITUDE, pass.peakAltitudeDeg.roundToInt())
            val pending = PendingIntent.getBroadcast(applicationContext, ISS_REQUEST + slot, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, pass.startMillis - ISS_LEAD, pending)
        }
    }

    companion object {
        private const val WORK_NAME = "events"
        private const val CHANNEL_ID = "events"
        private const val AURORA_ID = 10
        private const val METEOR_ID = 11
        internal const val ISS_ID = 12
        private const val ISS_REQUEST = 100
        private const val ISS_SLOTS = 3
        private const val ISS_LEAD = 10 * 60_000L
        private const val ISS_LOOKAHEAD = 6 * 3_600_000L
        const val ISS_MIN_ALTITUDE_DEG = 25.0
        private const val MIN_RATE = 20

        /** Extra i avsikten från notiserna: öppna fotoläget på Händelser. */
        const val EXTRA_OPEN_EVENTS = "open_events"

        /** Slår på jobbet (var tredje timme, första gången direkt) eller av det. */
        fun schedule(context: Context, on: Boolean) {
            val work = WorkManager.getInstance(context)
            if (!on) {
                work.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<EventsWorker>(3, TimeUnit.HOURS).build()
            work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        /** "4" eller "3,7": NOAA:s prognos går i tredjedelar, så en decimal när det inte är jämnt. */
        internal fun kpText(kp: Double): String {
            val rounded = Math.round(kp * 10) / 10.0
            return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.getDefault(), "%.1f", rounded)
        }

        internal fun notify(context: Context, id: Int, title: String, text: String) {
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.events_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = context.getString(R.string.events_channel_description)
                },
            )
            val open = PendingIntent.getActivity(
                context,
                id,
                Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN_EVENTS, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_star)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            manager.notify(id, notification)
        }
    }
}

/** Alarmet före en ISS-passage: visar notisen (om passagen inte redan har börjat). */
class IssPassReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val start = intent.getLongExtra(EXTRA_START, 0L)
        if (start < System.currentTimeMillis()) return
        val format = android.text.format.DateFormat.getTimeFormat(context)
        EventsWorker.notify(
            context, EventsWorker.ISS_ID,
            context.getString(R.string.events_notify_iss_title, format.format(java.util.Date(start))),
            context.getString(
                R.string.events_notify_iss_text,
                intent.getStringExtra(EXTRA_FROM).orEmpty(), intent.getStringExtra(EXTRA_TO).orEmpty(), intent.getIntExtra(EXTRA_ALTITUDE, 0),
            ),
        )
    }

    companion object {
        const val EXTRA_START = "start"
        const val EXTRA_FROM = "from"
        const val EXTRA_TO = "to"
        const val EXTRA_ALTITUDE = "altitude"
    }
}

/** Svärmens namn ("PER" → Perseiderna). */
fun showerName(code: String): Int = when (code) {
    "QUA" -> R.string.shower_QUA
    "LYR" -> R.string.shower_LYR
    "ETA" -> R.string.shower_ETA
    "SDA" -> R.string.shower_SDA
    "CAP" -> R.string.shower_CAP
    "PER" -> R.string.shower_PER
    "DRA" -> R.string.shower_DRA
    "ORI" -> R.string.shower_ORI
    "STA" -> R.string.shower_STA
    "NTA" -> R.string.shower_NTA
    "LEO" -> R.string.shower_LEO
    "GEM" -> R.string.shower_GEM
    else -> R.string.shower_URS
}
