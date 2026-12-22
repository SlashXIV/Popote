package com.gabrielifrim.popote.timer

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.gabrielifrim.popote.R

/** Le décompte dans les notifications (et la pastille d'Android 16), puis la sonnerie. */
internal class TimerNotifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    init {
        manager.createNotificationChannel(NotificationChannel(RUNNING, context.getString(R.string.channel_running), NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false) })
        manager.createNotificationChannel(
            NotificationChannel(DONE, context.getString(R.string.channel_done), NotificationManager.IMPORTANCE_HIGH).apply {
                // Volume et réglages « Alarme » : une sonnerie de four passe même en silencieux.
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 600)
            },
        )
    }

    fun running(timer: KitchenTimer) = post(
        timer.id,
        builder(RUNNING, timer).setContentTitle(timer.label).setContentText(context.getString(R.string.timer_running))
            .setOngoing(true).setOnlyAlertOnce(true).setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setWhen(timer.endsAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
            .setRequestPromotedOngoing(true)
            .addAction(0, context.getString(R.string.timer_add_minute), action(TimerReceiver.MINUTE, timer.id))
            .addAction(0, context.getString(R.string.timer_stop), action(TimerReceiver.STOP, timer.id)).build(),
    )

    fun ring(timer: KitchenTimer) = post(
        timer.id,
        builder(DONE, timer).setContentTitle(context.getString(R.string.timer_done)).setContentText(timer.label)
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDeleteIntent(action(TimerReceiver.STOP, timer.id)).setTimeoutAfter(RING_FOR_MS)
            .addAction(0, context.getString(R.string.timer_add_minute), action(TimerReceiver.MINUTE, timer.id))
            .addAction(0, context.getString(R.string.timer_stop), action(TimerReceiver.STOP, timer.id)).build()
            // Sonne jusqu'à ce qu'on réagisse : en cuisine, un seul « ding » se perd sous la hotte.
            .apply { flags = flags or Notification.FLAG_INSISTENT },
    )

    fun cancel(id: Int) = manager.cancel(id)

    private fun builder(channel: String, timer: KitchenTimer) =
        NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_notification).setColor(0xFF7A2F6B.toInt()).setContentIntent(openIntent(context, timer))

    private fun action(name: String, id: Int): PendingIntent = PendingIntent.getBroadcast(
        context, id, Intent(context, TimerReceiver::class.java).setAction(name).putExtra(TimerReceiver.ID, id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    // Notifications refusées : le minuteur tourne quand même, visible dans l'app.
    @SuppressLint("MissingPermission")
    private fun post(id: Int, notification: Notification) { if (manager.areNotificationsEnabled()) manager.notify(id, notification) }

    private companion object {
        const val RUNNING = "minuteur"
        const val DONE = "minuteur-fini"
        const val RING_FOR_MS = 3 * 60_000L
    }
}
