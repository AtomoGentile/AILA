package circolareplus.algorithms

import circolareplus.domain.model.RepresentativeRating
import circolareplus.domain.model.SocialPreferenceScore
import circolareplus.domain.model.StudentProfile
import circolareplus.domain.model.User
import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.max
import kotlin.random.Random

/**
 * Risultato della disposizione calcolata dal SeatMapOptimizer.
 * @Serializable: viene pubblicata così com'è come JSON in /api/seat-map/publish.
 */
@Serializable
data class DeskAssignment(
    val row: Int,        // 0-indexed da davanti a dietro (0 = prima fila)
    val column: Int,     // 0-indexed da sinistra a destra
    val studentAId: String?,
    val studentBId: String?,
    // Terzo posto per i "banchi da trio" (SeatMapOptimizer.optimize(..., seatsPerDesk = 3)).
    // Default null: i banchi da coppia esistenti (storico, mappe già pubblicate) restano
    // validi senza bisogno di migrazione, sia lato client sia nel JSON già salvato sul server.
    val studentCId: String? = null,
    // Capienza del banco (2 = coppia, 3 = trio), salvata nel JSON pubblicato. Serve perché un
    // banco da trio può avere meno di tre occupanti (classe piccola, coppie vietate): dedurre
    // "trio" da studentCId != null faceva sparire il terzo posto in una mappa già pubblicata.
    // Default 2: le mappe pubblicate prima di questo campo restano banchi da coppia.
    val seats: Int = 2
)

/**
 * @Serializable (v1.1.6): le proposte NON ancora pubblicate vengono salvate come bozze nello
 * storage locale del Rappresentante (vedi LocalSettingsManager.saveSeatMapDraft), cosi'
 * uscendo dall'app senza pubblicare non si perdono. Solo i dati del risultato: tutto il resto
 * (pesi, storico, voti) resta fuori dalla bozza.
 */
@Serializable
data class SeatMapProposal(
    val id: String,
    val assignments: List<DeskAssignment>,
    val totalScore: Double,
    // null = nessun voto espresso: vedi SeatMapOptimizer.voteSatisfaction.
    val satisfaction: SeatMapOptimizer.VoteSatisfaction?,
    val socialScore: Double,
    val disciplinePenalty: Double,
    val didacticScore: Double,
    val heightPenalty: Double,
    val memoryPenalty: Double,
    val burnoutPenalty: Double,
    // Con default: le componenti sotto contribuiscono al totale ma non hanno un campo dedicato
    // fra le tre "voci principali" (sociale/didattica/disciplina) mostrate nelle schede.
    val priorityBonus: Double = 0.0,
    val columnNoisePenalty: Double = 0.0
)

/** One lexicographic order for search, ranking, saved proposals and recommendation badges. */
object SeatMapRanking {
    fun compare(
        scoreA: Double, satisfactionA: SeatMapOptimizer.VoteSatisfaction?,
        scoreB: Double, satisfactionB: SeatMapOptimizer.VoteSatisfaction?
    ): Int {
        val score = scoreA.compareTo(scoreB)
        if (score != 0) return score
        val discomfort = (satisfactionB?.uncomfortableStudents ?: Int.MAX_VALUE)
            .compareTo(satisfactionA?.uncomfortableStudents ?: Int.MAX_VALUE)
        if (discomfort != 0) return discomfort
        return (satisfactionA?.percentage ?: Double.NEGATIVE_INFINITY)
            .compareTo(satisfactionB?.percentage ?: Double.NEGATIVE_INFINITY)
    }

    fun compare(a: SeatMapProposal, b: SeatMapProposal): Int =
        compare(a.totalScore, a.satisfaction, b.totalScore, b.satisfaction)

    val bestFirst: Comparator<SeatMapProposal> = Comparator { a, b -> compare(b, a) }
}

/** @Serializable:una mappa dello storico puo' comparire dentro una bozza (input dell'ottimizzatore). */
@Serializable
data class SeatMapHistoryRecord(
    val mapIndex: Int, // 1 for N-1, 2 for N-2, 3 for N-3, 4 for N-4
    val pairs: Set<Pair<String, String>>,
    val deskAssignments: Map<String, Pair<Int, Int>>, // studentId -> (row, col)
    val publishedAt: String? = null,
    val publicationNumber: Int? = null,
    val id: String? = null
)

@Serializable
data class SeatRowRotationReset(
    val studentId: String,
    val resetAt: String,
    val lastMapId: String? = null,
    val lastMapPublishedAt: String? = null
)

@Serializable
data class SeatMapRotationPolicy(
    val rowCycleMaps: Int? = null,
    val companionWaitMaps: Int = 4
)

@Serializable
data class OptimizerWeights(
    val wSocial: Double = 1.0,      // Range 0.5 - 1.5
    val wDiscipline: Double = 1.0,  // Range 0.5 - 1.5
    val wDidactic: Double = 1.0     // Range 0.5 - 1.5
) {
    init {
        require(wSocial in 0.5..1.5)
        require(wDiscipline in 0.5..1.5)
        require(wDidactic in 0.5..1.5)
    }
}

/**
 * Motore di ottimizzazione per la Mappa Posti Aula (Specifica v2.6 / v3.0 Master)
 */
object SeatMapOptimizer {

    /**
     * Calcolo Matrice Sociale (S) e blindatura rifiuti
     */
    fun calculateSocialScore(scoreAtoB: SocialPreferenceScore, scoreBtoA: SocialPreferenceScore): Int {
        val a = scoreAtoB.value
        val b = scoreBtoA.value

        // Doppio Rifiuto Assoluto (-2 / -2)
        if (a == -2 && b == -2) return -1000

        // Rifiuto Singolo Assoluto (-2 / QUALSIASI)
        if (a == -2 || b == -2) return -500

        // Conflitto Medio (-1 / -1)
        if (a == -1 && b == -1) return -100

        // Rifiuto Lieve Unilaterale (-1 con 0 o +1)
        if ((a == -1 && (b == 0 || b == 1)) || (b == -1 && (a == 0 || a == 1))) return -40

        // Match Reciproco Massimo (+2 / +2)
        if (a == 2 && b == 2) return 90

        // Match Asimmetrico Forte (+2 / +1 o +1 / +2)
        if ((a == 2 && b == 1) || (a == 1 && b == 2)) return 65

        // Match Reciproco Medio (+1 / +1)
        if (a == 1 && b == 1) return 40

        // Unilaterale Massimo (+2 / 0 o 0 / +2)
        if ((a == 2 && b == 0) || (a == 0 && b == 2)) return 20

        // Unilaterale Medio (+1 / 0 o 0 / +1)
        if ((a == 1 && b == 0) || (a == 0 && b == 1)) return 10

        // Indifferenza Reciproca (0 / 0)
        return 0
    }

    /**
     * Calcolo Matrice Didattica (D) & Tutoring
     */
    fun calculateDidacticScore(levelA: Int, levelB: Int): Int {
        val pair = listOf(levelA, levelB).sortedDescending()
        val high = pair[0]
        val low = pair[1]

        return when {
            // Tutoring Diretto (5+1, 4+1)
            (high == 5 && low == 1) || (high == 4 && low == 1) -> 25
            // Pari Eccellenti (5+5)
            high == 5 && low == 5 -> 25
            // Pari Alti (5+4, 4+4)
            (high == 5 && low == 4) || (high == 4 && low == 4) -> 20
            // Tutoring Leggero (5+2: +20pt, 4+2: +15pt)
            high == 5 && low == 2 -> 20
            high == 4 && low == 2 -> 15
            // Supporto Didattico (5+3, 4+3, 3+1)
            (high == 5 && low == 3) || (high == 4 && low == 3) || (high == 3 && low == 1) -> 15
            // Pari Medi / Supporto Lieve (3+3, 3+2)
            (high == 3 && low == 3) || (high == 3 && low == 2) -> 10
            // Pari Bassi (2+2)
            high == 2 && low == 2 -> 0
            // Debole / Rischio Stallo (2+1)
            high == 2 && low == 1 -> -15
            // Stallo Didattico Assoluto (1+1)
            high == 1 && low == 1 -> -40
            else -> 0
        }
    }

    /**
     * Penalità Chiasso / Disciplina (C)
     */
    fun calculateDeskNoisePenalty(noiseA: Int, noiseB: Int): Int {
        return if (noiseA == 5 && noiseB == 5) {
            -180 // Azzera qualsiasi match +2/+2
        } else if ((noiseA == 5 && noiseB in 1..2) || (noiseB == 5 && noiseA in 1..2)) {
            0    // Bilanciamento virtuoso
        } else {
            0
        }
    }

    /**
     * Penalita' per una coppia segnata dal Rappresentante come "da separare per disciplina":
     * insieme fanno caos anche se separatamente vanno bene, cosa che il voto per persona non sa
     * dire. Stesso peso del doppio 5 di comportamento, e come quello non e' un divieto: con la
     * rotazione mensile l'ottimizzatore deve poter variare, e un vincolo rigido in piu' su una
     * classe piccola restringerebbe troppo le disposizioni possibili.
     */
    const val DISCIPLINE_PAIR_PENALTY = -180

