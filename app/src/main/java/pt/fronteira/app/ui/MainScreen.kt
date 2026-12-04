package pt.fronteira.app.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import pt.fronteira.app.data.EsimOffer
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
    BackHandler(enabled = vm.screen == MainViewModel.Screen.SETTINGS) { vm.screen = MainViewModel.Screen.HOME }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (vm.screen) {
            MainViewModel.Screen.HOME -> HomeScreen(vm, onToggleMonitoring, actions)
            MainViewModel.Screen.SETTINGS -> SettingsScreen(vm, onToggleMonitoring, actions)
        }
    }
}

@Composable
private fun screenPadding(): PaddingValues {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    return PaddingValues(
        start = 20.dp, end = 20.dp,
        top = insets.calculateTopPadding() + 16.dp,
        bottom = insets.calculateBottomPadding() + 32.dp,
    )
}

@Composable
private fun HomeScreen(vm: MainViewModel, onToggleMonitoring: (Boolean) -> Unit, actions: PermissionActions) {
    val status by vm.status.collectAsStateWithLifecycle()
    val esims by vm.esims.collectAsStateWithLifecycle()
    val risky = vm.enabled && (status?.state == ZoneState.APPROACHING || status?.state == ZoneState.OUTSIDE)

    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Header(vm.enabled) { vm.screen = MainViewModel.Screen.SETTINGS } }
        item { StatusHero(status, vm.enabled, vm.thresholdKm) }
        if (!vm.enabled) {
            item {
                Button(onClick = { onToggleMonitoring(true) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Ligar vigilância")
                }
            }
        }
        if (risky) {
            item {
                OutlinedButton(onClick = actions.openSimSettings, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Trocar SIM de dados")
                }
            }
        }
        if (risky || vm.highlightEsims) {
            item {
                EsimSuggestions(
                    esims = esims,
                    onAdd = { vm.screen = MainViewModel.Screen.SETTINGS },
                    onClose = if (vm.highlightEsims && !risky) ({ vm.highlightEsims = false }) else null,
                )
            }
        }
        if (!vm.perms.allOk) item { PermissionsCard(vm.perms, actions) }
        item { Footer() }
    }
}

@Composable
private fun SettingsScreen(vm: MainViewModel, onToggleMonitoring: (Boolean) -> Unit, actions: PermissionActions) {
    val update by vm.update.collectAsStateWithLifecycle()
    val esims by vm.esims.collectAsStateWithLifecycle()

    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SettingsTopBar { vm.screen = MainViewModel.Screen.HOME } }
        item { MonitoringCard(vm.enabled, onToggleMonitoring) }
        item {
            SimSection(
                sims = vm.sims,
                dataSubId = vm.dataSubId,
                travelSubId = vm.travelSubId,
                hasPhonePermission = vm.perms.phone,
                onSelect = vm::selectTravelSim,
                onForget = vm::forgetSim,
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
        item { EsimSettings(esims, onSave = vm::saveEsim, onDelete = vm::deleteEsim) }
    }
}

@Composable
private fun Header(enabled: Boolean, onOpenSettings: () -> Unit) {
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
        FilledTonalIconButton(onClick = onOpenSettings) {
            Icon(Icons.Filled.Settings, contentDescription = "Definições")
        }
    }
}

@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
        }
        Spacer(Modifier.width(4.dp))
        Text("Definições", style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun MonitoringCard(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val bg = if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    Surface(shape = MaterialTheme.shapes.medium, color = bg, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Column(Modifier.weight(1f)) {
                Text("App ativo", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (enabled) "Vigia a fronteira em segundo plano e arranca sozinho quando o telefone liga."
                    else "Desligado: sem GPS, sem avisos e sem gasto de bateria.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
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
    onForget: (Int) -> Unit,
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
                    SimRow(
                        sim,
                        selected = sim.subId == travelSubId,
                        isData = sim.subId == dataSubId,
                        onForget = { onForget(sim.subId) },
                    ) { onSelect(sim.subId) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Não vê a sua eSIM? Ligue-a uma vez no Gerenciador de chip e volte aqui. " +
                "A partir daí o app lembra-se dela, mesmo quando estiver desligada.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Abrir gestão de SIM (testar atalho)")
        }
    }
}

@Composable
private fun SimRow(sim: SimCard, selected: Boolean, isData: Boolean, onForget: () -> Unit, onClick: () -> Unit) {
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
                if (sim.isEsim) add("eSIM") else if (sim.slot >= 0) add("SIM ${sim.slot + 1}")
                if (sim.carrier.isNotBlank() && !sim.carrier.equals(sim.name, true)) add(sim.carrier)
                if (!sim.active) add("desligado agora")
            }.joinToString(" · ")
            Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!sim.active) {
                TextButton(onClick = onForget, contentPadding = PaddingValues(0.dp)) {
                    Text("Esquecer este chip", style = MaterialTheme.typography.labelMedium)
                }
            }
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

// ---------- eSIMs de viagem ----------

/** Cartão no ecrã principal com as eSIMs guardadas, mostrado quando são precisas. */
@Composable
private fun EsimSuggestions(esims: List<EsimOffer>, onAdd: () -> Unit, onClose: (() -> Unit)?) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionTitle(Icons.Filled.Star, "As suas eSIMs de viagem")
            }
            if (onClose != null) TextButton(onClick = onClose) { Text("Fechar") }
        }
        Spacer(Modifier.height(8.dp))
        if (esims.isEmpty()) {
            Text(
                "Ainda não guardou nenhuma sugestão de eSIM. Guarde nas Definições as que costuma usar, para as ter à mão perto da fronteira.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onAdd) { Text("Adicionar eSIM") }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                esims.forEach { EsimRow(it, onClick = null) }
            }
        }
    }
}

