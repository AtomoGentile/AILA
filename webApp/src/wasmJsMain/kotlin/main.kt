import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import circolareplus.data.AppContainer
import circolareplus.design.AilaAccent
import circolareplus.design.AilaTheme
import circolareplus.design.AppTheme
import circolareplus.design.UiStyle
import circolareplus.platform.OfflineStore
import circolareplus.ui.screens.MainAppShell
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/**
 * Punto d'ingresso della PWA: l'equivalente di MainActivity (Android) e MainViewController (iOS).
 * La sessione la ripristina MainAppShell da sé, dal token salvato nel localStorage.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // Tema riletto prima della prima composizione, come sulle altre piattaforme: senza, chi usa il
    // tema scuro vedrebbe un lampo chiaro a ogni avvio.
    AppTheme.isDarkMode = AppContainer.settings.isDarkMode
    AppTheme.uiStyle = UiStyle.fromKey(AppContainer.settings.uiStyleKey)
    AppTheme.accent = AilaAccent.fromKey(AppContainer.settings.accentKey)
    AppTheme.secondaryAccent = circolareplus.design.AilaAccent.fromKey(AppContainer.settings.secondaryAccentKey)
    AppTheme.tertiaryAccent = circolareplus.design.AilaAccent.fromKey(AppContainer.settings.tertiaryAccentKey)
    AppTheme.liteEffectsOverride = AppContainer.settings.liteEffectsOverride

    // Service worker, notifiche push, rientro in primo piano (come onStart/onResume su Android).
    circolareplus.web.installWebLifecycle()
    circolareplus.platform.initializeWebContentIngress()
    installCrashCounter { AppContainer.analytics.trackError("crash") }

    // La copia offline sta in IndexedDB (asincrona) ma l'app la legge in modo sincrono: va caricata
    // in memoria prima che parta la UI. Nel frattempo si vede la schermata di avvio di index.html.
    MainScope().launch {
        OfflineStore.init()
        // isA11YEnabled: Compose affianca al canvas una copia DOM dell'albero di accessibilita'
        // (un elemento per ogni nodo) e la risincronizza a ogni cambio di layout, cioe' a ogni
        // fotogramma di un'animazione o di uno scorrimento, sullo stesso thread che disegna. Su
        // schermate lunghe e' il costo piu' alto dopo il disegno, quindi su Android e computer e'
        // spenta. Su iOS invece deve restare accesa: ios-keyboard.js riconosce da li' il campo di
        // testo toccato e gli apre la tastiera dentro il gesto (senza, si apre e si richiude
        // subito). ?a11y=1 la riaccende dove e' spenta, ?a11y=0 la spegne anche su iOS: vedi
        // perf-debug.js.
        ComposeViewport(viewportContainerId = viewportContainerId(), configure = { isA11YEnabled = a11yRequested() }) {
            // Il primo fotogramma di Compose e' pronto: via la schermata di avvio HTML.
            LaunchedEffect(Unit) { hideSplash() }
            AilaTheme { MainAppShell() }
        }
    }
}

// Una pagina già aperta durante un aggiornamento può ancora avere il vecchio HTML in cache.
private fun viewportContainerId(): String? =
    js("document.getElementById('aila-viewport') ? 'aila-viewport' : null")

private fun a11yRequested(): Boolean = js("window.__ailaA11y === true")

private fun installCrashCounter(onCrash: () -> Unit) {
    val cb: () -> Unit = onCrash
    installCrashListenersJs(cb)
}

private fun installCrashListenersJs(onCrash: () -> Unit) {
    js("window.addEventListener('error', function() { onCrash(); }); window.addEventListener('unhandledrejection', function() { onCrash(); });")
}

private fun hideSplash() {
    js("if (window.__ailaStartupReady) window.__ailaStartupReady(); var s = document.getElementById('aila-splash'); if (s) { s.classList.add('done'); setTimeout(function () { s.remove(); }, 400); }")
}
