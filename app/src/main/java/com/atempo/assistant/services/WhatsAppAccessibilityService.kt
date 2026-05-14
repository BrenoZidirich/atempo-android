package com.atempo.assistant.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.atempo.assistant.core.BotState
import com.atempo.assistant.core.ConversationBuffer
import com.atempo.assistant.core.MessageDirection
import com.atempo.assistant.net.AtempoClient

/**
 * Núcleo do ATEMPO Android: serviço de acessibilidade que observa o WhatsApp.
 *
 * Responsabilidades:
 *   1. Detetar quando o WhatsApp está aberto numa conversa
 *   2. Extrair texto das mensagens (suas e dos clientes)
 *   3. Enviar mensagens novas para o servidor ATEMPO
 *   4. Quando o servidor devolver resposta IA, escrever no input do WA
 *      e enviar com toque humano-like
 *
 * NÃO usa a Meta API. Tudo passa pela app oficial do WhatsApp,
 * o que torna a deteção como bot praticamente impossível.
 */
class WhatsAppAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "ATEMPO/Accessibility"
        // ⚠️ APENAS WhatsApp Business — nunca tocar no WhatsApp pessoal
        private const val WHATSAPP_BUSINESS_PKG = "com.whatsapp.w4b"

        // ids do WA Business (prefixo .w4b). Para resiliência face a versões
        // antigas que ainda usam o namespace "com.whatsapp", procuramos os dois.
        private val ID_CONVERSATION_TITLE = listOf(
            "com.whatsapp.w4b:id/conversation_contact_name",
            "com.whatsapp:id/conversation_contact_name",
        )
        private val ID_INPUT_FIELD = listOf(
            "com.whatsapp.w4b:id/entry",
            "com.whatsapp:id/entry",
        )
        private val ID_SEND_BUTTON = listOf(
            "com.whatsapp.w4b:id/send",
            "com.whatsapp:id/send",
        )

        @Volatile var instance: WhatsAppAccessibilityService? = null
    }

    private lateinit var client: AtempoClient
    private val buffer = ConversationBuffer()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        client = AtempoClient.get(applicationContext)

        // Configuração programática (complementa o XML)
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                    AccessibilityEvent.TYPE_VIEW_SCROLLED or
                    AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            packageNames = arrayOf(WHATSAPP_BUSINESS_PKG)
            notificationTimeout = 100
            flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                    AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        Log.i(TAG, "✅ ATEMPO connected — observing WhatsApp")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        // Defesa em profundidade — só Business
        if (pkg != WHATSAPP_BUSINESS_PKG) return

        // Bot pausado pela dona? Não faz nada.
        if (!BotState.isEnabled(applicationContext)) return

        val root = rootInActiveWindow ?: return

        try {
            scanConversation(root)
        } catch (t: Throwable) {
            Log.e(TAG, "scan failed", t)
        }
    }

    /**
     * Percorre a árvore visível à procura de:
     *   - nome do contacto (topo da conversa)
     *   - mensagens (esquerda = cliente, direita = nós)
     */
    private fun scanConversation(root: AccessibilityNodeInfo) {
        val contactName = findFirstByAnyId(root, ID_CONVERSATION_TITLE)
            ?.text?.toString()
            ?: return  // não estamos numa conversa

        val messages = mutableListOf<Pair<MessageDirection, String>>()
        collectMessages(root, messages)
        if (messages.isEmpty()) return

        val newOnes = buffer.findNew(contactName, messages)
        for ((dir, text) in newOnes) {
            Log.i(TAG, "[${dir.name}] $contactName → $text")
            if (dir == MessageDirection.INCOMING) {
                client.sendIncomingMessage(contactName, text) { result ->
                    val reply = result.reply
                    if (!result.pending && !reply.isNullOrBlank()) {
                        replyInCurrentConversation(reply)
                    }
                }
            }
        }
    }

    private fun collectMessages(
        node: AccessibilityNodeInfo,
        out: MutableList<Pair<MessageDirection, String>>
    ) {
        if (node.viewIdResourceName?.endsWith("message_text") == true) {
            val text = node.text?.toString() ?: return
            // Heurística: se o pai-bubble está à direita do ecrã → enviada por nós
            val dir = if (isRightAligned(node)) MessageDirection.OUTGOING
                      else MessageDirection.INCOMING
            out.add(dir to text)
            return
        }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collectMessages(it, out) }
        }
    }

    private fun isRightAligned(node: AccessibilityNodeInfo): Boolean {
        val rect = android.graphics.Rect()
        node.getBoundsInScreen(rect)
        val screenWidth = resources.displayMetrics.widthPixels
        return rect.centerX() > screenWidth / 2
    }

    private fun findFirstByViewId(
        root: AccessibilityNodeInfo,
        id: String
    ): AccessibilityNodeInfo? {
        return root.findAccessibilityNodeInfosByViewId(id).firstOrNull()
    }

    /** Tenta vários IDs (Business primeiro, fallback antigo). */
    private fun findFirstByAnyId(
        root: AccessibilityNodeInfo,
        ids: List<String>
    ): AccessibilityNodeInfo? {
        for (id in ids) {
            findFirstByViewId(root, id)?.let { return it }
        }
        return null
    }

    /**
     * Escreve no campo de input do WA e toca em "Enviar".
     * Adiciona delay aleatório para parecer humano.
     */
    fun replyInCurrentConversation(text: String) {
        // Última linha de defesa — se a dona desligou o bot enquanto havia
        // resposta a caminho, não envia.
        if (!BotState.isEnabled(applicationContext)) return

        val root = rootInActiveWindow ?: return
        val input = findFirstByAnyId(root, ID_INPUT_FIELD) ?: return

        // delay humano: 0.8–2.5s antes de começar a escrever
        val typingDelay = (800..2500).random().toLong()
        android.os.Handler(mainLooper).postDelayed({
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    text
                )
            }
            input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

            // delay de "leitura final" antes de tocar Enviar (300–900ms)
            android.os.Handler(mainLooper).postDelayed({
                val send = findFirstByAnyId(rootInActiveWindow ?: return@postDelayed,
                                             ID_SEND_BUTTON)
                send?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Log.i(TAG, "✉️ replied: $text")
            }, (300..900).random().toLong())
        }, typingDelay)
    }

    override fun onInterrupt() {
        Log.w(TAG, "Service interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        Log.i(TAG, "Service destroyed")
    }
}