    fun calculateColumnNoisePenalty(noiseFront: Int, noiseBack: Int): Int {
        return if (noiseFront == 5 && noiseBack == 5) -120 else 0
    }

    /**
     * Penalità Altezza a Scalare (Paltezza)
     * Paltezza = max(0, floor((Hdavanti - Hdietro) / 5)) * 15 pt
     * Penalità altezza dimezzata in v1.1.6 (da 30 a 15 pt per scaglione di 5 cm): 30 pt
     * rendeva l'altezza troppo dominante rispetto a sociale/didattica/chiasso.
     */
    fun calculateHeightPenalty(heightFrontCm: Int, heightBackCm: Int): Int {
        val diff = heightFrontCm - heightBackCm
        if (diff <= 0) return 0
        val steps = diff / 5
        return steps * HEIGHT_PENALTY_PER_STEP
    }

    /** Punti per scaglione di 5 cm di altezza in più davanti (dimezzati in v1.1.6: era 30). */
    const val HEIGHT_PENALTY_PER_STEP = 15

    /**
     * Prevenzione Tutor Burnout (Pburnout) per studenti Livello 5
     * 2 mappe consecutive in tutoring (5+1): -80 pt
     * 3 mappe consecutive: -150 pt (forzatura a riposo didattico con L4 o L5)
     */
    fun calculateTutorBurnoutPenalty(
        studentId: String,
        partnerId: String,
        ratings: Map<String, RepresentativeRating>,
        consecutiveTutoringCount: Int
    ): Int {
        val rA = ratings[studentId] ?: return 0
        val rB = ratings[partnerId] ?: return 0

        val isTutoring5_1 = (rA.didactic == 5 && rB.didactic == 1) || (rB.didactic == 5 && rA.didactic == 1)
        if (!isTutoring5_1) return 0

        return when {
            consecutiveTutoringCount >= 2 -> 150
            consecutiveTutoringCount == 1 -> 80
            else -> 0
        }
    }

    /**
     * Penalità Memoria Storica (Pmemoria) su 4 Mappe
     * N-1: -300 pt ripetizione coppia, -150 pt stesso banco, -60 pt prima fila / -30 pt altre
     * N-2: -200 pt coppia, -100 pt stesso banco
     * N-3: -100 pt coppia, -50 pt stesso banco
     * N-4: -50 pt coppia, -25 pt stesso banco
     * Se classe < 22 studenti e media d'aula negativa: abbattimento del 50%
     */
    fun calculateMemoryPenalty(
        studentAId: String,
        studentBId: String,
        deskRow: Int,
        deskCol: Int,
        history: List<SeatMapHistoryRecord>,
        isSmallClass: Boolean = false
    ): Int {
        var totalPenalty = pairRepeatPenalty(studentAId, studentBId, history) +
            occupantDeskHistoryPenalty(studentAId, deskRow, deskCol, history) +
            occupantDeskHistoryPenalty(studentBId, deskRow, deskCol, history)

        if (isSmallClass) {
            totalPenalty = (totalPenalty * 0.5).toInt()
        }

        return totalPenalty
    }

    /**
     * Componente "erano una coppia" della penalità memoria: [studentAId] e [studentBId] sedevano
     * insieme (stesso banco) in una delle ultime 4 mappe. Fattorizzata fuori da
     * [calculateMemoryPenalty] perché nei banchi da trio va sommata una volta per OGNI coppia
     * possibile del banco (A-B, A-C, B-C: tre fatti storici distinti, nessun doppio conteggio),
     * mentre [occupantDeskHistoryPenalty] — l'altra componente, legata al singolo studente e non
     * alla coppia — va sommata una volta sola per studente, non per coppia in cui compare.
     */
    private fun pairRepeatPenalty(studentAId: String, studentBId: String, history: List<SeatMapHistoryRecord>): Int {
        val pairAB = studentAId to studentBId
        val pairBA = studentBId to studentAId
        var total = 0
        for (record in history) {
            if (record.pairs.contains(pairAB) || record.pairs.contains(pairBA)) {
                total += when (record.mapIndex) {
                    1 -> 300 // N-1
                    2 -> 200 // N-2
                    3 -> 100 // N-3
                    4 -> 50  // N-4
                    else -> 0
                }
            }
        }
        return total
    }

    /**
     * Componente "ero già a QUESTO banco fisico" della penalità memoria (più il bonus negativo di
     * "stessa fila" per N-1): dipende solo da [studentId] e dalla posizione del banco, non da chi
     * gli siede accanto. Vedi il commento su [pairRepeatPenalty] per il perché della separazione.
     */
    private fun occupantDeskHistoryPenalty(
        studentId: String,
        deskRow: Int,
        deskCol: Int,
        history: List<SeatMapHistoryRecord>
    ): Int {
        val deskPos = deskRow to deskCol
        var total = 0
        for (record in history) {
            val pos = record.deskAssignments[studentId]
            if (pos == deskPos) {
                total += when (record.mapIndex) {
                    1 -> 150 // N-1
                    2 -> 100 // N-2
                    3 -> 50  // N-3
                    4 -> 25  // N-4
                    else -> 0
                }
            }
            if (record.mapIndex == 1 && pos?.first == deskRow) {
                total += if (deskRow == 0) 60 else 30
            }
        }
        return total
    }

    /**
     * Priority Pass Bonus: +1000 pt per assegnazione entro le prime 3 file (row 0-indexed, quindi
     * righe 0, 1, 2), penalità severa se il priority pass c'è ma l'assegnazione è più indietro.
     * In precedenza il vincolo era "sempre e solo la prima fila" (row == 0); allargato su richiesta
     * a "prima, seconda o terza fila" per lasciare più margine all'ottimizzatore.
     */
    fun calculatePriorityBonus(profileA: StudentProfile?, profileB: StudentProfile?, row: Int): Int {
        var bonus = 0
        if (row <= MAX_PRIORITY_ROW) {
            if (profileA?.priorityPass == true) bonus += 1000
            if (profileB?.priorityPass == true) bonus += 1000
        } else {
            // Penalità severa se ha il priority pass ma è oltre la terza fila
            if (profileA?.priorityPass == true) bonus -= 1000
            if (profileB?.priorityPass == true) bonus -= 1000
        }
        return bonus
    }

    /**
     * Generalizza [calculatePriorityBonus] a un numero qualunque di occupanti del banco (coppia
     * o trio): stessa logica per ciascuno, un bonus/malus indipendente per persona invece che
     * incastrato in una firma a due parametri fissi.
     */
    private fun calculatePriorityBonusForOccupants(profiles: List<StudentProfile?>, row: Int): Int {
        var bonus = 0
        for (profile in profiles) {
            if (profile?.priorityPass != true) continue
            bonus += if (row <= MAX_PRIORITY_ROW) 1000 else -1000
        }
        return bonus
    }

    /** Riga massima (0-indexed) considerata valida per il Priority Pass: 2 = terza fila. */
    const val MAX_PRIORITY_ROW = 2

    /** Numero di banchi per fila usato in generazione (valore fisso, isolato per essere ritarabile in futuro). */
    const val DEFAULT_DESKS_PER_ROW = 3

    const val DEFAULT_MAX_ITERATIONS = 3000
    const val DEFAULT_MAX_NO_IMPROVEMENT = 600

    /**
     * Divieto Assoluto: true se A e B si rifiutano reciprocamente con -2/-2. Una disposizione che
     * affianca questa coppia nello stesso banco non deve MAI essere accettata dall'ottimizzatore,
     * indipendentemente dallo score (che pure la penalizza pesantemente con -1000, ma questo da solo
     * non basta a impedirla in modo strutturale).
     */
    fun isForbiddenPair(
        studentAId: String,
        studentBId: String,
        socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>
    ): Boolean {
        val aToB = socialPreferences[studentAId to studentBId]?.value ?: 0
        val bToA = socialPreferences[studentBId to studentAId]?.value ?: 0
        return aToB == -2 && bToA == -2
    }

    private fun hasForbiddenPairAtDesk(
        desk: DeskAssignment,
        socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>
    ): Boolean = deskPairIds(desk).any { (a, b) -> isForbiddenPair(a, b, socialPreferences) }

    /** Occupanti effettivi di un banco (2 per una coppia, fino a 3 per un trio), posti vuoti esclusi. */
    private fun deskOccupantIds(desk: DeskAssignment): List<String> =
        listOfNotNull(desk.studentAId, desk.studentBId, desk.studentCId)

    /** Tutte le coppie possibili fra gli occupanti di un banco: una sola (A,B) per una coppia,
     * tre — (A,B), (A,C), (B,C) — per un trio. Ogni funzione di punteggio "a coppia" esistente
     * (sociale, didattica, disciplina, burnout, ripetizione storica) viene sommata su ognuna: è
     * così che l'algoritmo resta lo stesso, solo applicato a più coppie per banco. */
    private fun deskPairIds(desk: DeskAssignment): List<Pair<String, String>> {
        val ids = deskOccupantIds(desk)
        if (ids.size < 2) return emptyList()
        val pairs = mutableListOf<Pair<String, String>>()
        for (i in ids.indices) {
            for (j in (i + 1) until ids.size) {
                pairs.add(ids[i] to ids[j])
            }
        }
        return pairs
    }

