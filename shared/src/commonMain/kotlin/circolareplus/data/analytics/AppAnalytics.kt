package circolareplus.data.analytics

import circolareplus.PrivacyPolicy
import circolareplus.data.local.LocalSettingsManager
import circolareplus.data.remote.ApiClient
import circolareplus.platform.appVersionName
import circolareplus.platform.currentTimeMillis
import circolareplus.platform.isAndroid
import circolareplus.platform.isIos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class AnalyticsBatchDto(
    val platform: String,
    val appVersion: String,
    val open: Boolean = false,
    val sections: Map<String, Int> = emptyMap(),
    val actions: Map<String, Int> = emptyMap(),
    val errors: Map<String, Int> = emptyMap()
)

/**
 * Raccolta analytics interna, privacy-first e best-effort:
 * - nessun IP, nessun orario preciso (solo giorno YYYY-MM-DD lato server), nessun contenuto;
 * - nessun evento inviato finche' l'informativa corrente non e' stata accettata o se l'utente
 *   ha disattivato la raccolta in Impostazioni -> Privacy;
 * - errori di rete ignorati silenziosamente per non disturbare mai l'esperienza d'uso.
 */
class AppAnalytics(
    private val settings: LocalSettingsManager,
    private val scope: CoroutineScope,
    private val sender: suspend (AnalyticsBatchDto) -> Boolean,
    private val platformProvider: () -> String = ::detectPlatform,
    private val versionProvider: () -> String = { normalizeVersion(appVersionName()) },
    private val dayProvider: () -> String = ::todayUtcDay
) {
    constructor(api: ApiClient, settings: LocalSettingsManager, scope: CoroutineScope) : this(
        settings = settings,
        scope = scope,
        sender = { dto -> api.postSilent("/api/analytics/events", dto) }
    )

    private var sessionActive: Boolean = false
    private var privacyAccepted: Boolean = false
    private var userEnabled: Boolean = true

    private var pendingOpen: Boolean = false
    private val pendingSections = mutableMapOf<String, Int>()
    private val pendingActions = mutableMapOf<String, Int>()
    private val pendingErrors = mutableMapOf<String, Int>()
    private var flushJob: Job? = null

    fun isCollecting(): Boolean = sessionActive && privacyAccepted && userEnabled

    fun configureSession(
        isLoggedIn: Boolean,
        acceptedVersion: String?,
        requiredVersion: String = PrivacyPolicy.CURRENT_VERSION,
        analyticsEnabled: Boolean
    ) {
        sessionActive = isLoggedIn && settings.authToken.isNotBlank()
        privacyAccepted = acceptedVersion != null && acceptedVersion == requiredVersion
        userEnabled = analyticsEnabled
        settings.analyticsEnabled = analyticsEnabled
        if (!isCollecting()) {
            clearBuffer()
        }
    }

    fun setUserEnabled(enabled: Boolean) {
        userEnabled = enabled
        settings.analyticsEnabled = enabled
        if (!enabled) clearBuffer()
    }

    fun trackAppOpen() {
        if (!isCollecting()) return
        val today = dayProvider()
        if (settings.lastAnalyticsOpenDay != today) {
            pendingOpen = true
        }
        val crashes = settings.pendingCrashCount
        if (crashes > 0) {
            pendingErrors["crash"] = (pendingErrors["crash"] ?: 0) + crashes
            settings.pendingCrashCount = 0
        }
        if (pendingOpen || pendingErrors.isNotEmpty()) {
            scheduleFlush(immediate = true)
        }
    }

    fun trackSection(section: String) {
        if (!isCollecting() || section !in ALLOWED_SECTIONS) return
        pendingSections[section] = ((pendingSections[section] ?: 0) + 1).coerceAtMost(50)
        scheduleFlush(immediate = false)
    }

    fun trackAction(action: String) {
        if (!isCollecting() || action !in ALLOWED_ACTIONS) return
        pendingActions[action] = ((pendingActions[action] ?: 0) + 1).coerceAtMost(50)
        scheduleFlush(immediate = false)
    }

    fun trackError(kind: String) {
        if (kind !in ALLOWED_ERRORS) return
        if (!isCollecting()) {
            if (kind == "crash" && settings.analyticsEnabled) {
                settings.pendingCrashCount = (settings.pendingCrashCount + 1).coerceAtMost(20)
            }
            return
        }
        pendingErrors[kind] = ((pendingErrors[kind] ?: 0) + 1).coerceAtMost(50)
        scheduleFlush(immediate = kind == "crash")
    }

    suspend fun flushNow(): Boolean {
        if (!isCollecting()) {
            clearBuffer()
            return false
        }
        val open = pendingOpen
        val sections = pendingSections.toMap()
        val actions = pendingActions.toMap()
        val errors = pendingErrors.toMap()
        if (!open && sections.isEmpty() && actions.isEmpty() && errors.isEmpty()) return false

        pendingOpen = false
        pendingSections.clear()
        pendingActions.clear()
        pendingErrors.clear()

        val sent = sender(
            AnalyticsBatchDto(
                platform = platformProvider(),
                appVersion = versionProvider(),
                open = open,
                sections = sections,
                actions = actions,
                errors = errors
            )
        )
        if (sent) {
            if (open) settings.lastAnalyticsOpenDay = dayProvider()
        } else {
            // Re-accoda in modo limitato per il prossimo tentativo senza crescere all'infinito.
            if (open) pendingOpen = true
            sections.forEach { (k, v) -> pendingSections[k] = ((pendingSections[k] ?: 0) + v).coerceAtMost(50) }
            actions.forEach { (k, v) -> pendingActions[k] = ((pendingActions[k] ?: 0) + v).coerceAtMost(50) }
            errors.forEach { (k, v) -> pendingErrors[k] = ((pendingErrors[k] ?: 0) + v).coerceAtMost(50) }
        }
        return sent
    }

    private fun scheduleFlush(immediate: Boolean) {
        if (immediate) {
            flushJob?.cancel()
            flushJob = scope.launch { flushNow() }
            return
        }
        if (flushJob?.isActive == true) return
        flushJob = scope.launch {
            delay(4_000L)
            flushNow()
        }
    }

    private fun clearBuffer() {
        flushJob?.cancel()
        flushJob = null
        pendingOpen = false
        pendingSections.clear()
        pendingActions.clear()
        pendingErrors.clear()
    }

    companion object {
        val ALLOWED_SECTIONS = setOf(
            "circolari", "calendario", "bacheca", "mappa", "gita", "forum", "sondaggi", "ai"
        )
        val ALLOWED_ACTIONS = setOf(
            "summary_read", "deadline_added", "proposal_created", "vote_cast", "comment_created"
        )
        val ALLOWED_ERRORS = setOf("crash", "sync", "ai")

        fun detectPlatform(): String = when {
            isAndroid() -> "android"
            isIos() -> "ios"
            else -> "pwa"
        }

        fun normalizeVersion(raw: String): String {
            val base = raw.trim().substringBefore(" (").trim()
            return base.replace(Regex("[^a-zA-Z0-9._+-]"), "").take(40).ifBlank { "unknown" }
        }

        private fun todayUtcDay(): String {
            // Howard Hinnant civil_from_days: converte il giorno epoch UTC in YYYY-MM-DD senza dipendenze.
            val days = currentTimeMillis() / 86_400_000L
            val z = days + 719468L
            val era = (if (z >= 0) z else z - 146096L) / 146097L
            val doe = (z - era * 146097L)
            val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
            val y = yoe + era * 400L
            val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
            val mp = (5L * doy + 2L) / 153L
            val d = doy - (153L * mp + 2L) / 5L + 1L
            val m = if (mp < 10L) mp + 3L else mp - 9L
            val year = if (m <= 2L) y + 1L else y
            return "${year.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
        }
    }
}
