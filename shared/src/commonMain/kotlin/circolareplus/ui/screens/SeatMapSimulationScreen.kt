package circolareplus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import circolareplus.algorithms.*
import circolareplus.design.*
import circolareplus.domain.model.RepresentativeRating
import circolareplus.domain.model.SocialPreferenceScore
import circolareplus.domain.model.StudentProfile
import circolareplus.domain.model.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Snapshot in memoria di tutti gli input reali necessari per una simulazione isolata.
 */
data class SeatMapSimulationSnapshot(
    val students: List<User>,
    val profiles: Map<String, StudentProfile>,
    val ratings: Map<String, RepresentativeRating>,
    val socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>,
    val disciplinePairs: Set<Pair<String, String>>,
    val history: List<SeatMapHistoryRecord>,
    val rowResets: List<SeatRowRotationReset>,
    val rotation: SeatMapRotationPolicy,
    val weights: OptimizerWeights,
    val currentAssignments: List<DeskAssignment>
)

private val MONTH_PRESETS = listOf(3, 6, 12)
private val SIMULATION_SEAT_OPTIONS = listOf(SeatMapOptimizer.SEATS_PER_DESK_PAIR, SeatMapOptimizer.SEATS_PER_DESK_TRIO)

@Composable
fun SeatMapSimulationScreen(
    loadSnapshot: suspend () -> SeatMapSimulationSnapshot,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<SeatMapSimulationSnapshot?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var loadingSnapshot by remember { mutableStateOf(true) }

    var monthCount by remember { mutableStateOf(3) }
    var monthConfigs by remember { mutableStateOf<List<SimulationMonthConfig>>(emptyList()) }
    var perMonthMode by remember { mutableStateOf(false) }
    var selectedConfigMonth by remember { mutableStateOf(1) }

    var simulationJob by remember { mutableStateOf<Job?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var completedMonths by remember { mutableStateOf(0) }
    var currentMonthSearches by remember { mutableStateOf(0) }
    var totalMonthSearches by remember { mutableStateOf(SeatMapSimulator.DEFAULT_SEARCHES_PER_MONTH) }
    var result by remember { mutableStateOf<SimulationResult?>(null) }
    var cancelledNotice by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        loadingSnapshot = true
        loadError = null
        try {
            val loaded = loadSnapshot()
            snapshot = loaded
            val (defaultRows, defaultSeats) = SeatMapSimulator.defaultLayoutSpec(
                loaded.currentAssignments,
                loaded.students.size
            )
            monthConfigs = (1..monthCount).map { idx ->
                SimulationMonthConfig(idx, defaultRows, defaultSeats)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadError = e.message ?: "Impossibile caricare i dati della classe per la simulazione."
        } finally {
            loadingSnapshot = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { simulationJob?.cancel() }
    }

    fun updateMonthCount(newCount: Int) {
        val clamped = newCount.coerceIn(SeatMapSimulator.MIN_MONTHS, SeatMapSimulator.MAX_MONTHS)
        monthCount = clamped
        if (selectedConfigMonth > clamped) selectedConfigMonth = clamped
        val snap = snapshot ?: return
        val (defaultRows, defaultSeats) = SeatMapSimulator.defaultLayoutSpec(snap.currentAssignments, snap.students.size)
        val template = monthConfigs.lastOrNull()
        monthConfigs = (1..clamped).map { idx ->
            monthConfigs.getOrNull(idx - 1)?.copy(monthIndex = idx)
                ?: SimulationMonthConfig(
                    monthIndex = idx,
                    rowSeats = template?.rowSeats ?: defaultRows,
                    seatsPerDesk = template?.seatsPerDesk ?: defaultSeats
                )
        }
    }

    fun updateActiveConfig(transform: (SimulationMonthConfig) -> SimulationMonthConfig) {
        if (monthConfigs.isEmpty()) return
        monthConfigs = if (!perMonthMode) {
            val updated = transform(monthConfigs.first())
            monthConfigs.map { it.copy(rowSeats = updated.rowSeats, seatsPerDesk = updated.seatsPerDesk) }
        } else {
            val idx = (selectedConfigMonth - 1).coerceIn(monthConfigs.indices)
            monthConfigs.toMutableList().also { list -> list[idx] = transform(list[idx]) }
        }
    }

    fun startSimulation(seed: Long = Random.nextLong()) {
        val snap = snapshot ?: return
        simulationJob?.cancel()
        cancelledNotice = false
        isRunning = true
        completedMonths = 0
        currentMonthSearches = 0
        totalMonthSearches = SeatMapSimulator.DEFAULT_SEARCHES_PER_MONTH
        result = null
        simulationJob = scope.launch {
            try {
                var lastUiMark = kotlin.time.TimeSource.Monotonic.markNow()
                var lastMonth = -1
                val simResult = withContext(Dispatchers.Default) {
                    SeatMapSimulator.simulate(
                        students = snap.students,
                        profiles = snap.profiles,
                        ratings = snap.ratings,
                        socialPreferences = snap.socialPreferences,
                        initialHistory = snap.history,
                        initialResets = snap.rowResets,
                        rotation = snap.rotation,
                        weights = snap.weights,
                        disciplinePairs = snap.disciplinePairs,
                        monthConfigs = monthConfigs,
                        seed = seed,
                        searchesPerMonth = SeatMapSimulator.DEFAULT_SEARCHES_PER_MONTH,
                        onProgress = { doneMonths, _, monthSearches, monthTotal ->
                            if (doneMonths != lastMonth || monthSearches == 0 || monthSearches == monthTotal ||
                                lastUiMark.elapsedNow().inWholeMilliseconds >= 50L
                            ) {
                                lastMonth = doneMonths
                                lastUiMark = kotlin.time.TimeSource.Monotonic.markNow()
                                withContext(Dispatchers.Main) {
                                    completedMonths = doneMonths
                                    currentMonthSearches = monthSearches
                                    totalMonthSearches = monthTotal
                                }
                            }
                        }
                    )
                }
                result = simResult
            } catch (_: CancellationException) {
                cancelledNotice = true
            } finally {
                isRunning = false
                simulationJob = null
            }
        }
    }

    val studentsMap = remember(snapshot) {
        snapshot?.students?.associateBy { it.id }.orEmpty()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.BackgroundLight)
    ) {
        if (loadingSnapshot) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    circolareplus.design.AilaCircularProgress(color = AppTheme.PrimaryBlue)
                    Text("Caricamento storico e vincoli…", style = MaterialTheme.typography.bodyMedium, color = AppTheme.TextMuted)
                }
            }
            return@Column
        }

        if (loadError != null || snapshot == null) {
            Box(Modifier.fillMaxSize().padding(AppTheme.Space16), contentAlignment = Alignment.Center) {
                AilaCard {
                    Column(Modifier.padding(AppTheme.Space16), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Errore di caricamento", style = MaterialTheme.typography.titleMedium, color = AppTheme.TintRedInk)
                        Text(loadError ?: "Dati non disponibili.", style = MaterialTheme.typography.bodyMedium, color = AppTheme.TextMuted)
                        AilaSecondaryButton(text = "Torna indietro", onClick = onBack, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            return@Column
        }

        val snap = snapshot!!
        val activeIndex = if (!perMonthMode) 0 else (selectedConfigMonth - 1).coerceIn(0, (monthConfigs.size - 1).coerceAtLeast(0))
        val activeConfig = monthConfigs.getOrNull(activeIndex)
        val allValid = monthConfigs.isNotEmpty() && monthConfigs.all { it.rowSeats.sum() >= snap.students.size }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppTheme.Space16,
                end = AppTheme.Space16,
                top = AppTheme.Space12,
                bottom = AppTheme.Space32
            ),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)
        ) {
            // Avviso compatto e arrotondato di modalità isolata
            item(key = "sim_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                        .background(AppTheme.TintAmber)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AppTheme.TintAmberInk)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "MODALITÀ SIMULAZIONE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AppTheme.TintAmberInk
                        )
                        Text(
                            text = "Nessuna modifica viene salvata o pubblicata. Parte da una copia in memoria.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.TintAmberInk.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Card 1: Orizzonte temporale e contesto
            item(key = "sim_horizon_card") {
                AilaCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SimInfoChip("${snap.students.size} studenti")
                            SimInfoChip("${snap.history.size} mappe in storico")
                            if (snap.rowResets.isNotEmpty()) {
                                SimInfoChip("${snap.rowResets.size} reset")
                            }
                        }

                        HorizontalDivider(color = AppTheme.Hairline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Mesi da simulare",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppTheme.TextDark
                                )
                                Text(
                                    text = "Ogni mese condiziona il successivo (1–12)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppTheme.TextMuted
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SimStepperButton(
                                    symbol = "\u2212",
                                    description = "Meno mesi",
                                    enabled = !isRunning && monthCount > SeatMapSimulator.MIN_MONTHS,
                                    onClick = { updateMonthCount(monthCount - 1) }
                                )
                                Text(
                                    text = "$monthCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AppTheme.TextDark,
                                    modifier = Modifier.widthIn(min = 28.dp),
                                    textAlign = TextAlign.Center
                                )
                                SimStepperButton(
                                    symbol = "+",
                                    description = "Più mesi",
                                    enabled = !isRunning && monthCount < SeatMapSimulator.MAX_MONTHS,
                                    onClick = { updateMonthCount(monthCount + 1) }
                                )
                            }
                        }

                        // Scelte rapide per mesi
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MONTH_PRESETS.forEach { preset ->
                                val active = monthCount == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (active) AppTheme.PrimaryBlue else AppTheme.TintSlate)
                                        .clickable(enabled = !isRunning) { updateMonthCount(preset) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$preset mesi",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else AppTheme.TextDark
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: Disposizione aula (uguale per tutti oppure per singolo mese)
            if (activeConfig != null) {
                item(key = "sim_layout_card") {
                    AilaCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Disposizione aula",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AppTheme.TextDark
                            )

                            if (monthCount > 1) {
                                AilaSegmentedTabs(
                                    labels = listOf("Uguale per tutti", "Per singolo mese"),
                                    selectedIndex = if (perMonthMode) 1 else 0,
                                    onSelect = { sel ->
                                        if (!isRunning) {
                                            val newPerMonth = sel == 1
                                            if (!newPerMonth && monthConfigs.isNotEmpty()) {
                                                val base = monthConfigs[activeIndex]
                                                monthConfigs = monthConfigs.map {
                                                    it.copy(rowSeats = base.rowSeats, seatsPerDesk = base.seatsPerDesk)
                                                }
                                            }
                                            perMonthMode = newPerMonth
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            AnimatedVisibility(
                                visible = perMonthMode && monthCount > 1,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        monthConfigs.forEach { cfg ->
                                            val isSelected = cfg.monthIndex == selectedConfigMonth
                                            val invalid = cfg.rowSeats.sum() < snap.students.size
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        when {
                                                            isSelected -> AppTheme.PrimaryBlue
                                                            invalid -> AppTheme.TintRed
                                                            else -> AppTheme.TintSlate
                                                        }
                                                    )
                                                    .clickable(enabled = !isRunning) { selectedConfigMonth = cfg.monthIndex }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                            ) {
                                                Text(
                                                    text = "Mese ${cfg.monthIndex}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = when {
                                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                                        invalid -> AppTheme.TintRedInk
                                                        else -> AppTheme.TextDark
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        AilaTextButton(
                                            onClick = {
                                                monthConfigs = monthConfigs.map {
                                                    it.copy(rowSeats = activeConfig.rowSeats, seatsPerDesk = activeConfig.seatsPerDesk)
                                                }
                                            },
                                            enabled = !isRunning
                                        ) {
                                            Text("Copia Mese ${activeConfig.monthIndex} su tutti")
                                        }
                                    }
                                }
                            }

                            AilaSegmentedTabs(
                                labels = listOf("Coppie (2)", "Trii (3)"),
                                selectedIndex = SIMULATION_SEAT_OPTIONS.indexOf(activeConfig.seatsPerDesk).coerceAtLeast(0),
                                onSelect = { sel ->
                                    if (!isRunning) {
                                        updateActiveConfig { it.copy(seatsPerDesk = SIMULATION_SEAT_OPTIONS[sel]) }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            val totalSeats = activeConfig.rowSeats.sum()
                            val seatsOk = totalSeats >= snap.students.size
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                                    .background(if (seatsOk) AppTheme.TintGreen else AppTheme.TintRed)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (seatsOk) "Capienza sufficiente" else "Posti insufficienti",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (seatsOk) AppTheme.TintGreenInk else AppTheme.TintRedInk
                                )
                                Text(
                                    text = "$totalSeats / ${snap.students.size} posti",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (seatsOk) AppTheme.TintGreenInk else AppTheme.TintRedInk
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeConfig.rowSeats.forEachIndexed { rowIdx, seats ->
                                    val partition = SeatMapOptimizer.partitionRow(seats, activeConfig.seatsPerDesk).joinToString("+")
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = "Fila ${rowIdx + 1}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = AppTheme.TextDark
                                            )
                                            Text(
                                                text = "banchi: $partition",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppTheme.TextMuted
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            SimStepperButton(
                                                symbol = "\u2212",
                                                description = "Meno posti in fila ${rowIdx + 1}",
                                                enabled = !isRunning && seats > 2,
                                                onClick = {
                                                    updateActiveConfig { cfg ->
                                                        cfg.copy(rowSeats = cfg.rowSeats.toMutableList().also {
                                                            it[rowIdx] = (seats - 1).coerceAtLeast(2)
                                                        })
                                                    }
                                                }
                                            )
                                            Text(
                                                text = "$seats",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AppTheme.TextDark,
                                                modifier = Modifier.widthIn(min = 28.dp),
                                                textAlign = TextAlign.Center
                                            )
                                            SimStepperButton(
                                                symbol = "+",
                                                description = "Più posti in fila ${rowIdx + 1}",
                                                enabled = !isRunning && seats < 24,
                                                onClick = {
                                                    updateActiveConfig { cfg ->
                                                        cfg.copy(rowSeats = cfg.rowSeats.toMutableList().also {
                                                            it[rowIdx] = (seats + 1).coerceAtMost(24)
                                                        })
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AilaSecondaryButton(
                                    text = "+ Aggiungi fila",
                                    onClick = {
                                        if (!isRunning && activeConfig.rowSeats.size < 10) {
                                            updateActiveConfig { cfg ->
                                                cfg.copy(rowSeats = cfg.rowSeats + (cfg.rowSeats.lastOrNull() ?: 6))
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    compact = true
                                )
                                AilaSecondaryButton(
                                    text = "\u2212 Rimuovi fila",
                                    onClick = {
                                        if (!isRunning && activeConfig.rowSeats.size > 1) {
                                            updateActiveConfig { cfg ->
                                                cfg.copy(rowSeats = cfg.rowSeats.dropLast(1))
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    compact = true
                                )
                            }
                        }
                    }
                }
            }

            // Azione principale: sempre evidente e ben separata
            item(key = "sim_action") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isRunning) {
                        val monthFraction = currentMonthSearches.toFloat() / totalMonthSearches.coerceAtLeast(1)
                        val progress = if (monthCount > 0) ((completedMonths + monthFraction) / monthCount).coerceIn(0f, 1f) else 0f
                        AilaCard {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Mese ${(completedMonths + 1).coerceAtMost(monthCount)} di $monthCount · $currentMonthSearches/$totalMonthSearches cicli",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AppTheme.TextDark
                                    )
                                    Text(
                                        text = "${(progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppTheme.PrimaryBlue
                                    )
                                }
                                // Lightweight determinate bar avoids infinite wavy animation during CPU-bound simulation.
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = AppTheme.PrimaryBlue,
                                    trackColor = AppTheme.TintSlate
                                )
                                AilaSecondaryButton(
                                    text = "Annulla simulazione",
                                    onClick = { simulationJob?.cancel() },
                                    modifier = Modifier.fillMaxWidth(),
                                    compact = true
                                )
                            }
                        }
                    } else {
                        AilaPrimaryButton(
                            text = if (result != null) "Rigenera percorso" else "Avvia simulazione",
                            enabled = allValid,
                            onClick = { startSimulation() },
                            fillMaxWidth = true,
                            large = true
                        )
                    }

                    Text(
                        text = if (cancelledNotice) {
                            "Simulazione annullata. Puoi riavviarla in qualsiasi momento."
                        } else {
                            "Il generatore usa scelte casuali: il risultato è uno dei percorsi possibili e un blocco più avanti non dimostra che ogni percorso fallisca."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.TextMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            result?.let { simResult ->
                items(simResult.months, key = { "sim_month_${it.monthIndex}" }) { month ->
                    SimulatedMonthCard(month = month, studentsMap = studentsMap)
                }

                if (simResult.failedMonthIndex != null) {
                    item(key = "sim_failed_card") {
                        AilaCard(containerColor = AppTheme.TintRed) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "SIMULAZIONE FERMATA AL MESE ${simResult.failedMonthIndex}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AppTheme.TintRedInk
                                )
                                Text(
                                    text = simResult.failureReason ?: "Nessuna disposizione trovata rispettando tutti i vincoli.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppTheme.TextDark
                                )
                                Text(
                                    text = "Nessun vincolo è stato rilassato. Poiché la simulazione usa scelte casuali, questo blocco riguarda questo percorso: prova a rigenerare oppure regola i posti delle file.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppTheme.TextMuted
                                )
                                AilaPrimaryButton(
                                    text = "Rigenera con un altro percorso",
                                    enabled = !isRunning,
                                    onClick = { startSimulation() },
                                    fillMaxWidth = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimInfoChip(label: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(AppTheme.TintSlate)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = AppTheme.TextDark
        )
    }
}

@Composable
private fun SimStepperButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (enabled) AppTheme.TintBlue else AppTheme.TintSlate)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) AppTheme.TintBlueInk else AppTheme.TextFaint
        )
    }
}

@Composable
private fun SimulatedMonthCard(
    month: SimulatedMonthResult,
    studentsMap: Map<String, User>
) {
    var showStudentsDetail by remember(month.monthIndex) { mutableStateOf(false) }
    val resetsCount = remember(month.studentStatuses) { month.studentStatuses.count { it.resetOccurredThisMonth } }

    AilaCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AppTheme.TintAmber)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "SIMULAZIONE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AppTheme.TintAmberInk
                        )
                    }
                    Text(
                        text = "Mese ${month.monthIndex}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.TextDark
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AppTheme.TintBlue)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Score ${month.totalScore.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.TintBlueInk
                    )
                }
            }

            // Griglia della disposizione simulata (sola lettura, nessun tasto Pubblica)
            val rowsGrouped = remember(month.assignments) {
                month.assignments
                    .filter { it.seats > 0 }
                    .groupBy { it.row }
                    .entries
                    .sortedBy { it.key }
                    .map { (row, desks) -> row to desks.sortedBy { it.column } }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rowsGrouped.forEach { (row, desks) ->
                    Text(
                        text = "Fila ${row + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.PrimaryBlue
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        desks.forEach { desk ->
                            val occupants = listOfNotNull(desk.studentAId, desk.studentBId, desk.studentCId)
                                .map { id ->
                                    studentsMap[id]?.let { "${it.firstName} ${it.lastName.take(1)}.".trim() } ?: id
                                }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AppTheme.DeskFloor)
                                    .border(1.dp, AppTheme.Hairline, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                occupants.forEach { label ->
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppTheme.TextDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = AppTheme.Hairline)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showStudentsDetail = !showStudentsDetail }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Stato rotazione studenti · $resetsCount reset",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppTheme.TextDark
                )
                Text(
                    text = if (showStudentsDetail) "Nascondi" else "Dettagli",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.PrimaryBlue
                )
            }

            val sortedStatuses = remember(month.studentStatuses, studentsMap) {
                month.studentStatuses.sortedBy {
                    studentsMap[it.studentId]?.let { u -> "${u.lastName.lowercase()} ${u.firstName.lowercase()}" } ?: it.studentId
                }
            }
            AnimatedVisibility(
                visible = showStudentsDetail,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sortedStatuses.forEach { status ->
                        val name = studentsMap[status.studentId]?.let { "${it.firstName} ${it.lastName}".trim() } ?: status.studentId
                        val doneLabel = if (status.completedRowsInCycle.isEmpty()) "ciclo azzerato"
                        else status.completedRowsInCycle.sorted().joinToString(", ") { "F${it + 1}" }
                        val rowLabel = status.assignedRow?.let { "F${it + 1}" } ?: "—"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = AppTheme.TextDark,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (status.isPriorityPass) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(AppTheme.TintBlue)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text("Pass", style = MaterialTheme.typography.labelSmall, color = AppTheme.TintBlueInk)
                                }
                            }
                            Text(
                                text = "$rowLabel · $doneLabel (${status.completedRowsInCycle.size}/${status.cycleTarget})",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppTheme.TextMuted
                            )
                            if (status.resetOccurredThisMonth) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(AppTheme.TintGreen)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text("RESET", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppTheme.TintGreenInk)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
