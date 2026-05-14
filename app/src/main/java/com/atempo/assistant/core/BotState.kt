package com.atempo.assistant.core

import android.content.Context
import android.content.SharedPreferences

/**
 * Estado global do bot: ligado / desligado.
 *
 * Persistido em SharedPreferences para sobreviver a reboots e
 * partilhado entre AccessibilityService, NotificationListener e UI.
 *
 * Default: ligado (true) — o bot responde a menos que a dona o pause.
 */
object BotState {
    private const val PREFS = "atempo"
    private const val KEY_ENABLED = "bot_enabled"

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Está o bot autorizado a responder agora? */
    fun isEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_ENABLED, true)

    fun setEnabled(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, value).apply()
    }
}