/** Secção no fim das Definições para gerir a lista. */
@Composable
private fun EsimSettings(esims: List<EsimOffer>, onSave: (EsimOffer) -> Unit, onDelete: (String) -> Unit) {
    var editing by remember { mutableStateOf<EsimOffer?>(null) }
    var creating by remember { mutableStateOf(false) }

    SectionCard {
        SectionTitle(
            Icons.Filled.Star, "eSIMs de viagem",
            "Guarde marcas e planos de eSIM para se lembrar deles quando sair da zona de roaming.",
        )
        Spacer(Modifier.height(12.dp))
        if (esims.isEmpty()) {
            Text("Nenhuma eSIM guardada.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                esims.forEach { e -> EsimRow(e, onClick = { editing = e }) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Adicionar eSIM")
        }
    }

    val current = editing
    if (creating || current != null) {
        EsimDialog(
            initial = current,
            onDismiss = { creating = false; editing = null },
            onSave = { offer -> onSave(offer); creating = false; editing = null },
            onDelete = if (current != null) ({ onDelete(current.id); editing = null }) else null,
        )
    }
}

@Composable
private fun EsimRow(e: EsimOffer, onClick: (() -> Unit)?) {
    val uriHandler = LocalUriHandler.current
    var base = Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.small)
        .background(MaterialTheme.colorScheme.surfaceContainer)
    if (onClick != null) base = base.clickable(onClick = onClick)
    Column(base.padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(e.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (e.price.isNotBlank()) Pill(e.price)
            if (onClick != null) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.Edit, contentDescription = "Editar", modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val details = listOf(e.plan, e.coverage).filter { it.isNotBlank() }.joinToString(" · ")
        if (details.isNotBlank()) {
            Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (e.notes.isNotBlank()) {
            Text(e.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        e.url?.let { url ->
            TextButton(
                onClick = { runCatching { uriHandler.openUri(url) } },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            ) { Text("Abrir site ↗", maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
private fun EsimDialog(
    initial: EsimOffer?,
    onDismiss: () -> Unit,
    onSave: (EsimOffer) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var link by remember { mutableStateOf(initial?.link ?: "") }
    var price by remember { mutableStateOf(initial?.price ?: "") }
    var plan by remember { mutableStateOf(initial?.plan ?: "") }
    var coverage by remember { mutableStateOf(initial?.coverage ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nova eSIM" else "Editar eSIM") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EsimField(name, { name = it }, "Nome / marca *", "ex.: Airalo, Holafly")
                EsimField(link, { link = it }, "Link", "ex.: airalo.com/switzerland", KeyboardType.Uri)
                EsimField(price, { price = it }, "Valor", "ex.: 9,50 €")
                EsimField(plan, { plan = it }, "Plano", "ex.: 10 GB · 30 dias")
                EsimField(coverage, { coverage = it }, "Países", "ex.: Suíça, Reino Unido")
                EsimField(notes, { notes = it }, "Notas", "ex.: código de desconto, conta usada", singleLine = false)
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apagar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    val base = initial ?: EsimOffer(name = name.trim())
                    onSave(
                        base.copy(
                            name = name.trim(), link = link.trim(), price = price.trim(),
                            plan = plan.trim(), coverage = coverage.trim(), notes = notes.trim(),
                        ),
                    )
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun EsimField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = if (keyboardType == KeyboardType.Uri) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
