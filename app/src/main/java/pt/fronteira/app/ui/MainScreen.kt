package pt.fronteira.app.ui

import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.fronteira.app.BuildConfig
import pt.fronteira.app.geo.Zone
import pt.fronteira.app.monitor.MonitorStatus
import pt.fronteira.app.monitor.Notifications
import pt.fronteira.app.monitor.Reason
import pt.fronteira.app.monitor.ZoneState
import pt.fronteira.app.telephony.SimCard
import pt.fronteira.app.ui.theme.stateColors
import pt.fronteira.app.update.Updater
import kotlin.math.roundToInt

@Composable
fun MainScreen(vm: MainViewModel, onToggleMonitoring: (Boolean) -> Unit, actions: PermissionActions) {
    val status by vm.status.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val insets = WindowInsets.safeDrawing.asPaddingValues()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 20.dp, end = 20.dp,
                top = insets.calculateTopPadding() + 16.dp,
                bottom = insets.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { Header(vm.enabled, onToggleMonitoring) }
            item { StatusHero(status, vm.enabled, vm.thresholdKm) }
            if (!vm.perms.allOk) item { PermissionsCard(vm.perms, actions) }
            item {
                SimSection(
                    sims = vm.sims,
                    dataSubId = vm.dataSubId,
                    travelSubId = vm.travelSubId,
                    hasPhonePermission = vm.perms.phone,
                    onSelect = vm::selectTravelSim,
                    onOpenSettings = actions.openSimSettings,
                    onRequestPermission = actions.requestBase,
                )
            }
            item { DistanceCard(vm.thresholdKm, vm::changeThreshold, vm::saveThreshold) }
            item {
                UpdateCard(
                    state = update,
                    autoUpdate = vm.autoUpdate,
                    canInstall = vm.perms.installUpdates,
                    onCheck = vm::checkUpdates,
                    onInstall = vm::installUpdate,
                    onAutoUpdate = vm::changeAutoUpdate,
                    onAllowInstall = actions.requestInstall,
                )
            }
            item { Footer() }
        }
    }
}

