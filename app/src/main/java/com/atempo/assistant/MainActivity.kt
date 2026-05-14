package com.atempo.assistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atempo.assistant.core.BotState
import com.atempo.assistant.ota.UpdateManager
import com.atempo.assistant.screens.*
import com.atempo.assistant.services.WhatsAppAccessibilityService
import com.atempo.assistant.ui.AtempoTheme
import com.atempo.assistant.ui.Hairline
import com.atempo.assistant.ui.Palette
import com.atempo.assistant.ui.Type
import kotlinx.coroutines.delay

enum class Tab(val label: String) {
    HOME("Hoje"),
    BRAND("Marca"),
    CATALOG("Catálogo"),
    HOURS("Horário"),
    INBOX("Caixa"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AtempoTheme {
                AtempoApp(
                    onOpenAccessibility = {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onOpenNotificationAccess = {
                        startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
                    }
                )
            }
        }
    }
}

fun isNotificationListenerEnabled(ctx: Context): Boolean {
    val enabled = Settings.Secure.getString(
        ctx.contentResolver, "enabled_notification_listeners"
    ) ?: return false
    return enabled.split(":").any { it.contains(ctx.packageName) }
}

@Composable
fun AtempoApp(
    onOpenAccessibility: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
) {
    var currentTab by remember { mutableStateOf(Tab.HOME) }

    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (currentTab) {
                    Tab.HOME -> HomeScreen(onOpenAccessibility, onOpenNotificationAccess)
                    Tab.BRAND -> PersonalityScreen()
                    Tab.CATALOG -> ServicesScreen()
                    Tab.HOURS -> ScheduleScreen()
                    Tab.INBOX -> ChatsScreen()
                }
            }
            BottomNav(currentTab) { currentTab = it }
        }
    }
}

