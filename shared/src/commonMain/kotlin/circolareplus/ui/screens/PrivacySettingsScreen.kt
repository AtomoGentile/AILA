package circolareplus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import circolareplus.PrivacyPolicy
import circolareplus.design.AilaBackBar
import circolareplus.design.AilaCard
import circolareplus.design.AilaSectionTitle
import circolareplus.design.AilaSwitch
import circolareplus.design.AppTheme
import kotlinx.coroutines.launch

/**
 * Schermata Impostazioni -> Privacy: mostra l'intera informativa e, alla fine,
 * il controllo per scollegare/ricollegare il proprio account dalle statistiche anonime.
 */
@Composable
fun PrivacySettingsScreen(
    acceptedVersion: String?,
    analyticsEnabled: Boolean,
    onToggleAnalytics: suspend (Boolean) -> Unit,
    onBackClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.BackgroundLight)
    ) {
        AilaBackBar(title = "Privacy", onBackClick = onBackClick)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space16),
            verticalArrangement = Arrangement.spacedBy(AppTheme.Space16)
        ) {
            AilaSectionTitle(
                text = if (!acceptedVersion.isNullOrBlank()) {
                    "Informativa (accettata: $acceptedVersion)"
                } else {
                    "Informativa (versione ${PrivacyPolicy.CURRENT_VERSION})"
                }
            )

            AilaCard(modifier = Modifier.fillMaxWidth()) {
                PrivacyPolicyContent(modifier = Modifier.padding(AppTheme.Space16))
            }

            AilaSectionTitle(text = "Statistiche anonime di sviluppo")

            AilaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(AppTheme.Space16),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Condividi statistiche anonime",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AppTheme.TextDark
                            )
                            Text(
                                text = if (analyticsEnabled) {
                                    "Attivo: invia solo conteggi aggregati anonimi (senza IP, orari o contenuti)."
                                } else {
                                    "Disattivato: nessun nuovo evento viene registrato per il tuo account."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.TextMuted
                            )
                        }
                        AilaSwitch(
                            checked = analyticsEnabled,
                            enabled = !isSaving,
                            onCheckedChange = { next ->
                                if (isSaving) return@AilaSwitch
                                isSaving = true
                                statusMessage = null
                                isError = false
                                scope.launch {
                                    try {
                                        onToggleAnalytics(next)
                                        statusMessage = if (next) {
                                            "Raccolta statistiche anonime riattivata."
                                        } else {
                                            "Hai scollegato il tuo account dalla raccolta dati."
                                        }
                                    } catch (e: Exception) {
                                        isError = true
                                        statusMessage = e.message ?: "Impossibile aggiornare la preferenza. Riprova."
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            }
                        )
                    }

                    Text(
                        text = "Disattivando questa opzione, nei resoconti di sviluppo potrebbe comunque apparire il numero totale degli utenti che hanno scelto di non partecipare, senza identificare chi sono.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.TextFaint
                    )

                    if (statusMessage != null) {
                        Text(
                            text = statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) AppTheme.TintRedInk else AppTheme.TextMuted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(AppTheme.Space16))
        }
    }
}
