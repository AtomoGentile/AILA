package circolareplus

import circolareplus.data.analytics.AnalyticsBatchDto
import circolareplus.data.analytics.AppAnalytics
import circolareplus.data.local.LocalSettingsManager
import com.russhwolf.settings.Settings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class InMemorySettings : Settings {
    private val map = mutableMapOf<String, Any>()
    override val keys: Set<String> get() = map.keys
    override val size: Int get() = map.size
    override fun clear() = map.clear()
    override fun remove(key: String) { map.remove(key) }
    override fun hasKey(key: String): Boolean = map.containsKey(key)
    override fun putInt(key: String, value: Int) { map[key] = value }
    override fun getInt(key: String, defaultValue: Int): Int = map[key] as? Int ?: defaultValue
    override fun getIntOrNull(key: String): Int? = map[key] as? Int
    override fun putLong(key: String, value: Long) { map[key] = value }
    override fun getLong(key: String, defaultValue: Long): Long = map[key] as? Long ?: defaultValue
    override fun getLongOrNull(key: String): Long? = map[key] as? Long
    override fun putString(key: String, value: String) { map[key] = value }
    override fun getString(key: String, defaultValue: String): String = map[key] as? String ?: defaultValue
    override fun getStringOrNull(key: String): String? = map[key] as? String
    override fun putFloat(key: String, value: Float) { map[key] = value }
    override fun getFloat(key: String, defaultValue: Float): Float = map[key] as? Float ?: defaultValue
    override fun getFloatOrNull(key: String): Float? = map[key] as? Float
    override fun putDouble(key: String, value: Double) { map[key] = value }
    override fun getDouble(key: String, defaultValue: Double): Double = map[key] as? Double ?: defaultValue
    override fun getDoubleOrNull(key: String): Double? = map[key] as? Double
    override fun putBoolean(key: String, value: Boolean) { map[key] = value }
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = map[key] as? Boolean ?: defaultValue
    override fun getBooleanOrNull(key: String): Boolean? = map[key] as? Boolean
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppAnalyticsTest {

    @Test
    fun privacyPolicyHasCurrentVersionAndDocumentsAnalyticsAndCloudflare() {
        assertEquals("2026-12-29", PrivacyPolicy.CURRENT_VERSION)
        val joined = PrivacyPolicy.sections.joinToString("\n") { "${it.first}: ${it.second}" }
        assertTrue(joined.contains("Statistiche anonime di sviluppo"))
        assertTrue(joined.contains("Impostazioni → Privacy"))
        assertTrue(joined.contains("Cloudflare"))
        assertTrue(joined.contains("15 gennaio 2027"))
    }

    @Test
    fun analyticsDoesNotCollectWithoutExactPrivacyVersionOrWhenOptedOut() = runTest {
        val store = InMemorySettings()
        val settings = LocalSettingsManager(store, store)
        settings.authToken = "tok"
        val sent = mutableListOf<AnalyticsBatchDto>()
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val analytics = AppAnalytics(
            settings = settings,
            scope = scope,
            sender = { sent.add(it); true },
            platformProvider = { "android" },
            versionProvider = { "2.0.8-beta.12" },
            dayProvider = { "2026-12-29" }
        )

        // Old version -> blocked
        analytics.configureSession(
            isLoggedIn = true,
            acceptedVersion = "2026-01-01",
            requiredVersion = PrivacyPolicy.CURRENT_VERSION,
            analyticsEnabled = true
        )
        assertFalse(analytics.isCollecting())
        analytics.trackSection("circolari")
        assertFalse(analytics.flushNow())
        assertTrue(sent.isEmpty())

        // Exact version + enabled -> collects
        analytics.configureSession(
            isLoggedIn = true,
            acceptedVersion = PrivacyPolicy.CURRENT_VERSION,
            requiredVersion = PrivacyPolicy.CURRENT_VERSION,
            analyticsEnabled = true
        )
        assertTrue(analytics.isCollecting())
        analytics.trackSection("circolari")
        analytics.trackAction("vote_cast")
        analytics.trackAction("unknown_action")
        assertTrue(analytics.flushNow())
        assertEquals(1, sent.size)
        assertEquals(mapOf("circolari" to 1), sent[0].sections)
        assertEquals(mapOf("vote_cast" to 1), sent[0].actions)

        // Opt-out -> clears buffer and stops collecting
        analytics.trackSection("mappa")
        analytics.setUserEnabled(false)
        assertFalse(analytics.isCollecting())
        assertFalse(analytics.flushNow())
        assertEquals(1, sent.size)
    }

    @Test
    fun normalizeVersionStripsBuildSuffix() {
        assertEquals("2.0.8-beta.12", AppAnalytics.normalizeVersion("2.0.8-beta.12 (build 42, abc123)"))
        assertEquals("unknown", AppAnalytics.normalizeVersion("   "))
    }
}