@Composable
fun BottomNav(current: Tab, onSelect: (Tab) -> Unit) {
    Column {
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .background(Palette.Bg)
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Tab.values().forEach { tab ->
                val selected = current == tab
                Column(
                    Modifier
                        .weight(1f)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        tab.label,
                        style = Type.Small.copy(
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        ),
                        color = if (selected) Palette.TextHi else Palette.TextMed,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .size(width = 18.dp, height = 1.dp)
                            .background(if (selected) Palette.Accent else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    onOpenAccessibility: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
) {
    val ctx = LocalContext.current
    var accessibilityOn by remember { mutableStateOf(WhatsAppAccessibilityService.instance != null) }
    var notificationsOn by remember { mutableStateOf(isNotificationListenerEnabled(ctx)) }
    var botEnabled by remember { mutableStateOf(BotState.isEnabled(ctx)) }
    var msgsToday by remember { mutableStateOf(0) }
    var activeConvos by remember { mutableStateOf(0) }
    var pendingCount by remember { mutableStateOf(0) }
    var newToday by remember { mutableStateOf(0) }

    // OTA — banner aparece quando há nova versão
    val updater = remember { UpdateManager(ctx) }
    var availableUpdate by remember { mutableStateOf<UpdateManager.Manifest?>(null) }
    var updating by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        // Primeiro check imediato, depois a cada 6 horas
        while (true) {
            updater.checkForUpdates { m -> availableUpdate = m }
            delay(6 * 60 * 60 * 1000L)
        }
    }

    LaunchedEffect(Unit) {
        // Estado local refresca rápido — não vai à rede
        while (true) {
            accessibilityOn = WhatsAppAccessibilityService.instance != null
            notificationsOn = isNotificationListenerEnabled(ctx)
            delay(2000)
        }
    }
    LaunchedEffect(Unit) {
        // Briefing (rede) — só de 30 em 30s
        while (true) {
            com.atempo.assistant.net.AtempoClient.get(ctx).getBriefing { j ->
                if (j != null) {
                    msgsToday = j.optInt("msgs_today", 0)
                    activeConvos = j.optInt("active_conversations", 0)
                    pendingCount = j.optInt("pending_approvals", 0)
                    newToday = j.optInt("new_contacts_today", 0)
                }
            }
            delay(30_000)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp)
    ) {
        Spacer(Modifier.height(56.dp))

        // Brand mark — minúsculo, em cima
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ATEMPO", style = Type.Label, color = Palette.TextMed)
            Spacer(Modifier.weight(1f))
            Text(
                "v${com.atempo.assistant.BuildConfig.VERSION_NAME}",
                style = Type.Caption,
                color = Palette.TextLow,
            )
        }

        Spacer(Modifier.height(48.dp))

        Text(today_pt(), style = Type.Body, color = Palette.TextMed)
        Spacer(Modifier.height(8.dp))
        Text("Bom dia.", style = Type.Display, color = Palette.TextHi)

        Spacer(Modifier.height(32.dp))
        BotToggle(
            enabled = botEnabled,
            onToggle = {
                val next = !botEnabled
                botEnabled = next
                BotState.setEnabled(ctx, next)
            },
        )

        // Banner de update — discreto mas visível
        availableUpdate?.let { update ->
            Spacer(Modifier.height(32.dp))
            UpdateBanner(
                manifest = update,
                updating = updating,
                progress = updateProgress,
                onUpdate = {
                    if (!updater.canInstallApks()) {
                        updater.openInstallPermission()
                        return@UpdateBanner
                    }
                    updating = true
                    updater.downloadAndInstall(
                        manifest = update,
                        onProgress = { p -> updateProgress = p },
                        onResult = { ok, err ->
                            updating = false
                            if (!ok) updateProgress = 0
                        },
                    )
                },
                onDismiss = { availableUpdate = null },
            )
        }

        Spacer(Modifier.height(48.dp))

        // Big numerals — cada métrica respira
        BigMetric(msgsToday.toString(), "mensagens hoje")
        Spacer(Modifier.height(32.dp))
        BigMetric(activeConvos.toString(), "conversas activas")
        Spacer(Modifier.height(32.dp))
        BigMetric(
            pendingCount.toString(),
            "a aguardar aprovação",
            alert = pendingCount > 0,
        )

        Spacer(Modifier.height(56.dp))
        Hairline()
        Spacer(Modifier.height(24.dp))

        Text("ESTADO", style = Type.Label, color = Palette.TextMed)
        Spacer(Modifier.height(20.dp))

        StatusLine(
            "Acessibilidade",
            if (accessibilityOn) "Activo" else "Inactivo · toque para configurar",
            accessibilityOn,
            onOpenAccessibility,
        )
        Spacer(Modifier.height(20.dp))
        StatusLine(
            "Notificações",
            if (notificationsOn) "Activo" else "Inactivo · toque para configurar",
            notificationsOn,
            onOpenNotificationAccess,
        )

        Spacer(Modifier.height(64.dp))

        Text(
            "Mantenha esta aplicação aberta em segundo plano.",
            style = Type.Caption,
            color = Palette.TextLow,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
fun BotToggle(enabled: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (enabled) Palette.Surface else Palette.SurfaceHi)
            .clickable(onClick = onToggle)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(
                    if (enabled) Palette.Live else Palette.TextLow,
                    shape = CircleShape,
                )
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (enabled) "ATIVO" else "PAUSADO",
                style = Type.Label.copy(letterSpacing = 2.sp),
                color = if (enabled) Palette.TextHi else Palette.TextMed,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (enabled) "A responder no WhatsApp Business"
                else "Toque para reativar",
                style = Type.Caption,
                color = Palette.TextMed,
            )
        }
        Text(
            if (enabled) "PAUSAR" else "LIGAR",
            style = Type.Label.copy(letterSpacing = 1.6.sp),
            color = if (enabled) Palette.Alert else Palette.Accent,
        )
    }
}

@Composable
fun BigMetric(value: String, label: String, alert: Boolean = false) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            value,
            style = Type.Numeral,
            color = if (alert) Palette.Alert else Palette.TextHi,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            label,
            style = Type.Body,
            color = Palette.TextMed,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

@Composable
fun StatusLine(title: String, sub: String, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .background(
                    if (active) Palette.Live else Palette.Idle,
                    shape = CircleShape,
                )
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.Body, color = Palette.TextHi)
            Text(sub, style = Type.Caption, color = Palette.TextMed)
        }
        Text("→", color = Palette.TextLow, fontSize = 16.sp)
    }
}

@Composable
fun UpdateBanner(
    manifest: UpdateManager.Manifest,
    updating: Boolean,
    progress: Int,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Palette.SurfaceHi)
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(Palette.Accent, androidx.compose.foundation.shape.CircleShape)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "ATUALIZAÇÃO DISPONÍVEL",
                style = Type.Label,
                color = Palette.Accent,
            )
            Spacer(Modifier.weight(1f))
            Text("v${manifest.versionName}", style = Type.Caption, color = Palette.TextMed)
        }
        Spacer(Modifier.height(14.dp))
        Text(manifest.changelog, style = Type.Body, color = Palette.TextHi)

        Spacer(Modifier.height(16.dp))

        if (updating) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Palette.HairlineStrong)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress / 100f)
                        .height(2.dp)
                        .background(Palette.Accent)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("A descarregar… $progress%", style = Type.Caption, color = Palette.TextMed)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .background(Palette.TextHi)
                        .clickable(onClick = onUpdate)
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "INSTALAR",
                        style = Type.Label.copy(letterSpacing = 2.sp),
                        color = Palette.Bg,
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .background(Palette.Surface)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "MAIS TARDE",
                        style = Type.Label.copy(letterSpacing = 2.sp),
                        color = Palette.TextMed,
                    )
                }
            }
        }
    }
}

private fun today_pt(): String {
    val cal = java.util.Calendar.getInstance()
    val days = arrayOf("Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado")
    val months = arrayOf(
        "janeiro", "fevereiro", "março", "abril", "maio", "junho",
        "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    )
    val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
    val month = months[cal.get(java.util.Calendar.MONTH)]
    val weekday = days[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]
    return "$weekday, $day de $month"
}
