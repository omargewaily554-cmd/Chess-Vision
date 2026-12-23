package com.chessvision

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.chessvision.engine.StockfishEngine
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** User-started foreground service for a bounded training-position analysis. */
class AnalysisService : Service() {
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile private var analysisTask: Future<*>? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                analysisTask?.cancel(true)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val fen = intent.getStringExtra(EXTRA_FEN).orEmpty()
                if (fen.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForeground(NOTIFICATION_ID, buildNotification("جارٍ تحليل وضعية التدريب…", ongoing = true))
                analysisTask?.cancel(true)
                analysisTask = executor.submit {
                    val result = StockfishEngine.analyze(this, fen)
                    if (!Thread.currentThread().isInterrupted) {
                        getSharedPreferences("analysis", Context.MODE_PRIVATE).edit().putString("last_result", result).apply()
                        sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).putExtra(EXTRA_RESULT, result))
                        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        manager.notify(NOTIFICATION_ID, buildNotification("اكتمل التحليل. افتح Chess Vision لعرض النتيجة.", ongoing = false))
                        stopForeground(STOP_FOREGROUND_DETACH)
                        stopSelf(startId)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(message: String, ongoing: Boolean): Notification {
        val openApp = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 2, Intent(this, AnalysisService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("Chess Vision")
            .setContentText(message)
            .setContentIntent(openApp)
            .setOnlyAlertOnce(true)
            .setOngoing(ongoing)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        if (ongoing) builder.addAction(android.R.drawable.ic_media_pause, "إيقاف التحليل", stopIntent)
        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "تحليل Chess Vision", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        analysisTask?.cancel(true)
        executor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.chessvision.action.START_ANALYSIS"
        const val ACTION_STOP = "com.chessvision.action.STOP_ANALYSIS"
        const val ACTION_RESULT = "com.chessvision.action.ANALYSIS_RESULT"
        const val EXTRA_FEN = "extra_fen"
        const val EXTRA_RESULT = "extra_result"
        private const val CHANNEL_ID = "chess_analysis"
        private const val NOTIFICATION_ID = 4102

        fun start(context: Context, fen: String) {
            val intent = Intent(context, AnalysisService::class.java)
                .setAction(ACTION_START).putExtra(EXTRA_FEN, fen)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, AnalysisService::class.java).setAction(ACTION_STOP))
        }
    }
}