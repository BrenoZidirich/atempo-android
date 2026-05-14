package com.atempo.assistant.services

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.atempo.assistant.AtempoApplication
import com.atempo.assistant.MainActivity
import com.atempo.assistant.R
import com.atempo.assistant.net.AtempoClient
import kotlinx.coroutines.*

/**
 * Foreground service "âncora" que mantém o processo da app vivo,
 * pinga o servidor a cada 60s e garante que o Accessibility nunca
 * é morto pelo Android para libertar memória.
 *
 * O utilizador vê uma notificação persistente discreta.
 */
class KeepAliveService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var client: AtempoClient

    override fun onCreate() {
        super.onCreate()
        client = AtempoClient.get(applicationContext)
        startForegroundNotification()
        startHeartbeat()
    }

    private fun startForegroundNotification() {
        val tap = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notif: Notification = NotificationCompat.Builder(this, AtempoApplication.CHANNEL_ID)
            .setContentTitle("ATEMPO ativo")
            .setContentText("A assistir o WhatsApp do salão")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .setContentIntent(tap)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun startHeartbeat() {
        scope.launch {
            while (isActive) {
                runCatching { client.heartbeat() }
                delay(60_000)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIF_ID = 42
    }
}
