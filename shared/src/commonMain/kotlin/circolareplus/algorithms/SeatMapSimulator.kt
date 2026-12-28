package circolareplus.algorithms

import circolareplus.domain.model.RepresentativeRating
import circolareplus.domain.model.SocialPreferenceScore
import circolareplus.domain.model.StudentProfile
import circolareplus.domain.model.User
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

/**
 * Configurazione di un singolo mese di simulazione a lungo termine.
 * @property monthIndex Indice del mese simulato (1..12).
 * @property rowSeats Posti per ciascuna fila, da davanti a dietro (es. [6, 6, 6, 6]).
 * @property seatsPerDesk Capienza preferita dei banchi (2 = coppie, 3 = trii).
 */
data class SimulationMonthConfig(
    val monthIndex: Int,
    val rowSeats: List<Int>,
    val seatsPerDesk: Int = SeatMapOptimizer.SEATS_PER_DESK_PAIR
)

/**
 * Stato di rotazione di un singolo studente al termine di un mese simulato.
 */
data class StudentSimulationStatus(
    val studentId: String,
    val assignedRow: Int?,
    val completedRowsInCycle: Set<Int>,
    val cycleTarget: Int,
    val resetOccurredThisMonth: Boolean,
    val totalResetsInSimulation: Int,
    val isPriorityPass: Boolean
)

/**
 * Risultato di un singolo mese simulato.
 */
data class SimulatedMonthResult(
    val monthIndex: Int,
    val config: SimulationMonthConfig,
    val assignments: List<DeskAssignment>,
    val studentStatuses: List<StudentSimulationStatus>,
    val totalScore: Double,
    val satisfaction: SeatMapOptimizer.VoteSatisfaction?
)

/**
 * Risultato complessivo di una simulazione multi-mese.
 * Se [failedMonthIndex] != null, la simulazione si è fermata a quel mese senza rilassare vincoli.
 */
data class SimulationResult(
    val seed: Long,
    val months: List<SimulatedMonthResult>,
    val failedMonthIndex: Int? = null,
    val failureReason: String? = null
)

/**
 * Simulatore in memoria a lungo termine per la rotazione della Mappa Posti.
 *
 * Isolamento totale: lavora esclusivamente su copie in memoria dello storico, dei marcatori
 * di reset, dei pass e dei vincoli. Usa esattamente [SeatMapOptimizer.optimize] senza duplicare
 * alcuna logica di rotazione e senza mai scrivere su D1, cache locale, bozze o notifiche.
 */
object SeatMapSimulator {
    const val MIN_MONTHS = 1
    const val MAX_MONTHS = 12
    const val DEFAULT_SIMULATION_ITERATIONS = 800
    const val DEFAULT_SIMULATION_NO_IMPROVEMENT = 250

    /**
     * Ricava i posti per fila e la dimensione banchi predefinita dalla disposizione attuale
     * (o una griglia automatica se non c'è alcuna mappa pubblicata).
     */
    fun defaultLayoutSpec(
        currentAssignments: List<DeskAssignment>,
        studentCount: Int
    ): Pair<List<Int>, Int> {
        val activeDesks = currentAssignments.filter { it.seats > 0 }
        if (activeDesks.isNotEmpty()) {
            val rowSeats = activeDesks
                .groupBy { it.row }
                .entries
                .sortedBy { it.key }
                .map { (_, desks) -> desks.sumOf { it.seats } }
            val hasTrios = activeDesks.any { it.seats >= SeatMapOptimizer.SEATS_PER_DESK_TRIO || it.studentCId != null }
            val seatsPerDesk = if (hasTrios) SeatMapOptimizer.SEATS_PER_DESK_TRIO else SeatMapOptimizer.SEATS_PER_DESK_PAIR
            if (rowSeats.sum() >= studentCount && rowSeats.isNotEmpty()) {
                return rowSeats to seatsPerDesk
            }
        }
        val seatsPerDesk = SeatMapOptimizer.SEATS_PER_DESK_PAIR
        val perRow = SeatMapOptimizer.DEFAULT_DESKS_PER_ROW * seatsPerDesk
        val rowCount = ((studentCount.coerceAtLeast(1) + perRow - 1) / perRow).coerceAtLeast(1)
        return List(rowCount) { perRow } to seatsPerDesk
    }

