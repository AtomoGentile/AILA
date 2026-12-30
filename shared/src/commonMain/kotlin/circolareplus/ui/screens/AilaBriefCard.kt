package circolareplus.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import circolareplus.data.remote.dto.AilaBriefItemDto
import circolareplus.data.remote.dto.AilaBriefKind
import androidx.compose.ui.text.style.TextOverflow
import circolareplus.design.*
import circolareplus.util.today

@Composable
internal fun AilaBriefCard(
    items: List<AilaBriefItemDto>, onDismiss: (AilaBriefItemDto) -> Unit,
    onOpen: (AilaBriefItemDto) -> Unit, onStudy: (String) -> Unit,
    loading: Boolean = false, error: String? = null, onRefresh: () -> Unit = {}, modifier: Modifier = Modifier,
    subjectColorsRevision: Int = 0,
    subjectColorsEnabled: Boolean = false,
    subjectColorOverrides: Map<String, String> = emptyMap(),
    conflicts: List<CalendarConflict> = emptyList(),
    onOpenConflict: (CalendarConflict) -> Unit = {}
) {
    if (AppTheme.isNothing) {
        NothingBriefCard(items, onDismiss, onOpen, onStudy, loading, error, onRefresh,
            modifier, subjectColorsEnabled, subjectColorOverrides, conflicts, onOpenConflict)
        return
    }
    val relevant = items
    var expanded by rememberSaveable { mutableStateOf(false) }
    val canExpand = remember(items) { items.drop(3).any { it.kind == AilaBriefKind.BUREAUCRACY } }
    val visible = remember(items, canExpand, expanded) { if (canExpand && expanded) items else items.take(3) }
    val dark = AppTheme.isDarkMode
    val glass = AppTheme.isGlass
    val nothing = AppTheme.isNothing
    val primaryText = AppTheme.TextDark
    val soft = AppTheme.TextMuted
    val accentDeep = AppTheme.AccentDeep
    val panelBrush = remember(dark, glass, nothing, accentDeep) {
        val panelColors = if (nothing) BRIEF_EMPTY_PANEL_COLORS
        else if (dark) listOf(Color(0xFF10172C), accentDeep, Color(0xFF17203B))
        else BRIEF_LIGHT_PANEL_COLORS
        Brush.linearGradient(panelColors)
    }
    val panelBorderColor = if (dark) Color.White.copy(alpha = .12f) else BRIEF_LIGHT_BORDER_COLOR
    val panelSurface = if (glass) Modifier.ailaGlassSurface(
        BRIEF_PANEL_SHAPE
    ) else Modifier.clip(BRIEF_PANEL_SHAPE)
        .background(panelBrush)
        .border(1.dp, panelBorderColor, BRIEF_PANEL_SHAPE)
    val todayIso = remember { today().toIso() }
    Box(
        modifier.fillMaxWidth().then(panelSurface)
    ) {
        if (!nothing) Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * .96f, size.height * .04f)
            val stroke = Stroke(1.dp.toPx())
            BRIEF_RING_SCALES.forEachIndexed { i, scale ->
                drawCircle(soft.copy(alpha = .12f - i * .025f), size.width * scale, center, style = stroke)
            }
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("AILA Brief", style = if (nothing) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall, fontWeight = if (nothing) FontWeight.Normal else FontWeight.SemiBold, color = primaryText)
                    Text("Quello che conta per te, adesso.",
                        style = MaterialTheme.typography.bodyMedium, color = soft)
                }
                AilaAssistantMark(modifier = Modifier.size(34.dp))
            }
            if(error != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(error, Modifier.weight(1f), color = soft, style = MaterialTheme.typography.bodySmall)
                circolareplus.design.AilaTextButton(onClick = onRefresh, colors = ButtonDefaults.textButtonColors(contentColor = primaryText)) { Text("Riprova") }
            }
            conflicts.forEach { conflict ->
                CalendarConflictNotice(conflict, includeDate = true, onClick = { onOpenConflict(conflict) })
            }
            if(conflicts.isEmpty() && relevant.isEmpty() && error == null) {
                Text("Sei in pari. Qui troverai novità, risposte e cose da fare per te.", color = soft, style = MaterialTheme.typography.bodyMedium)
            }
            AnimatedBriefItems(visible, spacing = 18.dp) { _, item ->
                val primaryBlue = AppTheme.PrimaryBlue
                val cardSurface = AppTheme.CardSurface
                val trackFill = AppTheme.TrackFill
                val hairline = AppTheme.Hairline
                val visuals = remember(item.id, item.title, item.date, item.kind, item.sourceId, item.isActive, item.isResult, subjectColorsEnabled, subjectColorOverrides, dark, glass, nothing, primaryBlue, primaryText, soft, cardSurface, trackFill, hairline, todayIso) {
                    val subjectColor = if (subjectColorsEnabled && item.kind == AilaBriefKind.EVENT) {
                        SubjectColors.choiceForSubject(item.title, subjectColorOverrides)
                    } else null
                    val tint = if (item.kind == AilaBriefKind.CIRCULAR && !item.isActive) soft else subjectColor?.let {
                        when {
                            it.key == "white" -> if (dark) Color.White else Color(0xFF667085)
                            it.key == "black" && dark -> SubjectColors.darkBlackInk
                            else -> it.color
                        }
                    } ?: if (nothing) primaryText else when (item.kind) {
                        AilaBriefKind.EVENT, AilaBriefKind.CIRCULAR, AilaBriefKind.BUREAUCRACY -> primaryBlue
                        AilaBriefKind.POLL, AilaBriefKind.RANKING_POLL -> if (dark) Color(0xFFC9B9FF) else Color(0xFF6D28D9)
                        AilaBriefKind.FORUM -> if (dark) Color(0xFFA0D5FF) else Color(0xFF0369A1)
                        AilaBriefKind.PROPOSAL -> if (dark) Color(0xFFFFBDD5) else Color(0xFFBE185D)
                        AilaBriefKind.SEATMAP -> if (dark) Color(0xFFA8D8B9) else Color(0xFF15803D)
                    }
                    val iconColor = when {
                        subjectColor?.key == "white" -> primaryText
                        glass && dark && subjectColor != null -> lerp(tint, primaryText, 0.55f)
                        else -> tint
                    }
                    val labelColor = if (glass && dark && subjectColor != null) primaryText else tint
                    val label = when (item.kind) {
                        AilaBriefKind.EVENT -> if (item.date == todayIso) "OGGI" else item.date?.let(::briefDate) ?: "CALENDARIO"
                        AilaBriefKind.CIRCULAR -> "CIRCOLARE N. ${item.sourceId}"
                        AilaBriefKind.POLL, AilaBriefKind.RANKING_POLL -> if (item.isResult) "RISULTATI" else "SONDAGGIO APERTO"
                        AilaBriefKind.FORUM -> "REVISIONE TRA PERE"
                        AilaBriefKind.PROPOSAL -> "BACHECA"
                        AilaBriefKind.SEATMAP -> "POSTI"
                        AilaBriefKind.BUREAUCRACY -> item.date?.let { "BUROCRAZIA · ${briefDate(it)}" } ?: "BUROCRAZIA"
                    }
                    val fillAlpha = if (dark) .17f else .10f
                    val itemFillBrush = if (nothing) Brush.horizontalGradient(listOf(cardSurface, cardSurface)) else if (subjectColor?.key == "rainbow") {
                        Brush.horizontalGradient(subjectColor.colors.map { it.copy(alpha = fillAlpha) })
                    } else if (subjectColor?.key == "black" && dark) {
                        BRIEF_DARK_BLACK_FILL_BRUSH
                    } else if (subjectColor?.key == "white") {
                        if (dark) BRIEF_DARK_WHITE_FILL_BRUSH else BRIEF_LIGHT_WHITE_FILL_BRUSH
                    } else {
                        Brush.horizontalGradient(listOf(tint.copy(alpha = fillAlpha), tint.copy(alpha = fillAlpha * .55f)))
                    }
                    val iconFillBrush = if (nothing) Brush.horizontalGradient(listOf(trackFill, trackFill)) else if (subjectColor?.key == "rainbow") {
                        Brush.horizontalGradient(subjectColor.colors.map { it.copy(alpha = if (dark) .34f else .23f) })
                    } else if (subjectColor?.key == "white") {
                        if (dark) BRIEF_DARK_WHITE_ICON_BRUSH else BRIEF_LIGHT_WHITE_ICON_BRUSH
                    } else {
                        Brush.horizontalGradient(listOf(tint.copy(alpha = if (dark) .34f else .20f), tint.copy(alpha = if (dark) .22f else .14f)))
                    }
                    val itemBorderColor = if (subjectColor?.key == "black") Color(0xFF0B0B0E)
                    else if (subjectColor?.key == "white") soft.copy(alpha = .62f)
                    else tint.copy(alpha = if (dark) .42f else .28f)
                    val itemBorderBrush = if (nothing) Brush.horizontalGradient(listOf(hairline, hairline)) else if (subjectColor?.key == "rainbow") {
                        Brush.horizontalGradient(subjectColor.colors.map { it.copy(alpha = if (dark) .68f else .52f) })
                    } else Brush.horizontalGradient(listOf(itemBorderColor, itemBorderColor))
                    BriefItemVisuals(subjectColor, tint, iconColor, labelColor, label, itemFillBrush, iconFillBrush, itemBorderBrush)
                }
                val subjectColor = visuals.subjectColor
                val tint = visuals.tint
                val iconColor = visuals.iconColor
                val labelColor = visuals.labelColor
                val label = visuals.label
                val itemFillBrush = visuals.itemFillBrush
                val iconFillBrush = visuals.iconFillBrush
                val itemBorderBrush = visuals.itemBorderBrush
                if (nothing) {
                    Column(Modifier.fillMaxWidth().clip(BRIEF_ITEM_SHAPE)
                        .background(itemFillBrush, BRIEF_ITEM_SHAPE).border(1.dp, itemBorderBrush, BRIEF_ITEM_SHAPE)
                        .clickable(role = Role.Button) { onOpen(item) }.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (subjectColor != null) {
                                Box(Modifier.width(3.dp).height(22.dp).background(if (subjectColor.key == "black" && dark) tint else subjectColor.color, BRIEF_BAR_SHAPE))
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(label, Modifier.weight(1f), color = AppTheme.TextMuted,
                                style = MaterialTheme.typography.labelMedium)
                            circolareplus.design.AilaIconControl(onClick = { onDismiss(item) },
                                modifier = Modifier.size(44.dp).semantics { contentDescription = "Non ora: ${item.title}" }) {
                                AppIcons.Close(Modifier.size(17.dp), soft)
                            }
                        }
                        Text(item.title, color = if (item.kind == AilaBriefKind.CIRCULAR && !item.isActive) soft else primaryText,
                            style = MaterialTheme.typography.titleMedium)
                        if (item.kind != AilaBriefKind.EVENT) Text(item.message, color = soft,
                            style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                Row(Modifier.fillMaxWidth().clip(BRIEF_ITEM_SHAPE)
                    .background(itemFillBrush, BRIEF_ITEM_SHAPE)
                    .border(1.dp, itemBorderBrush, BRIEF_ITEM_SHAPE)
                    .clickable(role=Role.Button) { onOpen(item) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).background(iconFillBrush, BRIEF_ICON_SHAPE),
                            contentAlignment = Alignment.Center
                        ) {
                            when(item.kind) {
                                AilaBriefKind.SEATMAP -> AppIcons.Chair(Modifier.size(20.dp), if (subjectColor?.key == "white") AppTheme.TextDark else tint)
                                AilaBriefKind.EVENT -> AppIcons.Calendar(Modifier.size(20.dp), iconColor)
                                AilaBriefKind.CIRCULAR, AilaBriefKind.BUREAUCRACY -> AppIcons.Document(Modifier.size(20.dp), tint)
                                AilaBriefKind.POLL, AilaBriefKind.RANKING_POLL -> AppIcons.Poll(Modifier.size(20.dp), tint)
                                AilaBriefKind.FORUM, AilaBriefKind.PROPOSAL -> AppIcons.ChatBubble(Modifier.size(20.dp), tint)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(label, color = labelColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(item.title, color = if (item.kind == AilaBriefKind.CIRCULAR && !item.isActive) soft else primaryText, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if(item.kind != AilaBriefKind.EVENT) Text(item.message, color = soft, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(4.dp))
                    circolareplus.design.AilaIconControl(onClick = { onDismiss(item) }, modifier = Modifier.size(32.dp).semantics { contentDescription = "Non ora: ${item.title}" }) {
                        AppIcons.Close(Modifier.size(17.dp), soft)
                    }
                }
                }
            }
            if (canExpand) {
                circolareplus.design.AilaTextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Mostra meno" else "Mostra tutte le scadenze")
                }
            }
        }
    }
}

private data class BriefItemVisuals(
    val subjectColor: SubjectColors.Choice?,
    val tint: Color,
    val iconColor: Color,
    val labelColor: Color,
    val label: String,
    val itemFillBrush: Brush,
    val iconFillBrush: Brush,
    val itemBorderBrush: Brush
)

private val BRIEF_PANEL_SHAPE = RoundedCornerShape(32.dp)
private val BRIEF_ITEM_SHAPE = RoundedCornerShape(24.dp)
private val BRIEF_ICON_SHAPE = RoundedCornerShape(12.dp)
private val BRIEF_BAR_SHAPE = RoundedCornerShape(2.dp)
private val BRIEF_RING_SCALES = floatArrayOf(.33f, .57f, .82f)
private val BRIEF_LIGHT_PANEL_COLORS = listOf(Color(0xFFF9FAFF), Color(0xFFE8EDF7), Color(0xFFF3F5FC))
private val BRIEF_EMPTY_PANEL_COLORS = listOf(Color.Transparent, Color.Transparent)
private val BRIEF_LIGHT_BORDER_COLOR = Color(0xFF27324B).copy(alpha = .12f)
private val BRIEF_DARK_BLACK_FILL_BRUSH = Brush.horizontalGradient(listOf(Color(0xFF212121), Color(0xFF16171A)))
private val BRIEF_DARK_WHITE_FILL_BRUSH = Brush.horizontalGradient(listOf(Color.White.copy(alpha = .18f), Color.White.copy(alpha = .10f)))
private val BRIEF_LIGHT_WHITE_FILL_BRUSH = Brush.horizontalGradient(listOf(Color.White.copy(alpha = .72f), Color.White.copy(alpha = .50f)))
private val BRIEF_DARK_WHITE_ICON_BRUSH = Brush.horizontalGradient(listOf(Color.White.copy(alpha = .32f), Color.White.copy(alpha = .22f)))
private val BRIEF_LIGHT_WHITE_ICON_BRUSH = Brush.horizontalGradient(listOf(Color.White.copy(alpha = .95f), Color.White.copy(alpha = .82f)))
private val BRIEF_MONTHS = listOf("gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic")

private fun briefDate(date: String): String {
    val parts = date.split('-')
    val month = parts.getOrNull(1)?.toIntOrNull()?.minus(1)
    return if(parts.size == 3 && month != null && month in BRIEF_MONTHS.indices) "${parts[2].toIntOrNull() ?: parts[2]} ${BRIEF_MONTHS[month]}" else date
}