@Composable
private fun Header(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Fronteira", style = MaterialTheme.typography.headlineMedium)
            Text(
                if (enabled) "A vigiar em segundo plano" else "Vigilância desligada",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun StatusHero(status: MonitorStatus?, enabled: Boolean, thresholdKm: Float) {
    val colors = stateColors(status?.state, enabled)
    val container by animateColorAsState(colors.container, tween(400), label = "container")
    val accent by animateColorAsState(colors.accent, tween(400), label = "accent")

    Surface(shape = MaterialTheme.shapes.large, color = container, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(accent))
                Spacer(Modifier.width(8.dp))
                Text(colors.label, style = MaterialTheme.typography.labelLarge, color = accent)
            }
            Spacer(Modifier.height(14.dp))

            val place = status?.countryName?.let { "${Zone.flag(status?.countryCode)}  $it" }
            when {
                status == null || (!status.hasLocation && status.state == ZoneState.UNKNOWN) -> {
                    Text("—", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (enabled) "À espera da primeira localização…" else "Ligue a vigilância para começar",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                status.reason == Reason.MARITIME -> {
                    Text("🚢  Rede marítima", style = MaterialTheme.typography.headlineMedium)
                    Text("Tarifas muito altas — desligue os dados.", style = MaterialTheme.typography.bodyLarge)
                }
                status.reason == Reason.FOREIGN_NETWORK -> {
                    Text(
                        "${Zone.flag(status.networkIso)}  ${Zone.countryName(status.networkIso)}",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text("Ligado a uma rede de fora da zona", style = MaterialTheme.typography.bodyLarge)
                }
                status.distanceKm != null && status.distanceKm <= 0.0 -> {
                    Text(place ?: "", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (status.reason == Reason.GEO_INSIDE_ZONE_NET) "Ainda ligado a uma rede da UE"
                        else "Está fora da zona de roaming",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                status.distanceKm != null -> {
                    Text(Notifications.km(status.distanceKm), style = MaterialTheme.typography.displayMedium)
                    Text("até ${place ?: "fronteira"}", style = MaterialTheme.typography.bodyLarge)
                }
                else -> {
                    Text("Sem GPS", style = MaterialTheme.typography.headlineMedium)
                    Text("A usar só a rede móvel para detetar o país", style = MaterialTheme.typography.bodyLarge)
                }
            }

            if (status != null) {
                Spacer(Modifier.height(16.dp))
                val net = if (status.networkIso.isNotBlank())
                    "${status.operatorName.ifBlank { "Rede" }} ${Zone.flag(status.networkIso)}" else "Sem rede"
                val ago = DateUtils.getRelativeTimeSpanString(
                    status.updatedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                )
                Text(
                    "$net · aviso a ${thresholdKm.roundToInt()} km · $ago",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String, subtitle: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
    if (subtitle != null) {
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PermissionsCard(p: PermState, actions: PermissionActions) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Configuração inicial", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Só uma vez: depois o app arranca sozinho quando o telefone liga.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Spacer(Modifier.height(8.dp))
            PermRow("Localização, telefone e notificações", p.essentialsOk, actions.requestBase)
            PermRow("Localização \"Permitir sempre\"", p.background, actions.requestBackground)
            PermRow("Bateria sem restrições", p.battery, actions.requestBattery)
        }
    }
}

@Composable
private fun PermRow(label: String, ok: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        if (ok) {
            Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF138A5E), modifier = Modifier.size(18.dp))
        } else {
            Box(Modifier.size(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)))
        }
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onTertiaryContainer)
        if (!ok) TextButton(onClick = onClick) { Text("Permitir") }
    }
}

@Composable
private fun SimSection(
    sims: List<SimCard>,
    dataSubId: Int,
    travelSubId: Int,
    hasPhonePermission: Boolean,
    onSelect: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onRequestPermission: () -> Unit,
) {
    SectionCard {
        SectionTitle(Icons.Filled.Settings, "SIM para usar fora da zona",
            "Quando se aproximar da fronteira, o aviso sugere mudar os dados para este SIM.")
        Spacer(Modifier.height(12.dp))
        when {
            !hasPhonePermission -> {
                Text("Dê a permissão de telefone para ver os seus SIM.", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onRequestPermission) { Text("Dar permissão") }
            }
            sims.isEmpty() -> Text("Nenhum SIM ativo encontrado.", style = MaterialTheme.typography.bodyMedium)
            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sims.forEach { sim ->
                    SimRow(sim, selected = sim.subId == travelSubId, isData = sim.subId == dataSubId) { onSelect(sim.subId) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Abrir gestão de SIM (testar atalho)")
        }
    }
}

@Composable
private fun SimRow(sim: SimCard, selected: Boolean, isData: Boolean, onClick: () -> Unit) {
    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .border(1.dp, border, MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(sim.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val extra = buildList {
                add("SIM ${sim.slot + 1}")
                if (sim.carrier.isNotBlank() && !sim.carrier.equals(sim.name, true)) add(sim.carrier)
                if (sim.isEsim) add("eSIM")
            }.joinToString(" · ")
            Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (isData) Pill("Dados agora")
        Spacer(Modifier.width(6.dp))
    }
}

@Composable
private fun Pill(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun DistanceCard(km: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionTitle(Icons.Filled.LocationOn, "Distância do aviso")
            }
            Text("${km.roundToInt()} km", style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = km,
            onValueChange = { onChange(it.roundToInt().toFloat()) },
            onValueChangeFinished = onDone,
            valueRange = 1f..20f,
            steps = 18,
        )
        Text(
            "Perto de rios e montanhas o telefone pode apanhar antenas do país vizinho antes da fronteira — 5 km é um bom equilíbrio.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpdateCard(
    state: Updater.State,
    autoUpdate: Boolean,
    canInstall: Boolean,
    onCheck: () -> Unit,
    onInstall: (Updater.Release) -> Unit,
    onAutoUpdate: (Boolean) -> Unit,
    onAllowInstall: () -> Unit,
) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionTitle(Icons.Filled.Refresh, "Atualizações")
                Spacer(Modifier.height(2.dp))
                Text("Versão ${BuildConfig.VERSION_NAME} · GitHub",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onCheck, enabled = state !is Updater.State.Checking && state !is Updater.State.Downloading) {
                Text("Verificar")
            }
        }
        Spacer(Modifier.height(8.dp))
        when (state) {
            Updater.State.Idle -> Unit
            Updater.State.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
            is Updater.State.UpToDate -> InfoLine("Está na versão mais recente.")
            is Updater.State.Available -> {
                InfoLine("Nova versão ${state.release.version} disponível.")
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { if (canInstall) onInstall(state.release) else onAllowInstall() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(),
                ) { Text(if (canInstall) "Atualizar agora" else "Permitir instalar atualizações") }
            }
            is Updater.State.Downloading -> {
                InfoLine("A descarregar ${state.release.version}… ${(state.progress * 100).roundToInt()}%")
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
            }
            Updater.State.Installing -> InfoLine("A instalar…")
            Updater.State.WaitingUser -> InfoLine("Confirme a instalação no ecrã do Android.")
            is Updater.State.Error -> InfoLine(state.message, error = true)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Atualizar sozinho em segundo plano", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = autoUpdate, onCheckedChange = onAutoUpdate)
        }
        if (!canInstall) {
            TextButton(onClick = onAllowInstall) { Text("Permitir que o app instale as suas atualizações") }
        }
    }
}

@Composable
private fun InfoLine(text: String, error: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (error) Icons.Filled.Warning else Icons.Filled.Info, null,
            tint = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Footer() {
    Text(
        "Zona sem roaming: UE + Islândia, Noruega e Liechtenstein. Fronteiras: Natural Earth. " +
            "O Android não permite que apps troquem o SIM de dados sozinhas — o aviso abre o ecrã certo para o fazer num toque.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}