    /**
     * Conta quante mappe consecutive (a partire da N-1, indietro nel tempo) vedono [studentId]
     * (livello didattico 5) appaiato con un compagno di livello 1, usando i rating ATTUALI come
     * proxy dei rating storici (lo storico non persiste i rating al momento della pubblicazione,
     * solo le coppie e i banchi — vedi [SeatMapHistoryRecord]). Si ferma al primo "buco".
     */
    fun computeConsecutiveTutoringCount(
        studentId: String,
        ratings: Map<String, RepresentativeRating>,
        history: List<SeatMapHistoryRecord>
    ): Int {
        val myRating = ratings[studentId] ?: return 0
        if (myRating.didactic != 5) return 0

        var count = 0
        for (mapIndex in 1..4) {
            val record = history.firstOrNull { it.mapIndex == mapIndex } ?: break
            val pair = record.pairs.firstOrNull { it.first == studentId || it.second == studentId } ?: break
            val partnerId = if (pair.first == studentId) pair.second else pair.first
            val partnerRating = ratings[partnerId] ?: break
            if (partnerRating.didactic != 1) break
            count++
        }
        return count
    }

    private fun deskAvgBehavior(desk: DeskAssignment, ratings: Map<String, RepresentativeRating>): Int? {
        val values = deskOccupantIds(desk).mapNotNull { ratings[it]?.behavior }
        return if (values.isEmpty()) null else values.sum() / values.size
    }

    private fun deskAvgHeight(desk: DeskAssignment, profiles: Map<String, StudentProfile>): Int? {
        val values = deskOccupantIds(desk).mapNotNull { profiles[it]?.heightCm }
        return if (values.isEmpty()) null else values.sum() / values.size
    }

    @Serializable
    data class ScoreBreakdown(
        val social: Double,
        val discipline: Double,
        val didactic: Double,
        val heightPenalty: Double,
        val columnNoisePenalty: Double,
        val memoryPenalty: Double,
        val burnoutPenalty: Double,
        val priorityBonus: Double,
        val total: Double,
        val hasForbiddenPair: Boolean
    )

    /**
     * Calcola il punteggio completo di una disposizione, cablando TUTTE le penalità della
     * specifica (incluse quelle storicamente mai invocate in produzione: altezza, chiasso di
     * colonna, burnout tutor).
     */
    fun scoreLayout(
        assignments: List<DeskAssignment>,
        profiles: Map<String, StudentProfile>,
        ratings: Map<String, RepresentativeRating>,
        socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>,
        history: List<SeatMapHistoryRecord>,
        weights: OptimizerWeights,
        isSmallClass: Boolean,
        /** Coppie da separare per disciplina, in un ordine qualsiasi (vedi [DISCIPLINE_PAIR_PENALTY]). */
        disciplinePairs: Set<Pair<String, String>> = emptySet()
    ): ScoreBreakdown {
        var social = 0.0
        var discipline = 0.0
        var didactic = 0.0
        var memory = 0.0
        var priority = 0.0
        var burnout = 0.0
        var height = 0.0
        var columnNoise = 0.0
        var hasForbiddenPair = false

        val byPosition = assignments.associateBy { it.row to it.column }

        for (desk in assignments) {
            val occupantIds = deskOccupantIds(desk)
            // Ogni coppia possibile del banco (una sola per una coppia, tre per un trio) prende
            // esattamente lo stesso trattamento di prima: stesse funzioni pairwise, sommate.
            for ((a, b) in deskPairIds(desk)) {
                val prefAtoB = socialPreferences[a to b] ?: SocialPreferenceScore.NEUTRAL
                val prefBtoA = socialPreferences[b to a] ?: SocialPreferenceScore.NEUTRAL
                social += calculateSocialScore(prefAtoB, prefBtoA)
                if (isForbiddenPair(a, b, socialPreferences)) hasForbiddenPair = true

                if ((a to b) in disciplinePairs || (b to a) in disciplinePairs) {
                    discipline += DISCIPLINE_PAIR_PENALTY
                }

                val ratA = ratings[a]
                val ratB = ratings[b]
                if (ratA != null && ratB != null) {
                    didactic += calculateDidacticScore(ratA.didactic, ratB.didactic)
                    discipline += calculateDeskNoisePenalty(ratA.behavior, ratB.behavior)

                    if (ratA.didactic == 5 && ratB.didactic == 1) {
                        burnout += calculateTutorBurnoutPenalty(a, b, ratings, computeConsecutiveTutoringCount(a, ratings, history))
                    } else if (ratB.didactic == 5 && ratA.didactic == 1) {
                        burnout += calculateTutorBurnoutPenalty(b, a, ratings, computeConsecutiveTutoringCount(b, ratings, history))
                    }
                }
            }

            // Penalità memoria: componente "erano insieme" per coppia + componente "già a questo
            // banco" per singolo occupante (vedi i commenti su pairRepeatPenalty/
            // occupantDeskHistoryPenalty per il perché sono tenute separate).
            var deskMemory = deskPairIds(desk).sumOf { (a, b) -> pairRepeatPenalty(a, b, history) } +
                occupantIds.sumOf { occupantDeskHistoryPenalty(it, desk.row, desk.column, history) }
            if (isSmallClass) deskMemory = (deskMemory * 0.5).toInt()
            memory += deskMemory

            priority += calculatePriorityBonusForOccupants(occupantIds.map { profiles[it] }, desk.row)

            // Confronto col banco immediatamente davanti nella stessa colonna (chiasso/altezza a scalare).
            val deskFront = byPosition[desk.row - 1 to desk.column]
            if (deskFront != null) {
                val noiseFront = deskAvgBehavior(deskFront, ratings)
                val noiseBack = deskAvgBehavior(desk, ratings)
                if (noiseFront != null && noiseBack != null) {
                    // calculateColumnNoisePenalty restituisce un valore <= 0: lo riportiamo a magnitudine positiva.
                    columnNoise += -calculateColumnNoisePenalty(noiseFront, noiseBack)
                }

                val heightFront = deskAvgHeight(deskFront, profiles)
                val heightBack = deskAvgHeight(desk, profiles)
                if (heightFront != null && heightBack != null) {
                    height += calculateHeightPenalty(heightFront, heightBack)
                }
            }
        }

        val total = (social * weights.wSocial) +
                (discipline * weights.wDiscipline) +
                (didactic * weights.wDidactic) -
                memory - height - burnout - columnNoise + priority

        return ScoreBreakdown(
            social = social,
            discipline = discipline,
            didactic = didactic,
            heightPenalty = height,
            columnNoisePenalty = columnNoise,
            memoryPenalty = memory,
            burnoutPenalty = burnout,
            priorityBonus = priority,
            total = total,
            hasForbiddenPair = hasForbiddenPair
        )
    }

    /**
     * Soddisfazione media degli studenti di una disposizione.
     * @property percentage 0-100, media delle soddisfazioni dei singoli studenti valutati.
     * @property evaluatedStudents studenti che hanno votato e siedono con almeno un compagno.
     * @property uncomfortableStudents fra questi, quanti siedono con almeno una persona che hanno
     * votato in negativo (-1 o -2).
     */
    @Serializable
    data class VoteSatisfaction(val percentage: Double, val evaluatedStudents: Int, val uncomfortableStudents: Int)

    /**
     * Soddisfazione stimata di una disposizione, calcolata sul SINGOLO studente: ciascuno guarda
     * solo i compagni con cui siede davvero, non l'insieme di tutte le sue preferenze (che in un
     * banco da due o tre non possono essere soddisfatte in blocco).
     *
     * Ogni compagno di banco vale in base al voto dato dallo studente: +2 = 100%, +1 = 75%,
     * 0 = 50%, -1 = 25%, -2 = 0% (lineare, `(voto + 2) / 4`). La soddisfazione dello studente è la
     * media sui suoi compagni (uno in un banco da coppia, fino a due in un trio); quella della
     * disposizione è la media sugli studenti valutati.
     *
     * Sono valutati solo gli studenti che hanno espresso almeno un voto (diverso da 0) su
     * qualcuno seduto in disposizione, e che siedono con almeno un compagno: chi non ha votato
     * varrebbe un 50% "neutro" che diluisce la media senza dire nulla, chi siede solo non ha
     * compagni da giudicare.
     *
     * Volutamente NON dipende da pesi dei cursori, modalità coppia/trio, storico, altezza, chiasso,
     * didattica o Priority Pass. Ritorna null se nessuno studente è valutabile ("non calcolabile" è
     * più onesto di un 0% o un 100% inventato).
     */
    fun voteSatisfaction(
        assignments: List<DeskAssignment>,
        socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>
    ): VoteSatisfaction? {
        val seated = assignments.flatMap { deskOccupantIds(it) }.toSet()
        val voters = socialPreferences
            .filter { (pair, score) -> score.value != 0 && pair.first in seated && pair.second in seated }
            .keys.map { it.first }.toSet()

        var evaluated = 0
        var uncomfortable = 0
        var sumOfSatisfactions = 0.0
        for (desk in assignments) {
            val occupants = deskOccupantIds(desk)
            for (student in occupants) {
                if (student !in voters) continue
                val mates = occupants.filter { it != student }
                if (mates.isEmpty()) continue
                val votes = mates.map { (socialPreferences[student to it]?.value ?: 0) }
                sumOfSatisfactions += votes.map { (it + 2) / 4.0 }.average()
                evaluated++
                if (votes.any { it < 0 }) uncomfortable++
            }
        }
        if (evaluated == 0) return null
        return VoteSatisfaction(sumOfSatisfactions / evaluated * 100.0, evaluated, uncomfortable)
    }

