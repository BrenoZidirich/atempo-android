package com.atempo.assistant.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atempo.assistant.net.AtempoClient
import com.atempo.assistant.ui.Hairline
import com.atempo.assistant.ui.Palette
import com.atempo.assistant.ui.Type
import kotlinx.coroutines.delay
import org.json.JSONArray

data class ConversationItem(
    val contact: String,
    val totalMsgs: Int,
    val lastAt: String,
    val lastText: String,
)

data class PendingItem(
    val id: String,
    val contact: String,
    val userText: String,
    val proposedReply: String,
    val sentiment: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen() {
    val ctx = LocalContext.current
    val client = remember { AtempoClient.get(ctx) }
    val snack = remember { SnackbarHostState() }

    var conversations by remember { mutableStateOf<List<ConversationItem>>(emptyList()) }
    var pending by remember { mutableStateOf<List<PendingItem>>(emptyList()) }

    LaunchedEffect(Unit) {
        // Fetch inicial — depois polling lento (10s) para sentir responsive
        // mas sem martelar o servidor
        client.listConversations { arr -> conversations = parseConversations(arr) }
        client.listPending { arr -> pending = parsePending(arr) }
        while (true) {
            delay(10_000)
            client.listConversations { arr -> conversations = parseConversations(arr) }
            client.listPending { arr -> pending = parsePending(arr) }
        }
    }

    Scaffold(
        containerColor = Palette.Bg,
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        LazyColumn(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .padding(horizontal = 28.dp),
        ) {
            item {
                Spacer(Modifier.height(56.dp))
                Text("CAIXA", style = Type.Label, color = Palette.TextMed)
                Spacer(Modifier.height(20.dp))
                Text("Conversas.", style = Type.Display, color = Palette.TextHi)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Tudo o que entra. Aprove, edite ou deixe a IA tratar.",
                    style = Type.Body, color = Palette.TextMed,
                )
                Spacer(Modifier.height(48.dp))
            }

            if (pending.isNotEmpty()) {
                item { Eyebrow("PENDENTES · ${pending.size}") }
                items(pending) { p ->
                    PendingCard(
                        item = p,
                        onApprove = { editedText ->
                            client.approve(p.id, approved = true, editedText = editedText) { ok ->
                                if (ok) pending = pending.filter { it.id != p.id }
                            }
                        },
                        onReject = {
                            client.approve(p.id, approved = false, editedText = null) { ok ->
                                if (ok) pending = pending.filter { it.id != p.id }
                            }
                        },
                    )
                }
                item { Spacer(Modifier.height(40.dp)) }
            }

            item {
                Eyebrow("HISTÓRICO · ${conversations.size}")
            }
            if (conversations.isEmpty()) {
                item {
                    Text(
                        "Sem conversas ainda. As mensagens recebidas no WhatsApp aparecerão aqui.",
                        style = Type.Body, color = Palette.TextMed,
                    )
                }
            }
            itemsIndexed(conversations) { i, c ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(c.contact, style = Type.Body, color = Palette.TextHi)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            c.lastText.take(90),
                            style = Type.Caption,
                            color = Palette.TextMed,
                            maxLines = 2,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${c.totalMsgs}",
                        style = Type.Caption,
                        color = Palette.Accent,
                    )
                }
                if (i < conversations.size - 1) Hairline()
            }
            item { Spacer(Modifier.height(100.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingCard(item: PendingItem, onApprove: (String?) -> Unit, onReject: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var editedText by remember { mutableStateOf(item.proposedReply) }
    val isUrgent = item.sentiment == "urgent"

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isUrgent) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(Palette.Alert, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "URGENTE",
                    style = Type.Label.copy(letterSpacing = 2.sp),
                    color = Palette.Alert,
                )
                Spacer(Modifier.width(12.dp))
            }
            Text(item.contact, style = Type.Body, color = Palette.TextHi)
        }

        Spacer(Modifier.height(14.dp))
        Text(item.userText, style = Type.Body, color = Palette.TextMed)

        Spacer(Modifier.height(20.dp))
        Text("PROPOSTA", style = Type.Label, color = Palette.Accent)
        Spacer(Modifier.height(8.dp))
        if (editing) {
            UnderlineField("", editedText, multi = true) { editedText = it }
        } else {
            Text(item.proposedReply, style = Type.Body, color = Palette.TextHi)
        }

        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ButtonInline("Aprovar", primary = true, modifier = Modifier.weight(1f)) {
                onApprove(if (editing) editedText else null)
            }
            ButtonInline(
                if (editing) "Cancelar" else "Editar",
                modifier = Modifier.weight(1f),
            ) { editing = !editing }
            ButtonInline("Rejeitar", danger = true, modifier = Modifier.weight(1f)) { onReject() }
        }

        Spacer(Modifier.height(8.dp))
        Hairline()
    }
}

@Composable
fun ButtonInline(
    text: String,
    primary: Boolean = false,
    danger: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .background(
                when {
                    primary -> Palette.TextHi
                    else -> Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = Type.Small,
            color = when {
                primary -> Palette.Bg
                danger -> Palette.Alert
                else -> Palette.TextHi
            },
        )
    }
}

private fun parseConversations(arr: JSONArray?): List<ConversationItem> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        ConversationItem(
            contact = o.optString("contact"),
            totalMsgs = o.optInt("total_msgs"),
            lastAt = o.optString("last_at"),
            lastText = o.optString("last_text"),
        )
    }
}

private fun parsePending(arr: JSONArray?): List<PendingItem> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        PendingItem(
            id = o.optString("id"),
            contact = o.optString("contact"),
            userText = o.optString("user_text"),
            proposedReply = o.optString("proposed_reply"),
            sentiment = o.optString("sentiment", "neutral"),
        )
    }
}
