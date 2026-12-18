package dev.gaurav.cointrack

import android.Manifest
import androidx.core.content.edit
import android.app.*
import android.app.job.*
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.ui.graphics.toArgb
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.LocalTime

private const val JOB = 712
private const val CHANNEL = "payments"
const val OPEN_PLANS = "dev.gaurav.cointrack.PLANS"
const val ROUTINE = "dev.gaurav.cointrack.ROUTINE"

fun Ledger.dueSoon(day: LocalDate): Int {
    val until = day.plusDays(3)
    val bills = sources.count { s ->
        if (s.archived || s.closing == 0) false else {
            val cycle = s.closedCycle(day)
            cycle.due in day.minusDays(2)..until && !settled(s,cycle)
        }
    }
    return bills + routines.count { it.nextDue(entries)?.let { d -> d in day.minusDays(2)..until } == true }
}

fun scheduleChecks(context: Context, enabled: Boolean): Boolean {
    val jobs = context.getSystemService(JobScheduler::class.java) ?: return false
    val notifications = context.getSystemService(NotificationManager::class.java) ?: return false
    return runCatching {
        if (!enabled) {
            jobs.cancel(JOB)
            notifications.cancel(JOB)
            return true
        }
        notifications.createNotificationChannel(NotificationChannel(CHANNEL,"Upcoming payments",NotificationManager.IMPORTANCE_DEFAULT))
        if (jobs.getPendingJob(JOB) != null) return true
        val request = JobInfo.Builder(JOB, ComponentName(context, ReminderJob::class.java))
            .setPeriodic(4 * 60 * 60 * 1000L).setPersisted(true).build()
        jobs.schedule(request) == JobScheduler.RESULT_SUCCESS
    }.getOrDefault(false)
}

class ReminderJob : JobService() {
    private var task: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        task = CoroutineScope(Dispatchers.Main).launch {
            val retry = try {
                val today = LocalDate.now()
                val notified = getSharedPreferences("alerts",MODE_PRIVATE)
                if (LocalTime.now().hour in 8..20 && notified.getString("last",null) != today.toString()) {
                    val appearance = withContext(Dispatchers.IO) {
                        val database = openLedger()
                        try {
                            val book = database.dao().snapshot()
                            if (book.prefs.reminders && book.dueSoon(today) > 0) book.prefs.appearance() else null
                        } finally { database.close() }
                    }
                    if (appearance != null && (Build.VERSION.SDK_INT < 33 ||
                            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) {
                        val open = PendingIntent.getActivity(this@ReminderJob,0,
                            Intent(this@ReminderJob,MainActivity::class.java).setAction(OPEN_PLANS),
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
                        val notification = Notification.Builder(this@ReminderJob,CHANNEL)
                            .setColor(appearance.palette(night).accent.toArgb())
                            .setSmallIcon(R.drawable.ic_calendar_days).setContentTitle("Upcoming payments")
                            .setContentText("Review your card bills and renewals in Cointrack.")
                            .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build()
                        getSystemService(NotificationManager::class.java)?.notify(JOB,notification)
                        notified.edit { putString("last",today.toString()) }
                    }
                }
                false
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { true }
            jobFinished(params,retry)
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        task?.cancel()
        return true
    }
}

@Composable fun ReminderOption(m: JournalModel) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) m.settings(m.prefs.copy(reminders=true))
        else m.tell("Notifications are off. Upcoming payments stay here.")
    }
    Option(R.drawable.ic_calendar_days,"Payment reminders","Check for bills and renewals due within 3 days",m.prefs.reminders) {
        if (m.prefs.reminders) m.settings(m.prefs.copy(reminders=false))
        else if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else m.settings(m.prefs.copy(reminders=true))
    }
}