    /** Numero di posti per banco supportati dall'algoritmo: coppia (default, storico) o trio. */
    const val SEATS_PER_DESK_PAIR = 2
    const val SEATS_PER_DESK_TRIO = 3

    /**
     * Riferimento a un singolo posto di un banco: usato dalla ricerca locale e dall'editor
     * manuale. `seatIndex` 0/1/2 corrisponde a studentAId/studentBId/studentCId — prima era un
     * `isSeatA: Boolean` che copriva solo i banchi da coppia, generalizzato a un indice per
     * supportare anche il terzo posto dei banchi da trio.
     */
    data class SeatRef(val deskIndex: Int, val seatIndex: Int) {
        fun studentId(assignments: List<DeskAssignment>): String? {
            val desk = assignments[deskIndex]
            return when (seatIndex) {
                0 -> desk.studentAId
                1 -> desk.studentBId
                else -> desk.studentCId
            }
        }
    }

    private fun withSeat(desk: DeskAssignment, seatIndex: Int, studentId: String?): DeskAssignment =
        when (seatIndex) {
            0 -> desk.copy(studentAId = studentId)
            1 -> desk.copy(studentBId = studentId)
            else -> desk.copy(studentCId = studentId)
        }

    /** Tutti i posti esistenti (occupati o vuoti) della disposizione, [seatsPerDesk] per banco:
     * 2 per i banchi da coppia, 3 per i banchi da trio. Usata dalla ricerca locale per scegliere
     * a caso due posti da scambiare — mai il terzo posto quando si genera in modalità coppia,
     * altrimenti l'ottimizzatore "inventerebbe" trii anche quando non richiesto. */
    private fun allSeats(assignments: List<DeskAssignment>, seatsPerDesk: Int): List<SeatRef> =
        assignments.flatMapIndexed { deskIndex, desk ->
            // Con una disposizione personalizzata i banchi hanno capienze diverse (coppie e trii
            // nella stessa mappa): vale la capienza del banco, non quella richiesta in generale.
            (0 until (if (desk.seats in 0..SEATS_PER_DESK_TRIO) desk.seats else seatsPerDesk))
                .map { SeatRef(deskIndex, it) }
        }

    /** Scambia gli occupanti di due posti (anche di banchi diversi, anche il terzo posto di un
     * trio). Usata sia dalla ricerca locale sia dall'editor manuale (swap-by-tap) per applicare
     * uno scambio scelto dall'utente. */
    fun swapSeats(assignments: List<DeskAssignment>, seat1: SeatRef, seat2: SeatRef): List<DeskAssignment> {
        if (seat1 == seat2) return assignments

        if (seat1.deskIndex == seat2.deskIndex) {
            // Stesso banco: scambiare due posti equivale a invertirli fra loro.
            val desk = assignments[seat1.deskIndex]
            val student1 = seat1.studentId(assignments)
            val student2 = seat2.studentId(assignments)
            val swappedDesk = withSeat(withSeat(desk, seat1.seatIndex, student2), seat2.seatIndex, student1)
            return assignments.toMutableList().also { it[seat1.deskIndex] = swappedDesk }
        }

        val student1 = seat1.studentId(assignments)
        val student2 = seat2.studentId(assignments)
        return assignments.mapIndexed { index, desk ->
            when (index) {
                seat1.deskIndex -> withSeat(desk, seat1.seatIndex, student2)
                seat2.deskIndex -> withSeat(desk, seat2.seatIndex, student1)
                else -> desk
            }
        }
    }

    /** Un banco della disposizione richiesta dal Rappresentante: dove sta e quanti posti ha. */
    @Serializable
    data class DeskSlot(val row: Int, val column: Int, val seats: Int)

    /**
     * Divide una fila di [n] posti in banchi da 2 o 3, il piu' vicino possibile al tipo
     * preferito ([preferred]): con trii, 7 posti diventano 3+2+2 e 8 diventano 3+3+2; con
     * coppie, 8 diventano 2+2+2+2 e 7 diventano 2+2+3. Mai banchi singoli (n >= 2).
     */
    fun partitionRow(n: Int, preferred: Int): List<Int> {
        if (n <= 0) return emptyList()
        if (n < 4) return listOf(n.coerceAtLeast(2))
        return if (preferred >= SEATS_PER_DESK_TRIO) {
            val desks = (n + 2) / 3
            val base = n / desks
            val extra = n % desks
            List(desks) { if (it < extra) base + 1 else base }
        } else {
            val desks = n / 2
            List(desks) { if (n % 2 == 1 && it == desks - 1) 3 else 2 }
        }
    }

    /**
     * Banchi di una disposizione personalizzata: [rowSeats] sono i posti di ogni fila (da davanti
     * a dietro), [preferred] il tipo di banco preferito. Se i posti superano gli studenti, i trii
     * dell'ultima fila diventano coppie (da dietro verso davanti) finche' i conti tornano; i posti
     * che avanzano restano vuoti. Se non bastano, [IllegalArgumentException].
     */
    fun buildDeskSlots(rowSeats: List<Int>, preferred: Int, studentCount: Int): List<DeskSlot> {
        val capacity = rowSeats.sumOf { it }
        require(capacity >= studentCount) {
            "Posti insufficienti: la disposizione ne ha $capacity, ma gli iscritti sono $studentCount"
        }
        val slots = mutableListOf<DeskSlot>()
        rowSeats.forEachIndexed { row, seats ->
            partitionRow(seats, preferred).forEachIndexed { column, size -> slots.add(DeskSlot(row, column, size)) }
        }
        // Posti in piu': si tolgono da dietro, banco per banco (un banco intero se il surplus lo
        // copre, un trio diventa coppia per l'ultimo posto). Cosi' gli studenti restano nei banchi
        // davanti e non vengono sparsi in posti vuoti, e i trii dei primi banchi restano trii.
        var surplus = capacity - studentCount
        while (surplus > 0 && slots.isNotEmpty()) {
            val last = slots.last()
            if (surplus >= last.seats) {
                surplus -= last.seats
                slots.removeAt(slots.lastIndex)
            } else if (last.seats == SEATS_PER_DESK_TRIO) {
                slots[slots.lastIndex] = last.copy(seats = SEATS_PER_DESK_PAIR)
                surplus -= 1
            } else {
                // Un posto solo di troppo e l'ultimo banco e' una coppia: l'ultimo trio la assorbe.
                val trio = slots.indexOfLast { it.seats == SEATS_PER_DESK_TRIO }
                if (trio < 0) break
                slots[trio] = slots[trio].copy(seats = SEATS_PER_DESK_PAIR)
                surplus -= 1
            }
        }
        return slots
    }

    /**
     * Disposizione iniziale sui banchi dati: studenti mescolati, assegnati posto per posto
     * evitando le coppie vietate quando possibile. Nessuno resta fuori: chi non trova un posto
     * compatibile va in un posto libero qualsiasi (la ricerca locale poi lo sposta).
     */
    private fun buildInitialLayoutFromSlots(
        students: List<User>,
        socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>,
        random: Random,
        slots: List<DeskSlot>
    ): List<DeskAssignment> {
        val queue = students.shuffled(random).toMutableList()
        val desks = slots.map { slot ->
            val members = mutableListOf<User>()
            while (members.size < slot.seats && queue.isNotEmpty()) {
                val idx = queue.indexOfFirst { c -> members.none { isForbiddenPair(it.id, c.id, socialPreferences) } }
                if (idx < 0) break
                members.add(queue.removeAt(idx))
            }
            DeskAssignment(
                row = slot.row, column = slot.column,
                studentAId = members.getOrNull(0)?.id,
                studentBId = members.getOrNull(1)?.id,
                studentCId = members.getOrNull(2)?.id,
                seats = slot.seats
            )
        }.toMutableList()
        // Chi e' rimasto in coda (incompatibile con tutti i banchi visti): primo posto libero.
        for (student in queue) {
            val di = desks.indexOfFirst { d ->
                (d.studentAId == null) || (d.studentBId == null) || (d.seats >= 3 && d.studentCId == null)
            }
            if (di < 0) break
            val d = desks[di]
            desks[di] = when {
                d.studentAId == null -> d.copy(studentAId = student.id)
                d.studentBId == null -> d.copy(studentBId = student.id)
                else -> d.copy(studentCId = student.id)
            }
        }
        return desks
    }

