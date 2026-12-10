package com.hasib.guide.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.hasib.guide.HscGuideApp
import com.hasib.guide.MainActivity
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.data.DownloadProgressInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PdfDownloadService : Service() {

    companion object {
        const val ACTION_START = "com.hasib.guide.action.DOWNLOAD_START"
        const val ACTION_CANCEL = "com.hasib.guide.action.DOWNLOAD_CANCEL"
        const val EXTRA_LINK = "extra_link"
        const val EXTRA_TITLE = "extra_title"

        private const val CHANNEL_ID = "hsc_pdf_downloads"
        private const val FOREGROUND_NOTIF_ID = 1001
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private val activeLinks = LinkedHashSet<String>()
    private val notifManager by lazy {
        getSystemService(NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        observeProgress()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pdfManager = (application as HscGuideApp).repository.pdfManager
        when (intent?.action) {
            ACTION_CANCEL -> {
                val link = intent.getStringExtra(EXTRA_LINK)
                if (!link.isNullOrBlank()) {
                    pdfManager.cancelDownload(link)
                    activeLinks.remove(link)
                } else {
                    activeLinks.toList().forEach { pdfManager.cancelDownload(it) }
                    activeLinks.clear()
                }
                if (activeLinks.isEmpty()) stopSelfSafe()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val link = intent.getStringExtra(EXTRA_LINK) ?: return START_NOT_STICKY
                val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.notif_downloading_title)
                activeLinks.add(link)
                startForegroundWithNotification(buildProgressNotification(title, null))

                serviceScope.launch {
                    val result = pdfManager.performDownload(link, title)
                    activeLinks.remove(link)
                    if (!result.cancelled) {
                        postCompletionNotification(result.title, result.success, link.hashCode())
                    }
                    if (activeLinks.isEmpty()) {
                        stopSelfSafe()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun observeProgress() {
        val pdfManager = (application as HscGuideApp).repository.pdfManager
        observerJob = serviceScope.launch {
            pdfManager.progress.collect { map ->
                val current = map.values.lastOrNull() ?: return@collect
                notifManager.notify(
                    FOREGROUND_NOTIF_ID,
                    buildProgressNotification(current.title, current)
                )
            }
        }
    }

    private fun startForegroundWithNotification(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                FOREGROUND_NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(FOREGROUND_NOTIF_ID, notification)
        }
    }

    private fun buildProgressNotification(
        title: String,
        info: DownloadProgressInfo?
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PdfDownloadService::class.java).apply {
                action = ACTION_CANCEL
                if (info != null) putExtra(EXTRA_LINK, info.link)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = when {
            info == null -> getString(R.string.download_saving_subtitle)
            info.totalBytes > 0L -> getString(
                R.string.download_progress_mb,
                BengaliFormatter.formatMb(info.downloadedBytes),
                BengaliFormatter.formatMb(info.totalBytes)
            ) + " • ${BengaliFormatter.digits(info.percent.coerceAtLeast(0))}%"
            else -> getString(
                R.string.download_progress_unknown_mb,
                BengaliFormatter.formatMb(info.downloadedBytes)
            )
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.download_cancel_btn), cancelIntent)

        if (info != null && info.percent >= 0) {
            builder.setProgress(100, info.percent, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun postCompletionNotification(title: String, success: Boolean, idOffset: Int) {
        val openIntent = PendingIntent.getActivity(
            this,
            idOffset,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val statusTitle = getString(
            if (success) R.string.notif_download_complete_title else R.string.notif_download_failed_title
        )
        val statusBody = if (success) {
            "$title • ${getString(R.string.notif_download_complete_body)}"
        } else {
            title
        }
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(if (success) R.drawable.ic_check_circle else R.drawable.ic_cloud_off)
            .setContentTitle(statusTitle)
            .setContentText(statusBody)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        notifManager.notify(2000 + (idOffset and 0x7FFF), notif)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_downloads),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_downloads_desc)
            }
            notifManager.createNotificationChannel(channel)
        }
    }

    private fun stopSelfSafe() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
