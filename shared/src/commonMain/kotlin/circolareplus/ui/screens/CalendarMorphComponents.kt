package circolareplus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import circolareplus.data.SchoolTimetable
import circolareplus.design.*
import circolareplus.util.*

private val MorphSurfaceDarkTint = Color(0xFFB8C8E8).copy(alpha = 0.075f)
private val MorphSurfaceLightTint = Color.White.copy(alpha = 0.13f)

private class TimetableLessonVisual(
    val subjectColor: SubjectColors.Choice?,
    val markerBrush: Brush,
    val lineBrush: Brush,
    val hourLabel: String,
    val title: String
)

/** Only this 48dp strip claims vertical drags; the grid and event scroll never do. */
@Composable
internal fun CalendarMorphHandle(state: CalendarMorphState) {
    val scope = rememberCoroutineScope()
    val distance = with(LocalDensity.current) { 220.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    val reduced by rememberUpdatedState(AppTheme.reduceMotion)
    val description = if (state.timetable) "Torna al calendario" else "Apri orario della classe"
    val primaryBlue = AppTheme.PrimaryBlue
    val accentCyan = AppTheme.AccentCyan
    Box(
        Modifier.fillMaxWidth().height(48.dp)
            .semantics {
                contentDescription = description
                stateDescription = if (state.timetable) "Orario" else "Calendario"
                role = Role.Button
            }
            .clickable { state.settle(scope, !state.timetable, reduced) }
            .pointerInput(state, distance) {
                val tracker = VelocityTracker()
                var crossed = false
                var draggedY = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        state.beginDrag()
                        tracker.resetTracking()
                        draggedY = 0f
                        crossed = state.progress >= 0.5f
                    },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        draggedY += amount
                        tracker.addPosition(change.uptimeMillis, Offset(0f, draggedY))
                        state.drag(amount / distance)
                        val above = state.progress >= 0.5f
                        if (above != crossed) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            crossed = above
                        }
                    },
                    onDragEnd = { state.finish(scope, tracker.calculateVelocity().y / distance, reduced) },
                    onDragCancel = { state.finish(scope, 0f, reduced, cancelled = true) }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.width(42.dp).height(4.dp).drawBehind {
                val p = state.progress
                val pillWidth = (34f + 8f * p).dp.toPx()
                val left = (size.width - pillWidth) / 2f
                val radius = size.height / 2f
                drawRoundRect(
                    color = lerp(primaryBlue, accentCyan, p),
                    topLeft = Offset(left, 0f),
                    size = Size(pillWidth, size.height),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }
        )
    }
}

/** Measure at full size, then progressively reclaim space without scaling text or recomposing. */
internal fun Modifier.morphCollapse(visible: () -> Float): Modifier =
    clipToBounds()
        .graphicsLayer { alpha = visible().coerceIn(0f, 1f) }
        .morphInactive { visible() < 1f }
        .layout { measurable, constraints ->
            val v = visible().coerceIn(0f, 1f)
            val child = measurable.measure(constraints.copy(minHeight = 0))
            layout(child.width, (child.height * v).toInt()) { child.place(0, 0) }
        }

internal fun Modifier.morphInactive(inactive: Boolean): Modifier = if (!inactive) this else
    clearAndSetSemantics { }.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

/** Consume pointer input in the initial pass only when [inactive] returns true, without recomposing. */
internal fun Modifier.morphInactive(inactive: () -> Boolean): Modifier =
    pointerInput(inactive) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (inactive()) event.changes.forEach { it.consume() }
            }
        }
    }