    /**
     * Costruisce la disposizione iniziale: shuffle deterministico (seed) + raggruppamento
     * sequenziale a gruppi di [groupSize] (2 per i banchi da coppia, 3 per i banchi da trio) con
     * "repair pass" che salta i candidati che formerebbero una coppia vietata (-2/-2) con
     * QUALUNQUE membro già scelto per il gruppo, cercando il primo compagno compatibile più avanti
     * in coda. Se non ne restano abbastanza per completare il gruppo, questo resta più piccolo del
     * previsto (fino a un solo occupante): meglio un banco sotto-occupato che violare il Divieto
     * Assoluto.
     */
    private fun buildInitialLayout(
        students: List<User>,
        socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>,
        random: Random,
        groupSize: Int
    ): List<DeskAssignment> {
        val queue = students.shuffled(random).toMutableList()
        val groups = mutableListOf<List<User>>()

        while (queue.isNotEmpty()) {
            val group = mutableListOf(queue.removeAt(0))

            while (group.size < groupSize && queue.isNotEmpty()) {
                var candidateIndex = 0
                while (candidateIndex < queue.size &&
                    group.any { member -> isForbiddenPair(member.id, queue[candidateIndex].id, socialPreferences) }
                ) {
                    candidateIndex++
                }
                if (candidateIndex >= queue.size) break // Nessun compagno compatibile rimasto in coda.
                group.add(queue.removeAt(candidateIndex))
            }
            groups.add(group)
        }

        val maxCols = DEFAULT_DESKS_PER_ROW
        return groups.mapIndexed { index, group ->
            DeskAssignment(
                row = index / maxCols,
                column = index % maxCols,
                studentAId = group.getOrNull(0)?.id,
                studentBId = group.getOrNull(1)?.id,
                studentCId = group.getOrNull(2)?.id,
                seats = groupSize
            )
        }
    }

    /**
     * Ricerca locale (hill-climbing con accettazione probabilistica tipo simulated annealing) che
     * sostituisce il vecchio shuffle-e-scegli-il-migliore-di-3. Ad ogni iterazione tenta lo scambio
     * di due posti a caso: se lo scambio produrrebbe una coppia vietata (-2/-2) viene scartato a
     * priori, PRIMA di guardare lo score (vincolo strutturale, non solo penalizzante). Altrimenti la
     * mossa è accettata se migliora lo score, o con probabilità decrescente nel tempo se lo peggiora
     * (per sfuggire ai minimi locali). Tiene sempre traccia del miglior layout visto.
     */
    fun optimize(
        students: List<User>,
        profiles: Map<String, StudentProfile>,
        ratings: Map<String, RepresentativeRating>,
        socialPreferences: Map<Pair<String, String>, SocialPreferenceScore>,
        history: List<SeatMapHistoryRecord>,
        weights: OptimizerWeights,
        isSmallClass: Boolean,
        seed: Long,
        maxIterations: Int = DEFAULT_MAX_ITERATIONS,
        maxNoImprovement: Int = DEFAULT_MAX_NO_IMPROVEMENT,
        // 2 = banchi da coppia (default, storico), 3 = banchi da trio. Stesso identico algoritmo
        // (stesse funzioni di punteggio, stesso hill-climbing): cambia solo quante persone per
        // banco costruisce buildInitialLayout e quanti posti esplora la ricerca locale.
        seatsPerDesk: Int = SEATS_PER_DESK_PAIR,
        disciplinePairs: Set<Pair<String, String>> = emptySet(),
        // Banchi personalizzati (file con posti diversi, coppie e trii insieme): se presenti
        // sostituiscono la disposizione automatica a 3 banchi per fila.
        slots: List<DeskSlot>? = null,
        initialLayout: List<DeskAssignment>? = null,
        rotation: SeatMapRotationPolicy = SeatMapRotationPolicy(),
        rowResets: List<SeatRowRotationReset> = emptyList()
    ): List<DeskAssignment> {
        require(seatsPerDesk == SEATS_PER_DESK_PAIR || seatsPerDesk == SEATS_PER_DESK_TRIO) {
            "seatsPerDesk deve essere $SEATS_PER_DESK_PAIR (coppia) o $SEATS_PER_DESK_TRIO (trio), ricevuto $seatsPerDesk"
        }
        if (students.isEmpty()) return emptyList()

        // Use the existing hard-pair constraint in initialization, row matching and swaps.
        // Keep the original preferences for the objective and satisfaction calculations.
        val constraintPreferences = socialPreferences.toMutableMap()
        recentCompanionPairs(history, rotation.companionWaitMaps).forEach { constraintPreferences[it] = SocialPreferenceScore.STRONG_REJECTION }
        val random = Random(seed)

        val incumbent = initialLayout?.filter { it.seats > 0 }?.takeIf { layout ->
            val ids = layout.flatMap { deskOccupantIds(it) }
            ids.size == students.size && ids.toSet() == students.map { it.id }.toSet() &&
                layout.all { deskOccupantIds(it).size <= it.seats && !hasForbiddenPairAtDesk(it, constraintPreferences) } &&
                (slots == null || layout.map { Triple(it.row, it.column, it.seats) }.toSet() ==
                    slots.map { Triple(it.row, it.column, it.seats) }.toSet()) &&
                rowRotationViolations(layout, profiles, history, rotation, rowResets).isEmpty()
        }
        var current = incumbent ?: if (slots != null) buildInitialLayoutFromSlots(students, constraintPreferences, random, slots)
        else buildInitialLayout(students, constraintPreferences, random, seatsPerDesk)
        val rows = availableRows(current)
        val scoringHistory = rotationScoringHistory(history, profiles, rows, rotation, rowResets)
        val evaluator = PreparedScoreEvaluator(profiles, ratings, socialPreferences, scoringHistory, weights, isSmallClass, disciplinePairs)
        fun score(layout: List<DeskAssignment>) = evaluator.total(layout)
        val allowedRows = students.associate { student ->
            student.id to allowedRowsForStudent(student.id, profiles, history, rows, rotation, rowResets)
        }
        current = arrangeWithRowRotation(current, students, allowedRows, constraintPreferences, random)
        var currentScore = score(current)
        var best = current
        var bestScore = currentScore
        var bestSatisfaction = voteSatisfaction(best, socialPreferences)
        var noImprovement = 0
        var iteration = 0
        // Geometry never changes during a search: avoid rebuilding the seat list per move.
        val seats = allSeats(current, seatsPerDesk)
        fun valid(layout: List<DeskAssignment>) = layout.all { desk ->
            deskOccupantIds(desk).all { desk.row in allowedRows.getValue(it) } &&
                !hasForbiddenPairAtDesk(desk, constraintPreferences)
        }
        fun troubledSeats(layout: List<DeskAssignment>) = seats.filter { seat ->
            val id = seat.studentId(layout) ?: return@filter false
            deskOccupantIds(layout[seat.deskIndex]).any { mate ->
                mate != id && (socialPreferences[id to mate]?.value ?: 0) < 0
            }
        }
        var troubled = troubledSeats(current)

        while (iteration < maxIterations && noImprovement < maxNoImprovement) {
            iteration++

            if (seats.size < 2) break

            val seat1 = if (iteration % 3 == 0 && troubled.isNotEmpty()) troubled.random(random)
                else seats.random(random)
            var seat2 = seats.random(random)
            var guard = 0
            while (seat2 == seat1 && guard < 10) {
                seat2 = seats.random(random)
                guard++
            }
            if (seat2 == seat1) continue

            // A three-cycle can cross a barrier that no single legal/improving swap crosses.
            // Validate the FINAL cycle, not its intermediate swaps.
            val third = if (iteration % 5 == 0 && seats.size >= 3)
                seats.filter { it != seat1 && it != seat2 }.random(random) else null
            val candidate = if (third == null) swapSeats(current, seat1, seat2)
                else rotateSeats(current, seat1, seat2, third)
            if (!valid(candidate)) continue

            val candidateScore = score(candidate)
            val delta = candidateScore - currentScore

            val accepted = if (delta >= 0) {
                true
            } else {
                val temperature = (1.0 - iteration.toDouble() / maxIterations).coerceAtLeast(0.0)
                val acceptProbability = exp(delta / (1.0 + temperature * 50.0))
                random.nextDouble() < acceptProbability
            }

            if (accepted) {
                current = candidate
                troubled = troubledSeats(current)
                currentScore = candidateScore
                val currentSatisfaction = if (currentScore >= bestScore) voteSatisfaction(current, socialPreferences) else null
                if (SeatMapRanking.compare(currentScore, currentSatisfaction, bestScore, bestSatisfaction) > 0) {
                    best = current
                    bestScore = currentScore
                    bestSatisfaction = currentSatisfaction
                    noImprovement = 0
                } else {
                    noImprovement++
                }
            } else {
                noImprovement++
            }
        }

        // Deterministic best-improvement polish: inspect every pair, prioritizing discomfort.
        // Bounded passes keep this affordable; there is no claim of global optimality.
        for (pass in 0 until 3) {
            var improved = false
            val prioritySeats = troubledSeats(best).toSet()
            val orderedSeats = seats.sortedBy { if (it in prioritySeats) 0 else 1 }
            val origin = best
            for (a in orderedSeats.indices) for (b in a + 1 until orderedSeats.size) {
                val candidate = swapSeats(origin, orderedSeats[a], orderedSeats[b])
                if (!valid(candidate)) continue
                val candidateScore = score(candidate)
                if (candidateScore < bestScore) continue
                val satisfaction = voteSatisfaction(candidate, socialPreferences)
                if (SeatMapRanking.compare(candidateScore, satisfaction, bestScore, bestSatisfaction) > 0) {
                    best = candidate
                    bestScore = candidateScore
                    bestSatisfaction = satisfaction
                    improved = true
                }
            }
            if (!improved) break
        }
        return best
    }

