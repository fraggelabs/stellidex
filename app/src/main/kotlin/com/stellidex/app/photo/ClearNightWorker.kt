package com.stellidex.app.photo

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.stellidex.app.MainActivity
import com.stellidex.app.R
import com.stellidex.app.StellidexApp
import com.stellidex.astro.NightPlanner
import com.stellidex.data.CloudForecast
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Notiser om klara, mörka nätter. Ett jobb i bakgrunden tittar några gånger per dag, och på
 * eftermiddagen och kvällen (14–21) räknar det ut nattens bästa tid för stjärnor och hämtar MET
 * Norways molnprognos. Är det klart minst två timmar av den tiden kommer en notis – högst en per
 * natt.
 *
 * Inget räknas eller hämtas när notiserna är avslagna. Platsen är den appen redan har sparat.
 */
class ClearNightWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as StellidexApp
        if (!app.clearNightAlerts.isEnabled()) return Result.success()
        val now = System.currentTimeMillis()
        val hour = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
        if (hour !in FIRST_HOUR..LAST_HOUR) return Result.success()

        val location = app.locations.current().geo
        val night = NightPlanner.tonight(now, location)
        if (app.clearNightAlerts.lastNotifiedNight() == night) return Result.success()

        val plan = NightPlanner.plan(night, location)
        val window = plan.bestWindow ?: return Result.success() // ingen mörk tid utan störande måne
        if (window.endMillis < now) return Result.success()
        val forecast = app.clouds.forecast(location.latitudeDeg, location.longitudeDeg)
        val hours = (forecast as? CloudForecast.Hours)?.hours ?: return Result.success()
        // Bara det som är kvar av natten räknas: en klar stund som redan passerat lockar ingen ut.
        val remaining = com.stellidex.astro.TimeWindow(maxOf(window.startMillis, now), window.endMillis)
        val clear = clearStretch(remaining, hours) ?: return Result.success()

        notify(applicationContext, clear.startMillis, clear.endMillis)
        app.clearNightAlerts.markNotified(night)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "clear-night"
        private const val CHANNEL_ID = "clear-nights"
        private const val NOTIFICATION_ID = 1
        private const val FIRST_HOUR = 14
        private const val LAST_HOUR = 21

        /** Extra i avsikten från notisen: öppna fotoläget på I natt. */
        const val EXTRA_OPEN_TONIGHT = "open_tonight"

        /** Slår på jobbet (var tredje timme när det finns nät; första gången direkt) eller av det. */
        fun schedule(context: Context, on: Boolean) {
            val work = WorkManager.getInstance(context)
            if (!on) {
                work.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<ClearNightWorker>(3, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        internal fun notify(context: Context, fromMillis: Long, toMillis: Long) {
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.alerts_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = context.getString(R.string.alerts_channel_description)
                },
            )
            val format = android.text.format.DateFormat.getTimeFormat(context)
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN_TONIGHT, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_star)
                .setContentTitle(context.getString(R.string.alerts_title))
                .setContentText(context.getString(R.string.alerts_text, format.format(java.util.Date(fromMillis)), format.format(java.util.Date(toMillis))))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
        }
    }
}
