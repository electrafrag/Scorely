package com.scorely.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.scorely.app.MainActivity
import com.scorely.app.data.MatchStatus
import com.scorely.app.data.Prefs
import com.scorely.app.data.Repository
import com.scorely.app.data.Sport
import java.time.LocalDate
import java.util.concurrent.TimeUnit

object Notifier {
    private const val CHANNEL = "match_updates"

    fun show(ctx: Context, id: Int, title: String, text: String) {
        Prefs(ctx).logNotification(title, text)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Match updates", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(id, n)
    }
}

object NotificationScheduler {
    private const val WORK_NAME = "followed_teams_check"

    fun apply(ctx: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(ctx)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<FollowedTeamsWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

/** Every ~15 min: checks today's matches of followed teams and notifies on goals and full time. */
class FollowedTeamsWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        if (!prefs.notifications || prefs.followed.isEmpty()) return Result.success()
        val matches = try {
            listOf(Sport.FOOTBALL, Sport.BASKETBALL).flatMap { Repository(prefs).matches(it, LocalDate.now()).data }
        } catch (e: Exception) {
            return Result.retry()
        }
        val followed = prefs.followed
        val last = prefs.lastStates.toMutableMap()
        for (m in matches) {
            if (!followed.containsKey(m.home.id) && !followed.containsKey(m.away.id)) continue
            val state = "${m.homeScore ?: 0}-${m.awayScore ?: 0}|${m.status}"
            val prev = last[m.id]
            if (prev != null && prev != state) {
                val prevScore = prev.substringBefore('|')
                val score = state.substringBefore('|')
                val line = "${m.home.name} $score ${m.away.name}"
                when {
                    prevScore != score -> Notifier.show(applicationContext, m.id, "Goal!", line)
                    m.status == MatchStatus.FINISHED -> Notifier.show(applicationContext, m.id, "Full time", line)
                }
            }
            last[m.id] = state
        }
        prefs.lastStates = last
        return Result.success()
    }
}

/** Every ~6 hours: looks for a newer GitHub release and posts a notification once per new build. */
class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        return try {
            val u = com.scorely.app.data.Updater.check(prefs.githubToken)
            val sp = applicationContext.getSharedPreferences("updates", Context.MODE_PRIVATE)
            if (u != null && sp.getInt("notified", 0) < u.build) {
                Notifier.show(applicationContext, 9001, "Update available", "Scored build ${u.build} is ready. Open the app to install it.")
                sp.edit().putInt("notified", u.build).apply()
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("update_check", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