    /**
     * Esegue la simulazione mese per mese su copie in memoria, fermandosi al primo mese impossibile.
     */
    suspend fun simulate(
        students: List<User>,
        profiles: Map<String, StudentProfile>,
        ratings: Map<String, RepresentativeRating>,
        socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>,
        initialHistory: List<SeatMapHistoryRecord>,
        initialResets: List<SeatRowRotationReset> = emptyList(),
        rotation: SeatMapRotationPolicy = SeatMapRotationPolicy(),
        weights: OptimizerWeights = OptimizerWeights(),
        disciplinePairs: Set<Pair<String, String>> = emptySet(),
        monthConfigs: List<SimulationMonthConfig>,
        seed: Long,
        maxIterations: Int = DEFAULT_SIMULATION_ITERATIONS,
        maxNoImprovement: Int = DEFAULT_SIMULATION_NO_IMPROVEMENT,
        onProgress: suspend (completedMonths: Int, totalMonths: Int) -> Unit = { _, _ -> }
    ): SimulationResult {
        require(monthConfigs.size in MIN_MONTHS..MAX_MONTHS) {
            "Il numero di mesi della simulazione deve essere compreso tra $MIN_MONTHS e $MAX_MONTHS."
        }

        // Copie completamente isolate in memoria: gli input del chiamante non vengono mai toccati.
        var virtualHistory: List<SeatMapHistoryRecord> = initialHistory.map { it.copy() }
        val virtualResets: List<SeatRowRotationReset> = initialResets.map { it.copy() }
        val isSmallClass = students.size < 22
        val cumulativeResets = students.associate { it.id to 0 }.toMutableMap()
        val results = mutableListOf<SimulatedMonthResult>()

        onProgress(0, monthConfigs.size)

        for (config in monthConfigs) {
            currentCoroutineContext().ensureActive()
            delay(1)

            val slots = try {
                SeatMapOptimizer.buildDeskSlots(config.rowSeats, config.seatsPerDesk, students.size)
            } catch (e: IllegalArgumentException) {
                return SimulationResult(
                    seed = seed,
                    months = results,
                    failedMonthIndex = config.monthIndex,
                    failureReason = e.message ?: "Posti insufficienti per il mese ${config.monthIndex}."
                )
            }

            val rowsForMonth = slots.mapTo(mutableSetOf()) { it.row }
            val resetsBefore = students.associate { student ->
                student.id to SeatMapOptimizer.studentRowCycleState(
                    studentId = student.id,
                    profiles = profiles,
                    history = virtualHistory,
                    rows = rowsForMonth,
                    rotation = rotation,
                    rowResets = virtualResets
                ).resetCount
            }

            val generated = try {
                SeatMapOptimizer.optimize(
                    students = students,
                    profiles = profiles,
                    ratings = ratings,
                    socialPreferences = socialPreferences,
                    history = virtualHistory,
                    weights = weights,
                    isSmallClass = isSmallClass,
                    seed = seed + config.monthIndex,
                    maxIterations = maxIterations,
                    maxNoImprovement = maxNoImprovement,
                    seatsPerDesk = config.seatsPerDesk,
                    disciplinePairs = disciplinePairs,
                    slots = slots,
                    rotation = rotation,
                    rowResets = virtualResets
                )
            } catch (e: IllegalArgumentException) {
                return SimulationResult(
                    seed = seed,
                    months = results,
                    failedMonthIndex = config.monthIndex,
                    failureReason = e.message ?: "Mese ${config.monthIndex} impossibile con i vincoli di rotazione."
                )
            }

            val scoringHistory = SeatMapOptimizer.rotationScoringHistory(
                history = virtualHistory,
                profiles = profiles,
                rows = rowsForMonth,
                rotation = rotation,
                rowResets = virtualResets
            )
            val breakdown = SeatMapOptimizer.scoreLayout(
                assignments = generated,
                profiles = profiles,
                ratings = ratings,
                socialPreferences = socialPreferences,
                history = scoringHistory,
                weights = weights,
                isSmallClass = isSmallClass,
                disciplinePairs = disciplinePairs
            )
            val satisfaction = SeatMapOptimizer.voteSatisfaction(generated, socialPreferences)

            // Aggiunge la mappa simulata solo allo storico virtuale (spostando gli indici di +1).
            val virtualRecord = toHistoryRecord(generated, id = "sim_${seed}_${config.monthIndex}")
            virtualHistory = listOf(virtualRecord) + virtualHistory.map { it.copy(mapIndex = it.mapIndex + 1) }

            val assignedRowByStudent = buildMap {
                generated.forEach { desk ->
                    listOfNotNull(desk.studentAId, desk.studentBId, desk.studentCId).forEach { id ->
                        put(id, desk.row)
                    }
                }
            }

            val studentStatuses = students.map { student ->
                val stateAfter = SeatMapOptimizer.studentRowCycleState(
                    studentId = student.id,
                    profiles = profiles,
                    history = virtualHistory,
                    rows = rowsForMonth,
                    rotation = rotation,
                    rowResets = virtualResets
                )
                val resetNow = stateAfter.resetCount > (resetsBefore[student.id] ?: 0)
                if (resetNow) {
                    cumulativeResets[student.id] = (cumulativeResets[student.id] ?: 0) + 1
                }
                StudentSimulationStatus(
                    studentId = student.id,
                    assignedRow = assignedRowByStudent[student.id],
                    completedRowsInCycle = stateAfter.completedRows,
                    cycleTarget = stateAfter.cycleTarget,
                    resetOccurredThisMonth = resetNow,
                    totalResetsInSimulation = cumulativeResets[student.id] ?: 0,
                    isPriorityPass = profiles[student.id]?.priorityPass == true
                )
            }

            results.add(
                SimulatedMonthResult(
                    monthIndex = config.monthIndex,
                    config = config,
                    assignments = generated,
                    studentStatuses = studentStatuses,
                    totalScore = breakdown.total,
                    satisfaction = satisfaction
                )
            )
            onProgress(results.size, monthConfigs.size)
        }

        return SimulationResult(seed = seed, months = results)
    }

    private fun toHistoryRecord(assignments: List<DeskAssignment>, id: String): SeatMapHistoryRecord {
        val pairs = assignments.flatMap { desk ->
            val occupants = listOfNotNull(desk.studentAId, desk.studentBId, desk.studentCId)
            occupants.indices.flatMap { i -> ((i + 1) until occupants.size).map { j -> occupants[i] to occupants[j] } }
        }.toSet()
        val deskPositions = buildMap {
            assignments.forEach { desk ->
                listOfNotNull(desk.studentAId, desk.studentBId, desk.studentCId).forEach { studentId ->
                    put(studentId, desk.row to desk.column)
                }
            }
        }
        return SeatMapHistoryRecord(
            mapIndex = 1,
            pairs = pairs,
            deskAssignments = deskPositions,
            publishedAt = null,
            publicationNumber = null,
            id = id
        )
    }
}
