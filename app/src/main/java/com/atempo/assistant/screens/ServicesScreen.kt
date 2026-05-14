package com.atempo.assistant.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class ServiceItem(
    var id: String,
    var name: String,
    var price: Int,
    var durationMin: Int,
    var active: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicesScreen() {
    val ctx = LocalContext.current
    val client = remember { AtempoClient.get(ctx) }
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }

    var services by remember { mutableStateOf<List<ServiceItem>>(emptyList()) }
    var faq by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showAddFaq by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        client.getConfig { j ->
            if (j != null) {
                val arr = j.optJSONArray("services") ?: JSONArray()
                services = (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    ServiceItem(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        price = o.optInt("price"),
                        durationMin = o.optInt("duration_min"),
                        active = o.optBoolean("active", true),
                    )
                }
                val fa = j.optJSONArray("faq") ?: JSONArray()
                faq = (0 until fa.length()).map {
                    val o = fa.getJSONObject(it)
                    o.optString("trigger") to o.optString("answer")
                }
                loaded = true
            }
        }
    }

    fun saveAll() {
        val sArr = JSONArray()
        services.forEach {
            sArr.put(JSONObject().apply {
                put("id", it.id); put("name", it.name)
                put("price", it.price); put("duration_min", it.durationMin)
                put("active", it.active)
            })
        }
        val fArr = JSONArray()
        faq.forEach { (q, a) ->
            fArr.put(JSONObject().apply { put("trigger", q); put("answer", a) })
        }
        val cfg = JSONObject().apply { put("services", sArr); put("faq", fArr) }
        client.putConfig(cfg) { ok ->
            scope.launch { snack.showSnackbar(if (ok) "Guardado." else "Erro.") }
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
                Text("CATÁLOGO", style = Type.Label, color = Palette.TextMed)
                Spacer(Modifier.height(20.dp))
                Text("O que oferece.", style = Type.Display, color = Palette.TextHi)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Serviços, preços, duração. A IA usa esta lista para informar e marcar.",
                    style = Type.Body, color = Palette.TextMed,
                )
                Spacer(Modifier.height(48.dp))
                Eyebrow("SERVIÇOS · ${services.size}")
            }
            itemsIndexed(services) { i, svc ->
                ServiceRow(
                    svc = svc,
                    onChange = { updated ->
                        services = services.map { if (it.id == svc.id) updated else it }
                    },
                    onDelete = { services = services.filter { it.id != svc.id } },
                )
                if (i < services.size - 1) Hairline()
            }
            item {
                Spacer(Modifier.height(20.dp))
                ButtonGhost("+ Adicionar serviço") { showAddDialog = true }

                Spacer(Modifier.height(48.dp))
                Eyebrow("RESPOSTAS DIRECTAS · ${faq.size}")
                Text(
                    "Frases fixas que a IA usa quando reconhece a pergunta.",
                    style = Type.Caption, color = Palette.TextMed,
                )
                Spacer(Modifier.height(16.dp))
            }
            itemsIndexed(faq) { i, (q, a) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(q, style = Type.Caption, color = Palette.TextMed)
                        Spacer(Modifier.height(4.dp))
                        Text(a, style = Type.Body, color = Palette.TextHi)
                    }
                    TextButton(onClick = { faq = faq.filter { it.first != q } }) {
                        Text("Remover", style = Type.Small, color = Palette.Alert)
                    }
                }
                if (i < faq.size - 1) Hairline()
            }
            item {
                Spacer(Modifier.height(20.dp))
                ButtonGhost("+ Adicionar resposta") { showAddFaq = true }

                Spacer(Modifier.height(48.dp))
                ButtonPrimary("Guardar", enabled = loaded) { saveAll() }
                Spacer(Modifier.height(100.dp))
            }
        }
    }

    if (showAddDialog) {
        AddServiceDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { svc ->
                services = services + svc
                showAddDialog = false
            }
        )
    }
    if (showAddFaq) {
        AddFaqDialog(
            onDismiss = { showAddFaq = false },
            onAdd = { q, a ->
                faq = faq + (q to a)
                showAddFaq = false
            }
        )
    }
}

@Composable
fun ServiceRow(svc: ServiceItem, onChange: (ServiceItem) -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                svc.name,
                style = Type.Body,
                color = if (svc.active) Palette.TextHi else Palette.TextLow,
            )
            Spacer(Modifier.height(4.dp))
            Row {
                Text(
                    "${svc.price}€",
                    style = Type.Caption,
                    color = if (svc.active) Palette.Accent else Palette.TextLow,
                )
                Text("  ·  ", style = Type.Caption, color = Palette.TextLow)
                Text("${svc.durationMin} min", style = Type.Caption, color = Palette.TextMed)
            }
        }
        Switch(
            checked = svc.active,
            onCheckedChange = { onChange(svc.copy(active = it)) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.Bg,
                checkedTrackColor = Palette.Accent,
                checkedBorderColor = Palette.Accent,
                uncheckedThumbColor = Palette.TextMed,
                uncheckedTrackColor = Color.Transparent,
                uncheckedBorderColor = Palette.HairlineStrong,
            ),
        )
        TextButton(onClick = onDelete) {
            Text("×", color = Palette.TextLow, fontSize = 20.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddServiceDialog(onDismiss: () -> Unit, onAdd: (ServiceItem) -> Unit) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = { Text("Novo serviço", style = Type.Headline, color = Palette.TextHi) },
        text = {
            Column {
                UnderlineField("Designação", name) { name = it }
                UnderlineField("Preço (€)", price) { price = it.filter { c -> c.isDigit() } }
                UnderlineField("Duração (min)", duration) { duration = it.filter { c -> c.isDigit() } }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    onAdd(ServiceItem(
                        id = name.lowercase().replace(" ", "_").take(20),
                        name = name,
                        price = price.toIntOrNull() ?: 0,
                        durationMin = duration.toIntOrNull() ?: 30,
                        active = true,
                    ))
                }
            }) { Text("Adicionar", style = Type.Body, color = Palette.Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", style = Type.Body, color = Palette.TextMed)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFaqDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var a by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = { Text("Nova resposta", style = Type.Headline, color = Palette.TextHi) },
        text = {
            Column {
                UnderlineField("Quando o cliente perguntar…", q) { q = it }
                UnderlineField("…a IA responderá", a, multi = true) { a = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (q.isNotBlank() && a.isNotBlank()) onAdd(q, a)
            }) { Text("Adicionar", style = Type.Body, color = Palette.Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", style = Type.Body, color = Palette.TextMed)
            }
        },
    )
}

