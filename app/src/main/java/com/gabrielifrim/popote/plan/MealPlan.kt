package com.gabrielifrim.popote.plan

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.gabrielifrim.popote.MainActivity
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Un plat du menu, et ses portions. */
data class PlannedDish(val recipeId: Long, val servings: Int)

/** Un geste à faire à une heure donnée, écrit d'avance pour que l'alarme n'ait rien à recalculer. */
data class Cue(val at: Long, val dish: String, val text: String, val recipeId: Long, val servings: Int, val step: Int)

data class MealPlan(val serveAt: Long, val dishes: List<PlannedDish>)

/** Les gestes à annoncer à [now] : tous ceux de la même minute, car on lance un four pendant qu'on émince. */
internal fun due(cues: List<Cue>, now: Long): List<Cue> {
    val last = cues.lastOrNull { it.at <= now + 1_000 && it.at > now - 10 * 60_000 } ?: return emptyList()
    return cues.filter { it.at == last.at }
}

/** Le menu suivi en ce moment, et les rappels « c'est l'heure de… » qui vont avec. */
class MealPlans(private val context: Context) {
    private val prefs = context.getSharedPreferences("menu", Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val state = MutableStateFlow(read())
    val plan: StateFlow<MealPlan?> = state

    private fun read(): MealPlan? {
        val serveAt = prefs.getLong("serveAt", 0).takeIf { it > 0 } ?: return null
        val dishes = prefs.getString("dishes", "").orEmpty().split(",").mapNotNull { d -> d.split(":").takeIf { it.size == 2 }?.let { PlannedDish(it[0].toLong(), it[1].toInt()) } }
        // Un menu servi depuis plus d'une heure est terminé.
        return MealPlan(serveAt, dishes).takeIf { dishes.isNotEmpty() && serveAt + HOUR > System.currentTimeMillis() }
    }

    fun follow(plan: MealPlan, cues: List<Cue>) {
        prefs.edit(commit = true) {
            putLong("serveAt", plan.serveAt)
            putString("dishes", plan.dishes.joinToString(",") { "${it.recipeId}:${it.servings}" })
            putString("cues", cues.joinToString("\n") { c -> listOf(c.at, c.recipeId, c.servings, c.step, c.dish.replace('|', ' '), c.text.replace('\n', ' ')).joinToString("|") })
        }
        state.value = plan
        armNext()
    }

    fun stop() {
        prefs.edit(commit = true) { clear() }
        alarms.cancel(pending())
        NotificationManagerCompat.from(context).cancel(NOTIFICATION)
        state.value = null
    }

    private fun cues() = prefs.getString("cues", "").orEmpty().lines().mapNotNull { line ->
        line.split("|", limit = 6).takeIf { it.size == 6 }?.let { Cue(it[0].toLong(), it[4], it[5], it[1].toLong(), it[2].toInt(), it[3].toInt()) }
    }

    /** Une seule alarme armée à la fois : la prochaine. */
    fun armNext() {
        val next = cues().firstOrNull { it.at > System.currentTimeMillis() + 1_000 }
        if (next == null) { alarms.cancel(pending()); return }
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pending())
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pending())
    }

    /** L'heure d'un geste : on le dit, puis on arme le suivant. */
    @SuppressLint("MissingPermission")
    fun announce() {
        val now = System.currentTimeMillis()
        val manager = NotificationManagerCompat.from(context)
        val due = due(cues(), now)
        due.firstOrNull()?.let { cue ->
            manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.channel_plan), NotificationManager.IMPORTANCE_HIGH))
            val open = Intent(context, MainActivity::class.java).setAction(MainActivity.OPEN_COOKING).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.RECIPE, cue.recipeId).putExtra(MainActivity.SERVINGS, cue.servings).putExtra(MainActivity.STEP, cue.step)
            val notification = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification).setColor(0xFF7A2F6B.toInt())
                .setContentTitle(cue.text).setContentText(cue.dish)
                .setStyle(NotificationCompat.BigTextStyle().bigText((listOf(cue.dish) + due.drop(1).map { "${it.text}\n${it.dish}" }).joinToString("\n\n"))).setCategory(NotificationCompat.CATEGORY_REMINDER).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(context, NOTIFICATION, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
            if (manager.areNotificationsEnabled()) manager.notify(NOTIFICATION, notification)
        }
        armNext()
    }

    private fun pending() = PendingIntent.getBroadcast(context, NOTIFICATION, Intent(context, PlanReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private companion object {
        const val CHANNEL = "menu"
        const val NOTIFICATION = 1_000_000
        const val HOUR = 3_600_000L
    }
}

class PlanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val plans = (context.applicationContext as PopoteApp).plans
        if (intent.action == null) plans.announce() else plans.armNext() // redémarrage ou mise à jour
    }
}
