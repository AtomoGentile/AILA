package circolareplus.platform

/**
 * Riconosce la piattaforma di runtime.
 *
 * Usato per applicare logica platform-specific senza dipendenze da moduli
 * di configurazione - per esempio, nascondere la sezione "Scarica modelli" su iOS
 * dove l'AI è quella di sistema.
 */

expect fun isIos(): Boolean

expect fun isAndroid(): Boolean

/**
 * Vero nella PWA (il browser). Sul web tutto gira su un solo thread e si disegna con Skia dentro un
 * canvas: gli effetti che sul telefono sono quasi gratis (sfocature in tempo reale, animazioni che
 * non finiscono mai) li' si pagano a ogni fotogramma. Lo legge AppTheme.liteEffects.
 */
expect fun isWeb(): Boolean

/**
 * Vero sui dispositivi con risorse limitate (Android low-RAM / pre-Android 12 / <= 4 core,
 * iOS in Risparmio Energetico o <= 3.5 GB di RAM, e PWA). Usato da AppTheme.liteEffects quando
 * l'utente non ha forzato una scelta manuale nelle Impostazioni.
 */
expect fun isLowEndDevice(): Boolean

/**
 * Raggio degli angoli arrotondati dello schermo del telefono (0 se lo schermo e' squadrato o non
 * si riesce a saperlo). Serve alle superfici che arrivano fino al bordo in alto (il pannello della
 * Home in Liquid Glass): con gli angoli squadrati il loro bordo di luce finiva sotto la curva
 * dello schermo e se ne perdeva un pezzo proprio dove il riflesso e' piu' forte.
 */
@androidx.compose.runtime.Composable
expect fun displayCornerRadius(): androidx.compose.ui.unit.Dp

/** Versione dell'app installata come la mostra il sistema (es. "1.0.178 (854c8e4)"). */
expect fun appVersionName(): String

/**
 * Vero se nel sistema e' attivo "Riduci movimento" (iOS: Accessibilita' > Movimento) o "Rimuovi
 * animazioni" (Android, scala durata animazioni a 0). Chi soffre di chinetosi o si distrae col
 * movimento lo accende apposta: l'app deve sostituire scorrimenti, rimbalzi e animazioni continue
 * con dissolvenze brevi o immagini ferme. Lo legge AilaTheme e lo copia in AppTheme.reduceMotion.
 */
@androidx.compose.runtime.Composable
expect fun isReduceMotionEnabled(): Boolean

/** Indirizzo base della PWA usato per generare i link condivisibili (es. recupero password). */
expect fun pwaBaseUrl(): String
