package com.atempo.assistant.core

/**
 * Mantém um histórico das últimas mensagens vistas por conversa,
 * para o Accessibility só reportar mensagens NOVAS (evita duplicados
 * quando o WA re-renderiza o ecrã 10× por segundo).
 */
enum class MessageDirection { INCOMING, OUTGOING }

class ConversationBuffer(private val maxPerConvo: Int = 60) {

    private val seen = mutableMapOf<String, ArrayDeque<String>>()

    @Synchronized
    fun findNew(
        contact: String,
        currentMessages: List<Pair<MessageDirection, String>>
    ): List<Pair<MessageDirection, String>> {
        val history = seen.getOrPut(contact) { ArrayDeque() }
        val novel = mutableListOf<Pair<MessageDirection, String>>()
        for ((dir, txt) in currentMessages) {
            val key = "${dir.name}|$txt"
            if (key in history) continue
            history.addLast(key)
            while (history.size > maxPerConvo) history.removeFirst()
            novel.add(dir to txt)
        }
        return novel
    }

    @Synchronized
    fun clear(contact: String? = null) {
        if (contact == null) seen.clear() else seen.remove(contact)
    }
}
