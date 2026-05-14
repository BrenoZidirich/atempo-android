package com.atempo.assistant.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalityScreen() {
    val ctx = LocalContext.current
    val client = remember { AtempoClient.get(ctx) }
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }

    var loaded by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var assistantName by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var persona by remember { mutableStateOf("discreta") }
    var tone by remember { mutableStateOf(45f) }
    var emoji by remember { mutableStateOf(20f) }
    var signature by remember { mutableStateOf("") }
    var customInstructions by remember { mutableStateOf("") }
    var afterHours by remember { mutableStateOf("") }
    var upsell by remember { mutableStateOf(true) }
    var approval by remember { mutableStateOf(false) }
    var sentiment by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        client.getConfig { j ->
            if (j != null) {
                name = j.optString("name")
                assistantName = j.optString("assistant_name")
                address = j.optString("address")
                phone = j.optString("phone")
                persona = j.optString("persona_preset", "discreta")
                tone = j.optInt("tone", 45).toFloat()
                emoji = j.optInt("emoji_level", 20).toFloat()
                signature = j.optString("signature")
                customInstructions = j.optString("custom_instructions")
                afterHours = j.optString("after_hours_message")
                upsell = j.optBoolean("upsell_enabled", true)
                approval = j.optBoolean("approval_mode", false)
                sentiment = j.optBoolean("sentiment_alerts", true)
                loaded = true
            }
        }
    }

    fun save() {
        val cfg = JSONObject().apply {
            put("name", name); put("assistant_name", assistantName)
            put("address", address); put("phone", phone)
            put("persona_preset", persona)
            put("tone", tone.toInt()); put("emoji_level", emoji.toInt())
            put("signature", signature); put("custom_instructions", customInstructions)
            put("after_hours_message", afterHours)
            put("upsell_enabled", upsell)
            put("approval_mode", approval)
            put("sentiment_alerts", sentiment)
        }
        client.putConfig(cfg) { ok ->
            scope.launch { snack.showSnackbar(if (ok) "Guardado." else "Erro ao guardar.") }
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
            Text("MARCA", style = Type.Label, color = Palette.TextMed)
            Spacer(Modifier.height(20.dp))
            Text("A voz da casa.", style = Type.Display, color = Palette.TextHi)
            Spacer(Modifier.height(12.dp))
            Text(
                "Defina como o seu assistente conversa com os clientes. Cada detalhe constrói a experiência.",
                style = Type.Body,
                color = Palette.TextMed,
            )

            Spacer(Modifier.height(48.dp))
            Eyebrow("IDENTIDADE")
            UnderlineField("Nome do estabelecimento", name) { name = it }
            UnderlineField("Nome do assistente", assistantName) { assistantName = it }
            UnderlineField("Morada", address) { address = it }
            UnderlineField("Contacto telefónico", phone) { phone = it }

            Spacer(Modifier.height(48.dp))
            Eyebrow("PERSONALIDADE")
            Text(
                "Cada perfil define um carácter. Refine depois com os controlos.",
                style = Type.Caption,
                color = Palette.TextMed,
            )
            Spacer(Modifier.height(20.dp))
            PersonaList(persona) { persona = it }

            Spacer(Modifier.height(40.dp))
            Eyebrow("TOM")
            SliderRow(
                left = "Formal", right = "Descontraído",
                value = tone, onChange = { tone = it },
            )
            Spacer(Modifier.height(28.dp))
            Eyebrow("EMOJIS")
            SliderRow(
                left = "Nenhuns", right = "Frequentes",
                value = emoji, onChange = { emoji = it },
            )

            Spacer(Modifier.height(48.dp))
            Eyebrow("ASSINATURA")
            UnderlineField("Termo opcional no fim das mensagens", signature) { signature = it }

            Spacer(Modifier.height(40.dp))
            Eyebrow("FORA DE HORAS")
            UnderlineField("Resposta automática quando fechado", afterHours, multi = true) { afterHours = it }

            Spacer(Modifier.height(40.dp))
            Eyebrow("INSTRUÇÕES ESPECÍFICAS")
            UnderlineField(
                "Indicações adicionais que a IA deve seguir sempre",
                customInstructions, multi = true,
            ) { customInstructions = it }

            Spacer(Modifier.height(48.dp))
            Eyebrow("COMPORTAMENTO")
            ToggleRow("Sugestão de serviços", "Propõe complementos no momento certo", upsell) { upsell = it }
            Hairline()
            ToggleRow("Modo de aprovação", "Respostas críticas aguardam validação", approval) { approval = it }
            Hairline()
            ToggleRow("Detecção de tom", "Sinaliza clientes em desconforto", sentiment) { sentiment = it }

            Spacer(Modifier.height(56.dp))
            ButtonPrimary("Guardar", enabled = loaded) { save() }
            Spacer(Modifier.height(100.dp))
        }
    }
}

