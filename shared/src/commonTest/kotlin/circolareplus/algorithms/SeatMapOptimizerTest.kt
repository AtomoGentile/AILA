package circolareplus.algorithms

import circolareplus.domain.model.RepresentativeRating
import circolareplus.domain.model.SocialPreferenceScore
import circolareplus.domain.model.StudentProfile
import circolareplus.domain.model.User
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class SeatMapOptimizerTest {
    @Test fun refinementStartsFromTheProvidedValidMap() {
        val students = listOf("a", "b", "c", "d").map {
            User(id = it, firstName = it, lastName = "", username = it)
        }
        val layout = listOf(DeskAssignment(0, 0, "a", "d"), DeskAssignment(0, 1, "b", "c"))
        val result = SeatMapOptimizer.optimize(students, emptyMap(), emptyMap(), emptyMap(), emptyList(),
            OptimizerWeights(), true, seed = 101L, maxIterations = 0, initialLayout = layout)
        assertEquals(layout, result)
    }

    @Test fun refinementRejectsAnIncumbentThatViolatesCurrentHistory() {
        val students = listOf("a", "b", "c", "d").map {
            User(id = it, firstName = it, lastName = "", username = it)
        }
        val layout = listOf(DeskAssignment(0, 0, "a", "d"), DeskAssignment(0, 1, "b", "c"))
        val history = listOf(SeatMapHistoryRecord(1, setOf("a" to "d"), emptyMap(), circolareplus.util.today().toIso()))
        val result = SeatMapOptimizer.optimize(students, emptyMap(), emptyMap(), emptyMap(), history,
            OptimizerWeights(), true, seed = 101L, maxIterations = 0, initialLayout = layout)
        assertTrue(SeatMapOptimizer.recentCompanionViolations(result, history).isEmpty())
    }


    @Test
    fun rowCycleResetReleasesAllRowsButKeepsPriorityPassHistory() {
        val rows = setOf(0, 1, 2, 3)
        val profiles = mapOf("priority" to StudentProfile("priority", 170, priorityPass = true))
        val history = listOf(
            SeatMapHistoryRecord(1, emptySet(), mapOf("s1" to (1 to 0), "priority" to (1 to 1)), "2026-10-30", 8),
            SeatMapHistoryRecord(2, emptySet(), mapOf("s1" to (0 to 0), "priority" to (0 to 1)), "2026-09-30", 7)
        )
        val policy = SeatMapRotationPolicy(rowCycleMaps = 2, companionWaitMaps = 4)
        assertEquals(setOf(1, 2, 3), SeatMapOptimizer.allowedRowsForStudent("s1", profiles,
            listOf(history[1].copy(mapIndex = 1)), rows, policy))
        assertEquals(rows, SeatMapOptimizer.allowedRowsForStudent("s1", profiles, history, rows, policy))
        assertEquals(setOf(2), SeatMapOptimizer.allowedRowsForStudent("priority", profiles, history, rows, policy))
        val scoring = SeatMapOptimizer.rotationScoringHistory(history, profiles, rows, policy)
        assertTrue(scoring.all { it.deskAssignments.keys == setOf("priority") })
    }

    @Test
    fun priorityPassRotatesOnlyThroughFirstThreeRowsAndResetsAfterThreeDistinctRows() {
        val profiles = mapOf("s1" to StudentProfile("s1", 170, priorityPass = true))
        val rows = setOf(0, 1, 2, 3)
        // Due file fatte (anche con date lontanissime: il calendario non conta).
        val afterTwo = listOf(
            SeatMapHistoryRecord(2, emptySet(), mapOf("s1" to (0 to 0)), "2020-01-01"),
            SeatMapHistoryRecord(1, emptySet(), mapOf("s1" to (1 to 0)), "2026-09-30")
        )
        assertEquals(setOf(2), SeatMapOptimizer.allowedRowsForStudent("s1", profiles, afterTwo, rows))

        // Completate tutte e 3 le file accessibili (0, 1, 2) -> reset immediato: tutte e 3 riaperte,
        // compresa la fila 2 appena usata (stessa fila due mesi di seguito a cavallo del reset).
        val afterThree = listOf(
            SeatMapHistoryRecord(3, emptySet(), mapOf("s1" to (0 to 0)), "2026-08-31"),
            SeatMapHistoryRecord(2, emptySet(), mapOf("s1" to (1 to 0)), "2026-09-30"),
            SeatMapHistoryRecord(1, emptySet(), mapOf("s1" to (2 to 0)), "2026-10-31")
        )
        assertEquals(setOf(0, 1, 2), SeatMapOptimizer.allowedRowsForStudent("s1", profiles, afterThree, rows))
        // Stessa fila 2 subito dopo il reset: nessuna violazione, e ora nel nuovo ciclo fila 2 è fatta.
        val afterRepeatAtBoundary = listOf(
            SeatMapHistoryRecord(4, emptySet(), mapOf("s1" to (0 to 0))),
            SeatMapHistoryRecord(3, emptySet(), mapOf("s1" to (1 to 0))),
            SeatMapHistoryRecord(2, emptySet(), mapOf("s1" to (2 to 0))),
            SeatMapHistoryRecord(1, emptySet(), mapOf("s1" to (2 to 0)))
        )
        assertEquals(setOf(0, 1), SeatMapOptimizer.allowedRowsForStudent("s1", profiles, afterRepeatAtBoundary, rows))
    }

    @Test
    fun absentStudentDoesNotResetWithClassAndNewStudentStartsFresh() {
        val rows = setOf(0, 1, 2)
        // s1 ha fatto tutte e 3 le file (0, 1, 2) -> si azzera.
        // absent era assente nella mappa 1: ha fatto solo 0 e 1 -> deve ancora fare 2, non si azzera con s1.
        // newcomer non compare nello storico -> parte da zero (tutte le file consentite).
        val history = listOf(
            SeatMapHistoryRecord(3, emptySet(), mapOf("s1" to (0 to 0), "absent" to (0 to 1))),
            SeatMapHistoryRecord(2, emptySet(), mapOf("s1" to (1 to 0), "absent" to (1 to 1))),
            SeatMapHistoryRecord(1, emptySet(), mapOf("s1" to (2 to 0)))
        )
        assertEquals(rows, SeatMapOptimizer.allowedRowsForStudent("s1", emptyMap(), history, rows))
        assertEquals(setOf(2), SeatMapOptimizer.allowedRowsForStudent("absent", emptyMap(), history, rows))
        assertEquals(rows, SeatMapOptimizer.allowedRowsForStudent("newcomer", emptyMap(), history, rows))
    }

    @Test
    fun manuallyRepeatedRowDoesNotCountTwiceAndRemovedHistoricalRowIsIgnored() {
        val rows = setOf(0, 1, 2)
        // s1 ha ripetuto la fila 0 a mano due volte e in passato era in fila 5 (non più esistente).
        val history = listOf(
            SeatMapHistoryRecord(4, emptySet(), mapOf("s1" to (5 to 0))),
            SeatMapHistoryRecord(3, emptySet(), mapOf("s1" to (0 to 0))),
            SeatMapHistoryRecord(2, emptySet(), mapOf("s1" to (0 to 0))),
            SeatMapHistoryRecord(1, emptySet(), mapOf("s1" to (1 to 0)))
        )
        // Solo 0 e 1 sono file diverse valide -> resta obbligatoria la 2 (la ripetizione di 0 non azzera il ciclo).
        assertEquals(setOf(2), SeatMapOptimizer.allowedRowsForStudent("s1", emptyMap(), history, rows))
    }

    @Test
    fun manualResetMarkerClearsRowsOnlyForTargetStudentAndKeepsCompanionHistory() {
        val rows = setOf(0, 1, 2)
        val history = listOf(
            SeatMapHistoryRecord(2, setOf("s1" to "s2"), mapOf("s1" to (0 to 0), "s2" to (0 to 0)), "2026-09-01 10:00:00", id = "m1"),
            SeatMapHistoryRecord(1, setOf("s1" to "s3"), mapOf("s1" to (1 to 0), "s2" to (1 to 0)), "2026-10-01 10:00:00", id = "m2")
        )
        val resets = listOf(
            SeatRowRotationReset(studentId = "s1", resetAt = "2026-10-02 10:00:00", lastMapId = "m2", lastMapPublishedAt = "2026-10-01 10:00:00")
        )
        // Per s1 il marcatore azzera le file; per s2 no.
        assertEquals(rows, SeatMapOptimizer.allowedRowsForStudent("s1", emptyMap(), history, rows, rowResets = resets))
        assertEquals(setOf(2), SeatMapOptimizer.allowedRowsForStudent("s2", emptyMap(), history, rows, rowResets = resets))
        // I vincoli sui compagni di banco restano intatti.
        assertTrue(("s1" to "s2") in SeatMapOptimizer.recentCompanionPairs(history))
        assertTrue(("s1" to "s3") in SeatMapOptimizer.recentCompanionPairs(history))

        // Una mappa pubblicata DOPO il marcatore ricomincia a contare per s1.
        val afterNewMap = listOf(
            SeatMapHistoryRecord(1, emptySet(), mapOf("s1" to (0 to 0), "s2" to (2 to 0)), "2026-11-01 10:00:00", id = "m3"),
            history[1].copy(mapIndex = 2),
            history[0].copy(mapIndex = 3)
        )
        assertEquals(setOf(1, 2), SeatMapOptimizer.allowedRowsForStudent("s1", emptyMap(), afterNewMap, rows, rowResets = resets))
    }

    @Test
    fun optimizerHonorsFourMapCycleForEveryStudentAcrossSeeds() {
        val students = (0 until 8).map { User("s$it", "Nome", "$it", "s$it") }
        val history = (1..3).map { ago ->
            SeatMapHistoryRecord(ago, emptySet(), students.mapIndexed { index, student ->
                student.id to ((index + ago) % 4 to 0)
            }.toMap())
        }
        val slots = (0..3).map { SeatMapOptimizer.DeskSlot(it, 0, 2) }
        for (seed in 1L..5L) {
            val result = SeatMapOptimizer.optimize(students, emptyMap(), emptyMap(), emptyMap(), history,
                OptimizerWeights(), true, seed, maxIterations = 60, slots = slots)
            result.forEach { desk -> listOfNotNull(desk.studentAId, desk.studentBId).forEach {
                assertEquals(it.removePrefix("s").toInt() % 4, desk.row)
            } }
            assertEquals(8, result.sumOf { listOfNotNull(it.studentAId, it.studentBId).size })
        }
    }

    @Test
    fun reportsInsufficientRowCapacityNamingForcedStudentsWithoutRelaxingConstraints() {
        val students = (0 until 8).map { User("s$it", "Nome", "$it", "s$it") }
        val history = (1..3).map { ago ->
            SeatMapHistoryRecord(ago, emptySet(), students.associate { it.id to (ago - 1 to 0) })
        }
        val ex = assertFailsWith<IllegalArgumentException> {
            SeatMapOptimizer.optimize(students, emptyMap(), emptyMap(), emptyMap(), history,
                OptimizerWeights(), true, 1L, slots = (0..3).map { SeatMapOptimizer.DeskSlot(it, 0, 2) })
        }
        val msg = ex.message.orEmpty()
        assertTrue("fila 4" in msg, "Deve indicare la fila senza posti sufficienti: $msg")
        assertTrue("Nome 0" in msg && "Nome 7" in msg, "Deve elencare gli studenti bloccati: $msg")
        assertTrue("reset manuale" in msg.lowercase(), "Deve suggerire il reset manuale: $msg")
    }

    @Test
    fun multiMonthSimulationIsIsolatedAndDoesNotAffectOfficialGeneration() = kotlinx.coroutines.test.runTest {
        val students = (0 until 12).map { User("s$it", "Studente", "$it", "s$it") }
        val profiles = mapOf("s0" to StudentProfile("s0", 170, priorityPass = true))
        val initialRows = listOf(0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2)
        val history = listOf(
            SeatMapHistoryRecord(1, setOf("s0" to "s1"), students.mapIndexed { idx, u -> u.id to (initialRows[idx] to 0) }.toMap(), id = "h1")
        )
        val resets = listOf(
            SeatRowRotationReset("s2", "2026-10-01 10:00:00", lastMapId = "h1", lastMapPublishedAt = "2026-10-01 09:00:00")
        )
        val historySnapshot = history.map { it.copy() }
        val resetsSnapshot = resets.map { it.copy() }
        val rowSeats = listOf(4, 4, 4)
        val slots = SeatMapOptimizer.buildDeskSlots(rowSeats, SeatMapOptimizer.SEATS_PER_DESK_PAIR, students.size)
        val rotation = SeatMapRotationPolicy(rowCycleMaps = null, companionWaitMaps = 1)

        val officialBefore = SeatMapOptimizer.optimize(
            students = students, profiles = profiles, ratings = emptyMap(), socialPreferences = emptyMap(),
            history = history, weights = OptimizerWeights(), isSmallClass = true, seed = 42L,
            maxIterations = 80, slots = slots, rotation = rotation, rowResets = resets
        )

        val configs = (1..4).map { month ->
            SimulationMonthConfig(monthIndex = month, rowSeats = rowSeats, seatsPerDesk = SeatMapOptimizer.SEATS_PER_DESK_PAIR)
        }
        val sim = SeatMapSimulator.simulate(
            students = students, profiles = profiles, ratings = emptyMap(), socialPreferences = emptyMap(),
            initialHistory = history, initialResets = resets, rotation = rotation,
            monthConfigs = configs, seed = 99L, searchesPerMonth = 3
        )

        assertEquals(4, sim.months.size, "Simulazione interrotta: ${sim.failureReason}")
        assertNull(sim.failedMonthIndex)
        // Lo storico e i marcatori originali sono intatti.
        assertEquals(historySnapshot, history)
        assertEquals(resetsSnapshot, resets)
        // La generazione ufficiale con lo stesso seed dà il medesimo risultato prima e dopo la simulazione.
        val officialAfter = SeatMapOptimizer.optimize(
            students = students, profiles = profiles, ratings = emptyMap(), socialPreferences = emptyMap(),
            history = history, weights = OptimizerWeights(), isSmallClass = true, seed = 42L,
            maxIterations = 80, slots = slots, rotation = rotation, rowResets = resets
        )
        assertEquals(officialBefore, officialAfter)
    }

    @Test
    fun wholeDeskMovesToHoleWithItsOccupantsAndCapacity() {
        val layout = listOf(DeskAssignment(3, 0, "a", "b"), DeskAssignment(3, 1, null, null, seats = 0),
            DeskAssignment(3, 2, "c", "d", "e", seats = 3))
        val moved = SeatMapOptimizer.swapDesks(layout, 0, 1)
        assertEquals(listOf("a", "b"), listOf(moved[1].studentAId, moved[1].studentBId))
        assertEquals(2, moved[1].seats)
        assertEquals(0, moved[0].seats)
        assertEquals("e", moved[2].studentCId)
        assertEquals(1, moved[1].column)
    }

    @Test
    fun testBlindaturaRifiutiAssoluti() {
        // Rifiuto assoluto doppio (-2 / -2) deve restituire -1000 pt
        val scoreDoubleRejection = SeatMapOptimizer.calculateSocialScore(
            SocialPreferenceScore.STRONG_REJECTION,
            SocialPreferenceScore.STRONG_REJECTION
        )
        assertEquals(-1000, scoreDoubleRejection, "Il doppio rifiuto assoluto deve valere -1000 pt")

        // Rifiuto assoluto singolo (-2 / +2) deve annullare il match e restituire -500 pt
        val scoreSingleRejection = SeatMapOptimizer.calculateSocialScore(
            SocialPreferenceScore.STRONG_REJECTION,
            SocialPreferenceScore.STRONG_AFFINITY
        )
        assertEquals(-500, scoreSingleRejection, "Il rifiuto assoluto singolo deve valere -500 pt blindati")

        // Match reciproco massimo (+2 / +2) deve restituire 90 pt
        val scoreReciprocal = SeatMapOptimizer.calculateSocialScore(
            SocialPreferenceScore.STRONG_AFFINITY,
            SocialPreferenceScore.STRONG_AFFINITY
        )
        assertEquals(90, scoreReciprocal, "Il match reciproco massimo deve valere 90 pt")
    }

    @Test
    fun testPenalitaAltezza() {
        // Nessun ostacolo se Hdavanti <= Hdietro
        assertEquals(0, SeatMapOptimizer.calculateHeightPenalty(170, 175))
        assertEquals(0, SeatMapOptimizer.calculateHeightPenalty(170, 170))

        // Penalità altezza dimezzata in v1.1.6: da 30 a 15 pt per scaglione di 5 cm.
        // Scarto di 5 cm davanti -> -15 pt
        assertEquals(15, SeatMapOptimizer.calculateHeightPenalty(175, 170))

        // Scarto di 10 cm davanti -> -30 pt
        assertEquals(30, SeatMapOptimizer.calculateHeightPenalty(180, 170))

        // Scarto di 15 cm davanti -> -45 pt
        assertEquals(45, SeatMapOptimizer.calculateHeightPenalty(185, 170))
    }

    @Test
    fun testPrevenzioneTutorBurnout() {
        val ratings = mapOf(
            "student_l5" to RepresentativeRating("student_l5", didactic = 5, behavior = 2),
            "student_l1" to RepresentativeRating("student_l1", didactic = 1, behavior = 3)
        )

        // 1 mappa consecutiva -> penalità 80 pt
        val pen2 = SeatMapOptimizer.calculateTutorBurnoutPenalty("student_l5", "student_l1", ratings, consecutiveTutoringCount = 1)
        assertEquals(80, pen2)

        // 2 o più mappe consecutive -> penalità 150 pt
        val pen3 = SeatMapOptimizer.calculateTutorBurnoutPenalty("student_l5", "student_l1", ratings, consecutiveTutoringCount = 2)
        assertEquals(150, pen3)
    }

    @Test
    fun testPriorityPass() {
        val profileWithPriority = StudentProfile(userId = "s1", heightCm = 170, priorityPass = true)
        val normalProfile = StudentProfile(userId = "s2", heightCm = 175, priorityPass = false)

        // Prime tre file (row 0, 1, 2 — MAX_PRIORITY_ROW) assegnano +1000 pt
        for (row in 0..SeatMapOptimizer.MAX_PRIORITY_ROW) {
            assertEquals(
                1000,
                SeatMapOptimizer.calculatePriorityBonus(profileWithPriority, normalProfile, row = row),
                "Il priority pass deve valere +1000 pt in riga $row"
            )
        }

        // Oltre la terza fila applica penalità per mancato rispetto del priority pass
        val penaltyBeyond = SeatMapOptimizer.calculatePriorityBonus(
            profileWithPriority, normalProfile, row = SeatMapOptimizer.MAX_PRIORITY_ROW + 1
        )
        assertEquals(-1000, penaltyBeyond)
    }

    @Test
    fun testVincoloHardCoppiaVietataMaiPresenteInOutput() {
        val students = (1..10).map { User(id = "s$it", firstName = "S", lastName = "$it", username = "s$it") }
        // s1 e s2 si rifiutano reciprocamente in modo assoluto: non devono MAI finire nello stesso banco.
        val socialPreferences = mapOf(
            ("s1" to "s2") to SocialPreferenceScore.STRONG_REJECTION,
            ("s2" to "s1") to SocialPreferenceScore.STRONG_REJECTION
        )

        repeat(50) { i ->
            val assignments = SeatMapOptimizer.optimize(
                students = students,
                profiles = emptyMap(),
                ratings = emptyMap(),
                socialPreferences = socialPreferences,
                history = emptyList(),
                weights = OptimizerWeights(),
                isSmallClass = false,
                seed = i.toLong(),
                maxIterations = 200,
                maxNoImprovement = 100
            )

            val forbiddenDesk = assignments.firstOrNull { desk ->
                val ids = setOfNotNull(desk.studentAId, desk.studentBId)
                ids.containsAll(setOf("s1", "s2"))
            }
            assertTrue(forbiddenDesk == null, "La coppia vietata s1/s2 non deve mai comparire nello stesso banco (seed=$i)")
        }
    }

    @Test
    fun testBanchiDaTrioProduconoTreOccupantiPerBanco() {
        val students = (1..12).map { User(id = "s$it", firstName = "S", lastName = "$it", username = "s$it") }

        val assignments = SeatMapOptimizer.optimize(
            students = students,
            profiles = emptyMap(),
            ratings = emptyMap(),
            socialPreferences = emptyMap(),
            history = emptyList(),
            weights = OptimizerWeights(),
            isSmallClass = false,
            seed = 1L,
            maxIterations = 100,
            maxNoImprovement = 50,
            seatsPerDesk = SeatMapOptimizer.SEATS_PER_DESK_TRIO
        )

        // 12 studenti / 3 per banco = 4 banchi, tutti pieni (nessun vincolo -2/-2 da rispettare qui).
        assertEquals(4, assignments.size)
        assertTrue(assignments.all { it.studentAId != null && it.studentBId != null && it.studentCId != null })

        // Nessuno studente deve comparire due volte nella disposizione.
        val allIds = assignments.flatMap { listOfNotNull(it.studentAId, it.studentBId, it.studentCId) }
        assertEquals(students.size, allIds.toSet().size)
    }

    private val A2 = SocialPreferenceScore.STRONG_AFFINITY
    private val M2 = SocialPreferenceScore.STRONG_REJECTION
    private val M1 = SocialPreferenceScore.MILD_REJECTION

    @Test
    fun testSoddisfazioneDelSingoloInBaseAiCompagniDiBanco() {
        // Ogni voto verso il compagno di banco: +2 -> 100%, +1 -> 75%, 0 -> 50%, -1 -> 25%, -2 -> 0%.
        fun satisfactionOfPair(vote: SocialPreferenceScore): Double {
            val layout = listOf(DeskAssignment(0, 0, "a", "b"))
            // Solo "a" vota (e b resta neutro) -> e' l'unico studente valutato.
            return SeatMapOptimizer.voteSatisfaction(layout, mapOf(("a" to "b") to vote))!!.percentage
        }
        assertEquals(100.0, satisfactionOfPair(SocialPreferenceScore.STRONG_AFFINITY))
        assertEquals(75.0, satisfactionOfPair(SocialPreferenceScore.MEDIUM_AFFINITY))
        assertEquals(25.0, satisfactionOfPair(M1))
        assertEquals(0.0, satisfactionOfPair(M2))
    }

    @Test
    fun testSoddisfazioneIgnoraLePreferenzeSuChiNonSiedeAccanto() {
        // "a" vuole +2 con "c" ma siede con "b" (voto 0): conta solo b -> 50%, non 0% per "c" mancato.
        val layout = listOf(DeskAssignment(0, 0, "a", "b"), DeskAssignment(0, 1, "c", "d"))
        val prefs = mapOf(("a" to "c") to A2)
        val result = SeatMapOptimizer.voteSatisfaction(layout, prefs)!!
        assertEquals(50.0, result.percentage)
        assertEquals(1, result.evaluatedStudents)
        assertEquals(0, result.uncomfortableStudents)
    }

    @Test
    fun testSoddisfazioneMediaSuStudentiEConteggioDisagio() {
        val layout = listOf(DeskAssignment(0, 0, "a", "b"), DeskAssignment(0, 1, "c", "d"))
        val prefs = mapOf(
            ("a" to "b") to A2,  // a: 100%
            ("c" to "d") to M2   // c: 0%, e siede con chi ha rifiutato
        )
        val result = SeatMapOptimizer.voteSatisfaction(layout, prefs)!!
        assertEquals(50.0, result.percentage) // media di a (100) e c (0); b e d non hanno votato
        assertEquals(2, result.evaluatedStudents)
        assertEquals(1, result.uncomfortableStudents)
    }

    @Test
    fun testSoddisfazioneTrioFaLaMediaSuiDueCompagni() {
        val layout = listOf(DeskAssignment(0, 0, "a", "b", "c", seats = 3))
        // a siede con b (+2 -> 100%) e c (-2 -> 0%): media 50%, e' a disagio.
        val prefs = mapOf(("a" to "b") to A2, ("a" to "c") to M2)
        val result = SeatMapOptimizer.voteSatisfaction(layout, prefs)!!
        assertEquals(50.0, result.percentage)
        assertEquals(1, result.uncomfortableStudents)
    }

    @Test
    fun testSoddisfazioneNonCalcolabile() {
        val layout = listOf(DeskAssignment(0, 0, "a", "b"))
        assertEquals(null, SeatMapOptimizer.voteSatisfaction(layout, emptyMap()))
        // Il voto riguarda uno studente fuori dalla disposizione: non conta.
        assertEquals(null, SeatMapOptimizer.voteSatisfaction(layout, mapOf(("a" to "zz") to A2)))
        // Chi vota ma siede da solo non ha compagni da giudicare.
        val alone = listOf(DeskAssignment(0, 0, "a", null), DeskAssignment(0, 1, "b", "c"))
        assertEquals(null, SeatMapOptimizer.voteSatisfaction(alone, mapOf(("a" to "b") to A2)))
    }

    @Test
    fun testCapienzaBancoSopravviveAncheConMenoDiTreStudenti() {
        // Un solo studente in modalità trio: nessun banco ha un terzo occupante, ma la capienza
        // (che decide se disegnare il terzo posto nella mappa pubblicata) deve restare 3.
        val students = listOf(User(id = "s1", firstName = "S", lastName = "1", username = "s1"))

        fun seatsFor(seatsPerDesk: Int) = SeatMapOptimizer.optimize(
            students = students,
            profiles = emptyMap(),
            ratings = emptyMap(),
            socialPreferences = emptyMap(),
            history = emptyList(),
            weights = OptimizerWeights(),
            isSmallClass = true,
            seed = 1L,
            seatsPerDesk = seatsPerDesk
        ).map { it.seats }

        assertEquals(listOf(3), seatsFor(SeatMapOptimizer.SEATS_PER_DESK_TRIO))
        assertEquals(listOf(2), seatsFor(SeatMapOptimizer.SEATS_PER_DESK_PAIR))
    }

    @Test
    fun testBanchiDaTrioRispettanoIlVincoloHardCoppiaVietata() {
        val students = (1..12).map { User(id = "s$it", firstName = "S", lastName = "$it", username = "s$it") }
        // s1 rifiuta in modo assoluto sia s2 sia s3: nessuno dei due può mai finire al suo banco,
        // nemmeno come "terzo" di un trio altrimenti compatibile.
        val socialPreferences = mapOf(
            ("s1" to "s2") to SocialPreferenceScore.STRONG_REJECTION,
            ("s2" to "s1") to SocialPreferenceScore.STRONG_REJECTION,
            ("s1" to "s3") to SocialPreferenceScore.STRONG_REJECTION,
            ("s3" to "s1") to SocialPreferenceScore.STRONG_REJECTION
        )

        repeat(30) { i ->
            val assignments = SeatMapOptimizer.optimize(
                students = students,
                profiles = emptyMap(),
                ratings = emptyMap(),
                socialPreferences = socialPreferences,
                history = emptyList(),
                weights = OptimizerWeights(),
                isSmallClass = false,
                seed = i.toLong(),
                maxIterations = 200,
                maxNoImprovement = 100,
                seatsPerDesk = SeatMapOptimizer.SEATS_PER_DESK_TRIO
            )

            val violatingDesk = assignments.firstOrNull { desk ->
                val ids = setOfNotNull(desk.studentAId, desk.studentBId, desk.studentCId)
                ids.contains("s1") && (ids.contains("s2") || ids.contains("s3"))
            }
            assertTrue(violatingDesk == null, "s1 non deve mai condividere un banco da trio con s2 o s3 (seed=$i)")
        }
    }

    @Test
    fun testConsecutiveTutoringCount() {
        val ratings = mapOf(
            "tutor" to RepresentativeRating("tutor", didactic = 5, behavior = 2),
            "partnerN1" to RepresentativeRating("partnerN1", didactic = 1, behavior = 3),
            "partnerN2" to RepresentativeRating("partnerN2", didactic = 1, behavior = 3),
            "partnerN3" to RepresentativeRating("partnerN3", didactic = 3, behavior = 3) // non L1: interrompe la catena
        )

        val history = listOf(
            SeatMapHistoryRecord(mapIndex = 1, pairs = setOf("tutor" to "partnerN1"), deskAssignments = emptyMap()),
            SeatMapHistoryRecord(mapIndex = 2, pairs = setOf("tutor" to "partnerN2"), deskAssignments = emptyMap()),
            SeatMapHistoryRecord(mapIndex = 3, pairs = setOf("tutor" to "partnerN3"), deskAssignments = emptyMap())
        )

        // Le prime 2 mappe (N-1, N-2) sono tutoring 5+1 consecutivo; la terza (N-3) rompe la catena -> conteggio 2.
        val count = SeatMapOptimizer.computeConsecutiveTutoringCount("tutor", ratings, history)
        assertEquals(2, count)

        // Uno studente non di livello 5 non accumula mai burnout.
        val countNonTutor = SeatMapOptimizer.computeConsecutiveTutoringCount("partnerN1", ratings, history)
        assertEquals(0, countNonTutor)
    }

    @Test
    fun testScoreLayoutCablaTutteLePenalita() {
        val profiles = mapOf(
            "f1" to StudentProfile(userId = "f1", heightCm = 180),
            "f2" to StudentProfile(userId = "f2", heightCm = 180),
            "b1" to StudentProfile(userId = "b1", heightCm = 170),
            "b2" to StudentProfile(userId = "b2", heightCm = 170)
        )
        val ratings = mapOf(
            "f1" to RepresentativeRating("f1", didactic = 3, behavior = 5),
            "f2" to RepresentativeRating("f2", didactic = 3, behavior = 5),
            "b1" to RepresentativeRating("b1", didactic = 3, behavior = 5),
            "b2" to RepresentativeRating("b2", didactic = 3, behavior = 5)
        )
        val assignments = listOf(
            DeskAssignment(row = 0, column = 0, studentAId = "f1", studentBId = "f2"),
            DeskAssignment(row = 1, column = 0, studentAId = "b1", studentBId = "b2")
        )

        val breakdown = SeatMapOptimizer.scoreLayout(
            assignments = assignments,
            profiles = profiles,
            ratings = ratings,
            socialPreferences = emptyMap(),
            history = emptyList(),
            weights = OptimizerWeights(),
            isSmallClass = false
        )

        // Banco davanti e dietro entrambi a chiasso 5 nella stessa colonna -> -120 pt (magnitudine 120).
        assertEquals(120.0, breakdown.columnNoisePenalty)
        // Differenza altezza 10cm tra fila davanti e dietro -> 2 scaglioni da 15 pt = 30 pt
        // (penalità altezza dimezzata in v1.1.6: prima erano 2 scaglioni da 30 pt = 60 pt).
        assertEquals(30.0, breakdown.heightPenalty)
    }

    @Test
    fun testOptimizeMiglioraLoScoreRispettoAShuffleNaive() {
        val students = (1..12).map { User(id = "s$it", firstName = "S", lastName = "$it", username = "s$it") }
        val ratings = students.associate { it.id to RepresentativeRating(it.id, didactic = (it.id.removePrefix("s").toInt() % 5) + 1, behavior = 3) }
        val socialPreferences = mapOf(
            ("s1" to "s2") to SocialPreferenceScore.STRONG_AFFINITY,
            ("s2" to "s1") to SocialPreferenceScore.STRONG_AFFINITY,
            ("s3" to "s4") to SocialPreferenceScore.MILD_REJECTION,
            ("s4" to "s3") to SocialPreferenceScore.MILD_REJECTION
        )
        val weights = OptimizerWeights()

        fun naiveShuffleScore(seed: Long): Double {
            val shuffled = students.shuffled(kotlin.random.Random(seed)).chunked(2)
            val assignments = shuffled.mapIndexed { index, pair ->
                DeskAssignment(
                    row = index / SeatMapOptimizer.DEFAULT_DESKS_PER_ROW,
                    column = index % SeatMapOptimizer.DEFAULT_DESKS_PER_ROW,
                    studentAId = pair.getOrNull(0)?.id,
                    studentBId = pair.getOrNull(1)?.id
                )
            }
            return SeatMapOptimizer.scoreLayout(
                assignments, emptyMap(), ratings, socialPreferences, emptyList(), weights, isSmallClass = false
            ).total
        }

        val naiveAverage = (0 until 20).map { naiveShuffleScore(it.toLong()) }.average()

        val optimizedAssignments = SeatMapOptimizer.optimize(
            students = students,
            profiles = emptyMap(),
            ratings = ratings,
            socialPreferences = socialPreferences,
            history = emptyList(),
            weights = weights,
            isSmallClass = false,
            seed = 42L
        )
        val optimizedScore = SeatMapOptimizer.scoreLayout(
            optimizedAssignments, emptyMap(), ratings, socialPreferences, emptyList(), weights, isSmallClass = false
        ).total

        assertTrue(
            optimizedScore >= naiveAverage,
            "La ricerca locale ($optimizedScore) non dovrebbe fare peggio della media di shuffle casuali ($naiveAverage)"
        )
    }

    @Test
    fun laCoppiaDaSepararePenalizzaSoloQuelBanco() {
        val layout = listOf(
            DeskAssignment(row = 0, column = 0, studentAId = "marco", studentBId = "luca"),
            DeskAssignment(row = 0, column = 1, studentAId = "anna", studentBId = "sara")
        )
        fun discipline(pairs: Set<Pair<String, String>>) = SeatMapOptimizer.scoreLayout(
            layout, emptyMap(), emptyMap(), emptyMap(), emptyList(), OptimizerWeights(),
            isSmallClass = false, disciplinePairs = pairs
        ).discipline

        assertEquals(0.0, discipline(emptySet()))
        // In qualunque ordine sia stata segnata la coppia.
        assertEquals(SeatMapOptimizer.DISCIPLINE_PAIR_PENALTY.toDouble(), discipline(setOf("luca" to "marco")))
        // Marco con un altro compagno non e' penalizzato.
        assertEquals(0.0, discipline(setOf("marco" to "anna")))
    }

    @Test
    fun disposizionePersonalizzataRiempieEsattamenteGliIscritti() {
        assertEquals(listOf(3, 2, 2), SeatMapOptimizer.partitionRow(7, 3))
        assertEquals(listOf(3, 3, 2), SeatMapOptimizer.partitionRow(8, 3))
        assertEquals(listOf(2, 2, 2, 2), SeatMapOptimizer.partitionRow(8, 2))
        assertEquals(listOf(2, 2, 3), SeatMapOptimizer.partitionRow(7, 2))

        val students = (1..22).map { User(id = "s$it", firstName = "N$it", lastName = "C$it", username = "s$it") }
        val slots = SeatMapOptimizer.buildDeskSlots(listOf(8, 7, 7), SeatMapOptimizer.SEATS_PER_DESK_TRIO, students.size)
        assertEquals(22, slots.sumOf { it.seats })
        val layout = SeatMapOptimizer.optimize(
            students = students,
            profiles = emptyMap(),
            ratings = emptyMap(),
            socialPreferences = emptyMap(),
            history = emptyList(),
            weights = OptimizerWeights(),
            isSmallClass = false,
            seed = 7L,
            seatsPerDesk = SeatMapOptimizer.SEATS_PER_DESK_TRIO,
            slots = slots
        )
        val seated = layout.flatMap { listOfNotNull(it.studentAId, it.studentBId, it.studentCId) }
        assertEquals(22, seated.size)
        assertEquals(22, seated.toSet().size)
        // Le file hanno i posti richiesti.
        assertEquals(listOf(8, 7, 7), layout.groupBy { it.row }.toList().sortedBy { it.first }.map { (_, d) -> d.sumOf { it.seats } })
    }

    @Test
    fun postiInPiuSiTolgonoDaDietroSenzaSpezzareITrii() {
        // 3 persone in 3 file da 6: restano i trii davanti, il resto dei banchi sparisce.
        val slots = SeatMapOptimizer.buildDeskSlots(listOf(6, 6, 6), SeatMapOptimizer.SEATS_PER_DESK_TRIO, 3)
        assertEquals(1, slots.size)
        assertEquals(3, slots.first().seats)
        // 22 iscritti, 23 posti con trii: un solo trio diventa coppia, gli altri restano.
        val s2 = SeatMapOptimizer.buildDeskSlots(listOf(8, 8, 7), SeatMapOptimizer.SEATS_PER_DESK_TRIO, 22)
        assertEquals(22, s2.sumOf { it.seats })
        assertTrue(s2.count { it.seats == 3 } >= 4)
    }

    @Test
    fun swapDesksSpostaCoppiaNelVuotoConservandoLeCoordinate() {
        val layout = listOf(
            DeskAssignment(row = 0, column = 0, studentAId = "marco", studentBId = "luca"),
            DeskAssignment(row = 0, column = 1, studentAId = "anna", studentBId = "sara")
        )
        val emptyBench = DeskAssignment(row = 1, column = 0, studentAId = null, studentBId = null, seats = 3)
        val all = layout + emptyBench

        val swapped = SeatMapOptimizer.swapDesks(all, deskIndex1 = 0, deskIndex2 = 2)
        // La coppia viaggia col banco e ora sta alla posizione del vuoto; le coordinate restano
        // ancorate al posto della griglia, quindi si vede esattamente lo scambio voluto.
        val toVacantSpot = swapped.first { it.row to it.column == 1 to 0 }
        assertEquals("marco", toVacantSpot.studentAId)
        assertEquals("luca", toVacantSpot.studentBId)
        // Il banco trasportato e' quello di partenza: la capienza viaggia con gli occupanti.
        assertEquals(2, toVacantSpot.seats)
        // Dove stava la coppia restano solo posti vuoti: lo slot libero si e' spostato.
        val atOldPairSpot = swapped.first { it.row to it.column == 0 to 0 }
        assertNull(atOldPairSpot.studentAId)
        assertNull(atOldPairSpot.studentBId)
        // Gli altri banchi restano identici.
        val untouched = swapped.first { it.row to it.column == 0 to 1 }
        assertEquals("anna", untouched.studentAId)
        assertEquals("sara", untouched.studentBId)
        // Immutabile: la lista di partenza non cambia, e lo scambio si puo' annullare ruotando a ritroso.
        assertEquals("marco", all[0].studentAId)
        assertEquals(all, SeatMapOptimizer.swapDesks(swapped, deskIndex1 = 0, deskIndex2 = 2))
        // Indici uguali / fuori range: lista invariata, nessun crash.
        assertEquals(all, SeatMapOptimizer.swapDesks(all, 1, 1))
        assertEquals(all, SeatMapOptimizer.swapDesks(all, 0, 99))
    }

    @Test
    fun withVacantDesksMaterializzaIlBancoMancanteEPesaZero() {
        // 22 iscritti su 4 file da 3 coppie: 12 banchi nella griglia scelta, 2 posti avanzano, e
        // buildDeskSlots toglie l'ultimo banco dal fondo (11 banchi, vuoto in fondo).
        val slots = SeatMapOptimizer.fullDeskSlots(listOf(6, 6, 6, 6), SeatMapOptimizer.SEATS_PER_DESK_PAIR)
        assertEquals(12, slots.size)
        val generated = SeatMapOptimizer.buildDeskSlots(listOf(6, 6, 6, 6), SeatMapOptimizer.SEATS_PER_DESK_PAIR, 22)
        assertEquals(11, generated.size)

        val layout = generated.mapIndexed { index, slot ->
            DeskAssignment(
                row = slot.row, column = slot.column,
                studentAId = "s$index", studentBId = "t$index", seats = slot.seats
            )
        }
        val fullGrid = SeatMapOptimizer.withVacantDesks(layout, slots)
        val vacant = fullGrid.filter { it.studentAId == null && it.studentBId == null && it.studentCId == null }
        assertEquals(1, vacant.size)
        // Il banco mancante sta dove buildDeskSlots l'ha tolto: ultima coppia dell'ultima fila.
        assertEquals(3 to 2, vacant.first().row to vacant.first().column)
        // Idempotente: riapplicarla non aggiunge niente e non tocca i banchi gia' presenti.
        assertEquals(fullGrid, SeatMapOptimizer.withVacantDesks(fullGrid, slots))
        // Un banco gia' presente alle coordinate di uno slot resta com'e' (anche occupato).
        assertEquals("s0" to "t0", fullGrid.first { it.row to it.column == 0 to 0 }.let { it.studentAId to it.studentBId })
        // Le funzioni di punteggio ignorano i banchi vuoti: nessuna penalita' fantasma, nessun crash.
        fun total(assignments: List<DeskAssignment>) = SeatMapOptimizer.scoreLayout(
            assignments, emptyMap(), emptyMap(), emptyMap(), emptyList(),
            OptimizerWeights(), isSmallClass = false
        ).total
        assertEquals(total(layout), total(fullGrid))
    }
}
