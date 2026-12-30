package circolareplus.data.local

import circolareplus.ai.assistant.AssistantConversation
import circolareplus.ai.cleanGeminiApiKey
import circolareplus.ai.tier
import circolareplus.algorithms.OptimizerWeights
import circolareplus.algorithms.SeatMapHistoryRecord
import circolareplus.algorithms.SeatMapOptimizer
import circolareplus.algorithms.SeatMapProposal
import circolareplus.domain.model.CircularAiClassification
import circolareplus.domain.model.NotificationLogEntry
import circolareplus.domain.model.RepresentativeRating
import circolareplus.domain.model.SocialPreferenceScore
import circolareplus.domain.model.StudentProfile
import circolareplus.platform.createSecureSettings
import circolareplus.platform.currentTimeMillis
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * Gestione dello storage locale delle impostazioni utente su Android e iOS
 * (API Key personale per AI locale, silenziare notifiche bacheca, credenziali locali,
 * storico notifiche ricevute)
 */
class LocalSettingsManager(
    private val settings: Settings = Settings(),
    // Token e chiave Gemini: vedi createSecureSettings (su iOS il Portachiavi, su Android le
    // stesse preferenze).
    private val secure: Settings = createSecureSettings() ?: settings
) {
    private val notificationChanges = MutableStateFlow(0)
    val notificationRevision = notificationChanges.asStateFlow()

    private var aiPreferencesCache: circolareplus.data.remote.dto.AcaPreferencesDto? = null
    private var classificationCache: Map<Int, CircularAiClassification>? = null

    var cachedAiPreferences: circolareplus.data.remote.dto.AcaPreferencesDto
        get() = aiPreferencesCache ?: runCatching {
            Json.decodeFromString<circolareplus.data.remote.dto.AcaPreferencesDto>(settings.getString("aca_policy_v1", "{}"))
        }.getOrDefault(circolareplus.data.remote.dto.AcaPreferencesDto()).also { aiPreferencesCache = it }
        set(value) {
            aiPreferencesCache = value
            settings.putString("aca_policy_v1", Json.encodeToString(value))
            circolareplus.ai.AcaPolicyState.preferences = value
        }
    var pendingAiPolicySync: Boolean
        get() = settings.getBoolean("aca_policy_pending", false)
        set(value) { settings.putBoolean("aca_policy_pending", value) }

    fun hasAcceptedForumRules(userId: String): Boolean =
        userId.isNotBlank() && settings.getBoolean("forum_rules_accepted_$userId", false)

    fun setAcceptedForumRules(userId: String, accepted: Boolean) {
        if (userId.isNotBlank()) settings.putBoolean("forum_rules_accepted_$userId", accepted)
    }
    companion object {
        private const val KEY_USER_AI_API_KEY = "user_ai_api_key"
        private const val KEY_AI_PROVIDER = "ai_provider"
        private const val KEY_COMPATIBLE_AI_FORMAT = "compatible_ai_format"
        private const val KEY_COMPATIBLE_AI_BASE_URL = "compatible_ai_base_url"
        private const val KEY_COMPATIBLE_AI_MODEL = "compatible_ai_model"
        private const val KEY_COMPATIBLE_AI_API_KEY = "compatible_ai_api_key"
        private const val KEY_COMPATIBLE_AI_CONFIGS_MIGRATED = "compatible_ai_configs_migrated"
        private const val KEY_SEEN_BUREAUCRACY = "seen_bureaucracy"
        private const val KEY_DISMISSED_BUREAUCRACY = "dismissed_bureaucracy"
        private const val KEY_LOCAL_AI_ENABLED = "local_ai_enabled"
        private const val KEY_LOCAL_AI_MODEL = "local_ai_model_id"
        private const val KEY_ASSISTANT_THINKING = "assistant_thinking_enabled"
        private const val KEY_BOARD_NOTIFICATIONS_ENABLED = "board_notifications_enabled"
        private const val KEY_SYSTEM_NOTIFICATIONS_ENABLED = "system_notifications_enabled"
        private const val KEY_SEATMAP_DUMMIES_MENU_ENABLED = "seatmap_dummies_menu_enabled"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_CACHED_USER = "cached_user_json"
        private const val KEY_API_BASE_URL = "api_base_url"
        private const val KEY_NOTIFICATION_LOG = "notification_log_json"
        private const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        private const val KEY_RECENT_SEARCHES = "recent_searches"
        private const val KEY_SUBMITTED_POLLS = "submitted_polls"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_UI_STYLE = "ui_style"
        private const val KEY_LITE_EFFECTS = "lite_effects_override"
        private const val KEY_ACCENT = "accent_color"
        private const val KEY_SUBJECT_COLORS_ENABLED = "subject_colors_enabled"
        private const val KEY_SUBJECT_COLOR_OVERRIDES = "subject_color_overrides"
        private const val KEY_DAY_SELECTOR_COLORS_ENABLED = "day_selector_colors_enabled"
        private const val KEY_LAST_ONLINE_SYNC = "last_online_sync_millis"
        private const val KEY_LAST_FULL_OFFLINE_SYNC = "last_full_offline_sync_millis"
        private const val KEY_OFFLINE_CIRCULAR_LIMIT = "offline_circular_limit"
        const val DEFAULT_OFFLINE_CIRCULAR_LIMIT = 100
        private const val KEY_MUTED_NOTIFICATIONS = "muted_notification_kinds"
        private const val KEY_LAST_SEEN_CIRCULAR = "last_seen_circular_number"
        private const val KEY_LAST_SEEN_PROPOSAL = "last_seen_proposal_id"
        private const val KEY_LAST_SEEN_SEATMAP = "last_seen_seatmap_signature"
        private const val KEY_LAST_SEEN_PREFERENCES_OPEN = "last_seen_preferences_open"
        private const val KEY_LAST_SEEN_POLL_ID = "last_seen_poll_id"
        private const val KEY_LAST_SEEN_POLL_CREATED_AT = "last_seen_poll_created_at"
        private const val KEY_BG_ANALYSES_CURSOR = "bg_analyses_cursor"
        private const val KEY_DATA_OWNER = "data_owner_user_id"
        private const val KEY_FCM_TOPICS = "fcm_topics"
        private const val KEY_ASSISTANT_HISTORY = "assistant_history_json"
        private const val KEY_CIRCULAR_ANALYSES = "circular_analyses_json"
        private const val KEY_BG_LAST_CIRCULAR = "bg_last_circular_number"
        private const val KEY_CLASS_LESSON_HOURS = "class_lesson_hours"
        /** Bozze delle proposte della mappa posti (generate e non ancora pubblicate), in JSON. */
        private const val KEY_SEATMAP_DRAFTS = "seatmap_proposals_draft_json"
        private const val KEY_UPDATE_CHANNEL = "update_channel_preference"
        private const val KEY_UPDATE_LAST_CHECK = "update_last_check_millis"
        private const val KEY_UPDATE_DOWNLOADED_IDENTITY = "update_downloaded_identity"
        private const val KEY_UPDATE_DISMISSED_TAG = "update_dismissed_tag"
        private const val KEY_DEBUG_MENU = "debug_menu_enabled"
        /** Nelle impostazioni normali: i segreti nel Portachiavi sono di questa installazione. */
        private const val KEY_SECRETS_OWNED = "secrets_in_secure_storage"
        private const val KEY_IOS_FIRST_LAUNCH = "ios_first_launch_millis"
        /** Scritto da Swift (AilaBackground.swift): righe separate da "\n", max 100. */
        const val KEY_BG_LOG = "bg_log"
        private const val KEY_ANALYTICS_ENABLED = "analytics_enabled"
        private const val KEY_PRIVACY_ACCEPTED_VERSION = "privacy_accepted_version"
        private const val KEY_PENDING_CRASH_COUNT = "analytics_pending_crash_count"
        private const val KEY_LAST_ANALYTICS_OPEN_DAY = "analytics_last_open_day"

        /** Quante analisi di circolari tenere sul telefono: le piu' recenti, per numero. */
        private const val MAX_CACHED_ANALYSES = 100
        /**
         * Quante conversazioni di AILA Assistant tenere, e quanti messaggi per conversazione.
         *
         * Ci sono dei tetti perche' sotto c'e' SharedPreferences (Android) / NSUserDefaults
         * (iOS): vengono caricati interi in memoria all'avvio, quindi non sono il posto dove far
         * crescere senza limite delle trascrizioni. Venti conversazioni da quaranta messaggi
         * sono qualche centinaio di KB nel caso peggiore, e coprono largamente il "ma cosa mi
         * aveva detto l'altra volta?" che e' il motivo per cui la cronologia esiste.
         */
        private const val MAX_ASSISTANT_CONVERSATIONS = 20
        private const val MAX_ASSISTANT_MESSAGES = 40
        /** Quante ricerche recenti tenere: quante ne mostra la schermata di ricerca. */
        private const val MAX_RECENT_SEARCHES = 5

        /** Le notifiche più vecchie di così vengono scartate automaticamente ad ogni lettura. */
        private const val NOTIFICATION_RETENTION_DAYS = 7
        private const val NOTIFICATION_RETENTION_MILLIS = NOTIFICATION_RETENTION_DAYS * 24L * 60 * 60 * 1000
    }

    private val json = Json { ignoreUnknownKeys = true }

    /** URL del Worker Cloudflare. Vuoto = usa [circolareplus.data.remote.ApiConfig.DEFAULT_BASE_URL]. */
    var apiBaseUrlOverride: String
        get() = settings.getString(KEY_API_BASE_URL, "")
        set(value) = settings.putString(KEY_API_BASE_URL, value)

    /** Data del primo avvio dell'app su iOS per la stima della scadenza della firma. */
    var iosFirstLaunchMillis: Long
        get() {
            var v = settings.getLong(KEY_IOS_FIRST_LAUNCH, 0L)
            if (v == 0L) {
                v = currentTimeMillis()
                settings.putLong(KEY_IOS_FIRST_LAUNCH, v)
            }
            return v
        }
        set(value) = settings.putLong(KEY_IOS_FIRST_LAUNCH, value)

    /** Ripulita sia in scrittura sia in lettura, cosi' si sistema anche una chiave gia' salvata. */
    var userAiApiKey: String
        get() = cleanGeminiApiKey(readSecret(KEY_USER_AI_API_KEY))
        set(value) = writeSecret(KEY_USER_AI_API_KEY, cleanGeminiApiKey(value))

    /**
     * Provider AI scelto: uno degli `id` di [circolareplus.ai.AiProvider].
     *
     * Dalla v1.5.0 il default e' `AILA_CLOUD` — il servizio incluso per tutti, che non ha
     * bisogno di chiavi — anche per chi non ha mai scelto niente. Le installazioni che hanno
     * salvato un provider a mano lo tengono; chi aveva ancora `"GITHUB_MODELS"` (mai collegato
     * alle chiamate vere) passa al servizio incluso, come chi parte da zero.
     */
    var aiProvider: String
        get() = settings.getString(KEY_AI_PROVIDER, "AILA_CLOUD")
        set(value) = settings.putString(KEY_AI_PROVIDER, value)

    var compatibleAiFormat: String
        get() = settings.getString(KEY_COMPATIBLE_AI_FORMAT, "OPENAI")
        set(value) {
            val previous = compatibleAiFormat
            if (previous != value && !settings.getBoolean(KEY_COMPATIBLE_AI_CONFIGS_MIGRATED, false)) {
                val suffix = previous.lowercase()
                val oldBase = "${KEY_COMPATIBLE_AI_BASE_URL}_$suffix"
                val oldModel = "${KEY_COMPATIBLE_AI_MODEL}_$suffix"
                val oldKey = "${KEY_COMPATIBLE_AI_API_KEY}_$suffix"
                if (settings.getStringOrNull(oldBase) == null) {
                    settings.putString(oldBase, settings.getString(KEY_COMPATIBLE_AI_BASE_URL, ""))
                }
                if (settings.getStringOrNull(oldModel) == null) {
                    settings.putString(oldModel, settings.getString(KEY_COMPATIBLE_AI_MODEL, ""))
                }
                if (secure.getStringOrNull(oldKey) == null) {
                    val legacyKey = readSecret(KEY_COMPATIBLE_AI_API_KEY)
                    if (legacyKey.isNotBlank()) writeSecret(oldKey, legacyKey)
                }
                settings.putBoolean(KEY_COMPATIBLE_AI_CONFIGS_MIGRATED, true)
            }
            settings.putString(KEY_COMPATIBLE_AI_FORMAT, value)
        }

    var compatibleAiBaseUrl: String
        get() = compatibleAiBaseUrlFor(compatibleAiFormat)
        set(value) = settings.putString(compatibleKey(KEY_COMPATIBLE_AI_BASE_URL), value.trim())

    var compatibleAiModel: String
        get() = settings.getString(compatibleKey(KEY_COMPATIBLE_AI_MODEL),
            if (!settings.getBoolean(KEY_COMPATIBLE_AI_CONFIGS_MIGRATED, false) && compatibleAiFormat == settings.getString(KEY_COMPATIBLE_AI_FORMAT, "OPENAI")) settings.getString(KEY_COMPATIBLE_AI_MODEL, "") else "")
        set(value) = settings.putString(compatibleKey(KEY_COMPATIBLE_AI_MODEL), value.trim())

    var compatibleAiApiKey: String
        get() = compatibleAiApiKeyFor(compatibleAiFormat)
        set(value) = writeSecret(compatibleKey(KEY_COMPATIBLE_AI_API_KEY), value.trim())

    fun compatibleAiBaseUrlFor(format: String): String = settings.getString(
        compatibleKey(KEY_COMPATIBLE_AI_BASE_URL, format),
        if (hasLegacyCompatibleConfig(format)) settings.getString(KEY_COMPATIBLE_AI_BASE_URL, "") else ""
    )

    fun compatibleAiApiKeyFor(format: String): String =
        readSecret(compatibleKey(KEY_COMPATIBLE_AI_API_KEY, format)).ifBlank {
            if (hasLegacyCompatibleConfig(format)) readSecret(KEY_COMPATIBLE_AI_API_KEY) else ""
        }

    private fun hasLegacyCompatibleConfig(format: String): Boolean =
        format == compatibleAiFormat && !settings.getBoolean(KEY_COMPATIBLE_AI_CONFIGS_MIGRATED, false)

    private fun compatibleKey(base: String, format: String = compatibleAiFormat): String =
        "${base}_${format.lowercase()}"

    var assistantGoogleModel: String
        get() = settings.getString("assistant_google_model", "")
        set(value) = settings.putString("assistant_google_model", value.trim().removePrefix("models/"))

    fun assistantReasoning(provider: String, model: String): String =
        settings.getString("assistant_reasoning:$provider:$model",
            if (provider in listOf("AILA_CLOUD", "ON_DEVICE")) {
                if (settings.getBoolean(KEY_ASSISTANT_THINKING, false)) "on" else "off"
            } else ""
        )

    fun setAssistantReasoning(provider: String, model: String, value: String) {
        settings.putString("assistant_reasoning:$provider:$model", value)
    }

    var isLocalAiEnabled: Boolean
        get() = settings.getBoolean(KEY_LOCAL_AI_ENABLED, true)
        set(value) = settings.putBoolean(KEY_LOCAL_AI_ENABLED, value)

    /**
     * `id` del modello di AI locale scelto (vedi `LocalAiCatalog`). Vuoto = nessuna scelta
     * ancora fatta, quindi vale il consigliato per la fascia di RAM del telefono.
     *
     * Si salva l'id e non il percorso del file: il percorso cambia a ogni reinstallazione
     * dell'app, l'id no.
     */
    var localAiModelId: String
        get() = settings.getString(KEY_LOCAL_AI_MODEL, "")
        set(value) = settings.putString(KEY_LOCAL_AI_MODEL, value)

    var isBoardNotificationEnabled: Boolean
        get() = settings.getBoolean(KEY_BOARD_NOTIFICATIONS_ENABLED, true)
        set(value) = settings.putBoolean(KEY_BOARD_NOTIFICATIONS_ENABLED, value)

    var isSystemNotificationsEnabled: Boolean
        get() = settings.getBoolean(KEY_SYSTEM_NOTIFICATIONS_ENABLED, true)
        set(value) = settings.putBoolean(KEY_SYSTEM_NOTIFICATIONS_ENABLED, value)

    /** Il Rappresentante puo' nascondere il pannello di gestione dei fantocci nella Mappa Posti. */
    var isSeatMapDummiesMenuEnabled: Boolean
        get() = settings.getBoolean(KEY_SEATMAP_DUMMIES_MENU_ENABLED, true)
        set(value) = settings.putBoolean(KEY_SEATMAP_DUMMIES_MENU_ENABLED, value)

    /**
     * Onboarding a 3 schermate già visto: mostrato una sola volta al primo avvio, prima del
     * login. Si azzera solo svuotando i dati dell'app (o con [clear], cioè al logout).
     */
    var hasSeenOnboarding: Boolean
        get() = settings.getBoolean(KEY_ONBOARDING_SEEN, false)
        set(value) = settings.putBoolean(KEY_ONBOARDING_SEEN, value)

    /**
     * Ultime ricerche fatte nella ricerca globale, più recente per prima. Salvate in locale e
     * mai inviate al server: servono solo a ripresentare le voci nella schermata di ricerca.
     */
    val recentSearches: List<String>
        get() = settings.getStringOrNull(KEY_RECENT_SEARCHES)
            ?.split("\n")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

    /** Registra una ricerca in cima all'elenco, senza duplicati e tenendone al massimo cinque. */
    fun rememberSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        val updated = (listOf(clean) + recentSearches.filter { !it.equals(clean, ignoreCase = true) })
            .take(MAX_RECENT_SEARCHES)
        settings.putString(KEY_RECENT_SEARCHES, updated.joinToString("\n"))
    }

    fun clearRecentSearches() {
        settings.remove(KEY_RECENT_SEARCHES)
    }

    /**
     * Sondaggi per cui lo studente ha premuto "Invia le mie scelte".
     *
     * **Per ora è solo locale.** Perché l'algoritmo possa partire "quando tutti hanno finito"
     * serve che l'invio arrivi al server: una colonna `submitted_at` su `interrogation_votes` (o
     * una tabella a parte) e un endpoint che la valorizzi. Finché non c'è, questo flag serve a
     * chiudere il flusso lato studente — sa di aver finito e non tocca più i voti per sbaglio —
     * ma il Rappresentante non può vedere chi ha inviato.
     */
    fun getSubmittedPollIds(): Set<String> =
        settings.getStringOrNull(KEY_SUBMITTED_POLLS)
            ?.split("\n")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty()

    fun isPollSubmitted(pollId: String): Boolean =
        pollId in getSubmittedPollIds()

    fun setPollSubmitted(pollId: String, submitted: Boolean) {
        val current = settings.getStringOrNull(KEY_SUBMITTED_POLLS)?.split("\n")
            ?.filter { it.isNotBlank() }.orEmpty()
        val updated = if (submitted) (current + pollId).distinct() else current.filter { it != pollId }
        settings.putString(KEY_SUBMITTED_POLLS, updated.joinToString("\n"))
    }

    /** Ore di lezione al giorno della classe (5 o 6), l'ultima nota: serve anche senza rete. */
    var classLessonHours: Int
        get() = settings.getInt(KEY_CLASS_LESSON_HOURS, 6).takeIf { it == 5 || it == 6 } ?: 6
        set(value) = settings.putInt(KEY_CLASS_LESSON_HOURS, value)

    // --- Bozze delle proposte della Mappa Posti -------------------------------------------------
    // Le tre proposte calcolate ma NON ancora pubblicate restano sul dispositivo del
    // Rappresentante (nessun server): uscendo e rientrando non si perdono. Con loro si salvano gli
    // input dell'ottimizzatore dell'ultima generazione, perche' l'editor manuale ricalcola
    // l'andamento live riusando quelli (vedi MainAppShell, stati seatMapOptimizer*).
    // Muoiono alla pubblicazione (sostituite da una nuova generazione) o al tasto "Riavvolgi".

    fun readSeatMapDraft(): SeatMapProposalsDraft? {
        val raw = settings.getStringOrNull(KEY_SEATMAP_DRAFTS) ?: return null
        // Stesso criterio delle analisi e della cronologia: JSON vecchio o corrotto = bozza inesistente.
        return try {
            json.decodeFromString<SeatMapProposalsDraft>(raw)
        } catch (e: Exception) {
            null
        }
    }

    fun saveSeatMapDraft(draft: SeatMapProposalsDraft) {
        if (draft.proposals.isEmpty()) return
        settings.putString(KEY_SEATMAP_DRAFTS, json.encodeToString(draft))
    }

    fun clearSeatMapDraft() {
        settings.remove(KEY_SEATMAP_DRAFTS)
    }

    // --- Aggiornamenti dell'app (vedi circolareplus.update.AppUpdateManager) -------------------

    var updateChannelPreference: String
        get() = settings.getString(KEY_UPDATE_CHANNEL, "auto")
        set(value) = settings.putString(KEY_UPDATE_CHANNEL, value)

    /** Ultimo controllo automatico delle release su GitHub: tra uno e l'altro passano ore. */
    var updateLastCheckMillis: Long
        get() = settings.getLong(KEY_UPDATE_LAST_CHECK, 0L)
        set(value) = settings.putLong(KEY_UPDATE_LAST_CHECK, value)

    /** Tag per cui l'utente ha toccato "Piu' tardi": l'avviso automatico non si ripete per quello. */
    var updateDownloadedIdentity: String
        get() = settings.getString(KEY_UPDATE_DOWNLOADED_IDENTITY, "")
        set(value) = settings.putString(KEY_UPDATE_DOWNLOADED_IDENTITY, value)

    var updateDismissedTag: String
        get() = settings.getString(KEY_UPDATE_DISMISSED_TAG, "")
        set(value) = settings.putString(KEY_UPDATE_DISMISSED_TAG, value)

    // --- Aspetto -----------------------------------------------------------------------------

    var isDarkMode: Boolean
        get() = settings.getBoolean(KEY_DARK_MODE, false)
        set(value) = settings.putBoolean(KEY_DARK_MODE, value)

    /** Stile grafico: "auto", "glass" o "expressive" (vedi circolareplus.design.UiStyle). */
    var nothingExperienceJson: String
        get() = settings.getString("nothing_experience_v1", "{}")
        set(value) { settings.putString("nothing_experience_v1", value) }

    var uiStyleKey: String
        get() = settings.getString(KEY_UI_STYLE, "auto")
        set(value) = settings.putString(KEY_UI_STYLE, value)

    /** Scelta manuale "Effetti leggeri": null = Automatico, true = Attivi, false = Disattivi. */
    var liteEffectsOverride: Boolean?
        get() = when (settings.getStringOrNull(KEY_LITE_EFFECTS)) {
            "on" -> true
            "off" -> false
            else -> null
        }
        set(value) = when (value) {
            true -> settings.putString(KEY_LITE_EFFECTS, "on")
            false -> settings.putString(KEY_LITE_EFFECTS, "off")
            null -> settings.remove(KEY_LITE_EFFECTS)
        }

    /** Ultima risposta buona dal server: e' l'eta' dei dati mostrati quando si e' offline. */
    var lastOnlineSyncMillis: Long
        get() = settings.getLong(KEY_LAST_ONLINE_SYNC, 0L)
        set(value) = settings.putLong(KEY_LAST_ONLINE_SYNC, value)

    /** Ultimo "scarica tutto per l'uso offline" completato (vedi OfflineSync). */
    var lastFullOfflineSyncMillis: Long
        get() = settings.getLong(KEY_LAST_FULL_OFFLINE_SYNC, 0L)
        set(value) = settings.putLong(KEY_LAST_FULL_OFFLINE_SYNC, value)

    /**
     * Quante circolari, dalla piu' recente, tenere sul telefono con PDF e testo per la ricerca
     * offline. 0 = tutte. Vedi OfflineSync.
     */
    var offlineCircularLimit: Int
        get() = settings.getInt(KEY_OFFLINE_CIRCULAR_LIMIT, DEFAULT_OFFLINE_CIRCULAR_LIMIT)
        set(value) = settings.putInt(KEY_OFFLINE_CIRCULAR_LIMIT, value)

    /** Colore principale scelto dall'utente ("blue" = predefinito AILA). */
    var accentKey: String
        get() = settings.getString(KEY_ACCENT, "blue")
        set(value) = settings.putString(KEY_ACCENT, value)

    /** Le materie sono colorate per impostazione iniziale; scelta conservata solo sul dispositivo. */
    var subjectColorsEnabled: Boolean
        get() = settings.getBoolean(KEY_SUBJECT_COLORS_ENABLED, true)
        set(value) = settings.putBoolean(KEY_SUBJECT_COLORS_ENABLED, value)

    /** Solo le personalizzazioni vengono salvate: le materie non modificate usano i colori standard. */
    var subjectColorOverrides: Map<String, String>
        get() = runCatching {
            json.decodeFromString<Map<String, String>>(settings.getString(KEY_SUBJECT_COLOR_OVERRIDES, "{}"))
        }.getOrDefault(emptyMap())
        set(value) {
            settings.putString(KEY_SUBJECT_COLOR_OVERRIDES, Json.encodeToString(value))
        }

    /** Indicatori colorati per gli eventi nel selettore mensile; la scelta resta sul dispositivo. */
    var daySelectorColorsEnabled: Boolean
        get() = settings.getBoolean(KEY_DAY_SELECTOR_COLORS_ENABLED, true)
        set(value) = settings.putBoolean(KEY_DAY_SELECTOR_COLORS_ENABLED, value)

    var localTranscriptionOnly: Boolean
        get() = settings.getBoolean("local_transcription_only", false)
        set(value) = settings.putBoolean("local_transcription_only", value)

    var preferLocalTranscription: Boolean
        get() = settings.getBoolean("prefer_local_transcription", true)
        set(value) = settings.putBoolean("prefer_local_transcription", value)

    var secondaryAccentKey: String
        get() = settings.getString("secondary_accent_color", "violet")
        set(value) = settings.putString("secondary_accent_color", value)
    var tertiaryAccentKey: String
        get() = settings.getString("tertiary_accent_color", "teal")
        set(value) = settings.putString("tertiary_accent_color", value)

    // --- Filtri delle notifiche ----------------------------------------------------------------

    /**
     * Categorie di notifiche silenziate. Si memorizzano quelle SPENTE e non quelle accese, così
     * una categoria nuova aggiunta in futuro parte attiva senza bisogno di migrazioni.
     */
    fun isNotificationKindEnabled(kind: String): Boolean =
        kind !in (settings.getStringOrNull(KEY_MUTED_NOTIFICATIONS)?.split("\n").orEmpty())

    /** Le categorie spente, da mandare al server insieme al token push (vedi FcmRepository). */
    val mutedNotificationKinds: List<String>
        get() = settings.getStringOrNull(KEY_MUTED_NOTIFICATIONS)?.split("\n")
            ?.filter { it.isNotBlank() }.orEmpty()

    fun setNotificationKindEnabled(kind: String, enabled: Boolean) {
        val muted = settings.getStringOrNull(KEY_MUTED_NOTIFICATIONS)?.split("\n")
            ?.filter { it.isNotBlank() }.orEmpty()
        val updated = if (enabled) muted.filter { it != kind } else (muted + kind).distinct()
        settings.putString(KEY_MUTED_NOTIFICATIONS, updated.joinToString("\n"))
    }

    // --- Rilevamento novità --------------------------------------------------------------------
    // Servono a capire cosa è cambiato dall'ultima volta che l'utente ha guardato, per poter
    // scrivere una notifica locale. Il push vero (FCM) resta, ma copre solo i casi in cui il
    // server manda davvero un messaggio: tutto il resto (nuova circolare vista al primo
    // caricamento, nuova proposta, nuova disposizione dei banchi) prima non lasciava traccia.

    var lastSeenCircularNumber: Int
        get() = settings.getInt(KEY_LAST_SEEN_CIRCULAR, 0)
        set(value) = settings.putInt(KEY_LAST_SEEN_CIRCULAR, value)

    /**
     * Ultimo numero circolare visto dal refresh in background iOS. Separato da
     * [lastSeenCircularNumber], che è il segnalibro della campanella: se il background lo
     * spostasse, la campanella non registrerebbe più le circolari nuove.
     */
    var bgLastCircularNumber: Int
        get() = settings.getInt(KEY_BG_LAST_CIRCULAR, 0)
        set(value) = settings.putInt(KEY_BG_LAST_CIRCULAR, value)

    /** Menu diagnostica sbloccato con 7 tocchi su "Versione" nelle Impostazioni. */
    var isDebugMenuEnabled: Boolean
        get() = settings.getBoolean(KEY_DEBUG_MENU, false)
        set(value) = settings.putBoolean(KEY_DEBUG_MENU, value)

    /** Log dei risvegli in background (scritto da Swift), vuoto se assente. */
    val backgroundLog: String
        get() = settings.getStringOrNull(KEY_BG_LOG) ?: ""

    fun clearBackgroundLog() {
        settings.remove(KEY_BG_LOG)
    }

    /** Raccolta statistiche anonime di sviluppo (attiva di default, disattivabile in Impostazioni -> Privacy). */
    var analyticsEnabled: Boolean
        get() = settings.getBoolean(KEY_ANALYTICS_ENABLED, true)
        set(value) = settings.putBoolean(KEY_ANALYTICS_ENABLED, value)

    /** Ultima versione dell'informativa sulla privacy accettata dall'utente. */
    var privacyAcceptedVersion: String
        get() = settings.getString(KEY_PRIVACY_ACCEPTED_VERSION, "")
        set(value) = settings.putString(KEY_PRIVACY_ACCEPTED_VERSION, value)

    /** Contatore locale dei crash non gestiti da inviare (solo il numero) al prossimo avvio. */
    var pendingCrashCount: Int
        get() = settings.getInt(KEY_PENDING_CRASH_COUNT, 0)
        set(value) = settings.putInt(KEY_PENDING_CRASH_COUNT, value.coerceAtLeast(0))

    /** Ultimo giorno UTC (YYYY-MM-DD) in cui e' stata inviata l'apertura giornaliera. */
    var lastAnalyticsOpenDay: String
        get() = settings.getString(KEY_LAST_ANALYTICS_OPEN_DAY, "")
        set(value) = settings.putString(KEY_LAST_ANALYTICS_OPEN_DAY, value)

    var lastSeenProposalId: String
        get() = settings.getString(KEY_LAST_SEEN_PROPOSAL, "")
        set(value) = settings.putString(KEY_LAST_SEEN_PROPOSAL, value)

    var lastSeenSeatMapSignature: String
        get() = settings.getString(KEY_LAST_SEEN_SEATMAP, "")
        set(value) = settings.putString(KEY_LAST_SEEN_SEATMAP, value)

    var lastSeenPreferencesOpen: Boolean
        get() = settings.getBoolean(KEY_LAST_SEEN_PREFERENCES_OPEN, false)
        set(value) = settings.putBoolean(KEY_LAST_SEEN_PREFERENCES_OPEN, value)

    var lastSeenPollId: String
        get() = settings.getString(KEY_LAST_SEEN_POLL_ID, "")
        set(value) = settings.putString(KEY_LAST_SEEN_POLL_ID, value)

    /**
     * Data di creazione del sondaggio piu' recente gia' visto. Prima si confrontava la data di un
     * sondaggio con l'id (un UUID) dell'ultimo visto: a seconda della prima cifra dell'UUID non
     * si segnalava mai nulla o si ripetevano tutti i sondaggi a ogni apertura.
     */
    var lastSeenPollCreatedAt: String
        get() = settings.getString(KEY_LAST_SEEN_POLL_CREATED_AT, "")
        set(value) = settings.putString(KEY_LAST_SEEN_POLL_CREATED_AT, value)

    /** Utente a cui appartengono i dati personali salvati qui (chiave AI, campanella, assistente...). */
    var dataOwnerId: String
        get() = settings.getString(KEY_DATA_OWNER, "")
        set(value) = settings.putString(KEY_DATA_OWNER, value)

    /**
     * Topic FCM a cui questo telefono e' iscritto (separati da virgola). Non si cancella con i dati
     * dell'account: serve a toglierlo dai topic della classe precedente se entra qualcun altro.
     */
    var fcmTopics: List<String>
        get() = settings.getString(KEY_FCM_TOPICS, "").split(',').filter { it.isNotBlank() }
        set(value) = settings.putString(KEY_FCM_TOPICS, value.joinToString(","))

    /** Cursore di /api/circulars/analyses usato dal giro in background (vedi BackgroundCircularsSync). */
    var backgroundAnalysesCursor: String
        get() = settings.getString(KEY_BG_ANALYSES_CURSOR, "")
        set(value) = settings.putString(KEY_BG_ANALYSES_CURSOR, value)

    var authToken: String
        get() = readSecret(KEY_AUTH_TOKEN)
        set(value) = writeSecret(KEY_AUTH_TOKEN, value)

    var currentUserId: String
        get() = settings.getString(KEY_USER_ID, "")
        set(value) = settings.putString(KEY_USER_ID, value)

    /**
     * Ultimo profilo utente ricevuto dal server, in JSON.
     *
     * Serve a una cosa sola: poter entrare nell'app senza rete. Prima, all'avvio in modalità
     * aereo, il ripristino della sessione falliva e l'app cancellava il token — cioè faceva
     * uscire dall'account invece di mostrare gli stati "nessuna connessione". Con questa copia,
     * il token resta e si entra con l'ultimo profilo conosciuto. Viene svuotata al logout.
     */
    var cachedUserJson: String
        get() = settings.getString(KEY_CACHED_USER, "")
        set(value) = settings.putString(KEY_CACHED_USER, value)

    /**
     * Aggiunge una notifica al log locale (mai inviata al server) e scarta quelle più vecchie
     * della soglia di conservazione. Va chiamata dal lato piattaforma che riceve davvero il push
     * (es. il FirebaseMessagingService su Android), non dal solo invio.
     */
    fun addNotification(title: String, body: String, category: String = "", id: String? = null) {
        val now = currentTimeMillis()
        val entry = NotificationLogEntry(
            id = id ?: "$now-${(0..999999).random()}",
            title = title,
            body = body,
            receivedAtMillis = now,
            category = category
        )
        val updated = (readNotifications(now) + entry).sortedByDescending { it.receivedAtMillis }
        writeNotifications(updated)
        notificationChanges.update { it + 1 }
    }

    /**
     * Punto unico con cui Android e iOS registrano un push appena ricevuto: applica gli
     * interruttori dell'utente, evita i doppioni e scrive nella campanella. Ritorna `true` se
     * la piattaforma deve anche mostrare la notifica di sistema (banner).
     *
     * - Categoria silenziata in Impostazioni: né campanella né banner.
     * - "Notifiche di sistema" spento: solo campanella, niente banner.
     * - [messageId] già visto (es. iOS: prima `willPresent`, poi il tocco `didReceive` sullo
     *   stesso messaggio): non si scrive di nuovo, la campanella non ha doppioni.
     *
     * [messageId] deve essere l'id del messaggio FCM; se assente si registra senza dedup.
     */
    fun onPushReceived(messageId: String?, title: String, body: String, category: String): Boolean {
        val kind = when (category) {
            "seatmap_preferences" -> "seatmap"
            "ranking_polls" -> "polls"
            else -> category
        }
        if (kind.isNotBlank() && !isNotificationKindEnabled(kind)) return false

        val id = messageId?.takeIf { it.isNotBlank() }?.let { "push-$it" }
        val alreadyLogged = id != null && readNotifications(currentTimeMillis()).any { it.id == id }
        if (!alreadyLogged) addNotification(title, body, category, id)
        return isSystemNotificationsEnabled
    }

    /** Elenco notifiche non scadute, più recenti prima. Le scritture rimuovono quelle scadute. */
    fun listNotifications(): List<NotificationLogEntry> =
        readNotifications(currentTimeMillis()).sortedByDescending { it.receivedAtMillis }

    fun markAllNotificationsRead() {
        writeNotifications(readNotifications(currentTimeMillis()).map { it.copy(read = true) })
    }

    fun markNotificationCategoriesRead(categories: Set<String>) {
        val fresh = readNotifications(currentTimeMillis())
        if (fresh.any { !it.read && it.category in categories }) {
            writeNotifications(fresh.map { if (it.category in categories) it.copy(read = true) else it })
        }
    }

    var seenBureaucracyPracticeIds: Set<String>
        get() = settings.getStringOrNull(KEY_SEEN_BUREAUCRACY)?.lineSequence()?.filter(String::isNotBlank)?.toSet().orEmpty()
        set(value) = settings.putString(KEY_SEEN_BUREAUCRACY, value.joinToString("\n"))

    var dismissedBureaucracyPracticeIds: Set<String>
        get() = settings.getStringOrNull(KEY_DISMISSED_BUREAUCRACY)?.lineSequence()?.filter(String::isNotBlank)?.toSet().orEmpty()
        set(value) = settings.putString(KEY_DISMISSED_BUREAUCRACY, value.joinToString("\n"))

    fun clearNotifications() {
        settings.remove(KEY_NOTIFICATION_LOG)
    }

    /**
     * Le conversazioni archiviate di AILA Assistant, la piu' recente prima.
     *
     * Stanno sul dispositivo e non sul server di proposito: una trascrizione della chat contiene
     * le analisi personali delle circolari, le scadenze di chi ha chiesto e i dati della mappa
     * posti, cioe' esattamente quello che l'app promette di non far uscire dal telefono (vedi
     * README, "Privacy & AI"). Il prezzo accettato e' che la cronologia non si sincronizza fra
     * dispositivi e si perde a reinstallazione — e che il logout la cancella, perche'
     * [clear] svuota le impostazioni.
     */
    fun listAssistantConversations(): List<AssistantConversation> =
        readAssistantConversations().sortedByDescending { it.updatedAtMillis }

    /**
     * Salva una conversazione, o aggiorna quella con lo stesso `id` se c'e' gia'.
     *
     * Si chiama a ogni messaggio e non all'uscita dalla schermata: l'app puo' essere chiusa dal
     * sistema mentre il modello sta ancora rispondendo, e una cronologia che perde proprio
     * l'ultima conversazione e' quella che serve meno.
     */
    fun saveAssistantConversation(conversation: AssistantConversation) {
        if (conversation.messages.isEmpty()) return
        val existingList = readAssistantConversations()
        val previousPinned = existingList.firstOrNull { it.id == conversation.id }?.pinned ?: false
        val trimmed = conversation.copy(
            messages = conversation.messages.takeLast(MAX_ASSISTANT_MESSAGES),
            pinned = conversation.pinned || previousPinned
        )
        val others = existingList.filter { it.id != trimmed.id }
        val combined = (listOf(trimmed) + others)
        val pinned = combined.filter { it.pinned }.sortedByDescending { it.updatedAtMillis }
        val unpinned = combined.filterNot { it.pinned }.sortedByDescending { it.updatedAtMillis }
        val updated = (pinned + unpinned).take(MAX_ASSISTANT_CONVERSATIONS)
        writeAssistantConversations(updated)
    }

    fun setAssistantConversationPinned(id: String, pinned: Boolean) {
        val updated = readAssistantConversations().map {
            if (it.id == id) it.copy(pinned = pinned) else it
        }
        writeAssistantConversations(updated)
    }

    fun deleteAssistantConversation(id: String) {
        writeAssistantConversations(readAssistantConversations().filter { it.id != id })
    }

    /**
     * Le analisi AI delle circolari gia' prodotte (o scaricate dalla cache del server), per numero.
     *
     * Stavano solo in memoria: a ogni riavvio dell'app le spiegazioni sparivano dalla lista e
     * tornavano una per volta, quando tornavano — con l'AI locale, solo aprendo ciascuna
     * circolare. Non si salvano i ripieghi euristici ([CircularAiClassification.isFallback]): non
     * sono spiegazioni, e tenerli bloccherebbe una nuova analisi.
     */
    fun readClassificationCache(): Map<Int, CircularAiClassification> {
        classificationCache?.let { return it }
        val raw = settings.getStringOrNull(KEY_CIRCULAR_ANALYSES) ?: return emptyMap<Int, CircularAiClassification>().also { classificationCache = it }
        return try {
            json.decodeFromString<List<CircularAiClassification>>(raw).associateBy { it.circularNumber }
        } catch (e: Exception) {
            emptyMap()
        }.also { classificationCache = it }
    }

    fun saveClassification(classification: CircularAiClassification) {
        if (classification.isFallback) return
        val updated = (readClassificationCache() + (classification.circularNumber to classification))
            .values
            .sortedByDescending { it.circularNumber }
            .take(MAX_CACHED_ANALYSES)
        classificationCache = updated.associateBy { it.circularNumber }
        settings.putString(KEY_CIRCULAR_ANALYSES, json.encodeToString(updated))
    }

    /**
     * Piu' analisi arrivate dal server in una volta sola (una scrittura invece di una per
     * analisi). Non sostituisce un'analisi migliore gia' salvata con una di livello inferiore.
     */
    fun mergeClassifications(incoming: List<CircularAiClassification>) {
        if (incoming.isEmpty()) return
        val merged = readClassificationCache().toMutableMap()
        for (analysis in incoming) {
            if (analysis.isFallback) continue
            val current = merged[analysis.circularNumber]
            if (current == null || current.tier <= analysis.tier) merged[analysis.circularNumber] = analysis
        }
        val updated = merged.values.sortedByDescending { it.circularNumber }.take(MAX_CACHED_ANALYSES)
        classificationCache = updated.associateBy { it.circularNumber }
        settings.putString(KEY_CIRCULAR_ANALYSES, json.encodeToString(updated))
    }

    fun clearAssistantHistory() {
        settings.remove(KEY_ASSISTANT_HISTORY)
    }

    private fun readAssistantConversations(): List<AssistantConversation> {
        val raw = settings.getStringOrNull(KEY_ASSISTANT_HISTORY) ?: return emptyList()
        // Stesso criterio del log notifiche: se il JSON e' di un formato vecchio o corrotto si
        // riparte da vuoto, invece di far crashare l'apertura della chat per una cronologia.
        return try {
            json.decodeFromString<List<AssistantConversation>>(raw)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeAssistantConversations(conversations: List<AssistantConversation>) {
        settings.putString(KEY_ASSISTANT_HISTORY, json.encodeToString(conversations))
    }

    private fun readNotifications(now: Long): List<NotificationLogEntry> {
        val raw = settings.getStringOrNull(KEY_NOTIFICATION_LOG) ?: return emptyList()
        val all = try {
            json.decodeFromString<List<NotificationLogEntry>>(raw)
        } catch (e: Exception) {
            emptyList()
        }
        return all.filter { now - it.receivedAtMillis <= NOTIFICATION_RETENTION_MILLIS }
    }

    private fun writeNotifications(entries: List<NotificationLogEntry>) {
        settings.putString(KEY_NOTIFICATION_LOG, json.encodeToString(entries))
    }

    /**
     * Al logout: via tutto quello che appartiene all'account (sessione, chiave AI personale,
     * campanella, cronologia dell'assistente, analisi della sua classe, ricerche, segni di
     * "gia' visto"). Restano le preferenze del telefono: tema, stile, colore, notifiche, modello di
     * AI locale scelto, onboarding. Prima il logout toglieva solo il token, e chi entrava dopo sullo
     * stesso telefono si ritrovava chiave Gemini e conversazioni dell'altro.
     */
    fun clearUserData() {
        aiPreferencesCache = null
        classificationCache = null
        settings.remove("aca_policy_v1"); settings.remove("aca_policy_pending")
        circolareplus.ai.AcaPolicyState.preferences = circolareplus.data.remote.dto.AcaPreferencesDto()
        circolareplus.platform.IncomingContentInbox.clear()
        listOf(
            KEY_AUTH_TOKEN, KEY_USER_ID, KEY_CACHED_USER, KEY_USER_AI_API_KEY, KEY_COMPATIBLE_AI_API_KEY,
            KEY_COMPATIBLE_AI_FORMAT, KEY_COMPATIBLE_AI_BASE_URL, KEY_COMPATIBLE_AI_MODEL, KEY_COMPATIBLE_AI_CONFIGS_MIGRATED,
            KEY_NOTIFICATION_LOG, KEY_SEEN_BUREAUCRACY, KEY_DISMISSED_BUREAUCRACY, KEY_ASSISTANT_HISTORY, KEY_CIRCULAR_ANALYSES,
            KEY_RECENT_SEARCHES, KEY_SUBMITTED_POLLS,
            KEY_LAST_SEEN_CIRCULAR, KEY_LAST_SEEN_PROPOSAL, KEY_LAST_SEEN_SEATMAP,
            KEY_LAST_SEEN_PREFERENCES_OPEN, KEY_LAST_SEEN_POLL_ID, KEY_LAST_SEEN_POLL_CREATED_AT,
            KEY_BG_LAST_CIRCULAR, KEY_BG_ANALYSES_CURSOR,
            KEY_LAST_ONLINE_SYNC, KEY_LAST_FULL_OFFLINE_SYNC, KEY_DATA_OWNER,
            KEY_SEATMAP_DRAFTS
        ).forEach { settings.remove(it) }
        for (format in listOf("openai", "anthropic", "google")) {
            listOf(KEY_COMPATIBLE_AI_BASE_URL, KEY_COMPATIBLE_AI_MODEL, KEY_COMPATIBLE_AI_API_KEY)
                .forEach { settings.remove("${it}_$format") }
        }
        clearSecrets()
    }

    /**
     * Svuota le impostazioni (usato al logout) tenendo però il flag dell'onboarding: dopo un
     * logout si torna al login, non alle schermate di presentazione — quelle si vedono una volta
     * sola per installazione.
     */
    fun clear() {
        aiPreferencesCache = null
        classificationCache = null
        val onboardingSeen = hasSeenOnboarding
        clearSecrets()
        settings.clear()
        hasSeenOnboarding = onboardingSeen
    }

    // --- Segreti (token, chiave Gemini) ----------------------------------------------------

    private val separateSecureStorage get() = secure !== settings

    private fun readSecret(key: String): String {
        if (!separateSecureStorage) return settings.getString(key, "")
        // Il Portachiavi sopravvive alla disinstallazione, le impostazioni no: senza il segno
        // nelle impostazioni quel che c'e' e' di un'installazione precedente e non deve valere.
        if (!settings.getBoolean(KEY_SECRETS_OWNED, false)) {
            runCatching { secure.remove(key) }
        } else {
            val stored = runCatching { secure.getString(key, "") }.getOrDefault("")
            if (stored.isNotEmpty()) return stored
        }
        // Salvato in chiaro da una versione precedente (o rimasto li' perche' il Portachiavi non
        // rispondeva): si sposta.
        val legacy = settings.getString(key, "")
        if (legacy.isNotEmpty()) writeSecret(key, legacy)
        return legacy
    }

    private fun writeSecret(key: String, value: String) {
        if (!separateSecureStorage) {
            settings.putString(key, value)
            return
        }
        // Primo segreto di questa installazione: via quelli rimasti da una precedente, che
        // altrimenti diventerebbero validi insieme al nuovo segno.
        if (!settings.getBoolean(KEY_SECRETS_OWNED, false)) clearSecrets()
        val saved = runCatching {
            if (value.isEmpty()) secure.remove(key) else secure.putString(key, value)
        }.isSuccess
        if (saved) {
            settings.putBoolean(KEY_SECRETS_OWNED, true)
            settings.remove(key)
        } else {
            // Portachiavi non disponibile: meglio in chiaro che perdere il login.
            settings.putString(key, value)
        }
    }

    private fun clearSecrets() {
        if (!separateSecureStorage) return
        (listOf(KEY_AUTH_TOKEN, KEY_USER_AI_API_KEY, KEY_COMPATIBLE_AI_API_KEY) +
            listOf("openai", "anthropic", "google").map { "${KEY_COMPATIBLE_AI_API_KEY}_$it" })
            .forEach { key -> runCatching { secure.remove(key) } }
    }
}

/**
 * Una bozza di proposte della mappa posti: le tre disposizioni calcolate e non ancora
 * pubblicate piu' gli input dell'ottimizzatore con cui sono nate (pesi, storico, voti e
 * preferenze). Serve a ripresentare le proposte uguali dopo il rientro nell'app (v1.1.6) e a
 * far ricalcolare live l'editor manuale con gli stessi parametri di prima, senza rifare le
 * chiamate di rete. I tipi sono tutti @Serializable: DeskAssignment/SeatMapProposal/...
 * nell'algoritmo, StudentProfile/RepresentativeRating/SocialPreferenceScore nel dominio;
 * le coppie (String,String) e (Int,Int) usano i serializer predefiniti di kotlinx.serialization.
 */
@Serializable
data class SeatMapProposalsDraft(
    val requestedDeskSlots: List<SeatMapOptimizer.DeskSlot>? = null,
    val retainedProposalIds: Set<String> = emptySet(),
    /** Le tre proposte, nello stesso ordine mostrato dalla schermata (prima la "MIGLIORE"). */
    val proposals: List<SeatMapProposal> = emptyList(),
    /** Modalita' richiesta per l'ultima generazione: etichetta "banchi da due/tre" in UI. */
    val seatsPerDesk: Int = SeatMapOptimizer.SEATS_PER_DESK_PAIR,
    // Input dell'ottimizzatore dell'ultima generazione, per il ricalcolo live nell'editor.
    val profiles: Map<String, StudentProfile> = emptyMap(),
    val ratings: Map<String, RepresentativeRating> = emptyMap(),
    val disciplinePairs: Set<Pair<String, String>> = emptySet(),
    val socialPreferences: Map<Pair<String, String>, SocialPreferenceScore> = emptyMap(),
    val history: List<SeatMapHistoryRecord> = emptyList(),
    val weights: OptimizerWeights = OptimizerWeights(),
    val isSmallClass: Boolean = false,
    val rotation: circolareplus.algorithms.SeatMapRotationPolicy = circolareplus.algorithms.SeatMapRotationPolicy(),
    val rowResets: List<circolareplus.algorithms.SeatRowRotationReset> = emptyList()
)
