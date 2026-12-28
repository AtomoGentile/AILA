package circolareplus.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import circolareplus.ai.AnalysisActivity
import circolareplus.data.AppContainer
import circolareplus.platform.AppForeground
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Servizio in primo piano che tiene vivo il processo mentre l'app analizza circolari (cloud o
 * locali), elabora risposte dell'assistente/ACA o prepara allegati, con notifica di stato e tasto Stop.
 */
class AnalysisForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        acquireWakeLock()
        // Va chiamato subito: Android concede pochi secondi fra startForegroundService e
        // startForeground prima di chiudere l'app.
        startInForeground(AnalysisActivity.state.value)
        scope.launch {
            AnalysisActivity.state.collect { state ->
                if (!state.needsKeepAlive) {
                    releaseWakeLock()
                    ServiceCompat.stopForeground(this@AnalysisForegroundService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    notificationManager().notify(NOTIFICATION_ID, buildNotification(state))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AnalysisActivity.requestStopAll()
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        AnalysisActivity.requestStopAll()
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "aila:background_work").apply {
                setReferenceCounted(false)
                // Tetto di sicurezza: 2 ore max se un servizio rimanesse bloccato.
                acquire(2 * 60 * 60 * 1000L)
            }
        } catch (_: Exception) {
            // Il servizio in primo piano resta comunque attivo.
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
    }

    private fun startInForeground(state: AnalysisActivity.State) {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(state),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        )
    }

    private fun notificationManager(): NotificationManager =
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun buildNotification(state: AnalysisActivity.State): android.app.Notification {
        ensureChannel(this)
        val title = state.displayTitle
        val text = state.displayDetail.ifBlank { "Elaborazione in background…" }
        val stopIntent = PendingIntent.getService(
            this,
            0,
            Intent(this, AnalysisForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openApp = packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
            PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        // L'icona di stato dell'app sta nel modulo :androidApp, non visibile da qui per nome.
        val smallIcon = resources.getIdentifier("ic_stat_aila", "drawable", packageName)
            .takeIf { it != 0 } ?: android.R.drawable.stat_notify_sync
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(smallIcon)
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openApp)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "aila_analysis"
        private const val REPLY_CHANNEL_ID = "aila_notifications"
        private const val NOTIFICATION_ID = 7_301
        private const val REPLY_NOTIFICATION_BASE_ID = 7_400
        private const val ACTION_STOP = "circolareplus.analysis.STOP"

        private val observerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private var observing = false

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Attività in corso", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Mostrata mentre AILA analizza circolari o prepara risposte in background."
                }
            )
        }

        private fun notifyAssistantCompletion(context: Context, event: AnalysisActivity.AssistantCompletion) {
            if (AppForeground.isForeground) return
            if (!AppContainer.settings.isSystemNotificationsEnabled) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                nm.getNotificationChannel(REPLY_CHANNEL_ID) != null
            ) {
                REPLY_CHANNEL_ID
            } else {
                ensureChannel(context)
                CHANNEL_ID
            }
            val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launch ->
                launch.putExtra("notification_category", "assistant")
                PendingIntent.getActivity(
                    context,
                    event.conversationId.hashCode(),
                    launch,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            }
            val smallIcon = context.resources.getIdentifier("ic_stat_aila", "drawable", context.packageName)
                .takeIf { it != 0 } ?: android.R.drawable.stat_notify_chat
            val notification = NotificationCompat.Builder(context, channelId)
                .setContentTitle(event.title)
                .setContentText(event.preview)
                .setStyle(NotificationCompat.BigTextStyle().bigText(event.preview))
                .setSmallIcon(smallIcon)
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build()
            val id = REPLY_NOTIFICATION_BASE_ID + (event.conversationId.hashCode() and 0x0FFF)
            try {
                nm.notify(id, notification)
            } catch (_: SecurityException) {
                // Permesso POST_NOTIFICATIONS negato.
            }
        }

        /**
         * Avvia il servizio quando parte un'attività che deve proseguire in background. Da chiamare
         * una volta in `Application.onCreate`: il servizio si ferma da solo quando tutte le attività
         * terminano.
         */
        fun observe(context: Context) {
            if (observing) return
            observing = true
            val appContext = context.applicationContext
            observerScope.launch {
                AnalysisActivity.state
                    .map { it.needsKeepAlive }
                    .distinctUntilChanged()
                    .collect { needed ->
                        if (!needed) return@collect
                        try {
                            ContextCompat.startForegroundService(
                                appContext,
                                Intent(appContext, AnalysisForegroundService::class.java)
                            )
                        } catch (_: Exception) {
                            // Da Android 12 un servizio in primo piano non si avvia se l'app è già
                            // in background: il lavoro prosegue nello scope di processo finché vivo.
                        }
                    }
            }
            observerScope.launch {
                AnalysisActivity.assistantCompletions.collect { event ->
                    notifyAssistantCompletion(appContext, event)
                }
            }
        }
    }
}