    /** Cache desk contributions, but recompute column interactions and the final weighted sum.
     * Integer-valued components are summed BEFORE weighting, exactly like scoreLayout: no
     * floating-point deltas that could turn a true tie into a different primary score. */
    internal class PreparedScoreEvaluator(
        private val profiles: Map<String, StudentProfile>,
        private val ratings: Map<String, RepresentativeRating>,
        private val preferences: Map<Pair<String, String>, SocialPreferenceScore>,
        private val history: List<SeatMapHistoryRecord>,
        private val weights: OptimizerWeights,
        private val smallClass: Boolean,
        private val disciplinePairs: Set<Pair<String, String>>
    ) {
        private data class DeskValue(val score: ScoreBreakdown, val height: Int?, val behavior: Int?)
        private val cache = mutableMapOf<DeskAssignment, DeskValue>()

        fun total(layout: List<DeskAssignment>): Double {
            val values = layout.map { desk ->
                // Seat order within a desk has no effect on any objective component.
                val ids = deskOccupantIds(desk).sorted()
                val key = desk.copy(studentAId = ids.getOrNull(0), studentBId = ids.getOrNull(1),
                    studentCId = ids.getOrNull(2))
                cache.getOrPut(key) { DeskValue(
                    scoreLayout(listOf(key), profiles, ratings, preferences, history, weights, smallClass, disciplinePairs),
                    deskAvgHeight(key, profiles), deskAvgBehavior(key, ratings)) }
            }
            val indices = layout.indices.associateBy { layout[it].row to layout[it].column }
            var height = 0.0
            var noise = 0.0
            layout.forEachIndexed { i, desk ->
                val front = indices[desk.row - 1 to desk.column] ?: return@forEachIndexed
                val a = values[front]
                val b = values[i]
                if (a.height != null && b.height != null) height += calculateHeightPenalty(a.height, b.height)
                if (a.behavior != null && b.behavior != null) noise -= calculateColumnNoisePenalty(a.behavior, b.behavior)
            }
            val scores = values.map { it.score }
            return scores.sumOf { it.social } * weights.wSocial +
                scores.sumOf { it.discipline } * weights.wDiscipline +
                scores.sumOf { it.didactic } * weights.wDidactic -
                scores.sumOf { it.memoryPenalty } - height - scores.sumOf { it.burnoutPenalty } - noise +
                scores.sumOf { it.priorityBonus }
        }
    }

    /** Bounded large-neighborhood repair. All other desks stay fixed. Enumerates combinations,
     * not permutations of equivalent seats; prunes forbidden pairs and row violations before
     * scoring. Complete for up to three full trios within the default leaf/node budgets.
     * Returns the incumbent if interrupted by the work budget, never a worse solution. */
    internal fun improveDeskNeighborhood(
        layout: List<DeskAssignment>, deskIndices: List<Int>,
        profiles: Map<String, StudentProfile>, ratings: Map<String, RepresentativeRating>,
        preferences: Map<Pair<String, String>, SocialPreferenceScore>, history: List<SeatMapHistoryRecord>,
        weights: OptimizerWeights, isSmallClass: Boolean,
        disciplinePairs: Set<Pair<String, String>> = emptySet(), maxCandidates: Int = 3000,
        rotation: SeatMapRotationPolicy = SeatMapRotationPolicy(),
        rowResets: List<SeatRowRotationReset> = emptyList()
    ): List<DeskAssignment> {
        require(deskIndices.distinct().size == deskIndices.size && deskIndices.size in 2..3)
        require(deskIndices.all { it in layout.indices && layout[it].seats in 1..3 })
        if (maxCandidates <= 0) return layout
        val constraints = preferences.toMutableMap()
        recentCompanionPairs(history, rotation.companionWaitMaps).forEach { constraints[it] = SocialPreferenceScore.STRONG_REJECTION }
        val rows = availableRows(layout)
        val ids = deskIndices.flatMap { index ->
            val desk = layout[index]
            deskOccupantIds(desk) + List(desk.seats - deskOccupantIds(desk).size) { null }
        }.sortedWith(compareBy<String?> { it == null }.thenBy { it })
        val allowed = ids.filterNotNull().associateWith { allowedRowsForStudent(it, profiles, history, rows, rotation, rowResets) }
        val scoringHistory = rotationScoringHistory(history, profiles, rows, rotation, rowResets)
        val evaluator = PreparedScoreEvaluator(profiles, ratings, preferences, scoringHistory, weights, isSmallClass, disciplinePairs)
        var best = layout
        var bestScore = evaluator.total(layout)
        var bestSatisfaction = voteSatisfaction(layout, preferences)
        val working = layout.toMutableList()
        var leaves = 0
        var nodes = 0
        val maxNodes = maxCandidates.toLong() * 20
        fun visit(depth: Int, remaining: List<String?>) {
            if (leaves >= maxCandidates || ++nodes > maxNodes) return
            if (depth == deskIndices.size) {
                leaves++
                val score = evaluator.total(working)
                if (score < bestScore) return
                val satisfaction = voteSatisfaction(working, preferences)
                if (SeatMapRanking.compare(score, satisfaction, bestScore, bestSatisfaction) > 0) {
                    best = working.toList()
                    bestScore = score
                    bestSatisfaction = satisfaction
                }
                return
            }
            val index = deskIndices[depth]
            val desk = layout[index]
            val selected = mutableListOf<Int>()
            fun choose(start: Int) {
                if (leaves >= maxCandidates || ++nodes > maxNodes) return
                if (selected.size == desk.seats) {
                    val occupants = selected.map { remaining[it] }
                    working[index] = desk.copy(studentAId = occupants.getOrNull(0),
                        studentBId = occupants.getOrNull(1), studentCId = occupants.getOrNull(2))
                    val used = selected.toSet()
                    visit(depth + 1, remaining.filterIndexed { i, _ -> i !in used })
                    return
                }
                val last = remaining.size - (desk.seats - selected.size)
                for (i in start..last) {
                    val id = remaining[i]
                    if (i > start && id == remaining[i - 1]) continue // interchangeable vacancies
                    if (id != null && (desk.row !in allowed.getValue(id) ||
                        selected.any { previous -> remaining[previous]?.let { isForbiddenPair(id, it, constraints) } == true })) continue
                    selected.add(i)
                    choose(i + 1)
                    selected.removeAt(selected.lastIndex)
                }
            }
            choose(0)
        }
        visit(0, ids)
        return best
    }

    /** Simultaneous three-seat rotation; preserves occupants, desk capacity and reserved slots. */
    internal fun rotateSeats(
        assignments: List<DeskAssignment>, first: SeatRef, second: SeatRef, third: SeatRef
    ): List<DeskAssignment> {
        require(setOf(first, second, third).size == 3)
        val rotated = assignments.toMutableList()
        for ((target, source) in listOf(first to third, second to first, third to second)) {
            rotated[target.deskIndex] = withSeat(rotated[target.deskIndex], target.seatIndex, source.studentId(assignments))
        }
        return rotated
    }

    /** Ogni coppia torna disponibile dopo il suo numero di pubblicazioni intermedie. */
    fun recentCompanionPairs(
        history: List<SeatMapHistoryRecord>,
        mapsToWait: Int = SeatMapRotationPolicy().companionWaitMaps
    ): Set<Pair<String, String>> = buildSet {
        history.filter { it.mapIndex in 1..mapsToWait }.forEach { record ->
            record.pairs.forEach { pair ->
                add(pair)
                add(pair.second to pair.first)
            }
        }
    }

    fun recentCompanionViolations(
        layout: List<DeskAssignment>, history: List<SeatMapHistoryRecord>,
        mapsToWait: Int = SeatMapRotationPolicy().companionWaitMaps
    ): List<Pair<String, String>> {
        val blocked = recentCompanionPairs(history, mapsToWait)
        return layout.flatMap { deskPairIds(it) }.filter { it in blocked }
    }

    private fun availableRows(layout: List<DeskAssignment>): Set<Int> =
        layout.filter { it.seats > 0 }.mapTo(mutableSetOf()) { it.row }

