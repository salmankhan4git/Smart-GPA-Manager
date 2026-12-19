package com.salman.gpamanager.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.salman.gpamanager.MainActivity
import com.salman.gpamanager.R
import com.salman.gpamanager.domain.model.SemesterRecord
import java.util.concurrent.TimeUnit

class ExamReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: return Result.failure()
        val message = inputData.getString(KEY_MESSAGE) ?: return Result.failure()
        val notificationId = inputData.getInt(KEY_NOTIFICATION_ID, 1001)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        ensureChannel(applicationContext)
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "smart_gpa_reminders"
        const val KEY_TITLE = "title"
        const val KEY_MESSAGE = "message"
        const val KEY_NOTIFICATION_ID = "notification_id"

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Academic & Exam Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Optional notifications for midterm exams, final exams, and GPA goals."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}

object AcademicReminderScheduler {
    fun scheduleSemesterReminders(
        context: Context,
        semester: SemesterRecord,
        enabled: Boolean
    ) {
        val workManager = WorkManager.getInstance(context)
        val midTag = "exam_mid_${semester.userId}_${semester.id}"
        val finalTag = "exam_final_${semester.userId}_${semester.id}"

        if (!enabled) {
            workManager.cancelUniqueWork(midTag)
            workManager.cancelUniqueWork(finalTag)
            return
        }

        scheduleSingleExam(
            workManager = workManager,
            uniqueName = midTag,
            examMillis = semester.midtermDateMillis,
            title = "${semester.name} Midterm Exam Reminder",
            message = "Your ${semester.name} midterm exams are coming up soon. Review your sessional progress in Smart GPA Manager.",
            notificationId = ("mid_${semester.id}").hashCode()
        )
        scheduleSingleExam(
            workManager = workManager,
            uniqueName = finalTag,
            examMillis = semester.finalDateMillis,
            title = "${semester.name} Final Exam Reminder",
            message = "Your ${semester.name} final exams are approaching. Check your target GPA goals!",
            notificationId = ("final_${semester.id}").hashCode()
        )
    }

    fun sendGoalMilestoneNotification(
        context: Context,
        title: String,
        message: String
    ) {
        val request = OneTimeWorkRequestBuilder<ExamReminderWorker>()
            .setInputData(
                Data.Builder()
                    .putString(ExamReminderWorker.KEY_TITLE, title)
                    .putString(ExamReminderWorker.KEY_MESSAGE, message)
                    .putInt(ExamReminderWorker.KEY_NOTIFICATION_ID, 7701)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    private fun scheduleSingleExam(
        workManager: WorkManager,
        uniqueName: String,
        examMillis: Long?,
        title: String,
        message: String,
        notificationId: Int
    ) {
        if (examMillis == null) {
            workManager.cancelUniqueWork(uniqueName)
            return
        }
        val reminderAt = examMillis - TimeUnit.DAYS.toMillis(1)
        val now = System.currentTimeMillis()
        val delayMillis = when {
            reminderAt > now -> reminderAt - now
            examMillis > now -> 1_000L
            else -> {
                workManager.cancelUniqueWork(uniqueName)
                return
            }
        }
        val request = OneTimeWorkRequestBuilder<ExamReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(
                Data.Builder()
                    .putString(ExamReminderWorker.KEY_TITLE, title)
                    .putString(ExamReminderWorker.KEY_MESSAGE, message)
                    .putInt(ExamReminderWorker.KEY_NOTIFICATION_ID, notificationId)
                    .build()
            )
            .build()

        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)
    }
}
