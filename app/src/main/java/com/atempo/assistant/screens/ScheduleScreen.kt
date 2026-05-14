package com.atempo.assistant.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.atempo.assistant.net.AtempoClient
import com.atempo.assistant.ui.Hairline
import com.atempo.assistant.ui.Palette
import com.atempo.assistant.ui.Type
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class DaySchedule(val key: String, val label: String, var open: Boolean, var start: String, var end: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen() {
    val ctx = LocalContext.current
    val client = remember { AtempoClient.get(ctx) }
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }

    val initial = remember {
        listOf(
            DaySchedule("mon", "Segunda", true, "09:00", "20:00"),
            DaySchedule("tue", "Terça",   true, "09:00", "20:00"),
            DaySchedule("wed", "Quarta",  true, "09:00", "20:00"),
            DaySchedule("thu", "Quinta",  true, "09:00", "20:00"),
            DaySchedule("fri", "Sexta",   true, "09:00", "20:00"),
            DaySchedule("sat", "Sábado",  true, "09:00", "18:00"),
            DaySchedule("sun", "Domingo", false, "10:00", "13:00"),
        )
    }
    var days by remember { mutableStateOf(initial) }
    var blacklistText by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        client.getConfig { j ->
            if (j != null) {
                val sched = j.optJSONObject("schedule")
                if (sched != null) {
                    days = days.map { d ->
                        val v = sched.opt(d.key)
                        if (v is JSONArray && v.length() == 2) {
                            d.copy(open = true, start = v.getString(0), end = v.getString(1))
                        } else {
                            d.copy(open = false)
                        }
                    }
                }
                val bl = j.optJSONArray("blacklist") ?: JSONArray()
                blacklistText = (0 until bl.length()).joinToString("\n") { bl.getString(it) }
                loaded = true
            }
        }
    }

    fun save() {
        val sched = JSONObject()
        days.forEach { d ->
            if (d.open) {
                sched.put(d.key, JSONArray().put(d.start).put(d.end))
            } else {
                sched.put(d.key, JSONObject.NULL)
            }
        }
        val bl = JSONArray()
        blacklistText.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { bl.put(it) }
        val cfg = JSONObject().put("schedule", sched).put("blacklist", bl)
        client.putConfig(cfg) { ok ->
            scope.launch { snack.showSnackbar(if (ok) "Guardado." else "Erro.") }
        }
    }

    Scaffold(
        containerColor = Palette.Bg,
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp)
        ) {
            Spacer(Modifier.height(56.dp))
            Text("HORÁRIO", style = Type.Label, color = Palette.TextMed)
            Spacer(Modifier.height(20.dp))
            Text("Quando atende.", style = Type.Display, color = Palette.TextHi)
            Spacer(Modifier.height(12.dp))
            Text(
                "Fora destas horas, a IA não responde — envia apenas a mensagem definida em Marca.",
                style = Type.Body, color = Palette.TextMed,
            )

            Spacer(Modifier.height(48.dp))
            Eyebrow("SEMANA")
            days.forEachIndexed { i, d ->
                DayRow(d) { upd -> days = days.map { if (it.key == d.key) upd else it } }
                if (i < days.size - 1) Hairline()
            }

            Spacer(Modifier.height(48.dp))
            Eyebrow("LISTA NEGRA")
            Text(
                "Nomes ou números que a IA deve ignorar — vendedores, spammers, contactos pessoais.",
                style = Type.Caption, color = Palette.TextMed,
            )
            Spacer(Modifier.height(12.dp))
            UnderlineField("Um por linha", blacklistText, multi = true) { blacklistText = it }

            Spacer(Modifier.height(48.dp))
            ButtonPrimary("Guardar", enabled = loaded) { save() }
            Spacer(Modifier.height(100.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayRow(day: DaySchedule, onChange: (DaySchedule) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(day.label, style = Type.Body, color = Palette.TextHi, modifier = Modifier.weight(1f))

        if (day.open) {
            CompactTime(day.start) { onChange(day.copy(start = it)) }
            Text(" — ", style = Type.Body, color = Palette.TextMed)
            CompactTime(day.end) { onChange(day.copy(end = it)) }
        } else {
            Text("Encerrado", style = Type.Caption, color = Palette.TextLow)
        }

        Spacer(Modifier.width(12.dp))
        Switch(
            checked = day.open,
            onCheckedChange = { onChange(day.copy(open = it)) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.Bg,
                checkedTrackColor = Palette.Accent,
                checkedBorderColor = Palette.Accent,
                uncheckedThumbColor = Palette.TextMed,
                uncheckedTrackColor = Color.Transparent,
                uncheckedBorderColor = Palette.HairlineStrong,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompactTime(value: String, onChange: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        modifier = Modifier.width(70.dp),
        textStyle = Type.Body.copy(color = Palette.TextHi),
        colors = TextFieldDefaults.colors(
            focusedTextColor = Palette.TextHi,
            unfocusedTextColor = Palette.TextHi,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Palette.Accent,
            unfocusedIndicatorColor = Palette.HairlineStrong,
            cursorColor = Palette.Accent,
        ),
    )
}
