package id.its.mia.feature.transcript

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
import dagger.hilt.android.qualifiers.ApplicationContext
import id.its.mia.MainActivity
import id.its.mia.R
import javax.inject.Inject
import javax.inject.Singleton

interface GradeNotifier {
    fun ensureChannel()
    fun showGradeChanges(changes: List<GradeChange>)
}

@Singleton
class GradeNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) : GradeNotifier {

    override fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pembaruan Nilai",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Notifikasi saat nilai mata kuliah baru atau berubah di myITS Academics."
            }
            manager.createNotificationChannel(channel)
        }
    }

    override fun showGradeChanges(changes: List<GradeChange>) {
        if (changes.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel()

        val title = if (changes.size == 1) {
            "Nilai baru: ${changes.first().namaMk}"
        } else {
            "${changes.size} nilai mata kuliah diperbarui"
        }

        val body = if (changes.size == 1) {
            val item = changes.first()
            if (item.oldGrade != null) {
                "${item.oldGrade} → ${item.newGrade}"
            } else {
                "Nilai: ${item.newGrade}"
            }
        } else {
            changes.take(3).joinToString(", ") { "${it.namaMk} (${it.newGrade})" }
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ROUTE, ROUTE_TRANSCRIPT)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_REQUEST_CODE,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mia_grade)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_mia_grade)
                    .setContentTitle("Pembaruan nilai")
                    .setContentText("Buka aplikasi untuk melihat detail.")
                    .build(),
            )
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "mia_grade_updates"
        const val EXTRA_OPEN_ROUTE = "id.its.mia.extra.OPEN_ROUTE"
        const val ROUTE_TRANSCRIPT = "transcript"
        private const val NOTIFICATION_ID = 4101
        private const val NOTIFICATION_REQUEST_CODE = 4102
    }
}
