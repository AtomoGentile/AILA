package circolareplus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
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
    var expandedConfigMonth by remember { mutableStateOf<Int?>(1) }

    var simulationJob by remember { mutableStateOf<Job?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var completedMonths by remember { mutableStateOf(0) }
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

    fun startSimulation(seed: Long = Random.nextLong()) {
        val snap = snapshot ?: return
        simulationJob?.cancel()
        cancelledNotice = false
        isRunning = true
        completedMonths = 0
        result = null
        simulationJob = scope.launch {
            try {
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
                        onProgress = { done, _ ->
                            withContext(Dispatchers.Main) { completedMonths = done }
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppTheme.TintAmber)
                .padding(horizontal = AppTheme.Space16, vertical = 8.dp)
        ) {
            Text(
                text = "MODALITÀ SIMULAZIONE · Nessuna modifica viene salvata o pubblicata",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = AppTheme.TintAmberInk
            )
        }

        if (loadingSnapshot) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = AppTheme.PrimaryBlue)
                    Text("Caricamento storico e vincoli…", color = AppTheme.TextMuted)
                }
            }
            return@Column
        }

        if (loadError != null || snapshot == null) {
            Box(Modifier.fillMaxSize().padding(AppTheme.Space16), contentAlignment = Alignment.Center) {
                AilaCard {
                    Column(Modifier.padding(AppTheme.Space16), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Errore di caricamento", style = MaterialTheme.typography.titleMedium, color = AppTheme.TintRedInk)
                        Text(loadError ?: "Dati non disponibili.", color = AppTheme.TextMuted)
                        AilaTextButton(onClick = onBack) { Text("Torna indietro") }
                    }
                }
            }
            return@Column
        }

        val snap = snapshot!!

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(AppTheme.Space16),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)
        ) {
            item {
                AilaCard {
                    Column(Modifier.fillMaxWidth().padding(AppTheme.Space16), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Simulazione rotazione a lungo termine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = AppTheme.TextDark
                        )
                        Text(
                            text = "Parte da una copia in memoria dello storico reale (${snap.history.size} mappe), dei marcatori di reset (${snap.rowResets.size}), dei Priority Pass e dei vincoli. Il generatore usa scelte casuali: il risultato è uno dei percorsi possibili e un blocco in un mese futuro non dimostra che ogni altro percorso fallisca.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.TextMuted
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Numero di mesi (1–12)", style = MaterialTheme.typography.labelLarge, color = AppTheme.TextDark)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AilaTextButton(
                                    onClick = { updateMonthCount(monthCount - 1) },
                                    enabled = !isRunning && monthCount > SeatMapSimulator.MIN_MONTHS
                                ) { Text("−") }
                                Text(
                                    text = "$monthCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppTheme.TextDark
                                )
                                AilaTextButton(
                                    onClick = { updateMonthCount(monthCount + 1) },
                                    enabled = !isRunning && monthCount < SeatMapSimulator.MAX_MONTHS
                                ) { Text("+") }
                            }
                        }

                        if (monthConfigs.size > 1) {
                            AilaTextButton(
                                onClick = {
                                    val first = monthConfigs.first()
                                    monthConfigs = monthConfigs.map { it.copy(rowSeats = first.rowSeats, seatsPerDesk = first.seatsPerDesk) }
                                },
                                enabled = !isRunning
                            ) {
                                Text("Applica disposizione del Mese 1 a tutti i mesi")
                            }
                        }

                        monthConfigs.forEachIndexed { index, config ->
                            val isExpanded = expandedConfigMonth == config.monthIndex
                            val totalSeats = config.rowSeats.sum()
                            val seatsOk = totalSeats >= snap.students.size
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, AppTheme.TextMuted.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedConfigMonth = if (isExpanded) null else config.monthIndex
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "Mese ${config.monthIndex}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = AppTheme.TextDark
                                        )
                                        Text(
                                            text = "File: ${config.rowSeats.joinToString(" + ")} = $totalSeats posti · ${if (config.seatsPerDesk == SeatMapOptimizer.SEATS_PER_DESK_TRIO) "Trii (3)" else "Coppie (2)"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (seatsOk) AppTheme.TextMuted else AppTheme.TintRedInk
                                        )
                                    }
                                    Text(
                                        text = if (isExpanded) "Chiudi" else "Modifica",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppTheme.PrimaryBlue
                                    )
                                }

                                if (isExpanded) {
                                    val seatOptions = listOf(SeatMapOptimizer.SEATS_PER_DESK_PAIR, SeatMapOptimizer.SEATS_PER_DESK_TRIO)
                                    AilaSegmentedTabs(
                                        labels = listOf("Coppie (2)", "Trii (3)"),
                                        selectedIndex = seatOptions.indexOf(config.seatsPerDesk).coerceAtLeast(0),
                                        onSelect = { sel ->
                                            if (!isRunning) {
                                                monthConfigs = monthConfigs.toMutableList().also { list ->
                                                    list[index] = config.copy(seatsPerDesk = seatOptions[sel])
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    config.rowSeats.forEachIndexed { rowIdx, seats ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Fila ${rowIdx + 1}", style = MaterialTheme.typography.bodyMedium, color = AppTheme.TextDark)
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                AilaTextButton(
                                                    onClick = {
                                                        val updatedRows = config.rowSeats.toMutableList().also { it[rowIdx] = (seats - 1).coerceAtLeast(2) }
                                                        monthConfigs = monthConfigs.toMutableList().also { it[index] = config.copy(rowSeats = updatedRows) }
                                                    },
                                                    enabled = !isRunning && seats > 2
                                                ) { Text("−") }
                                                Text("$seats posti", style = MaterialTheme.typography.bodyMedium, color = AppTheme.TextDark)
                                                AilaTextButton(
                                                    onClick = {
                                                        val updatedRows = config.rowSeats.toMutableList().also { it[rowIdx] = (seats + 1).coerceAtMost(24) }
                                                        monthConfigs = monthConfigs.toMutableList().also { it[index] = config.copy(rowSeats = updatedRows) }
                                                    },
                                                    enabled = !isRunning && seats < 24
                                                ) { Text("+") }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AilaTextButton(
                                            onClick = {
                                                val updatedRows = config.rowSeats + (config.rowSeats.lastOrNull() ?: 6)
                                                monthConfigs = monthConfigs.toMutableList().also { it[index] = config.copy(rowSeats = updatedRows) }
                                            },
                                            enabled = !isRunning && config.rowSeats.size < 10
                                        ) { Text("+ Aggiungi fila") }
                                        AilaTextButton(
                                            onClick = {
                                                val updatedRows = config.rowSeats.dropLast(1)
                                                monthConfigs = monthConfigs.toMutableList().also { it[index] = config.copy(rowSeats = updatedRows) }
                                            },
                                            enabled = !isRunning && config.rowSeats.size > 1
                                        ) { Text("− Rimuovi fila") }
                                    }
                                }
                            }
                        }

                        val allValid = monthConfigs.isNotEmpty() && monthConfigs.all { it.rowSeats.sum() >= snap.students.size }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AilaPrimaryButton(
                                text = when {
                                    isRunning -> "Simulazione mese ${completedMonths + 1}/$monthCount…"
                                    result != null -> "Rigenera percorso"
                                    else -> "Avvia simulazione"
                                },
                                enabled = !isRunning && allValid,
                                onClick = { startSimulation() },
                                modifier = Modifier.weight(1f)
                            )
                            if (isRunning) {
                                AilaTextButton(onClick = { simulationJob?.cancel() }) {
                                    Text("Annulla")
                                }
                            }
                        }
                        if (cancelledNotice) {
                            Text(
                                text = "Simulazione annullata.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextMuted
                            )
                        }
                    }
                }
            }

            result?.let { simResult ->
                items(simResult.months, key = { "sim_month_${it.monthIndex}" }) { month ->
                    SimulatedMonthCard(month = month, studentsMap = studentsMap)
                }

                if (simResult.failedMonthIndex != null) {
                    item {
                        AilaCard(containerColor = AppTheme.TintRed) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "SIMULAZIONE FERMATA AL MESE ${simResult.failedMonthIndex}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AppTheme.TintRedInk
                                )
                                Text(
                                    text = simResult.failureReason ?: "Nessuna disposizione trovata rispettando tutti i vincoli.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppTheme.TextDark
                                )
                                Text(
                                    text = "Nessun vincolo è stato rilassato. Poiché la simulazione usa scelte casuali, questo blocco riguarda questo percorso: puoi rigenerare per provare un altro percorso oppure regolare i posti delle file.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppTheme.TextMuted
                                )
                                AilaPrimaryButton(
                                    text = "Rigenera con un altro percorso",
                                    enabled = !isRunning,
                                    onClick = { startSimulation() }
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
private fun SimulatedMonthCard(
    month: SimulatedMonthResult,
    studentsMap: Map<String, User>
) {
    var showStudentsDetail by remember(month.monthIndex) { mutableStateOf(true) }

    AilaCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(AppTheme.Space16),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                Text(
                    text = "Score ${month.totalScore.toInt()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppTheme.TextMuted
                )
            }

            // Griglia della disposizione simulata (sola lettura, nessun tasto Pubblica)
            val rowsGrouped = remember(month.assignments) {
                month.assignments
                    .filter { it.seats > 0 }
                    .groupBy { it.row }
                    .entries
                    .sortedBy { it.key }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        desks.sortedBy { it.column }.forEach { desk ->
                            val occupants = listOfNotNull(desk.studentAId, desk.studentBId, desk.studentCId)
                                .map { id ->
                                    studentsMap[id]?.let { "${it.firstName} ${it.lastName.take(1)}.".trim() } ?: id
                                }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AppTheme.DeskFloor)
                                    .padding(6.dp),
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showStudentsDetail = !showStudentsDetail },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val resetsCount = month.studentStatuses.count { it.resetOccurredThisMonth }
                Text(
                    text = "Stato rotazione studenti (${resetsCount} reset questo mese)",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppTheme.TextDark
                )
                Text(
                    text = if (showStudentsDetail) "Nascondi" else "Mostra",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppTheme.PrimaryBlue
                )
            }

            if (showStudentsDetail) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    month.studentStatuses.sortedBy {
                        studentsMap[it.studentId]?.let { u -> "${u.lastName.lowercase()} ${u.firstName.lowercase()}" } ?: it.studentId
                    }.forEach { status ->
                        val name = studentsMap[status.studentId]?.let { "${it.firstName} ${it.lastName}".trim() } ?: status.studentId
                        val doneLabel = if (status.completedRowsInCycle.isEmpty()) "ciclo azzerato"
                        else status.completedRowsInCycle.sorted().joinToString(", ") { "F${it + 1}" }
                        val rowLabel = status.assignedRow?.let { "F${it + 1}" } ?: "—"
                        val passTag = if (status.isPriorityPass) " [Pass]" else ""
                        val resetTag = if (status.resetOccurredThisMonth) " · RESET" else ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$name$passTag",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextDark,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$rowLabel · fatte: $doneLabel (${status.completedRowsInCycle.size}/${status.cycleTarget})$resetTag",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (status.resetOccurredThisMonth) AppTheme.TintGreenInk else AppTheme.TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
