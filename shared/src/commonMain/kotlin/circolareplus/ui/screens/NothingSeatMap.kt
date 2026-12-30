@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package circolareplus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import circolareplus.algorithms.DeskAssignment
import circolareplus.domain.model.User
import circolareplus.design.*
import circolareplus.platform.SeatMapPerspective

@Composable
internal fun NothingSeatMapContent(assignments: List<DeskAssignment>, studentsMap: Map<String,User>,
    focusedStudentId: String?, representative: Boolean, generating: Boolean,
    onManage: ()->Unit, controls: @Composable ()->Unit,
    modifier: Modifier=Modifier,
    perspective: SeatMapPerspective = SeatMapPerspective.STUDENT,
    onPerspectiveChange: (SeatMapPerspective) -> Unit = {}) {
    var detail by remember {mutableStateOf<DeskAssignment?>(null)}
    val cells=remember(assignments, perspective) {deskGridCells(assignments, perspective)}
    val boardBanner: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(1.dp).background(AppTheme.Hairline))
            Text(
                if (perspective == SeatMapPerspective.TEACHER) "LAVAGNA E CATTEDRA · PROF" else "LAVAGNA E CATTEDRA",
                style=MaterialTheme.typography.labelSmall,color=AppTheme.TextMuted
            )
            Box(Modifier.weight(1f).height(1.dp).background(AppTheme.Hairline))
        }
    }
    Column(modifier.fillMaxWidth()) {
        controls()
        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(if(generating) "Ricerca in corso…" else "${assignments.count {!it.isVacantDesk}} banchi",Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,color=AppTheme.TextMuted)
            if (assignments.isNotEmpty()) {
                AilaTextButton(onClick = {
                    onPerspectiveChange(
                        if (perspective == SeatMapPerspective.TEACHER) SeatMapPerspective.STUDENT
                        else SeatMapPerspective.TEACHER
                    )
                }) {
                    Text(if (perspective == SeatMapPerspective.TEACHER) "Vista studenti" else "Vista prof")
                }
            }
            if(representative) AilaTextButton(onManage) {Text("Gestione")}
        }
        if(assignments.isEmpty()) {
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
                AilaEmptyState("Nessuna mappa pubblicata",if(representative) "Apri Gestione per raccogliere le preferenze e preparare la disposizione." else "La disposizione comparirà qui dopo la pubblicazione.")
            }
        } else {
            if (perspective == SeatMapPerspective.STUDENT) boardBanner()
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal=20.dp)
                    .padding(bottom = if (perspective == SeatMapPerspective.TEACHER) 0.dp else 16.dp + LocalBottomBarPadding.current)
            ) {
                val columns = cells.first.coerceAtLeast(1)
                val rows = remember(cells, columns) { cells.second.chunked(columns) }
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(AppTheme.TrackFill)
                    .verticalScroll(rememberScrollState())) {
                    Column(Modifier.fillMaxWidth().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        rows.forEach { row ->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                row.forEach { cell ->
                                    if(cell==null || cell.value.isVacantDesk) Box(Modifier.weight(1f))
                                    else {
                                        val desk=cell.value
                                        val requester=remember(desk.row,desk.column) {BringIntoViewRequester()}
                                        val third = desk.hasThirdSeat
                                        val focusedSeatIndex = when {
                                            focusedStudentId == null -> -1
                                            desk.studentAId == focusedStudentId -> 0
                                            desk.studentBId == focusedStudentId -> 1
                                            third && desk.studentCId == focusedStudentId -> 2
                                            else -> -1
                                        }
                                        val active = focusedSeatIndex >= 0
                                        LaunchedEffect(active) {if(active) {withFrameNanos {};requester.bringIntoView()}}
                                        SeatMapDeskCard(
                                            desk = desk,
                                            studentsMap = studentsMap,
                                            showThirdSeat = third,
                                            modifier = Modifier.weight(1f).bringIntoViewRequester(requester)
                                                .clickable(role=Role.Button) {detail=desk}
                                                .semantics {contentDescription="Dettaglio banco F${desk.row+1}C${desk.column+1}"},
                                            canFocus = true,
                                            isFocusedDesk = active,
                                            focusedSeatIndex = focusedSeatIndex
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (perspective == SeatMapPerspective.TEACHER) {
                Box(Modifier.padding(bottom = 12.dp + LocalBottomBarPadding.current)) {
                    boardBanner()
                }
            }
        }
    }
    detail?.let {desk -> AilaBottomSheet(onDismissRequest={detail=null}) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Fila ${desk.row+1} · Banco ${desk.column+1}",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,color=AppTheme.TextDark)
                AilaIconButton("Chiudi dettaglio banco",{detail=null}) {AppIcons.Close(Modifier.size(18.dp),it)}
            }
            val ids=if(desk.hasThirdSeat) listOf(desk.studentAId,desk.studentBId,desk.studentCId) else listOf(desk.studentAId,desk.studentBId)
            ids.forEachIndexed {index,id ->
                Text("POSTO ${index+1}",style=MaterialTheme.typography.labelSmall,color=AppTheme.TextMuted)
                Text(if(id==null) "Vuoto" else studentsMap[id]?.let {"${it.firstName} ${it.lastName}"} ?: "Studente non disponibile",style=MaterialTheme.typography.bodyLarge,color=AppTheme.TextDark)
            }
        }
    } }
}

@Composable
internal fun NothingDeskCard(desk: DeskAssignment, students: Map<String,User>, third: Boolean,
    focusedId: String?, numbers: Boolean, modifier: Modifier) {
    val seatCount = if (third) 3 else 2
    val focused = focusedId != null && (
        desk.studentAId == focusedId || desk.studentBId == focusedId || (third && desk.studentCId == focusedId)
    )
    val shape=RoundedCornerShape(14.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(AppTheme.CardSurface)
        .border(if(focused)2.dp else 1.dp,if(focused)AppTheme.PrimaryBlue else AppTheme.Hairline,shape)
        .padding(8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text("F${desk.row+1} · C${desk.column+1}"+(if(third) " / 3" else ""),style=MaterialTheme.typography.labelSmall,color=AppTheme.TextMuted)
        for (index in 0 until seatCount) {
            val id = when (index) {
                0 -> desk.studentAId
                1 -> desk.studentBId
                else -> desk.studentCId
            }
            val active=id != null && id==focusedId
            val ink=if(active)AppTheme.BackgroundLight else AppTheme.TextDark
            if(index>0) Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.Hairline))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).then(if(active)Modifier.background(AppTheme.TextDark).padding(4.dp) else Modifier),
                verticalAlignment=Alignment.Top,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                if(numbers) Text("${index+1}",style=MaterialTheme.typography.labelSmall,color=if(active)ink else AppTheme.TextMuted)
                Column(Modifier.weight(1f)) {
                    val user=students[id]
                    Text(user?.firstName ?: if(id==null)"Vuoto" else "Studente",style=MaterialTheme.typography.bodyMedium,color=ink,
                        maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if(user != null) Text(user.lastName,style=MaterialTheme.typography.bodySmall,color=if(active)ink else AppTheme.TextMuted,
                        maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }
}
