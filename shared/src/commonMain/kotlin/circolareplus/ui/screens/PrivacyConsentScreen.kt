package circolareplus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import circolareplus.PrivacyPolicy
import circolareplus.design.AilaCard
import circolareplus.design.AilaPrimaryButton
import circolareplus.design.AilaTextButton
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.platform.PlatformBackHandler
import kotlinx.coroutines.launch

/**
 * Schermata bloccante per l'accettazione obbligatoria dell'informativa sulla privacy.
 * Compare al primo accesso dopo l'introduzione del consenso e ad ogni aggiornamento della versione.
 */
@Composable
fun PrivacyConsentScreen(
    requiredVersion: String = PrivacyPolicy.CURRENT_VERSION,
    previousVersion: String? = null,
    onAccept: suspend (String) -> Unit,
    onLogout: () -> Unit
) {
    PlatformBackHandler(enabled = true) {}

    val scope = rememberCoroutineScope()
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.BackgroundLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = AppTheme.Space16, vertical = AppTheme.Space16)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppTheme.TintSlate),
                contentAlignment = Alignment.Center
            ) {
                AppIcons.Lock(modifier = Modifier.size(22.dp), color = AppTheme.TintSlateInk)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (previousVersion != null) "Informativa privacy aggiornata" else "Informativa sulla privacy",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.TextDark
                )
                Text(
                    text = "Versione $requiredVersion · Accettazione richiesta per continuare",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(AppTheme.Space12))

        AilaCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(AppTheme.Space16),
                verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)
            ) {
                PrivacyPolicyContent()
            }
        }

        Spacer(modifier = Modifier.height(AppTheme.Space12))

        Text(
            text = "Accettando puoi usare AILA. Le statistiche anonime di sviluppo sono attive di default e puoi disattivarle subito dopo in Impostazioni → Privacy.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.TextMuted
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(AppTheme.Space8))
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TintRedInk,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(AppTheme.Space12))

        AilaPrimaryButton(
            text = if (isSubmitting) "Salvataggio…" else "Accetto e continuo",
            enabled = !isSubmitting,
            fillMaxWidth = true,
            large = true,
            onClick = {
                if (isSubmitting) return@AilaPrimaryButton
                errorMessage = null
                isSubmitting = true
                scope.launch {
                    try {
                        onAccept(requiredVersion)
                    } catch (e: Exception) {
                        errorMessage = e.message ?: "Impossibile salvare l'accettazione. Controlla la connessione e riprova."
                    } finally {
                        isSubmitting = false
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(AppTheme.Space4))

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            AilaTextButton(onClick = onLogout, enabled = !isSubmitting) {
                Text("Esci dall'account", color = AppTheme.TextMuted)
            }
        }
    }
}