@Composable
internal fun TimetableTimeline(
    classLabel: String?,
    date: CivilDate,
    progressProvider: () -> Float,
    subjectColorsEnabled: Boolean,
    subjectColorOverrides: Map<String, String>
) {
    val uri = LocalUriHandler.current
    val staticTransition = AppTheme.reduceMotion || AppTheme.liteEffects
    val reduceMotion = AppTheme.reduceMotion
    val accentCyan = AppTheme.AccentCyan
    val isDarkMode = AppTheme.isDarkMode
    val hairline = AppTheme.Hairline
    val defaultMarkerBrush = remember(accentCyan) {
        Brush.verticalGradient(listOf(accentCyan, accentCyan))
    }
    val defaultLineBrush = remember(accentCyan) {
        val faded = accentCyan.copy(alpha = 0.35f)
        Brush.verticalGradient(listOf(faded, faded))
    }
    AnimatedContent(
        targetState = date.toIso(),
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            val enter = fadeIn(ailaFadeSpec(160))
            val exit = fadeOut(ailaFadeSpec(100))
            if (staticTransition) enter togetherWith exit
            else (enter + slideInHorizontally(ailaNavigationSpring()) { direction * it / 10 }) togetherWith
                (exit + slideOutHorizontally(ailaNavigationSpring()) { -direction * it / 10 })
        }, label = "timetable-date"
    ) { iso ->
        val lessons = remember(classLabel, iso) { SchoolTimetable.lessons(classLabel, iso) }
        val lessonVisuals = remember(lessons, subjectColorsEnabled, subjectColorOverrides, defaultMarkerBrush, defaultLineBrush) {
            lessons.map { lesson ->
                val subjectColor = if (subjectColorsEnabled) SubjectColors.choiceForSubject(lesson.subject, subjectColorOverrides) else null
                val markerColors = subjectColor?.let { if (it.colors.size == 1) listOf(it.colors[0], it.colors[0]) else it.colors }
                val markerBrush = markerColors?.let { Brush.verticalGradient(it) } ?: defaultMarkerBrush
                val lineBrush = markerColors?.let { colors -> Brush.verticalGradient(colors.map { color -> color.copy(alpha = 0.42f) }) } ?: defaultLineBrush
                val hourLabel = if (lesson.fromHour == lesson.toHour) "${lesson.fromHour}ª" else "${lesson.fromHour}ª–${lesson.toHour}ª"
                val title = if (lesson.subject.length <= 4) lesson.subject else lesson.subject.lowercase().replaceFirstChar { it.uppercase() }
                TimetableLessonVisual(subjectColor, markerBrush, lineBrush, hourLabel, title)
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            if (lessons.isEmpty()) {
                Text(if (SchoolTimetable.week(classLabel) == null) "Orario non disponibile per questa classe"
                    else "Nessuna lezione prevista per questa data",
                    style = MaterialTheme.typography.bodyLarge, color = AppTheme.TextMuted,
                    modifier = Modifier.padding(vertical = 24.dp))
            }
            lessons.forEachIndexed { index, lesson ->
                val visual = lessonVisuals[index]
                val subjectColor = visual.subjectColor
                Row(
                    Modifier.fillMaxWidth().graphicsLayer {
                        val reveal = ((progressProvider() - 0.18f - index * 0.055f) / 0.38f).coerceIn(0f, 1f)
                        alpha = reveal
                        translationY = if (reduceMotion) 0f else (1f - reveal) * 18.dp.toPx()
                    }.heightIn(min = 76.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(visual.hourLabel,
                        style = MaterialTheme.typography.labelLarge, color = accentCyan,
                        modifier = Modifier.widthIn(min = 52.dp))
                    val markerBorder = if (subjectColor?.key == "black" && isDarkMode) SubjectColors.darkBlackOutline
                        else hairline
                    Box(Modifier.width(16.dp).height(76.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(1.dp).fillMaxHeight().background(visual.lineBrush))
                        Box(Modifier.size(7.dp).clip(CircleShape).background(visual.markerBrush).border(1.dp, markerBorder, CircleShape))
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp, top = 10.dp, bottom = 10.dp)) {
                        Text(visual.title,
                            style = MaterialTheme.typography.titleMedium, color = AppTheme.TextDark)
                        Text(lesson.timeLabel, style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                    }
                }
            }
            Text("${classLabel.orEmpty()} · A.S. ${SchoolTimetable.SCHOOL_YEAR}",
                style = MaterialTheme.typography.labelSmall, color = AppTheme.TextMuted,
                modifier = Modifier.padding(top = 12.dp))
            Text("Orario di base · possibili variazioni nelle comunicazioni scolastiche. Le ore indicate non sono fasce dell’orologio.",
                style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted,
                modifier = Modifier.padding(top = 8.dp))
            circolareplus.design.AilaTextButton(onClick = { uri.openUri(SchoolTimetable.SOURCE_URL) }) { Text("Apri orario ufficiale", color = accentCyan) }
        }
    }
}

/** The outgoing event pane retains its width while the calendar grows across the tablet. */
@Composable
internal fun CalendarMorphWideLayout(progressProvider: () -> Float, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier.clipToBounds()) { measurables, constraints ->
        val progress = progressProvider()
        val gap = 4.dp.roundToPx()
        val half = (constraints.maxWidth - gap) / 2
        val mainWidth = (half + (constraints.maxWidth - half) * progress).toInt()
        val main = measurables[0].measure(constraints.copy(minWidth = mainWidth, maxWidth = mainWidth))
        val events = measurables[1].measure(constraints.copy(minWidth = half, maxWidth = half))
        layout(constraints.maxWidth, constraints.maxHeight) {
            main.placeRelative(0, 0)
            events.placeRelative(mainWidth + gap, 0)
        }
    }
}

/** Preserve the existing Material/Glass surface at rest; its background alone recedes. */
@Composable
internal fun CalendarMorphSurface(progressProvider: () -> Float, content: @Composable ColumnScope.() -> Unit) {
    val cornerRadius = AppTheme.CardCornerRadius
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val tint = if (AppTheme.isDarkMode) MorphSurfaceDarkTint else MorphSurfaceLightTint
    Box(Modifier.fillMaxWidth().glassPageMotion().clip(shape)) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - progressProvider() }
            .then(if (AppTheme.isGlass) Modifier.ailaGlassSurface(shape, tint = tint)
                else Modifier.background(AppTheme.CardSurface)))
        Column(Modifier.fillMaxWidth(), content = content)
    }
}
