package com.atempo.assistant

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.atempo.assistant.services.KeepAliveService

/**
 * Bootstrap da app ATEMPO.
 * Cria o canal de notificação e arranca o serviço de foreground
 * que mantém a app viva (necessário para Accessibility funcionar 24/7).
 */
class AtempoApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startKeepAlive()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ATEMPO Assistente",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantém o assistente disponível em background"
                setShowBadge(false)
            }
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(channel)
        }
    }

    private fun startKeepAlive() {
        val intent = Intent(this, KeepAliveService::class.java)
        ContextCompat.startForegroundService(this, intent)
    }

    companion object {
        const val CHANNEL_ID = "atempo_main"
    }
}
