package com.gabrielifrim.popote.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import com.gabrielifrim.popote.MainActivity
import com.gabrielifrim.popote.PopoteApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Un minuteur : l'heure de fin fait foi, jamais un compteur. Il survit à l'app fermée et au redémarrage. */
data class KitchenTimer(val id: Int, val label: String, val endsAt: Long, val totalSeconds: Int, val recipeId: Long, val servings: Int, val step: Int) {
    fun remaining(now: Long): Int = ((endsAt - now + 999) / 1000).coerceAtLeast(0).toInt()
}

/** Une ligne par minuteur ; le libellé en dernier peut contenir n'importe quoi sauf un saut de ligne. */
internal fun KitchenTimer.encode() = listOf(id, endsAt, totalSeconds, recipeId, servings, step, label.replace('\n', ' ')).joinToString("|")

internal fun decodeTimer(line: String): KitchenTimer? {
    val f = line.split("|", limit = 7).takeIf { it.size == 7 } ?: return null
    return runCatching { KitchenTimer(f[0].toInt(), f[6], f[1].toLong(), f[2].toInt(), f[3].toLong(), f[4].toInt(), f[5].toInt()) }.getOrNull()
}

/** Les minuteurs en cours : liste, alarmes et notifications avancent ensemble. */
class Timers(private val context: Context) {
    private val prefs = context.getSharedPreferences("timers", Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifier = TimerNotifier(context)
    private val state = MutableStateFlow(prefs.getString(KEY, "").orEmpty().lines().mapNotNull(::decodeTimer))
    val timers: StateFlow<List<KitchenTimer>> = state

    private fun update(next: List<KitchenTimer>) {
        prefs.edit(commit = true) { putString(KEY, next.joinToString("\n") { it.encode() }) }
        state.value = next
    }

    fun start(label: String, seconds: Int, recipeId: Long, servings: Int, step: Int) {
        val id = (state.value.maxOfOrNull { it.id } ?: 0) + 1
        val timer = KitchenTimer(id, label, System.currentTimeMillis() + seconds * 1000L, seconds, recipeId, servings, step)
        update(state.value + timer)
        arm(timer)
    }

    /** Une minute de plus, en cours de route ou après la sonnerie. */
    fun addMinute(id: Int) {
        val old = state.value.find { it.id == id } ?: return
        val timer = old.copy(endsAt = maxOf(old.endsAt, System.currentTimeMillis()) + 60_000, totalSeconds = old.totalSeconds + 60)
        update(state.value.map { if (it.id == id) timer else it })
        notifier.cancel(id)
        arm(timer)
    }

    fun stop(id: Int) {
        alarms.cancel(pending(id))
        notifier.cancel(id)
        update(state.value.filter { it.id != id })
    }

    /** L'alarme a sonné. */
    fun ring(id: Int) { state.value.find { it.id == id }?.let(notifier::ring) }

    /** Un arrêt forcé (gestionnaire de batterie) efface les alarmes : on les remet à l'ouverture de l'app. */
    fun armRunning() = state.value.filter { it.endsAt > System.currentTimeMillis() }.forEach(::arm)

    /** Après un redémarrage : on remet les alarmes et on signale ce qui vient de finir, pas un minuteur de la veille. */
    fun rearm() {
        armRunning()
        val now = System.currentTimeMillis()
        for (timer in state.value.filter { it.endsAt <= now }) if (now - timer.endsAt < STALE_MS) notifier.ring(timer) else stop(timer.id)
    }

    private fun arm(timer: KitchenTimer) {
        val pending = pending(timer.id)
        // setAlarmClock : même MIUI ne la retarde pas, et l'heure de fin s'affiche dans la barre d'état.
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(timer.endsAt, openIntent(context, timer)), pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timer.endsAt, pending)
        }
        notifier.running(timer)
    }

    private fun pending(id: Int): PendingIntent = PendingIntent.getBroadcast(
        context, id, Intent(context, TimerReceiver::class.java).setAction(TimerReceiver.RING).putExtra(TimerReceiver.ID, id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val KEY = "timers"
        const val STALE_MS = 15 * 60_000L
    }
}

/** Ouvre la recette à l'étape du minuteur. */
internal fun openIntent(context: Context, timer: KitchenTimer): PendingIntent = PendingIntent.getActivity(
    context, timer.id,
    Intent(context, MainActivity::class.java).setAction(MainActivity.OPEN_COOKING).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .putExtra(MainActivity.RECIPE, timer.recipeId).putExtra(MainActivity.SERVINGS, timer.servings).putExtra(MainActivity.STEP, timer.step),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val timers = (context.applicationContext as PopoteApp).timers
        val id = intent.getIntExtra(ID, -1)
        when (intent.action) {
            RING -> timers.ring(id)
            STOP -> timers.stop(id)
            MINUTE -> timers.addMinute(id)
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> timers.rearm()
        }
    }

    companion object {
        const val RING = "com.gabrielifrim.popote.RING"
        const val STOP = "com.gabrielifrim.popote.STOP"
        const val MINUTE = "com.gabrielifrim.popote.MINUTE"
        const val ID = "id"
    }
}