// ─────────────────────────────────────────────────────
//  DESIGN SYSTEM COMPONENTS
// ─────────────────────────────────────────────────────

@Composable
fun Eyebrow(text: String) {
    Text(text, style = Type.Label, color = Palette.TextMed)
    Spacer(Modifier.height(14.dp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnderlineField(
    label: String,
    value: String,
    multi: Boolean = false,
    onChange: (String) -> Unit,
) {
    Column(Modifier.padding(bottom = 18.dp)) {
        Text(label, style = Type.Caption, color = Palette.TextMed)
        Spacer(Modifier.height(6.dp))
        BasicUnderline(value, multi, onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicUnderline(value: String, multi: Boolean, onChange: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = !multi,
        minLines = if (multi) 2 else 1,
        modifier = Modifier.fillMaxWidth(),
        colors = TextFieldDefaults.colors(
            focusedTextColor = Palette.TextHi,
            unfocusedTextColor = Palette.TextHi,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            focusedIndicatorColor = Palette.Accent,
            unfocusedIndicatorColor = Palette.HairlineStrong,
            cursorColor = Palette.Accent,
        ),
        textStyle = Type.Body.copy(color = Palette.TextHi),
    )
}

@Composable
fun SliderRow(left: String, right: String, value: Float, onChange: (Float) -> Unit) {
    Column {
        Slider(
            value = value, onValueChange = onChange, valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = Palette.Accent,
                activeTrackColor = Palette.Accent,
                inactiveTrackColor = Palette.HairlineStrong,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(left, style = Type.Caption, color = Palette.TextLow)
            Text(right, style = Type.Caption, color = Palette.TextLow)
        }
    }
}

@Composable
fun PersonaList(current: String, onPick: (String) -> Unit) {
    val opts = listOf(
        Triple("discreta", "Discreta", "Calma, confiante, mínima. Concierge."),
        Triple("proxima", "Próxima", "Profissional e amável. Sem familiaridades."),
        Triple("vivaz", "Vivaz", "Carácter e graça. Para casas jovens."),
        Triple("classica", "Clássica", "Formal à portuguesa. Sem emojis."),
    )
    Column {
        opts.forEachIndexed { i, (id, label, desc) ->
            val sel = current == id
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onPick(id) }
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(
                            if (sel) Palette.Accent else Color.Transparent,
                            shape = CircleShape,
                        )
                        .then(
                            if (!sel) Modifier.background(Palette.HairlineStrong, CircleShape)
                            else Modifier
                        )
                )
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        label,
                        style = Type.Body,
                        color = if (sel) Palette.TextHi else Palette.TextMed,
                    )
                    Text(desc, style = Type.Caption, color = Palette.TextLow)
                }
            }
            if (i < opts.size - 1) Hairline()
        }
    }
}

@Composable
fun ToggleRow(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.Body, color = Palette.TextHi)
            Text(sub, style = Type.Caption, color = Palette.TextMed)
        }
        Switch(
            checked = value, onCheckedChange = onChange,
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

@Composable
fun ButtonPrimary(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(if (enabled) Palette.TextHi else Palette.HairlineStrong)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            style = Type.Label.copy(letterSpacing = 2.sp),
            color = Palette.Bg,
        )
    }
}

@Composable
fun ButtonGhost(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Type.Body, color = Palette.Accent)
    }
}