    data class RowCycleState(
        val accessibleRows: Set<Int>,
        val completedRows: Set<Int>,
        val allowedRows: Set<Int>,
        val activeMapIndices: Set<Int>,
        val resetCount: Int,
        val cycleTarget: Int
    )

    private fun normalizeTimestamp(value: String): String =
        value.trim().replace('T', ' ').substringBefore('.').removeSuffix("Z")

    private fun isRecordAfterReset(
        record: SeatMapHistoryRecord,
        reset: SeatRowRotationReset,
        historyById: Map<String, SeatMapHistoryRecord>
    ): Boolean {
        val markerMap = reset.lastMapId?.let { historyById[it] }
        if (markerMap != null) return record.mapIndex < markerMap.mapIndex
        val cutoff = normalizeTimestamp(reset.lastMapPublishedAt ?: reset.resetAt)
        val recordTime = record.publishedAt?.let { normalizeTimestamp(it) } ?: return true
        return recordTime > cutoff
    }

    /**
     * Stato del ciclo delle file per singolo studente, ripercorrendo lo storico dalla mappa
     * più vecchia (mapIndex più alto) alla più recente, considerando solo le mappe successive
     * a eventuali marcatori di reset manuale per lo studente.
     * - Priority Pass: solo file accessibili 0..MAX_PRIORITY_ROW presenti nella mappa; azzera
     *   quando sono state completate tutte.
     * - Studenti senza pass: tutte le file presenti nella mappa; azzera quando sono state
     *   completate [rotation.rowCycleMaps] file diverse (o tutte le file se null).
     * - Assenze, righe non presenti nella mappa attuale e ripetizioni della stessa fila non
     *   fanno avanzare il ciclo oltre il dovuto.
     */
    fun studentRowCycleState(
        studentId: String,
        profiles: Map<String, StudentProfile>,
        history: List<SeatMapHistoryRecord>,
        rows: Set<Int>,
        rotation: SeatMapRotationPolicy = SeatMapRotationPolicy(),
        rowResets: List<SeatRowRotationReset> = emptyList()
    ): RowCycleState {
        val isPriority = profiles[studentId]?.priorityPass == true
        val accessible = if (isPriority) rows.filterTo(mutableSetOf()) { it <= MAX_PRIORITY_ROW } else rows
        if (accessible.isEmpty()) {
            return RowCycleState(emptySet(), emptySet(), emptySet(), emptySet(), 0, 0)
        }
        val target = if (isPriority) accessible.size
        else (rotation.rowCycleMaps ?: accessible.size).coerceIn(1, accessible.size)

        val studentResets = rowResets.filter { it.studentId == studentId }
        val historyById = if (studentResets.isEmpty()) emptyMap()
        else history.mapNotNull { record -> record.id?.let { it to record } }.toMap()

        val relevantHistory = if (studentResets.isEmpty()) history
        else history.filter { record -> studentResets.all { reset -> isRecordAfterReset(record, reset, historyById) } }

        val done = mutableSetOf<Int>()
        val activeMapIndices = mutableSetOf<Int>()
        var resetCount = 0

        for (record in relevantHistory.sortedByDescending { it.mapIndex }) {
            val row = record.deskAssignments[studentId]?.first ?: continue
            if (row !in accessible) continue
            done.add(row)
            activeMapIndices.add(record.mapIndex)
            if (done.size >= target) {
                done.clear()
                activeMapIndices.clear()
                resetCount++
            }
        }

        return RowCycleState(
            accessibleRows = accessible,
            completedRows = done.toSet(),
            allowedRows = accessible - done,
            activeMapIndices = activeMapIndices.toSet(),
            resetCount = resetCount,
            cycleTarget = target
        )
    }

    internal fun rotationScoringHistory(
        history: List<SeatMapHistoryRecord>,
        profiles: Map<String, StudentProfile>,
        rows: Set<Int>,
        rotation: SeatMapRotationPolicy,
        rowResets: List<SeatRowRotationReset> = emptyList()
    ): List<SeatMapHistoryRecord> {
        val studentIds = history.flatMapTo(mutableSetOf()) { it.deskAssignments.keys }
        val activeByStudent = studentIds.associateWith { id ->
            studentRowCycleState(id, profiles, history, rows, rotation, rowResets).activeMapIndices
        }
        return history.map { record ->
            val deskAssignments = record.deskAssignments.filterKeys { studentId ->
                record.mapIndex in activeByStudent.getValue(studentId)
            }
            record.copy(deskAssignments = deskAssignments)
        }
    }

    internal fun allowedRowsForStudent(
        studentId: String,
        profiles: Map<String, StudentProfile>,
        history: List<SeatMapHistoryRecord>,
        rows: Set<Int>,
        rotation: SeatMapRotationPolicy = SeatMapRotationPolicy(),
        rowResets: List<SeatRowRotationReset> = emptyList()
    ): Set<Int> = studentRowCycleState(studentId, profiles, history, rows, rotation, rowResets).allowedRows

    fun rowRotationViolations(
        layout: List<DeskAssignment>,
        profiles: Map<String, StudentProfile>,
        history: List<SeatMapHistoryRecord>,
        rotation: SeatMapRotationPolicy = SeatMapRotationPolicy(),
        rowResets: List<SeatRowRotationReset> = emptyList()
    ): List<String> {
        val rows = availableRows(layout)
        return layout.flatMap { desk ->
            deskOccupantIds(desk).filter {
                desk.row !in allowedRowsForStudent(it, profiles, history, rows, rotation, rowResets)
            }
        }.distinct()
    }

    private fun displayStudentName(user: User): String =
        "${user.firstName} ${user.lastName}".trim().ifEmpty { user.username.ifEmpty { user.id } }

    private fun explainRowRotationFailure(
        layout: List<DeskAssignment>,
        students: List<User>,
        allowedRows: Map<String, Set<Int>>,
        failingStudentId: String,
        visitedSeats: Set<SeatRef>
    ): String {
        val rowCapacity = layout.filter { it.seats > 0 }
            .groupBy { it.row }
            .mapValues { (_, desks) -> desks.sumOf { it.seats } }
        val nameOf = students.associate { it.id to displayStudentName(it) }

        val noAllowed = students.filter { allowedRows.getValue(it.id).isEmpty() }
        if (noAllowed.isNotEmpty()) {
            val names = noAllowed.joinToString(", ") { nameOf.getValue(it.id) }
            return "Rotazione delle file impossibile: nessuna fila consentita disponibile per $names. " +
                "Modifica le file della disposizione oppure chiedi un reset manuale della rotazione."
        }

        val forcedOverloaded = allowedRows.entries
            .filter { (_, allowed) -> allowed.size == 1 }
            .groupBy { (_, allowed) -> allowed.first() }
            .mapValues { (_, entries) -> entries.map { it.key } }
            .filter { (row, forcedIds) -> forcedIds.size > (rowCapacity[row] ?: 0) }
            .toList()
            .sortedBy { it.first }

        if (forcedOverloaded.isNotEmpty()) {
            val details = forcedOverloaded.joinToString("; ") { (row, forcedIds) ->
                val cap = rowCapacity[row] ?: 0
                val names = forcedIds.joinToString(", ") { nameOf[it] ?: it }
                "fila ${row + 1} ($cap posti disponibili, ma ${forcedIds.size} studenti hanno come unica scelta questa fila: $names)"
            }
            val suggestedRows = forcedOverloaded.joinToString(", ") { "fila ${it.first + 1}" }
            return "Rotazione delle file impossibile: posti insufficienti in $details. " +
                "Aumenta i posti in $suggestedRows oppure chiedi un reset manuale della rotazione."
        }

        val bottleneckRows = (visitedSeats.map { layout[it.deskIndex].row } + allowedRows.getValue(failingStudentId))
            .toSet().sorted()
        val restrictedStudents = students.filter {
            val allowed = allowedRows.getValue(it.id)
            allowed.isNotEmpty() && allowed.all { r -> r in bottleneckRows }
        }
        val totalCap = bottleneckRows.sumOf { rowCapacity[it] ?: 0 }
        val rowsLabel = bottleneckRows.joinToString(", ") { "fila ${it + 1}" }
        val names = restrictedStudents.joinToString(", ") { nameOf.getValue(it.id) }
        return "Rotazione delle file impossibile: posti insufficienti nelle file richieste ($rowsLabel: $totalCap posti per ${restrictedStudents.size} studenti: $names). " +
            "Aumenta i posti in $rowsLabel oppure chiedi un reset manuale della rotazione."
    }

