package com.atempo.assistant.services

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.atempo.assistant.core.BotState
import com.atempo.assistant.net.AtempoClient

/**
 * Captura mensagens novas via notificações E responde diretamente.
 *
 * Estratégia "Direct Reply": cada notificação do WhatsApp traz uma
 * action "REPLY" com RemoteInput que aceita texto. Usamos isso para
 * responder SEM TER que abrir o WA — funciona com o WA em background.
 *
 * Isto é exatamente o mesmo mecanismo usado pelo WearOS / Auto.
 */
class WhatsAppNotificationListener : NotificationListenerService() {

    companion object {
        private const val TAG = "ATEMPO/Notif"
        // ⚠️ APENAS WhatsApp Business — nunca tocar no WhatsApp pessoal
        private const val WHATSAPP_BUSINESS_PKG = "com.whatsapp.w4b"
    }

    private lateinit var client: AtempoClient
    private val recentTexts = ArrayDeque<String>()  // anti-duplicação

    override fun onCreate() {
        super.onCreate()
        client = AtempoClient.get(applicationContext)
        Log.i(TAG, "🔔 NotificationListener active")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName
        // Só WhatsApp Business — pessoal nunca é tocado
        if (pkg != WHATSAPP_BUSINESS_PKG) return

        // Bot pausado pela dona? Ignora.
        if (!BotState.isEnabled(applicationContext)) {
            Log.d(TAG, "bot paused — ignoring notification")
            return
        }

        val n = sbn.notification
        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return

        // Filtros — lixo do WA
        if (text.matches(Regex("\\d+\\s+mensagens?\\s+novas?", RegexOption.IGNORE_CASE))) return
        if (text.matches(Regex("novas?\\s+mensagens?:?\\s*\\d+", RegexOption.IGNORE_CASE))) return
        if (text.contains("checking for new messages", true)) return
        if (text.contains("a verificar novas mensagens", true)) return

        // 🚫 Auto-loop: ignorar mensagens enviadas pelo PRÓPRIO utilizador
        // (quando o WA mostra "Você: <texto>" na notificação após enviarmos algo)
        val lcTitle = title.lowercase().trim()
        if (lcTitle in setOf("você", "voce", "you", "tu", "eu")) {
            Log.d(TAG, "skipping self message: $text")
            return
        }
        if (text.startsWith("Você:", true) || text.startsWith("You:", true)) {
            Log.d(TAG, "skipping self prefix")
            return
        }

        if (title.contains(":")) {
            Log.d(TAG, "skipping group: $title")
            return
        }

        // Anti-duplicação curta (WhatsApp re-posta a mesma notif várias vezes)
        val key = "$title|$text"
        if (key in recentTexts) {
            Log.d(TAG, "dedup: $text")
            return
        }
        recentTexts.addLast(key)
        while (recentTexts.size > 30) recentTexts.removeFirst()

        Log.i(TAG, "📨 from=$title text=$text")

        // Procurar a action "Responder" no próprio notification
        val replyAction = findReplyAction(n)
        if (replyAction == null) {
            Log.w(TAG, "⚠️ no reply action — preciso de Acessibilidade para responder")
        }

        client.sendIncomingMessage(title, text) { result ->
            if (result.escalate) {
                Log.w(TAG, "🚨 ESCALATE (${result.sentiment}) — $title: $text")
                // TODO: push notification ao dono
            }
            if (result.pending) {
                Log.i(TAG, "⏸ pending approval — não responde")
                return@sendIncomingMessage
            }
            val reply = result.reply
            if (reply.isNullOrBlank()) return@sendIncomingMessage
            if (replyAction != null) {
                directReply(replyAction, reply)
            } else {
                Log.w(TAG, "discarded reply (no action): $reply")
            }
        }
    }

    /** Encontra a action de "Reply" embutida na notificação do WA. */
    private fun findReplyAction(n: Notification): Notification.Action? {
        val actions = n.actions ?: return null
        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            if (remoteInputs.isEmpty()) continue
            // O WhatsApp normalmente nomeia esta action "Reply" / "Responder"
            return action
        }
        return null
    }

    /** Envia o texto usando a action embutida — não abre o WhatsApp. */
    private fun directReply(action: Notification.Action, text: String) {
        try {
            val remoteInput = action.remoteInputs?.firstOrNull() ?: return
            val intent = Intent()
            val bundle = Bundle().apply { putCharSequence(remoteInput.resultKey, text) }
            RemoteInput.addResultsToIntent(arrayOf(remoteInput), intent, bundle)

            // Pequeno delay humano antes de enviar (1–3s)
            val humanDelay = (1000..3000).random().toLong()
            android.os.Handler(mainLooper).postDelayed({
                try {
                    action.actionIntent.send(applicationContext, 0, intent)
                    Log.i(TAG, "✉️ direct-reply sent: $text")
                } catch (t: Throwable) {
                    Log.e(TAG, "direct-reply send failed", t)
                }
            }, humanDelay)
        } catch (t: Throwable) {
            Log.e(TAG, "directReply failed", t)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "✅ connected")
    }
}
