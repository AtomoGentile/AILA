package circolareplus.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import circolareplus.design.AilaIconButton
import circolareplus.design.AilaEmptyState
import circolareplus.design.AilaIconAction
import circolareplus.design.AilaCard
import circolareplus.design.ailaDialogMotion
import circolareplus.design.rememberAilaDialogCloser
import circolareplus.design.AilaDestructiveButton
import circolareplus.design.AilaPrimaryButton
import circolareplus.design.AilaSecondaryButton
import circolareplus.design.AilaSwitch
import circolareplus.design.ailaAppear
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.design.ailaFieldColors
import circolareplus.domain.model.Proposal
import circolareplus.domain.model.ProposalComment
import circolareplus.domain.model.ProposalOutcome
import circolareplus.domain.model.ProposalStatus
import circolareplus.domain.model.UnlockRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(
    proposals: List<Proposal>,
    currentUserId: String = "",
    focusProposalId: String? = null,
    isRepresentative: Boolean = false,
    // Rappresentanti e Guardia di Sicurezza: i tre ruoli che firmano lo svelamento di un autore
    // anonimo (2 Rappresentanti + 1 Guardia). Il Rappresentante da solo non basta.
    canModerateIdentity: Boolean = isRepresentative,
    unlockRequests: List<UnlockRequest> = emptyList(),
    onVote: (String, Int) -> Unit = { _, _ -> },
    onChangeStatus: (String, ProposalStatus, ProposalOutcome?) -> Unit = { _, _, _ -> },
    onCreateProposalClick: () -> Unit = {},
    onOpenAttachment: (circolareplus.data.remote.dto.ContentAttachmentDto) -> Unit = {},
    onLoadComments: suspend (String) -> List<ProposalComment> = { emptyList() },
    onAddComment: suspend (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDelete: (String) -> Unit = {},
    onEdit: (String, String, String) -> Unit = { _, _, _ -> },
    onRequestUnlock: suspend (proposalId: String, commentId: String?, reason: String) -> Unit = { _, _, _ -> },
    onApproveUnlock: (String) -> Unit = {},
    onRejectUnlock: (String) -> Unit = {}
) {
    var selectedStatusFilter by remember(focusProposalId) { mutableStateOf<ProposalStatus?>(null) }
    var focusedFilterApplied by remember(focusProposalId) { mutableStateOf(false) }
    val boardScope = rememberCoroutineScope()
    var deleteRequests by remember { mutableStateOf<List<circolareplus.data.remote.dto.ContentDeleteRequestDto>>(emptyList()) }
    var boardReports by remember { mutableStateOf<List<circolareplus.data.remote.dto.ProposalReportDto>>(emptyList()) }
    var showReportsDialog by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var reportTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var deleteRequestTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    suspend fun reloadModeration() {
        if (!canModerateIdentity) return
        coroutineScope {
            val del = async {
                runCatching { circolareplus.data.AppContainer.proposalsRepository.listDeleteRequests() }.getOrDefault(deleteRequests)
            }
            val rep = async {
                runCatching { circolareplus.data.AppContainer.proposalsRepository.listReports() }.getOrDefault(boardReports)
            }
            deleteRequests = del.await()
            boardReports = rep.await()
        }
    }

    LaunchedEffect(canModerateIdentity, proposals.size) {
        reloadModeration()
    }

    LaunchedEffect(focusProposalId,proposals) {
        if(!focusedFilterApplied && focusProposalId!=null) proposals.firstOrNull {it.id==focusProposalId}?.let {
            selectedStatusFilter=if(it.status==ProposalStatus.CHIUSA) ProposalStatus.CHIUSA else null
            focusedFilterApplied=true
        }
    }
    var showHelp by remember { mutableStateOf(false) }
    if(showHelp) circolareplus.design.AilaAlertDialog(onDismissRequest={showHelp=false}, title={Text("La bacheca della classe")},
        text={Text("Proponi un’idea per la classe: i compagni possono votarla e commentarla. Segui lo stato della proposta, da nuova a chiusa, e il suo esito. Puoi scegliere se pubblicare con il tuo nome o in forma anonima.")},
        confirmButton={circolareplus.design.AilaTextButton(onClick={showHelp=false}){Text("Ho capito")}})

    Box(modifier = Modifier.fillMaxSize().background(AppTheme.BackgroundLight)) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if(AppTheme.isNothing) 20.dp else AppTheme.Space16)
            .padding(top = AppTheme.Space4)
    ) {
        ForumIntroduction(false, onCreateProposalClick, {showHelp=true}, title="Bacheca",
            description="Fai una proposta oppure vota e commenta quelle dei compagni.", createLabel="Nuova proposta")
        Spacer(Modifier.height(12.dp))
        val statusFilterOptions = remember { listOf<ProposalStatus?>(null, ProposalStatus.NUOVA, ProposalStatus.IN_ANALISI, ProposalStatus.CHIUSA) }
        val statusFilterLabels = remember { listOf("Tutte", "Nuove", "In analisi", "Chiuse") }
        circolareplus.design.AilaFilterBar(
            labels=statusFilterLabels,
            selectedIndex=statusFilterOptions.indexOf(selectedStatusFilter),
            onSelect={selectedStatusFilter=statusFilterOptions[it]}
        )

        feedbackMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            AilaCard(containerColor = AppTheme.TintGreen) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = AppTheme.TintGreenInk, modifier = Modifier.weight(1f))
                    circolareplus.design.AilaTextButton(onClick = { feedbackMessage = null }) { Text("OK") }
                }
            }
        }

        if (canModerateIdentity) {
            val openCount = remember(boardReports) { boardReports.count { it.status == "OPEN" } }
            if (openCount > 0) {
                Spacer(Modifier.height(8.dp))
                circolareplus.design.AilaTextButton(onClick = { showReportsDialog = true }) {
                    Text("Segnalazioni aperte ($openCount)")
                }
            }
        }

        Spacer(modifier = Modifier.height(AppTheme.Space16))

        // Ricalcolato solo quando cambiano le proposte o il filtro, non a ogni ricomposizione.
        // "Tutte" non include le chiuse: restano raccolte nel filtro "Chiuse", cosi' la bacheca
        // mostra solo quello su cui c'e' ancora qualcosa da dire.
        val filtered = remember(proposals, selectedStatusFilter) {
            proposals.filter {
                if (selectedStatusFilter == null) it.status != ProposalStatus.CHIUSA
                else it.status == selectedStatusFilter
            }
        }

        val contentPadding = PaddingValues(bottom = AppTheme.Space24 + circolareplus.design.LocalBottomBarPadding.current)
        val unlockPanel: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space12)) {
                UnlockRequestsPanel(
                    requests = unlockRequests,
                    onApprove = onApproveUnlock,
                    onReject = onRejectUnlock
                )
                if (canModerateIdentity && deleteRequests.isNotEmpty()) {
                    DeleteRequestsPanel(
                        requests = deleteRequests,
                        onApprove = { reqId ->
                            val executed = circolareplus.data.AppContainer.proposalsRepository.approveDelete(reqId)
                            reloadModeration()
                            feedbackMessage = if (executed) "Contenuto eliminato con tutte le firme." else "Firma registrata."
                        },
                        onReject = { reqId ->
                            circolareplus.data.AppContainer.proposalsRepository.rejectDelete(reqId)
                            reloadModeration()
                            feedbackMessage = "Richiesta di eliminazione rifiutata."
                        }
                    )
                }
            }
        }
        val emptyState: @Composable () -> Unit = {
            ForumEmptyState(
                title = if(proposals.isEmpty()) "Nessuna proposta" else "Nessuna proposta con questo filtro",
                description = if(proposals.isEmpty()) "Tocca «Nuova proposta» per aggiungerne una."
                    else "Scegli un altro stato per vedere le proposte.",
                privacyLabel = "Puoi proporre anche in forma anonima."
            )
        }
        val proposalCard: @Composable (Proposal, Modifier) -> Unit = { proposal, modifier ->
            ProposalCardItem(
                modifier = modifier,
                proposal = proposal,
                currentUserId = currentUserId,
                canDelete = proposal.authorId == currentUserId,
                // Chi può modificare: l'autore la propria proposta, il Rappresentante
                // qualunque. Prima era riservata al Rappresentante anche sulle proprie, e
                // per correggere un refuso bisognava cancellare e riscrivere, perdendo voti
                // e commenti già raccolti.
                canEdit = isRepresentative || proposal.authorId == currentUserId,
                isRepresentative = isRepresentative,
                canModerateIdentity = canModerateIdentity,
                onVote = onVote,
                onEdit = onEdit,
                onOpenAttachment = onOpenAttachment,
                onChangeStatus = onChangeStatus,
                onLoadComments = onLoadComments,
                onAddComment = onAddComment,
                onDelete = onDelete,
                onRequestUnlock = onRequestUnlock,
                onReport = { proposalId, commentId -> reportTarget = proposalId to commentId },
                onRequestSignedDelete = { scope, targetId, preview -> deleteRequestTarget = Triple(scope, targetId, preview) }
            )
        }

        // La chiave è l'id: senza, lo stato locale di ogni card (voto, commenti aperti) restava
        // legato alla POSIZIONE e passava alla proposta che le subentrava quando una si
        // spostava di filtro — da qui i voti "doppi" dopo aver cambiato stato a una proposta.
        // contentType: la lista riusa le card già composte invece di ricostruirle da zero
        // mentre si scorre. animateItem: cambiando filtro le card scivolano al loro posto
        // invece di teletrasportarsi.
        val animateListItems = !AppTheme.reduceMotion && !AppTheme.liteEffects
        if (circolareplus.design.LocalWideLayout.current) {
            // Tablet e iPad larghi: due colonne "a mattoncini", ogni card alta quanto serve
            // (aprendo i commenti si allunga solo la sua colonna).
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                verticalItemSpacing = AppTheme.Space12,
                horizontalArrangement = Arrangement.spacedBy(AppTheme.Space12),
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize()
            ) {
                if (canModerateIdentity && (unlockRequests.isNotEmpty() || deleteRequests.isNotEmpty())) {
                    item(key = "unlock-requests", span = StaggeredGridItemSpan.FullLine) { unlockPanel() }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty", span = StaggeredGridItemSpan.FullLine) { emptyState() }
                }
                itemsIndexed(
                    filtered,
                    key = { _, proposal -> proposal.id },
                    contentType = { _, _ -> "proposal" }
                ) { _, proposal ->
                    proposalCard(
                        proposal,
                        if (animateListItems) Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null) else Modifier
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(AppTheme.Space12),
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize()
            ) {
                if (canModerateIdentity && (unlockRequests.isNotEmpty() || deleteRequests.isNotEmpty())) {
                    item(key = "unlock-requests") { unlockPanel() }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") { emptyState() }
                }
                itemsIndexed(
                    filtered,
                    key = { _, proposal -> proposal.id },
                    contentType = { _, _ -> "proposal" }
                ) { _, proposal ->
                    proposalCard(
                        proposal,
                        if (animateListItems) Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null) else Modifier
                    )
                }
            }
        }
    }

    reportTarget?.let { (proposalId, commentId) ->
        ReportContentDialog(
            title = if (commentId == null) "Segnala proposta" else "Segnala commento",
            onDismiss = { reportTarget = null },
            onSubmit = { reason ->
                circolareplus.data.AppContainer.proposalsRepository.reportProposal(proposalId, reason, commentId)
                feedbackMessage = "Segnalazione inviata ai moderatori."
                reloadModeration()
            }
        )
    }

    deleteRequestTarget?.let { (scope, targetId, preview) ->
        RequestDeleteDialog(
            title = if (scope == "BOARD_PROPOSAL") "Richiedi eliminazione proposta" else "Richiedi eliminazione commento",
            preview = preview,
            onDismiss = { deleteRequestTarget = null },
            onSubmit = { reason ->
                circolareplus.data.AppContainer.proposalsRepository.requestDelete(scope, targetId, reason)
                reloadModeration()
                feedbackMessage = "Richiesta di eliminazione inviata (in attesa delle firme)."
            }
        )
    }

    if (showReportsDialog) {
        circolareplus.design.AilaBottomSheet(onDismissRequest = { showReportsDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Segnalazioni in Bacheca", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = AppTheme.TextDark, modifier = Modifier.weight(1f))
                    circolareplus.design.AilaIconControl(onClick = { showReportsDialog = false }, modifier = Modifier.size(36.dp)) {
                        AppIcons.Close(Modifier.size(18.dp), AppTheme.TextMuted)
                    }
                }
                if (boardReports.isEmpty()) {
                    Text("Nessuna segnalazione.", color = AppTheme.TextMuted)
                } else {
                    boardReports.forEach { rep ->
                        AilaCard {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (rep.status == "OPEN") AppTheme.TintAmber else AppTheme.TintGreen)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        if (rep.status == "OPEN") "Aperta" else "Chiusa",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (rep.status == "OPEN") AppTheme.TintAmberInk else AppTheme.TintGreenInk
                                    )
                                }
                                Text(rep.proposalTitle, style = MaterialTheme.typography.titleSmall, color = AppTheme.TextDark)
                                Text(rep.reason, style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                                if (rep.status == "OPEN") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        circolareplus.design.AilaTextButton(onClick = {
                                            showReportsDialog = false
                                            deleteRequestTarget = Triple(
                                                if (rep.commentId != null) "BOARD_COMMENT" else "BOARD_PROPOSAL",
                                                rep.commentId ?: rep.proposalId,
                                                rep.proposalTitle
                                            )
                                        }) { Text("Elimina (firme)") }
                                        circolareplus.design.AilaTextButton(onClick = {
                                            boardScope.launch {
                                                runCatching { circolareplus.data.AppContainer.proposalsRepository.closeReport(rep.id) }
                                                reloadModeration()
                                            }
                                        }) { Text("Chiudi segnalazione") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
fun ProposalCardItem(
    proposal: Proposal,
    isRepresentative: Boolean,
    modifier: Modifier = Modifier,
    currentUserId: String = "",
    canDelete: Boolean = false,
    canEdit: Boolean = false,
    canModerateIdentity: Boolean = false,
    onVote: (String, Int) -> Unit,
    onChangeStatus: (String, ProposalStatus, ProposalOutcome?) -> Unit,
    onLoadComments: suspend (String) -> List<ProposalComment> = { emptyList() },
    onAddComment: suspend (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDelete: (String) -> Unit = {},
    onEdit: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenAttachment: (circolareplus.data.remote.dto.ContentAttachmentDto) -> Unit = {},
    onRequestUnlock: suspend (String, String?, String) -> Unit = { _, _, _ -> },
    onReport: (proposalId: String, commentId: String?) -> Unit = { _, _ -> },
    onRequestSignedDelete: (scope: String, targetId: String, preview: String) -> Unit = { _, _, _ -> }
) {
    var isExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    // Il bersaglio di una richiesta di svelamento aperta da questa card: null = nessuna finestra,
    // altrimenti l'id del commento (o "" per l'autore della proposta).
    var unlockTargetCommentId by remember { mutableStateOf<String?>(null) }
    var showUnlockDialog by remember { mutableStateOf(false) }

    // Il voto parte da quello che il server sa (myVote), non da zero. Prima partiva sempre da 0:
    // dopo un ricaricamento, o tornando sulla scheda, un voto già dato risultava "non dato" e
    // votare di nuovo lo contava un'altra volta a schermo — sembravano due voti invece di uno.
    // Le chiavi fanno ripartire lo stato quando il server manda numeri nuovi.
    var userVote by remember(proposal.id, proposal.myVote, proposal.upvotes, proposal.downvotes) {
        mutableStateOf(proposal.myVote)
    }
    // I conteggi mostrati sono quelli del server, corretti per la differenza fra il voto che il
    // server conosceva e quello scelto adesso: così si aggiornano subito, senza aspettare.
    val shownUp = proposal.upvotes - (if (proposal.myVote == 1) 1 else 0) + (if (userVote == 1) 1 else 0)
    val shownDown = proposal.downvotes - (if (proposal.myVote == -1) 1 else 0) + (if (userVote == -1) 1 else 0)
    // Una proposta chiusa (accettata o rifiutata) ha già la sua decisione: non si vota più.
    val votingOpen = proposal.status != ProposalStatus.CHIUSA
    val commentsScope = rememberCoroutineScope()

    if (showEditDialog) {
        EditProposalDialog(
            initialTitle = proposal.title,
            initialDescription = proposal.description,
            onDismiss = { showEditDialog = false },
            onConfirm = { newTitle, newDescription ->
                showEditDialog = false
                onEdit(proposal.id, newTitle, newDescription)
            }
        )
    }

    if (showDeleteConfirm) {
        circolareplus.design.AilaConfirmDialog(
            title = "Eliminare la proposta?",
            message = "“${proposal.title}” verrà eliminata insieme ai suoi voti e ai " +
                "commenti. L'azione non può essere annullata.",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete(proposal.id)
            }
        )
    }

    if (showUnlockDialog) {
        UnlockRequestDialog(
            isComment = unlockTargetCommentId != null,
            onDismiss = { showUnlockDialog = false },
            onSubmit = { reason -> onRequestUnlock(proposal.id, unlockTargetCommentId, reason) },
            onDone = { showUnlockDialog = false }
        )
    }

    AilaCard(modifier = modifier) {
        // La card cresce e si ritira con un'animazione quando si aprono i commenti: prima
        // comparivano di colpo, facendo saltare tutta la lista sotto.
        val animateCardSize = !AppTheme.reduceMotion && !AppTheme.liteEffects
        Column(
            modifier = Modifier
                .then(if (animateCardSize) Modifier.animateContentSize() else Modifier)
                .padding(AppTheme.Space16)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val (statusLabel, statusColor) = when (proposal.status) {
                        ProposalStatus.NUOVA -> "NUOVA" to AppTheme.PrimaryBlue
                        ProposalStatus.IN_ANALISI -> "IN ANALISI" to AppTheme.TintAmberInk
                        ProposalStatus.CHIUSA -> when (proposal.outcome) {
                            ProposalOutcome.ACCETTATA -> "ACCETTATA" to AppTheme.TintGreenInk
                            ProposalOutcome.RIFIUTATA -> "RIFIUTATA" to AppTheme.TintRedInk
                            null -> "CHIUSA" to AppTheme.TextMuted
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
                            .background(if(AppTheme.isNothing) AppTheme.TrackFill else statusColor.copy(alpha = 0.15f))
                            .padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space4)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor
                        )
                    }
                    Spacer(modifier = Modifier.width(AppTheme.Space8))
                    Text(
                        text = authorLabel(
                            isAnonymous = proposal.isAnonymous,
                            isMine = proposal.authorId != null && proposal.authorId == currentUserId,
                            revealed = proposal.identityRevealed,
                            name = proposal.authorName
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (proposal.isEdited) {
                        // Pastiglia invece del testo fra parentesi: si vede senza doverla
                        // leggere, e dice quello che serve sapere — il testo non è più quello
                        // pubblicato all'inizio.
                        Text(
                            text = "Modificato",
                            style = MaterialTheme.typography.labelMedium,
                            color = AppTheme.TintAmberInk,
                            modifier = Modifier
                                // ButtonCornerRadius e' gia' una capsula (100dp).
                                .clip(RoundedCornerShape(AppTheme.ButtonCornerRadius))
                                .background(AppTheme.TintAmber)
                                .padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space4)
                        )
                        Spacer(modifier = Modifier.width(AppTheme.Space4))
                    }
                    // 44dp l'uno: erano 28dp con un'icona da 15, praticamente impossibili da
                    // centrare col pollice, e uno stava attaccato all'altro (matita e cestino).
                    if (canEdit) {
                        // Nome per lo screen reader: l'icona da sola non dice cosa fa il pulsante.
                        circolareplus.design.AilaIconControl(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.size(44.dp).semantics { contentDescription = "Modifica proposta" }
                        ) {
                            AppIcons.Pencil(modifier = Modifier.size(21.dp), color = AppTheme.TintSlateInk)
                        }
                    }
                    if (canDelete) {
                        circolareplus.design.AilaIconControl(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.size(44.dp).semantics { contentDescription = "Elimina proposta" }
                        ) {
                            AppIcons.Trash(modifier = Modifier.size(21.dp), color = AppTheme.TintRedInk)
                        }
                    } else if (canModerateIdentity) {
                        circolareplus.design.AilaIconControl(
                            onClick = { onRequestSignedDelete("BOARD_PROPOSAL", proposal.id, proposal.title) },
                            modifier = Modifier.size(44.dp).semantics { contentDescription = "Richiedi eliminazione proposta" }
                        ) {
                            AppIcons.Trash(modifier = Modifier.size(21.dp), color = AppTheme.TintRedInk)
                        }
                    }
                    circolareplus.design.AilaIconControl(
                        onClick = { onReport(proposal.id, null) },
                        modifier = Modifier.size(44.dp).semantics { contentDescription = "Segnala proposta" }
                    ) {
                        AppIcons.Warning(modifier = Modifier.size(19.dp), color = AppTheme.TextMuted)
                    }
                }
            }

            Spacer(modifier = Modifier.height(AppTheme.Space8))

            Text(
                text = proposal.title,
                style = MaterialTheme.typography.titleMedium,
                color = AppTheme.TextDark
            )

            Spacer(modifier = Modifier.height(AppTheme.Space4))

            Text(
                text = proposal.description,
                style = MaterialTheme.typography.bodyLarge,
                color = AppTheme.TextMuted
            )
            proposal.attachments.forEach { attachment ->
                Spacer(Modifier.height(AppTheme.Space8))
                LocalForumAttachment(attachment, enabled = true) { onOpenAttachment(attachment) }
            }

            // Svelamento dell'autore anonimo: lo chiedono i tre ruoli che poi lo firmano.
            if (canModerateIdentity && proposal.isAnonymous && !proposal.identityRevealed) {
                Spacer(modifier = Modifier.height(AppTheme.Space4))
                when (proposal.unlockRequestStatus) {
                    "PENDING" -> UnlockStatusNote("Svelamento dell'autore in attesa di approvazione")
                    "APPROVED" -> UnlockStatusNote("Autore svelato ai firmatari")
                    else -> UnlockLink(
                        text = if (proposal.unlockRequestStatus == "REJECTED") "Richiesta rifiutata — riproponi" else "Svela l'autore",
                        onClick = {
                            unlockTargetCommentId = null
                            showUnlockDialog = true
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppTheme.Space12))

            // Barra interazioni (Upvote, Downvote, Commenti)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Voti e commenti come pillole, non emoji sparse: prima erano tre coppie
                // "emoji + numero" allineate nel vuoto, senza area di tocco riconoscibile.
                // Toccare di nuovo il voto già dato lo toglie, come nelle app di voto.
                AilaIconAction(
                    label = "$shownUp",
                    tint = AppTheme.TintGreen,
                    ink = AppTheme.TintGreenInk,
                    selected = userVote == 1,
                    enabled = votingOpen,
                    onClick = {
                        val next = if (userVote == 1) 0 else 1
                        userVote = next
                        onVote(proposal.id, next)
                    }
                ) { ink -> AppIcons.ThumbUp(modifier = Modifier.size(19.dp), color = ink) }
                AilaIconAction(
                    label = "$shownDown",
                    tint = AppTheme.TintRed,
                    ink = AppTheme.TintRedInk,
                    selected = userVote == -1,
                    enabled = votingOpen,
                    onClick = {
                        val next = if (userVote == -1) 0 else -1
                        userVote = next
                        onVote(proposal.id, next)
                    }
                ) { ink -> AppIcons.ThumbDown(modifier = Modifier.size(19.dp), color = ink) }
                AilaIconAction(
                    label = "${proposal.commentsCount}",
                    tint = AppTheme.TintSlate,
                    ink = AppTheme.TintSlateInk,
                    selected = isExpanded,
                    onClick = { isExpanded = !isExpanded }
                ) { ink -> AppIcons.ChatBubble(modifier = Modifier.size(19.dp), color = ink) }
                if (!votingOpen) {
                    Text(
                        text = "Votazione chiusa",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.TextFaint,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Gestione della proposta, solo Rappresentante. Prima c'era un unico link piccolo
            // "Metti in analisi" / "Chiudi": ora si decide direttamente. L'analisi è per le
            // proposte complesse, per questo è un'azione secondaria e non il passaggio obbligato.
            if (isRepresentative) {
                Spacer(modifier = Modifier.height(AppTheme.Space12))
                when (proposal.status) {
                    ProposalStatus.NUOVA, ProposalStatus.IN_ANALISI -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                            AilaPrimaryButton(
                                text = "Accetta",
                                onClick = { onChangeStatus(proposal.id, ProposalStatus.CHIUSA, ProposalOutcome.ACCETTATA) },
                                large = true,
                                modifier = Modifier.weight(1f)
                            )
                            AilaDestructiveButton(
                                text = "Rifiuta",
                                onClick = { onChangeStatus(proposal.id, ProposalStatus.CHIUSA, ProposalOutcome.RIFIUTATA) },
                                large = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (proposal.status == ProposalStatus.NUOVA) {
                            Spacer(modifier = Modifier.height(AppTheme.Space8))
                            AilaSecondaryButton(
                                text = "Metti in analisi (proposta complessa)",
                                onClick = { onChangeStatus(proposal.id, ProposalStatus.IN_ANALISI, null) },
                                large = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    ProposalStatus.CHIUSA -> AilaSecondaryButton(
                        text = "Riapri la proposta",
                        onClick = { onChangeStatus(proposal.id, ProposalStatus.NUOVA, null) },
                        large = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Sezione commenti: si apre/chiude con la freccetta sul contatore sopra.
            if (isExpanded) {
                var comments by remember(proposal.id) { mutableStateOf<List<ProposalComment>>(emptyList()) }
                var isLoadingComments by remember(proposal.id) { mutableStateOf(true) }
                var loadError by remember(proposal.id) { mutableStateOf(false) }
                var commentInput by remember(proposal.id) { mutableStateOf("") }
                var commentAnonymous by remember(proposal.id) { mutableStateOf(false) }
                var isSending by remember(proposal.id) { mutableStateOf(false) }

                suspend fun reloadComments() {
                    isLoadingComments = true
                    loadError = false
                    comments = try {
                        onLoadComments(proposal.id)
                    } catch (e: Exception) {
                        loadError = true
                        emptyList()
                    }
                    isLoadingComments = false
                }

                LaunchedEffect(proposal.id) { reloadComments() }

                Spacer(modifier = Modifier.height(AppTheme.Space12))
                HorizontalDivider(color = AppTheme.Hairline)
                Spacer(modifier = Modifier.height(AppTheme.Space8))

                when {
                    isLoadingComments -> Text(
                        text = "Caricamento commenti…",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.TextFaint
                    )
                    loadError -> Text(
                        text = "Impossibile caricare i commenti.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.TintRedInk
                    )
                    comments.isEmpty() -> Text(
                        text = "Nessun commento. Scrivi il primo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.TextFaint
                    )
                    else -> Column(verticalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                        var showAllComments by remember(proposal.id) { mutableStateOf(false) }
                        val visibleComments = remember(comments, showAllComments) {
                            if (showAllComments || comments.size <= 6) comments else comments.take(6)
                        }
                        visibleComments.forEach { comment ->
                            Column {
                                Text(
                                    text = authorLabel(
                                        isAnonymous = comment.isAnonymous,
                                        isMine = comment.isMine,
                                        revealed = comment.identityRevealed,
                                        name = comment.authorName
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppTheme.TextDark
                                )
                                Text(
                                    text = comment.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppTheme.TextMuted
                                )
                                if (canModerateIdentity && comment.isAnonymous && !comment.identityRevealed && !comment.isMine) {
                                    when (comment.unlockRequestStatus) {
                                        "PENDING" -> UnlockStatusNote("Svelamento in attesa di approvazione")
                                        "APPROVED" -> UnlockStatusNote("Autore svelato ai firmatari")
                                        else -> UnlockLink(
                                            text = if (comment.unlockRequestStatus == "REJECTED") "Richiesta rifiutata — riproponi" else "Svela l'autore",
                                            onClick = {
                                                unlockTargetCommentId = comment.id
                                                showUnlockDialog = true
                                            }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    circolareplus.design.AilaIconControl(
                                        onClick = { onReport(proposal.id, comment.id) },
                                        modifier = Modifier.size(34.dp).semantics { contentDescription = "Segnala commento" }
                                    ) {
                                        AppIcons.Warning(modifier = Modifier.size(16.dp), color = AppTheme.TintAmberInk)
                                    }
                                    if (canModerateIdentity) {
                                        circolareplus.design.AilaIconControl(
                                            onClick = { onRequestSignedDelete("BOARD_COMMENT", comment.id, comment.content) },
                                            modifier = Modifier.size(34.dp).semantics { contentDescription = "Richiedi eliminazione commento" }
                                        ) {
                                            AppIcons.Trash(modifier = Modifier.size(16.dp), color = AppTheme.TintRedInk)
                                        }
                                    }
                                }
                            }
                        }
                        if (!showAllComments && comments.size > 6) {
                            circolareplus.design.AilaTextButton(onClick = { showAllComments = true }) {
                                Text("Mostra tutti (${comments.size})")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AppTheme.Space8))

                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    placeholder = { Text("Scrivi un commento...", style = MaterialTheme.typography.bodyLarge) },
                    maxLines = 4,
                    enabled = !isSending,
                    shape = RoundedCornerShape(AppTheme.SmallElementRadius),
                    colors = ailaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(AppTheme.Space8))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Anonimo per singolo commento, come per le proposte: una proposta firmata può
                    // avere anche un commento che non lo è, e viceversa.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clickable(enabled = !isSending) { commentAnonymous = !commentAnonymous }
                    ) {
                        AilaSwitch(
                            checked = commentAnonymous,
                            onCheckedChange = { commentAnonymous = it },
                            enabled = !isSending
                        )
                        Spacer(modifier = Modifier.width(AppTheme.Space8))
                        Text(
                            text = "Anonimo",
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppTheme.TextDark
                        )
                    }
                    AilaPrimaryButton(
                        text = "Invia",
                        enabled = commentInput.isNotBlank() && !isSending,
                        large = true,
                        onClick = {
                            val text = commentInput.trim()
                            val anonymous = commentAnonymous
                            commentsScope.launch {
                                isSending = true
                                try {
                                    onAddComment(proposal.id, text, anonymous)
                                    commentInput = ""
                                    reloadComments()
                                } catch (e: Exception) {
                                    // Il testo resta nel campo per poter riprovare l'invio.
                                } finally {
                                    isSending = false
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

/** "Anonimo", "Anonimo (tu)", "Anonimo · Mario Rossi" (svelato) o il nome dell'autore. */
private fun authorLabel(isAnonymous: Boolean, isMine: Boolean, revealed: Boolean, name: String): String = when {
    !isAnonymous -> name
    revealed -> "Anonimo · $name (svelato)"
    isMine -> "Anonimo (tu)"
    else -> "Anonimo"
}

/** Riga cliccabile alta almeno 44dp, per le azioni testuali dentro una card. */
@Composable
private fun UnlockLink(text: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(AppTheme.SmallElementRadius))
            .clickable(onClick = onClick)
            .padding(end = AppTheme.Space12)
    ) {
        AppIcons.Lock(modifier = Modifier.size(16.dp), color = AppTheme.PrimaryBlue)
        Spacer(modifier = Modifier.width(AppTheme.Space4))
        Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = AppTheme.PrimaryBlue)
    }
}

@Composable
private fun UnlockStatusNote(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.heightIn(min = 32.dp)
    ) {
        AppIcons.Lock(modifier = Modifier.size(15.dp), color = AppTheme.TintAmberInk)
        Spacer(modifier = Modifier.width(AppTheme.Space4))
        Text(text = text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = AppTheme.TintAmberInk)
    }
}

/**
 * Richieste di svelamento in attesa, in cima alla bacheca dei tre firmatari. Ognuno approva dal
 * proprio account: il quorum è 2 Rappresentanti + 1 Guardia di Sicurezza, quindi una persona
 * sola non può svelare nessuno, nemmeno aprendo lei la richiesta.
 */
@Composable
private fun UnlockRequestsPanel(
    requests: List<UnlockRequest>,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit
) {
    AilaCard(containerColor = AppTheme.TintAmber) {
        Column(modifier = Modifier.padding(AppTheme.Space16)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcons.Shield(modifier = Modifier.size(20.dp), color = AppTheme.TintAmberInk)
                Spacer(modifier = Modifier.width(AppTheme.Space8))
                Text(
                    text = "Svelamento anonimato · ${requests.size} in attesa",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.TintAmberInk
                )
            }
            Spacer(modifier = Modifier.height(AppTheme.Space4))
            Text(
                text = "Servono 2 Rappresentanti e 1 Guardia di Sicurezza. L'autore lo vedono solo i tre che firmano.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TextMuted
            )

            requests.forEach { request ->
                Spacer(modifier = Modifier.height(AppTheme.Space12))
                HorizontalDivider(color = AppTheme.Hairline)
                Spacer(modifier = Modifier.height(AppTheme.Space12))

                Text(
                    text = if (request.commentId != null) "Commento su “${request.proposalTitle}”" else request.proposalTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.TextDark
                )
                if (request.commentExcerpt != null) {
                    Text(
                        text = "“${request.commentExcerpt}”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTheme.TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(AppTheme.Space4))
                Text(
                    text = "Motivo (${request.requestedByName}): ${request.reason}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.TextMuted
                )
                Spacer(modifier = Modifier.height(AppTheme.Space4))
                Text(
                    text = "Rappresentanti ${request.representativeApprovals}/${request.representativesNeeded}" +
                        " · Guardia ${request.guardApprovals}/${request.guardsNeeded}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.TintAmberInk
                )

                Spacer(modifier = Modifier.height(AppTheme.Space8))
                if (request.approvedByMe) {
                    Text(
                        text = "Hai già approvato. Aspetti le altre firme.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTheme.TextFaint
                    )
                    Spacer(modifier = Modifier.height(AppTheme.Space8))
                    AilaSecondaryButton(
                        text = "Ritira la richiesta",
                        onClick = { onReject(request.id) },
                        large = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.Space8)) {
                        AilaPrimaryButton(
                            text = "Approva",
                            onClick = { onApprove(request.id) },
                            large = true,
                            modifier = Modifier.weight(1f)
                        )
                        AilaDestructiveButton(
                            text = "Rifiuta",
                            onClick = { onReject(request.id) },
                            large = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Finestra per aprire una richiesta di svelamento. La motivazione è obbligatoria (10 caratteri
 * come sul server) e finisce nell'audit: "in caso di gravi violazioni" (specifica, sez. 3.3) vuol
 * dire che la ragione deve restare scritta.
 */
@Composable
private fun UnlockRequestDialog(
    isComment: Boolean,
    onDismiss: () -> Unit,
    onSubmit: suspend (String) -> Unit,
    onDone: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val isValid = reason.trim().length >= 10

    val closer = rememberAilaDialogCloser()
    circolareplus.design.AilaAlertDialog(
        onDismissRequest = { if (!isSending) closer.close(onDismiss) },
        // Larga quasi quanto lo schermo sul telefono, non oltre MaxDialogWidth su tablet/iPad.
        modifier = Modifier
            .ailaDialogMotion(closer)
            .widthIn(max = circolareplus.design.MaxDialogWidth)
            .fillMaxWidth()
            .padding(horizontal = AppTheme.Space20),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        containerColor = AppTheme.SurfaceWhite,
        shape = RoundedCornerShape(AppTheme.CardCornerRadius),
        title = {
            Text(
                text = if (isComment) "Svelare l'autore del commento?" else "Svelare l'autore?",
                style = MaterialTheme.typography.titleLarge,
                color = AppTheme.TextDark
            )
        },
        text = {
            Column {
                Text(
                    text = "Serve l'approvazione di 2 Rappresentanti e di 1 Guardia di Sicurezza: la tua " +
                        "conta come la prima. Finché non firmano tutti, nessuno vede chi è. " +
                        "Da usare solo per gravi violazioni.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppTheme.TextMuted
                )
                Spacer(modifier = Modifier.height(AppTheme.Space12))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Motivo (almeno 10 caratteri)") },
                    minLines = 3,
                    enabled = !isSending,
                    shape = RoundedCornerShape(AppTheme.SmallElementRadius),
                    colors = ailaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(AppTheme.Space8))
                    Text(text = error!!, style = MaterialTheme.typography.bodyMedium, color = AppTheme.TintRedInk)
                }
            }
        },
        confirmButton = {
            AilaPrimaryButton(
                text = "Invia richiesta",
                enabled = isValid && !isSending,
                large = true,
                onClick = {
                    scope.launch {
                        isSending = true
                        error = null
                        try {
                            onSubmit(reason.trim())
                            closer.close(onDone)
                        } catch (e: Exception) {
                            error = e.message ?: "Richiesta non riuscita."
                        } finally {
                            isSending = false
                        }
                    }
                }
            )
        },
        dismissButton = {
            AilaSecondaryButton(text = "Annulla", onClick = { closer.close(onDismiss) }, large = true)
        }
    )
}

/**
 * Finestra di modifica di una proposta.
 *
 * Prima non c'era: chi si accorgeva di un errore nel testo poteva solo cancellare la proposta e
 * riscriverla, perdendo i voti e i commenti che aveva già raccolto. La categoria non si tocca
 * qui apposta — cambiarla sposterebbe la proposta sotto un altro filtro senza che chi l'ha
 * votata se ne accorga.
 */
@Composable
private fun EditProposalDialog(
    initialTitle: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf(initialDescription) }
    val isChanged = title.trim() != initialTitle || description.trim() != initialDescription
    val isValid = title.isNotBlank() && description.isNotBlank()

    val closer = rememberAilaDialogCloser()
    circolareplus.design.AilaAlertDialog(
        onDismissRequest = { closer.close(onDismiss) },
        modifier = Modifier.ailaDialogMotion(closer),
        // Stessa superficie e forma dei dialoghi del design system (AilaConfirmDialog).
        containerColor = AppTheme.SurfaceWhite,
        shape = RoundedCornerShape(AppTheme.CardCornerRadius),
        title = { Text("Modifica la proposta") },
        text = {
            Column {
                Text(
                    text = "Ai compagni comparirà la dicitura “Modificato”: i voti e i " +
                        "commenti già raccolti restano.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.TextMuted
                )
                Spacer(modifier = Modifier.height(AppTheme.Space12))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titolo") },
                    singleLine = true,
                    shape = RoundedCornerShape(AppTheme.SmallElementRadius),
                    colors = ailaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(AppTheme.Space8))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrizione") },
                    minLines = 3,
                    shape = RoundedCornerShape(AppTheme.SmallElementRadius),
                    colors = ailaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            circolareplus.design.AilaTextButton(
                enabled = isChanged && isValid,
                onClick = { closer.close { onConfirm(title.trim(), description.trim()) } }
            ) { Text("Salva") }
        },
        dismissButton = {
            circolareplus.design.AilaTextButton(onClick = { closer.close(onDismiss) }) { Text("Annulla") }
        }
    )
}