    /** Parte da una disposizione lecita: i vincoli di fila e i rifiuti reciproci restano
     * rigidi anche durante la ricerca locale. Matching per capienza, poi ricerca sui banchi. */
    private fun arrangeWithRowRotation(
        layout: List<DeskAssignment>, students: List<User>, allowedRows: Map<String, Set<Int>>,
        preferences: Map<Pair<String, String>, SocialPreferenceScore>, random: Random
    ): List<DeskAssignment> {
        if (layout.all { desk -> deskOccupantIds(desk).all { desk.row in allowedRows.getValue(it) } &&
                !hasForbiddenPairAtDesk(desk, preferences) }) return layout
        val seats = allSeats(layout, SEATS_PER_DESK_PAIR)
        val matched = mutableMapOf<SeatRef, String>()
        fun match(student: String, visited: MutableSet<SeatRef>): Boolean {
            for (seat in seats) {
                if (layout[seat.deskIndex].row !in allowedRows.getValue(student) || !visited.add(seat)) continue
                val previous = matched[seat]
                if (previous == null || match(previous, visited)) {
                    matched[seat] = student
                    return true
                }
            }
            return false
        }
        for (student in students) {
            val visited = mutableSetOf<SeatRef>()
            require(match(student.id, visited)) {
                explainRowRotationFailure(layout, students, allowedRows, student.id, visited)
            }
        }
        val members = Array(layout.size) { mutableListOf<String>() }
        var remaining = students.map { it.id }.shuffled(random)
        val deskOrder = layout.indices.shuffled(random)
        var budget = 200_000
        fun options(id: String) = deskOrder.filter { index ->
            val desk = layout[index]
            desk.row in allowedRows.getValue(id) && members[index].size < desk.seats &&
                members[index].none { isForbiddenPair(id, it, preferences) }
        }
        fun search(): Boolean {
            if (remaining.isEmpty()) return true
            if (--budget <= 0) return false
            val id = remaining.minBy { options(it).size }
            val targets = options(id)
            if (targets.isEmpty()) return false
            remaining = remaining - id
            val equivalentDesks = mutableSetOf<Triple<Int, Int, Set<String>>>()
            for (index in targets) {
                val desk = layout[index]
                if (!equivalentDesks.add(Triple(desk.row, desk.seats, members[index].toSet()))) continue
                members[index].add(id)
                if (search()) return true
                members[index].removeAt(members[index].lastIndex)
            }
            remaining = remaining + id
            return false
        }
        require(search()) {
            val nameOf = students.associate { it.id to displayStudentName(it) }
            val forcedByRow = allowedRows.entries
                .filter { (_, allowed) -> allowed.size == 1 }
                .groupBy { (_, allowed) -> allowed.first() }
                .toList()
                .sortedBy { it.first }
            val forcedInfo = if (forcedByRow.isEmpty()) "" else " Vincoli di fila unica: " +
                forcedByRow.joinToString("; ") { (row, entries) ->
                    "fila ${row + 1} (${entries.joinToString(", ") { nameOf[it.key] ?: it.key }})"
                } + "."
            "Non è stata trovata una disposizione che rispetti rotazione delle file e coppie vietate.$forcedInfo " +
                "Aumenta i posti nelle file vincolate, modifica i banchi o le preferenze, oppure chiedi un reset manuale della rotazione."
        }
        return layout.mapIndexed { index, desk -> desk.copy(
            studentAId = members[index].getOrNull(0), studentBId = members[index].getOrNull(1),
            studentCId = members[index].getOrNull(2)
        ) }
    }

    // -----------------------------------------------------------------------------------------
    // Editor manuale del Rappresentante: banchi interi e spazi vuoti (v1.1.6).
    // Funzioni pure in fondo al file, come swapSeats: nessuna funzione esistente cambia.
    // -----------------------------------------------------------------------------------------

    /**
     * Tutti i banchi della griglia scelta dal Rappresentante (una riga = [rowSeats] posti,
     * [preferred] il tipo di banco), SENZA l'ultima passata di [buildDeskSlots] che togglie i
     * banchi in surplus dal fondo: se i posti superano gli studenti (es. 22 studenti su 4 file da
     * 3 coppie = 12 banchi, 2 posti avanzano) la proposta generata e' corta di qualche banco, e
     * e' proprio il banco tolto che l'editor vuole vedere come slot vuoto trascinabile.
     */
    fun fullDeskSlots(rowSeats: List<Int>, preferred: Int): List<DeskSlot> =
        rowSeats.flatMapIndexed { row, seats ->
            partitionRow(seats, preferred).mapIndexed { column, size -> DeskSlot(row, column, size) }
        }

    /** Griglia esplicita: zero indica una posizione senza banco. */
    fun rectangularDeskSlots(rowSeats: List<Int>, preferred: Int): List<DeskSlot> {
        val occupied = fullDeskSlots(rowSeats, preferred)
        val columns = (occupied.maxOfOrNull { it.column } ?: 0) + 1
        return resizeDeskSlots(occupied, rowSeats.size, columns, preferred)
    }

    fun resizeDeskSlots(slots: List<DeskSlot>, rows: Int, columns: Int, preferred: Int): List<DeskSlot> {
        val oldRows = (slots.maxOfOrNull { it.row } ?: -1) + 1
        val byPosition = slots.associateBy { it.row to it.column }
        return (0 until rows).flatMap { row -> (0 until columns).map { column ->
            byPosition[row to column] ?: DeskSlot(row, column, if (row >= oldRows) preferred else 0)
        } }
    }

    /**
     * Scambia due banchi INTERI (fra essi anche banchi vuoti: trascinare un banco pieno sul posto
     * libero sposta lo spazio vuoto dove era il banco). Coordinate comprese? No: le coordinate
     * (row/column) RESTANO ancorate al posto della griglia, mentre occupanti e capienza viaggiano
     * col banco trascinato: cosi' lo scambio e' visivamente immediato (la coppia va dove e' stata
     * lasciata, il vuoto va dove era) e ogni banco resta in una posizione della griglia unica.
     * E' lo stesso schema di swapSeats (copy della lista, si modifica solo lo slot), qui a banco
     * intero; gli indici sono quelli della lista assignments, come i deskIndex dell'editor.
     * Indici fuori range o uguali: lista invariata (nessun crash su banchi rimossi dal vivo).
     */
    fun swapDesks(assignments: List<DeskAssignment>, deskIndex1: Int, deskIndex2: Int): List<DeskAssignment> {
        if (deskIndex1 == deskIndex2) return assignments
        if (deskIndex1 !in assignments.indices || deskIndex2 !in assignments.indices) return assignments

        val desk1 = assignments[deskIndex1]
        val desk2 = assignments[deskIndex2]
        return assignments.toMutableList().also {
            it[deskIndex1] = desk2.copy(row = desk1.row, column = desk1.column)
            it[deskIndex2] = desk1.copy(row = desk2.row, column = desk2.column)
        }
    }

    /** Come [swapDesks] ma su una proposta intera, immutabile: sostituisce solo `assignments`. */
    fun swapDesks(proposal: SeatMapProposal, deskIndex1: Int, deskIndex2: Int): SeatMapProposal =
        proposal.copy(assignments = swapDesks(proposal.assignments, deskIndex1, deskIndex2))

    /**
     * Completa la disposizione con banchi VUOTI (nessun occupante) finche' copre l'intera griglia
     * che il Rappresentante ha selezionato ([deskSlots], in genere [fullDeskSlots]): con piu'
     * posti che studenti esiste cosi' un banco libero reale da trascinare, invece del banco
     * "sparito" dal fondo alla generazione. Idempotente: i banchi gia' presenti alle coordinate
     * degli slot restano come sono (anche occupati), solo le coordinate mancanti si riempiono di
     * un banco vacante; i banchi fuori dagli slot non si perdono ma si riportano in fondo.
     *
     * Definizione di "vuoto": STUDANTI A/B/C a null, senza un campo `vacant` dedicato. Piu'
     * invasivo sarebbe aggiungere un campo a DeskAssignment (@Serializable: tocca l'immagine
     * serializzata pubblicata su server/bozze e le mappe gia' salvate), mentre "nessuno ci sta
     * seduto" e' gia' codificato dalla lista occupanti vuota (deskOccupantIds) che le funzioni di
     * punteggio e lo storico somma col metodo listOfNotNull. Capienza del banco vacante: ricavata
     * dallo slot (coppia 2, trio 3).
     */
    fun withVacantDesks(assignments: List<DeskAssignment>, deskSlots: List<DeskSlot>): List<DeskAssignment> {
        if (deskSlots.isEmpty()) return assignments

        val byPosition = assignments.associateBy { it.row to it.column }
        val covered = deskSlots.map { it.row to it.column }.toSet()
        val fullGrid = deskSlots.map { slot ->
            byPosition[slot.row to slot.column]
                ?: DeskAssignment(
                    row = slot.row,
                    column = slot.column,
                    studentAId = null,
                    studentBId = null,
                    seats = slot.seats
                )
        }
        // Banchi in coordinate non selezionate (es. mappa modificata a mano su misura): non si
        // scrivono via, si riappendono — restano visibili e trascinabili anche loro.
        val extras = assignments.filter { (it.row to it.column) !in covered }
        return fullGrid + extras
    }

    /** Come [withVacantDesks] ma su una proposta intera, immutabile: sostituisce solo `assignments`. */
    fun withVacantDesks(proposal: SeatMapProposal, deskSlots: List<DeskSlot>): SeatMapProposal =
        proposal.copy(assignments = withVacantDesks(proposal.assignments, deskSlots))
}
