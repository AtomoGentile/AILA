package circolareplus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import circolareplus.ai.AiProvider
import circolareplus.ai.AssistantProviderModel
import circolareplus.ai.assistant.AssistantAttachedFile
import circolareplus.ai.assistant.AssistantAuthor
import circolareplus.ai.assistant.AssistantConversation
import circolareplus.design.AilaAssistantBlue
import circolareplus.design.AilaAssistantTeal
import circolareplus.design.AilaAssistantViolet
import circolareplus.design.AilaDuration
import circolareplus.design.AilaLogoTile
import circolareplus.design.AppIcons
import circolareplus.design.AppTheme
import circolareplus.design.ailaFadeSpec
import circolareplus.design.ailaMorphClip
import circolareplus.design.ailaMorphShape
import circolareplus.design.ailaMoveSpec
import circolareplus.design.ailaSpatialSpring
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Palette AILA Neural Expressive ispirata a Gemini e coerente con ACA:
 * neri profondi OLED in dark mode con bagliore radiale blu/indaco del brand,
 * tema chiaro luminoso coordinato e bersagli touch grandi (48dp).
 */
internal data class AssistantSurfacePalette(
    val canvasBg: Color,
    val drawerBg: Color,
    val elevatedBg: Color,
    val composerBg: Color,
    val composerBorder: Color,
    val pillBg: Color,
    val activeRowBg: Color,
    val activeRowInk: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val hairline: Color,
    val accent: Color,
    val onAccent: Color,
    val secondaryAccent: Color,
    val userBubbleBg: Color,
    val userBubbleInk: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val dangerBg: Color,
    val dangerInk: Color
)

internal fun assistantSurfacePalette(): AssistantSurfacePalette {
    val dark = AppTheme.isDarkMode
    val nothing = AppTheme.isNothing
    val accent = if (nothing) AppTheme.TextDark else AppTheme.PrimaryBlue
    val onAccent = if (nothing) AppTheme.BackgroundLight else AppTheme.OnPrimaryButton
    val secondary = if (nothing) AppTheme.TextMuted else AppTheme.SecondaryIndigo

    return if (dark) {
        AssistantSurfacePalette(
            canvasBg = if (nothing) Color(0xFF060606) else Color(0xFF07080D),
            drawerBg = if (nothing) Color(0xFF101010) else Color(0xFF12141B),
            elevatedBg = if (nothing) Color(0xFF191919) else Color(0xFF191C26),
            composerBg = if (nothing) Color(0xFF181818) else Color(0xFF171A24),
            composerBorder = Color.White.copy(alpha = 0.10f),
            pillBg = if (nothing) Color(0xFF222222) else Color(0xFF222634),
            activeRowBg = if (nothing) Color(0xFF262626) else accent.copy(alpha = 0.22f),
            activeRowInk = if (nothing) Color(0xFFF5F5F3) else Color(0xFFE7EEFF),
            ink = Color(0xFFF3F5FA),
            inkMuted = Color(0xFFA6AEC2),
            inkFaint = Color(0xFF737C91),
            hairline = Color.White.copy(alpha = 0.09f),
            accent = accent,
            onAccent = onAccent,
            secondaryAccent = secondary,
            userBubbleBg = if (nothing) Color(0xFF242424) else Color(0xFF1A2A52),
            userBubbleInk = Color(0xFFF2F6FF),
            glowPrimary = if (nothing) Color.Transparent else accent.copy(alpha = 0.28f),
            glowSecondary = if (nothing) Color.Transparent else secondary.copy(alpha = 0.20f),
            dangerBg = AppTheme.TintRed,
            dangerInk = AppTheme.TintRedInk
        )
    } else {
        AssistantSurfacePalette(
            canvasBg = if (nothing) AppTheme.BackgroundLight else Color(0xFFF7F9FF),
            drawerBg = if (nothing) AppTheme.SurfaceWhite else Color(0xFFEDF1FB),
            elevatedBg = Color(0xFFFFFFFF),
            composerBg = Color(0xFFFFFFFF),
            composerBorder = accent.copy(alpha = 0.16f),
            pillBg = if (nothing) AppTheme.TrackFill else Color(0xFFE8EEFA),
            activeRowBg = AppTheme.SelectionContainer,
            activeRowInk = AppTheme.OnSelection,
            ink = AppTheme.TextDark,
            inkMuted = AppTheme.TextMuted,
            inkFaint = AppTheme.TextFaint,
            hairline = AppTheme.FieldOutline.copy(alpha = 0.35f),
            accent = accent,
            onAccent = onAccent,
            secondaryAccent = secondary,
            userBubbleBg = AppTheme.TintBlue,
            userBubbleInk = AppTheme.TintBlueInk,
            glowPrimary = if (nothing) Color.Transparent else accent.copy(alpha = 0.12f),
            glowSecondary = if (nothing) Color.Transparent else secondary.copy(alpha = 0.09f),
            dangerBg = AppTheme.TintRed,
            dangerInk = AppTheme.TintRedInk
        )
    }
}

/** Bagliore radiale ambientale stile Gemini / AILA Neural Expressive. */
internal fun Modifier.assistantNeuralBackdrop(palette: AssistantSurfacePalette, prominent: Boolean): Modifier =
    this
        .background(palette.canvasBg)
        .drawWithCache {
            if (palette.glowPrimary == Color.Transparent) {
                return@drawWithCache onDrawBehind {}
            }
            val factor = if (prominent) 1f else 0.35f
            val mainCenter = Offset(size.width * 0.52f, size.height * 0.68f)
            val mainRadius = size.maxDimension * 0.62f
            val mainBrush = Brush.radialGradient(
                0f to palette.glowPrimary.copy(alpha = palette.glowPrimary.alpha * factor),
                0.55f to palette.glowSecondary.copy(alpha = palette.glowSecondary.alpha * factor * 0.7f),
                1f to Color.Transparent,
                center = mainCenter,
                radius = mainRadius
            )
            val topBrush = if (prominent) {
                Brush.radialGradient(
                    0f to palette.glowSecondary.copy(alpha = palette.glowSecondary.alpha * 0.55f),
                    1f to Color.Transparent,
                    center = Offset(size.width * 0.18f, size.height * 0.18f),
                    radius = size.maxDimension * 0.42f
                )
            } else null
            onDrawBehind {
                drawRect(brush = mainBrush)
                if (topBrush != null) drawRect(brush = topBrush)
            }
        }

internal fun assistantReasoningLabel(value: String): String = when (value) {
    "on" -> "Attivato"
    "minimal" -> "Minimo"
    "low" -> "Basso"
    "medium" -> "Medio"
    "high" -> "Alto"
    "xhigh" -> "Molto alto"
    "max" -> "Massimo"
    else -> value
}

internal data class AssistantModelOption(
    val providerId: String,
    val title: String,
    val description: String
)

internal fun assistantModelOptions(
    localModelLabel: String,
    hasGoogleKey: Boolean = true,
    compatibleProviders: Map<String, String> = emptyMap(),
    showLocalApi: Boolean = true,
    localModelInstalled: Boolean = true
): List<AssistantModelOption> {
    val cleanLocal = localModelLabel.trim().ifBlank { "AI locale" }
    return listOfNotNull(
        AssistantModelOption(
            providerId = AiProvider.AILA_CLOUD.id,
            title = "AILA Cloud",
            description = "Gemma 4 incluso in AILA"
        ),
        AssistantModelOption(
            providerId = AiProvider.GOOGLE_AI_STUDIO.id,
            title = "Google Gemini",
            description = if (hasGoogleKey) "Chiave API personale attiva" else "Chiave API da configurare"
        ),
        AssistantModelOption(
            providerId = AiProvider.ON_DEVICE.id,
            title = cleanLocal,
            description = if (localModelInstalled) "Modello locale offline" else "Modello locale da scaricare"
        ).takeIf { showLocalApi }
    ) + compatibleProviders.map { (formatId, name) ->
        AssistantModelOption(formatId, name, "Chiave API personale attiva")
    }
}

// =================================================================================================
// Glifi vettoriali KMP-safe (solo Path, drawLine, drawCircle — zero drawArc / drawRoundRect)
// =================================================================================================

@Composable
internal fun AssistantMenuGlyph(
    modifier: Modifier = Modifier.size(21.dp),
    color: Color,
    openProgress: () -> Float = { 0f }
) {
    Spacer(
        modifier.drawWithCache {
            val stroke = (size.minDimension * 0.10f).coerceAtLeast(1.8.dp.toPx())
            val yTop = size.height * 0.36f
            val yBottom = size.height * 0.64f
            val w = size.width
            onDrawBehind {
                val p = openProgress().coerceIn(0f, 1f)
                // As the history drawer opens, the two bars subtly offset and compact toward the drawer edge.
                val topStart = w * (0.14f + 0.06f * p)
                val topEnd = w * (0.86f - 0.10f * p)
                val bottomStart = w * (0.14f + 0.06f * p)
                val bottomEnd = w * (0.86f - 0.26f * p)
                drawLine(color, Offset(topStart, yTop), Offset(topEnd, yTop), stroke, StrokeCap.Round)
                drawLine(color, Offset(bottomStart, yBottom), Offset(bottomEnd, yBottom), stroke, StrokeCap.Round)
            }
        }
    )
}

@Composable
internal fun AssistantGhostGlyph(
    modifier: Modifier = Modifier.size(22.dp),
    color: Color,
    filled: Boolean = false,
    eyeCutoutColor: Color = Color.White
) {
    Spacer(
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = (w * 0.09f).coerceAtLeast(1.6.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val body = Path().apply {
                moveTo(w * 0.20f, h * 0.80f)
                lineTo(w * 0.20f, h * 0.45f)
                cubicTo(w * 0.20f, h * 0.14f, w * 0.80f, h * 0.14f, w * 0.80f, h * 0.45f)
                lineTo(w * 0.80f, h * 0.80f)
                quadraticTo(w * 0.70f, h * 0.88f, w * 0.62f, h * 0.79f)
                quadraticTo(w * 0.50f, h * 0.88f, w * 0.38f, h * 0.79f)
                quadraticTo(w * 0.30f, h * 0.88f, w * 0.20f, h * 0.80f)
                close()
            }
            val eyeColor = if (filled) eyeCutoutColor else color
            val eyeR = w * 0.055f
            val leftEye = Offset(w * 0.40f, h * 0.48f)
            val rightEye = Offset(w * 0.60f, h * 0.48f)
            onDrawBehind {
                if (filled) drawPath(body, color) else drawPath(body, color, style = stroke)
                drawCircle(eyeColor, radius = eyeR, center = leftEye)
                drawCircle(eyeColor, radius = eyeR, center = rightEye)
            }
        }
    )
}

@Composable
internal fun AssistantPinGlyph(modifier: Modifier = Modifier.size(16.dp), color: Color, filled: Boolean = false) {
    Spacer(
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val strokeWidth = (w * 0.10f).coerceAtLeast(1.4.dp.toPx())
            val stroke = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val head = Path().apply {
                moveTo(w * 0.46f, h * 0.16f)
                lineTo(w * 0.84f, h * 0.54f)
                lineTo(w * 0.68f, h * 0.62f)
                lineTo(w * 0.54f, h * 0.76f)
                lineTo(w * 0.24f, h * 0.46f)
                lineTo(w * 0.38f, h * 0.32f)
                close()
            }
            val stemStart = Offset(w * 0.38f, h * 0.62f)
            val stemEnd = Offset(w * 0.16f, h * 0.84f)
            onDrawBehind {
                if (filled) drawPath(head, color) else drawPath(head, color, style = stroke)
                drawLine(color, stemStart, stemEnd, strokeWidth, StrokeCap.Round)
            }
        }
    )
}

@Composable
internal fun AssistantCopyGlyph(modifier: Modifier = Modifier.size(19.dp), color: Color) {
    Spacer(
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val strokeWidth = (w * 0.095f).coerceAtLeast(1.5.dp.toPx())
            val frontStroke = Stroke(strokeWidth, join = StrokeJoin.Round)
            val backStroke = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val front = Path().apply {
                moveTo(w * 0.34f, h * 0.34f)
                lineTo(w * 0.82f, h * 0.34f)
                lineTo(w * 0.82f, h * 0.86f)
                lineTo(w * 0.34f, h * 0.86f)
                close()
            }
            val back = Path().apply {
                moveTo(w * 0.24f, h * 0.66f)
                lineTo(w * 0.18f, h * 0.66f)
                lineTo(w * 0.18f, h * 0.16f)
                lineTo(w * 0.66f, h * 0.16f)
                lineTo(w * 0.66f, h * 0.24f)
            }
            onDrawBehind {
                drawPath(front, color, style = frontStroke)
                drawPath(back, color, style = backStroke)
            }
        }
    )
}

@Composable
internal fun AssistantOverflowGlyph(modifier: Modifier = Modifier.size(20.dp), color: Color) {
    Spacer(
        modifier.drawWithCache {
            val r = (size.minDimension * 0.085f).coerceAtLeast(1.6.dp.toPx())
            val cx = size.width / 2f
            val c1 = Offset(cx, size.height * 0.24f)
            val c2 = Offset(cx, size.height * 0.50f)
            val c3 = Offset(cx, size.height * 0.76f)
            onDrawBehind {
                drawCircle(color, r, c1)
                drawCircle(color, r, c2)
                drawCircle(color, r, c3)
            }
        }
    )
}

/**
 * Molla Material 3 Expressive con leggero scattino elastico finale (overshoot controllato),
 * che si spegne automaticamente quando è attivo "Riduci animazioni".
 */
internal fun <T> ailaExpressiveBounceSpring(
    damping: Float = 0.66f,
    stiffness: Float = 440f
): SpringSpec<T> = if (AppTheme.reduceMotion) {
    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
} else {
    spring(dampingRatio = damping, stiffness = stiffness)
}

/**
 * Tactile press scale/fade feedback matching Assistant's expressive spring vocabulary.
 * Apply BEFORE clip so the whole shape scales cleanly; pair with [assistantPressTint] AFTER clip.
 */
@Composable
private fun Modifier.assistantPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.90f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val active = pressed && enabled
    val scale = animateFloatAsState(
        targetValue = if (active && !AppTheme.reduceMotion && !AppTheme.isNothing) pressedScale else 1f,
        animationSpec = if (active) {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 900f)
        } else {
            ailaExpressiveBounceSpring(damping = 0.60f, stiffness = 520f)
        },
        label = "assistantBtnScale"
    )
    val alpha = animateFloatAsState(
        targetValue = if (active) 0.86f else 1f,
        animationSpec = tween(durationMillis = if (active) 60 else 150),
        label = "assistantBtnAlpha"
    )
    return this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        this.alpha = alpha.value
    }
}

/**
 * Pressed highlight overlay matching the clipped button bounds.
 * Must be placed AFTER clip / ailaMorphClip so the tint follows the circle or pill contour.
 */
@Composable
private fun Modifier.assistantPressTint(
    interactionSource: MutableInteractionSource,
    tint: Color,
    enabled: Boolean = true
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val active = pressed && enabled
    val overlayAlpha = animateFloatAsState(
        targetValue = if (active) tint.alpha else 0f,
        animationSpec = tween(durationMillis = if (active) 60 else 180),
        label = "assistantBtnTint"
    )
    return this.drawBehind {
        val a = overlayAlpha.value
        if (a > 0.001f) drawRect(tint.copy(alpha = a))
    }
}

@Composable
internal fun AssistantSettingsGearGlyph(modifier: Modifier = Modifier.size(20.dp), color: Color) {
    // Usa l'icona ufficiale a cursori di AILA: pulita, geometrica e coerente col resto dell'app.
    AppIcons.Sliders(modifier = modifier, color = color)
}

@Composable
internal fun AssistantChevronGlyph(
    modifier: Modifier = Modifier.size(14.dp),
    color: Color,
    pointUp: Boolean = false
) {
    Spacer(
        modifier.drawWithCache {
            val stroke = Stroke((size.minDimension * 0.13f).coerceAtLeast(1.5.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val topY = if (pointUp) size.height * 0.64f else size.height * 0.36f
            val tipY = if (pointUp) size.height * 0.34f else size.height * 0.66f
            val path = Path().apply {
                moveTo(size.width * 0.22f, topY)
                lineTo(size.width * 0.50f, tipY)
                lineTo(size.width * 0.78f, topY)
            }
            onDrawBehind {
                drawPath(path, color, style = stroke)
            }
        }
    )
}

@Composable
internal fun AssistantArrowLeftGlyph(modifier: Modifier = Modifier.size(21.dp), color: Color) {
    Spacer(
        modifier.drawWithCache {
            val strokeWidth = (size.minDimension * 0.10f).coerceAtLeast(1.8.dp.toPx())
            val stroke = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val cy = size.height / 2f
            val start = Offset(size.width * 0.22f, cy)
            val end = Offset(size.width * 0.80f, cy)
            val head = Path().apply {
                moveTo(size.width * 0.46f, size.height * 0.24f)
                lineTo(size.width * 0.20f, cy)
                lineTo(size.width * 0.46f, size.height * 0.76f)
            }
            onDrawBehind {
                drawLine(color, start, end, strokeWidth, StrokeCap.Round)
                drawPath(head, color, style = stroke)
            }
        }
    )
}

@Composable
internal fun AssistantMicGlyph(modifier: Modifier = Modifier.size(22.dp), color: Color) {
    Spacer(
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val strokeWidth = (w * 0.088f).coerceAtLeast(1.7.dp.toPx())
            val capStroke = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val cradleStroke = Stroke(strokeWidth, cap = StrokeCap.Round)
            val cap = Path().apply {
                moveTo(w * 0.36f, h * 0.24f)
                cubicTo(w * 0.36f, h * 0.08f, w * 0.64f, h * 0.08f, w * 0.64f, h * 0.24f)
                lineTo(w * 0.64f, h * 0.48f)
                cubicTo(w * 0.64f, h * 0.64f, w * 0.36f, h * 0.64f, w * 0.36f, h * 0.48f)
                close()
            }
            val cradle = Path().apply {
                moveTo(w * 0.22f, h * 0.46f)
                cubicTo(w * 0.22f, h * 0.78f, w * 0.78f, h * 0.78f, w * 0.78f, h * 0.46f)
            }
            val stemStart = Offset(w * 0.50f, h * 0.71f)
            val stemEnd = Offset(w * 0.50f, h * 0.88f)
            val baseStart = Offset(w * 0.36f, h * 0.88f)
            val baseEnd = Offset(w * 0.64f, h * 0.88f)
            onDrawBehind {
                drawPath(cap, color, style = capStroke)
                drawPath(cradle, color, style = cradleStroke)
                drawLine(color, stemStart, stemEnd, strokeWidth, StrokeCap.Round)
                drawLine(color, baseStart, baseEnd, strokeWidth, StrokeCap.Round)
            }
        }
    )
}

// =================================================================================================
// Top bar stile Gemini mobile: Menu lista chat + Selettore modello subito accanto, NIENTE tasto
// indietro (ci sono le gesture), NIENTE scritta "Incognito" in alto
// =================================================================================================

@Composable
internal fun AssistantHeaderBar(
    palette: AssistantSurfacePalette,
    hasMessages: Boolean,
    isThinking: Boolean,
    modelShortLabel: String,
    effortLabel: String?,
    isModelPickerOpen: Boolean,
    isIncognito: Boolean,
    isPinned: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleModelPicker: () -> Unit,
    onOpenSearch: () -> Unit,
    onToggleIncognito: () -> Unit,
    onNewChat: () -> Unit,
    onTogglePin: () -> Unit,
    onDeleteCurrent: () -> Unit,
    drawerOpenProgress: () -> Float = { 0f }
) {
    var overflowOpen by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isModelPickerOpen) 180f else 0f,
        animationSpec = ailaExpressiveBounceSpring(damping = 0.62f, stiffness = 460f),
        label = "modelPickerChevron"
    )
    val pickerPillScale by animateFloatAsState(
        targetValue = if (isModelPickerOpen) 1.03f else 1f,
        animationSpec = ailaExpressiveBounceSpring(damping = 0.64f, stiffness = 480f),
        label = "modelPickerPillScale"
    )
    val pickerPillBg by animateColorAsState(
        targetValue = if (isModelPickerOpen) palette.pillBg else Color.Transparent,
        animationSpec = tween(180),
        label = "modelPickerPillBg"
    )
    val incognitoBg by animateColorAsState(
        targetValue = if (isIncognito) palette.accent else Color.Transparent,
        animationSpec = tween(if (AppTheme.reduceMotion) 60 else 180),
        label = "incognitoBg"
    )
    val menuInteraction = remember { MutableInteractionSource() }
    val pickerInteraction = remember { MutableInteractionSource() }
    val newChatInteraction = remember { MutableInteractionSource() }
    val overflowInteraction = remember { MutableInteractionSource() }
    val incognitoInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Sinistra: Menu cronologia chat (48dp)
        Box(
            modifier = Modifier
                .size(48.dp)
                .assistantPressScale(menuInteraction, pressedScale = 0.88f)
                .then(
                    if (AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(CircleShape)
                    else Modifier.ailaMorphClip(menuInteraction, pressedPercent = 28)
                )
                .assistantPressTint(menuInteraction, palette.pillBg)
                .clickable(
                    interactionSource = menuInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenDrawer
                )
                .semantics { contentDescription = "Apri menu chat" },
            contentAlignment = Alignment.Center
        ) {
            AssistantMenuGlyph(color = palette.ink, openProgress = drawerOpenProgress)
        }

        Spacer(Modifier.width(4.dp))

        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .graphicsLayer {
                        scaleX = pickerPillScale
                        scaleY = pickerPillScale
                    }
                    .assistantPressScale(pickerInteraction, pressedScale = 0.96f)
                    .clip(RoundedCornerShape(100.dp))
                    .background(pickerPillBg)
                    .assistantPressTint(pickerInteraction, palette.pillBg)
                    .clickable(
                        interactionSource = pickerInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onToggleModelPicker
                    )
                    .padding(horizontal = 12.dp)
                    .semantics { contentDescription = "Seleziona modello e ragionamento" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = modelShortLabel,
                    style = TextStyle(
                        fontFamily = FontFamily.Default,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp
                    ),
                    modifier = Modifier.weight(1f, fill = false),
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isThinking || effortLabel != null) Text(
                    text = if (isThinking) "…" else effortLabel.orEmpty(),
                    style = TextStyle(
                        fontFamily = FontFamily.Default,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = if (isThinking) palette.accent else palette.inkMuted,
                    maxLines = 1
                )
                Box(modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }) {
                    AssistantChevronGlyph(Modifier.size(14.dp), color = palette.inkMuted)
                }
            }
        }

        // Destra: a chat vuota Incognito (48dp); in conversazione Nuova chat + ⋮ (48dp)
        Box {
            if (hasMessages) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .assistantPressScale(newChatInteraction, pressedScale = 0.88f)
                            .then(
                                if (AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(CircleShape)
                                else Modifier.ailaMorphClip(newChatInteraction, pressedPercent = 28)
                            )
                            .assistantPressTint(newChatInteraction, palette.pillBg)
                            .clickable(
                                interactionSource = newChatInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onNewChat
                            )
                            .semantics { contentDescription = "Nuova chat" },
                        contentAlignment = Alignment.Center
                    ) {
                        AppIcons.NewChat(Modifier.size(21.dp), color = palette.ink)
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .assistantPressScale(overflowInteraction, pressedScale = 0.88f)
                            .then(
                                if (AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(CircleShape)
                                else Modifier.ailaMorphClip(overflowInteraction, pressedPercent = 28)
                            )
                            .assistantPressTint(overflowInteraction, palette.pillBg)
                            .clickable(
                                interactionSource = overflowInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = { overflowOpen = true }
                            )
                            .semantics { contentDescription = "Altre opzioni chat" },
                        contentAlignment = Alignment.Center
                    ) {
                        AssistantOverflowGlyph(color = palette.ink)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .assistantPressScale(incognitoInteraction, pressedScale = 0.88f)
                        .then(
                            if (AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(CircleShape)
                            else Modifier.ailaMorphClip(incognitoInteraction, pressedPercent = 28)
                        )
                        .background(incognitoBg)
                        .assistantPressTint(incognitoInteraction, palette.pillBg)
                        .clickable(
                            interactionSource = incognitoInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onToggleIncognito
                        )
                        .semantics {
                            contentDescription = if (isIncognito) "Esci dalla chat in incognito" else "Chat in incognito"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Crossfade(targetState = isIncognito, animationSpec = ailaFadeSpec(AilaDuration.Quick), label = "incognitoBtn") { inc ->
                        if (inc) {
                            AppIcons.Close(Modifier.size(20.dp), color = palette.onAccent)
                        } else {
                            AssistantGhostGlyph(Modifier.size(22.dp), color = palette.ink)
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = overflowOpen,
                onDismissRequest = { overflowOpen = false },
                containerColor = palette.elevatedBg
            ) {
                if (!isIncognito) {
                    DropdownMenuItem(
                        text = { Text(if (isPinned) "Rimuovi dai fissati" else "Fissa conversazione", color = palette.ink) },
                        leadingIcon = { AssistantPinGlyph(Modifier.size(16.dp), color = palette.accent, filled = isPinned) },
                        onClick = { overflowOpen = false; onTogglePin() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Cerca nelle chat", color = palette.ink) },
                    leadingIcon = { AppIcons.Search(Modifier.size(16.dp), color = palette.inkMuted) },
                    onClick = { overflowOpen = false; onOpenSearch() }
                )
                DropdownMenuItem(
                    text = { Text(if (isIncognito) "Esci da incognito" else "Nuova chat in incognito", color = palette.ink) },
                    leadingIcon = { AssistantGhostGlyph(Modifier.size(16.dp), color = palette.inkMuted) },
                    onClick = { overflowOpen = false; onToggleIncognito() }
                )
                if (!isIncognito) {
                    DropdownMenuItem(
                        text = { Text("Elimina conversazione", color = palette.dangerInk) },
                        leadingIcon = { AppIcons.Trash(Modifier.size(16.dp), color = palette.dangerInk) },
                        onClick = { overflowOpen = false; onDeleteCurrent() }
                    )
                }
            }
        }
    }
}

// =================================================================================================
// Menu per provider, modello e ragionamento
// =================================================================================================

@Composable
internal fun AssistantModelPickerPopup(
    visible: Boolean,
    palette: AssistantSurfacePalette,
    options: List<AssistantModelOption>,
    selectedProviderId: String,
    modelLabel: String,
    models: List<AssistantProviderModel>,
    selectedModelId: String,
    modelStatus: String?,
    onSelectModel: ((String) -> Unit)?,
    onRetryModels: () -> Unit,
    reasoningOptions: List<String>,
    selectedReasoning: String,
    onSelectProvider: (String) -> Unit,
    onSelectReasoning: (String) -> Unit,
    onOpenAiSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    var modelsExpanded by remember(visible, selectedProviderId) { mutableStateOf(false) }
    var effortExpanded by remember(visible, selectedProviderId, selectedModelId) { mutableStateOf(false) }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(260)),
        modifier = Modifier.fillMaxSize().zIndex(20f)
    ) {
        val popupMotion = Modifier.animateEnterExit(
            enter = scaleIn(
                animationSpec = ailaExpressiveBounceSpring(damping = 0.66f, stiffness = 420f),
                initialScale = 0.80f,
                transformOrigin = TransformOrigin(0.24f, 0f)
            ) + slideInVertically(
                animationSpec = ailaExpressiveBounceSpring(damping = 0.68f, stiffness = 420f)
            ) { -44 } + fadeIn(tween(140)),
            exit = scaleOut(
                animationSpec = tween(230, easing = FastOutSlowInEasing),
                targetScale = 0.72f,
                transformOrigin = TransformOrigin(0.24f, 0f)
            ) + slideOutVertically(
                animationSpec = tween(230, easing = FastOutSlowInEasing)
            ) { -54 } + fadeOut(tween(170, delayMillis = 55))
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.44f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Box(
                modifier = popupMotion
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom))
                    .padding(top = 62.dp, start = 16.dp, end = 16.dp, bottom = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 280.dp, max = 360.dp)
                        .fillMaxWidth()
                        .then(
                            if (AppTheme.liteEffects) Modifier
                            else Modifier.shadow(22.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(alpha = 0.45f))
                        )
                        .clip(RoundedCornerShape(28.dp))
                        .background(palette.elevatedBg)
                        .border(1.dp, palette.hairline, RoundedCornerShape(28.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .then(
                            if (AppTheme.liteEffects || AppTheme.reduceMotion) Modifier
                            else Modifier.animateContentSize(ailaSpatialSpring())
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 10.dp)
                ) {
                    options.forEach { option ->
                        val selected = option.providerId == selectedProviderId
                        val rowBg by animateColorAsState(
                            targetValue = if (selected) palette.activeRowBg else Color.Transparent,
                            animationSpec = tween(180),
                            label = "modelRowBg"
                        )
                        val titleInk by animateColorAsState(
                            targetValue = if (selected) palette.activeRowInk else palette.ink,
                            animationSpec = tween(180),
                            label = "modelRowInk"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(rowBg)
                                .selectable(selected = selected, role = Role.RadioButton) { onSelectProvider(option.providerId) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = selected,
                                    enter = scaleIn(ailaExpressiveBounceSpring(damping = 0.58f, stiffness = 480f)) + fadeIn(ailaFadeSpec(AilaDuration.Quick)),
                                    exit = scaleOut(tween(120)) + fadeOut(tween(120))
                                ) {
                                    AppIcons.Check(Modifier.size(18.dp), color = palette.accent)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = option.title,
                                    style = TextStyle(
                                        fontSize = 15.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = titleInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = option.description,
                                    style = TextStyle(fontSize = 13.sp, lineHeight = 17.sp),
                                    color = if (selected) palette.activeRowInk.copy(alpha = 0.78f) else palette.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(palette.hairline))

                    val canPickModel = onSelectModel != null && models.isNotEmpty()
                    AssistantPickerField("Modello", modelLabel, palette, canPickModel, modelsExpanded) {
                        modelsExpanded = !modelsExpanded
                        if (modelsExpanded) effortExpanded = false
                    }
                    AnimatedVisibility(
                        visible = modelsExpanded && canPickModel,
                        enter = expandVertically(ailaSpatialSpring()) + fadeIn(tween(140)),
                        exit = shrinkVertically(ailaSpatialSpring()) + fadeOut(tween(120))
                    ) {
                        AssistantModelList(models, selectedModelId, palette) { id ->
                            onSelectModel?.invoke(id)
                            modelsExpanded = false
                        }
                    }
                    modelStatus?.let { status ->
                        Row(
                            Modifier.fillMaxWidth().padding(start = 46.dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(status, Modifier.weight(1f), color = palette.inkMuted, fontSize = 13.sp)
                            if (onSelectModel != null && status != "Caricamento modelli…") {
                                androidx.compose.material3.TextButton(onClick = onRetryModels) { Text("Riprova") }
                            }
                        }
                    }

                    if (reasoningOptions.isNotEmpty()) {
                        AssistantPickerField(
                            "Livello di ragionamento",
                            assistantReasoningLabel(selectedReasoning),
                            palette,
                            enabled = reasoningOptions.size > 1,
                            expanded = effortExpanded
                        ) {
                            effortExpanded = !effortExpanded
                            if (effortExpanded) modelsExpanded = false
                        }
                        AnimatedVisibility(
                            visible = effortExpanded && reasoningOptions.size > 1,
                            enter = expandVertically(ailaSpatialSpring()) + fadeIn(tween(140)),
                            exit = shrinkVertically(ailaSpatialSpring()) + fadeOut(tween(120))
                        ) {
                            AssistantEffortPicker(reasoningOptions, selectedReasoning, palette, onSelectReasoning)
                        }
                    }

                    // Pulsante standard "Impostazioni AI" (coerente con i tasti AILA)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .height(46.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(palette.pillBg)
                            .border(1.dp, palette.hairline, RoundedCornerShape(100.dp))
                            .clickable(role = Role.Button) {
                                onDismiss()
                                onOpenAiSettings()
                            }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        AssistantSettingsGearGlyph(Modifier.size(17.dp), color = palette.inkMuted)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Impostazioni AI",
                            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.ink
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantPickerField(
    label: String,
    value: String,
    palette: AssistantSurfacePalette,
    enabled: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val rotation by animateFloatAsState(if (expanded && enabled) 180f else 0f, ailaSpatialSpring())
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) palette.pillBg else Color.Transparent)
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = label
                    stateDescription = if (expanded) "$value, aperto" else value
                } else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = palette.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(value, color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        if (enabled) {
            AssistantChevronGlyph(
                Modifier.size(16.dp).graphicsLayer { rotationZ = rotation },
                color = if (expanded) palette.accent else palette.inkMuted
            )
        }
    }
}

@Composable
private fun AssistantModelList(
    models: List<AssistantProviderModel>,
    selectedModelId: String,
    palette: AssistantSurfacePalette,
    onSelect: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(models, query) {
        val term = query.trim()
        models.filter { it.name.contains(term, ignoreCase = true) || it.id.contains(term, ignoreCase = true) }
    }
    Column(
        Modifier.fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.drawerBg)
            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
            .padding(6.dp)
    ) {
        if (models.size > 6) {
            Row(
                Modifier.fillMaxWidth().height(44.dp)
                    .clip(RoundedCornerShape(12.dp)).background(palette.pillBg)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppIcons.Search(Modifier.size(16.dp), color = palette.inkMuted)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Cerca un modello", color = palette.inkMuted, fontSize = 14.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.ink, fontSize = 14.sp),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Cerca un modello" }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        if (filtered.isEmpty()) {
            Text("Nessun modello trovato", Modifier.padding(12.dp), color = palette.inkMuted, fontSize = 13.sp)
        } else {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 202.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                items(filtered, key = { it.id }) { model ->
                    val selected = model.id == selectedModelId
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.activeRowBg else Color.Transparent)
                            .selectable(selected = selected, role = Role.RadioButton) { onSelect(model.id) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(model.name, color = if (selected) palette.activeRowInk else palette.ink,
                                fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                            if (model.id.isNotBlank() && model.name != model.id) {
                                Text(model.id, color = palette.inkMuted, fontSize = 11.sp)
                            }
                        }
                        if (selected) AppIcons.Check(Modifier.padding(start = 6.dp).size(18.dp), color = palette.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantEffortPicker(
    options: List<String>,
    selection: String,
    palette: AssistantSurfacePalette,
    onSelect: (String) -> Unit
) {
    val level = options.indexOf(selection).coerceAtLeast(0)
    val latestLevel by rememberUpdatedState(level)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fraction by animateFloatAsState(
        targetValue = (level + 1f) / options.size,
        animationSpec = ailaExpressiveBounceSpring(damping = 0.64f, stiffness = 460f),
        label = "effortPillGrow"
    )

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(52.dp)
                .clip(RoundedCornerShape(26.dp)).background(palette.pillBg)
                .pointerInput(options, rtl) {
                    detectTapGestures { offset ->
                        val position = if (rtl) size.width - offset.x else offset.x
                        val target = (position / size.width * options.size).toInt().coerceIn(options.indices)
                        if (target != latestLevel) latestOnSelect(options[target])
                    }
                }
                .pointerInput(options, rtl) {
                    var dragLevel = -1
                    detectHorizontalDragGestures(
                        onDragStart = { dragLevel = latestLevel }
                    ) { change, _ ->
                        change.consume()
                        val position = if (rtl) size.width - change.position.x else change.position.x
                        val target = (position / size.width * options.size).toInt().coerceIn(options.indices)
                        if (target != dragLevel) {
                            dragLevel = target
                            latestOnSelect(options[target])
                        }
                    }
                }
                .semantics(mergeDescendants = true) {
                    contentDescription = "Pillola del ragionamento"
                    stateDescription = assistantReasoningLabel(options[level])
                    if (options.size > 1) {
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            level.toFloat(), 0f..options.lastIndex.toFloat(), options.size - 2
                        )
                        setProgress { requested ->
                            val target = requested.roundToInt().coerceIn(options.indices)
                            if (target != level) onSelect(options[target])
                            target != level
                        }
                    }
                }
        ) {
            Box(
                Modifier.width(maxWidth * fraction.coerceIn(0f, 1f)).fillMaxHeight()
                    .clip(RoundedCornerShape(26.dp)).background(palette.accent)
            )
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                options.forEachIndexed { index, _ ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        if (index == level) {
                            Box(
                                Modifier.width(3.dp).height(20.dp).clip(CircleShape)
                                    .background(palette.onAccent.copy(alpha = .92f))
                            )
                        } else {
                            Box(Modifier.size(5.dp).clip(CircleShape).background(
                                if (index < level) palette.onAccent.copy(alpha = .45f)
                                else palette.inkMuted.copy(alpha = .6f)
                            ))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, value ->
                val active = level == index
                Box(
                    Modifier.weight(1f).heightIn(min = 38.dp).padding(horizontal = 1.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) palette.activeRowBg else Color.Transparent)
                        .selectable(selected = active, role = Role.RadioButton) { onSelect(value) }
                        .padding(horizontal = 1.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        assistantReasoningLabel(value),
                        color = if (active) palette.activeRowInk else palette.inkMuted,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

// =================================================================================================
// Sidebar laterale stile Gemini con avatar INIZIALI del nome in basso a sinistra + Impostazioni AI
// =================================================================================================

@Composable
internal fun AssistantLeftDrawer(
    palette: AssistantSurfacePalette,
    drawerWidth: Dp,
    conversations: List<AssistantConversation>,
    activeConversationId: String?,
    userInitials: String,
    userDisplayName: String,
    activeModelLabel: String,
    onSelectConversation: (AssistantConversation) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onNewChat: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var pinnedExpanded by remember { mutableStateOf(true) }
    var showAllRecents by remember { mutableStateOf(false) }

    val pinned = remember(conversations) {
        conversations.filter { it.pinned }.sortedByDescending { it.updatedAtMillis }
    }
    val recents = remember(conversations) {
        conversations.filterNot { it.pinned }.sortedByDescending { it.updatedAtMillis }
    }
    val visibleRecents = if (showAllRecents) recents else recents.take(12)

    val searchInteraction = remember { MutableInteractionSource() }
    val closeInteraction = remember { MutableInteractionSource() }
    val newChatInteraction = remember { MutableInteractionSource() }
    val pinnedHeaderInteraction = remember { MutableInteractionSource() }
    val showMoreInteraction = remember { MutableInteractionSource() }
    val settingsInteraction = remember { MutableInteractionSource() }
    val pinnedChevronRotation by animateFloatAsState(
        targetValue = if (pinnedExpanded) 180f else 0f,
        animationSpec = ailaExpressiveBounceSpring(damping = 0.62f, stiffness = 460f),
        label = "pinnedChevronRotation"
    )

    Column(
        modifier = Modifier
            .width(drawerWidth)
            .fillMaxHeight()
            .background(palette.drawerBg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom))
            .padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(10.dp))

        // Intestazione sidebar: logo AILA + nome, Cerca + Chiudi (44dp)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                AilaLogoTile(size = 30.dp)
                Text(
                    text = "AILA",
                    style = TextStyle(
                        fontFamily = FontFamily.Default,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = palette.ink
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .assistantPressScale(searchInteraction, pressedScale = 0.88f)
                    .then(
                        if (AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(CircleShape)
                        else Modifier.ailaMorphClip(searchInteraction, pressedPercent = 28)
                    )
                    .assistantPressTint(searchInteraction, palette.pillBg)
                    .clickable(
                        interactionSource = searchInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onOpenSearch
                    )
                    .semantics { contentDescription = "Cerca nelle conversazioni" },
                contentAlignment = Alignment.Center
            ) {
                AppIcons.Search(Modifier.size(20.dp), color = palette.inkMuted)
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .assistantPressScale(closeInteraction, pressedScale = 0.88f)
                    .then(
                        if (AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(CircleShape)
                        else Modifier.ailaMorphClip(closeInteraction, pressedPercent = 28)
                    )
                    .assistantPressTint(closeInteraction, palette.pillBg)
                    .clickable(
                        interactionSource = closeInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onCloseDrawer
                    )
                    .semantics { contentDescription = "Chiudi menu laterale" },
                contentAlignment = Alignment.Center
            ) {
                AppIcons.Close(Modifier.size(19.dp), color = palette.inkMuted)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Pulsante grande "Nuova chat" (50dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .assistantPressScale(newChatInteraction, pressedScale = 0.96f)
                .then(
                    if (AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(RoundedCornerShape(100.dp))
                    else Modifier.ailaMorphClip(newChatInteraction, pressedPercent = 30)
                )
                .background(palette.activeRowBg)
                .assistantPressTint(newChatInteraction, palette.accent.copy(alpha = 0.14f))
                .clickable(
                    interactionSource = newChatInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onNewChat
                )
                .padding(horizontal = 18.dp)
                .semantics { contentDescription = "Nuova chat dal menu" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIcons.NewChat(Modifier.size(20.dp), color = palette.activeRowInk)
            Text(
                text = "Nuova chat",
                style = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                color = palette.activeRowInk
            )
        }

        Spacer(Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (pinned.isNotEmpty()) {
                item(key = "header-pinned") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .assistantPressScale(pinnedHeaderInteraction, pressedScale = 0.97f)
                            .clip(RoundedCornerShape(12.dp))
                            .assistantPressTint(pinnedHeaderInteraction, palette.pillBg)
                            .clickable(
                                interactionSource = pinnedHeaderInteraction,
                                indication = null
                            ) { pinnedExpanded = !pinnedExpanded }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Fissate",
                            style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.inkMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Box(modifier = Modifier.graphicsLayer { rotationZ = pinnedChevronRotation }) {
                            AssistantChevronGlyph(color = palette.inkMuted, pointUp = false)
                        }
                    }
                }
                item(key = "pinned-section") {
                    AnimatedVisibility(
                        visible = pinnedExpanded,
                        enter = if (AppTheme.reduceMotion) fadeIn(ailaFadeSpec(AilaDuration.Quick))
                            else expandVertically(ailaExpressiveBounceSpring(damping = 0.84f, stiffness = 420f)) +
                                fadeIn(ailaFadeSpec(AilaDuration.Quick)),
                        exit = if (AppTheme.reduceMotion) fadeOut(ailaFadeSpec(AilaDuration.Quick))
                            else shrinkVertically(ailaMoveSpec(AilaDuration.Quick)) +
                                fadeOut(ailaFadeSpec(AilaDuration.Quick))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            pinned.forEach { conv ->
                                androidx.compose.runtime.key("pin-${conv.id}") {
                                    AssistantDrawerConversationRow(
                                        conversation = conv,
                                        active = conv.id == activeConversationId,
                                        showLeadingPin = true,
                                        palette = palette,
                                        onClick = { onSelectConversation(conv) },
                                        onTogglePin = { onTogglePin(conv.id) }
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "spacer-pinned") { Spacer(Modifier.height(10.dp)) }
            }

            item(key = "header-recents") {
                Text(
                    text = "Tutte",
                    style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.inkMuted,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            if (recents.isEmpty() && pinned.isEmpty()) {
                item(key = "empty-recents") {
                    Text(
                        text = "Nessuna conversazione salvata",
                        style = TextStyle(fontSize = 14.sp),
                        color = palette.inkFaint,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                    )
                }
            } else {
                items(visibleRecents, key = { "rec-${it.id}" }) { conv ->
                    AssistantDrawerConversationRow(
                        conversation = conv,
                        active = conv.id == activeConversationId,
                        showLeadingPin = false,
                        palette = palette,
                        modifier = Modifier.animateItem(),
                        onClick = { onSelectConversation(conv) },
                        onTogglePin = { onTogglePin(conv.id) }
                    )
                }
                if (!showAllRecents && recents.size > 12) {
                    item(key = "show-more") {
                        Text(
                            text = "Mostra altre",
                            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .assistantPressScale(showMoreInteraction, pressedScale = 0.97f)
                                .clip(RoundedCornerShape(14.dp))
                                .assistantPressTint(showMoreInteraction, palette.pillBg)
                                .clickable(
                                    interactionSource = showMoreInteraction,
                                    indication = null
                                ) { showAllRecents = true }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }

        // Footer sidebar: iniziali del nome dell'utente in basso a sinistra + nome/modello + ingranaggio AI a destra
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.hairline))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 12.dp)
                .assistantPressScale(settingsInteraction, pressedScale = 0.97f)
                .clip(RoundedCornerShape(16.dp))
                .assistantPressTint(settingsInteraction, palette.pillBg)
                .clickable(
                    interactionSource = settingsInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenAiSettings
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .semantics { contentDescription = "Impostazioni AI" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = userInitials.ifBlank { "AI" },
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = palette.onAccent,
                    maxLines = 1
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = userDisplayName.ifBlank { "Impostazioni AI" },
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeModelLabel,
                    style = TextStyle(fontSize = 12.sp),
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AssistantSettingsGearGlyph(Modifier.size(20.dp), color = palette.inkMuted)
            }
        }
    }
}

@Composable
private fun AssistantDrawerConversationRow(
    conversation: AssistantConversation,
    active: Boolean,
    showLeadingPin: Boolean,
    palette: AssistantSurfacePalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val lite = AppTheme.liteEffects || AppTheme.reduceMotion
    val targetBg = if (active) palette.activeRowBg else Color.Transparent
    val targetInk = if (active) palette.activeRowInk else palette.ink
    val targetPinInk = if (active) palette.activeRowInk else palette.accent
    val rowInteraction = remember { MutableInteractionSource() }
    val pinInteraction = remember { MutableInteractionSource() }
    val rowBg = if (lite) targetBg else animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(180),
        label = "drawerRowBg"
    ).value
    val rowInk = if (lite) targetInk else animateColorAsState(
        targetValue = targetInk,
        animationSpec = tween(180),
        label = "drawerRowInk"
    ).value
    val pinInk = if (lite) targetPinInk else animateColorAsState(
        targetValue = targetPinInk,
        animationSpec = tween(180),
        label = "drawerPinInk"
    ).value
    val rowPressMod = if (lite) Modifier else Modifier.assistantPressScale(rowInteraction, pressedScale = 0.97f)
    val rowTintMod = if (lite) Modifier else Modifier.assistantPressTint(rowInteraction, palette.pillBg)
    val pinPressMod = if (lite) Modifier else Modifier.assistantPressScale(pinInteraction, pressedScale = 0.84f)
    val pinTintMod = if (lite) Modifier else Modifier.assistantPressTint(pinInteraction, palette.pillBg)
    val pinClipMod = if (lite || AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(CircleShape)
    else Modifier.ailaMorphClip(pinInteraction, pressedPercent = 28)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(rowPressMod)
            .clip(RoundedCornerShape(100.dp))
            .background(rowBg)
            .then(rowTintMod)
            .clickable(
                interactionSource = rowInteraction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showLeadingPin) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .then(pinPressMod)
                    .then(pinClipMod)
                    .then(pinTintMod)
                    .clickable(
                        interactionSource = pinInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onTogglePin
                    )
                    .semantics { contentDescription = "Rimuovi dai fissati" },
                contentAlignment = Alignment.Center
            ) {
                AssistantPinGlyph(
                    Modifier.size(15.dp),
                    color = pinInk,
                    filled = true
                )
            }
        }
        Text(
            text = conversationDisplayTitle(conversation),
            style = TextStyle(
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = rowInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!showLeadingPin) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .then(pinPressMod)
                    .then(pinClipMod)
                    .then(pinTintMod)
                    .clickable(
                        interactionSource = pinInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onTogglePin
                    )
                    .semantics { contentDescription = "Fissa" },
                contentAlignment = Alignment.Center
            ) {
                AssistantPinGlyph(
                    Modifier.size(14.dp),
                    color = palette.inkFaint.copy(alpha = 0.55f),
                    filled = false
                )
            }
        }
    }
}

// =================================================================================================
// Schermata di ricerca dedicata nelle chat
// =================================================================================================

@Composable
internal fun AssistantSearchOverlay(
    palette: AssistantSurfacePalette,
    conversations: List<AssistantConversation>,
    onClose: () -> Unit,
    onSelectConversation: (AssistantConversation) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val trimmed = query.trim()
    val filtered = remember(conversations, trimmed) {
        conversations
            .sortedWith(compareByDescending<AssistantConversation> { it.pinned }.thenByDescending { it.updatedAtMillis })
            .filter { conv ->
                trimmed.isEmpty() ||
                    conversationDisplayTitle(conv).contains(trimmed, ignoreCase = true) ||
                    conv.messages.any { it.text.contains(trimmed, ignoreCase = true) }
            }
    }

    val backInteraction = remember { MutableInteractionSource() }
    val clearInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvasBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .assistantPressScale(backInteraction, pressedScale = 0.88f)
                    .then(
                        if (AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(CircleShape)
                        else Modifier.ailaMorphClip(backInteraction, pressedPercent = 28)
                    )
                    .background(palette.elevatedBg)
                    .border(1.dp, palette.hairline, CircleShape)
                    .assistantPressTint(backInteraction, palette.pillBg)
                    .clickable(
                        interactionSource = backInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClose
                    )
                    .semantics { contentDescription = "Chiudi ricerca chat" },
                contentAlignment = Alignment.Center
            ) {
                AssistantArrowLeftGlyph(color = palette.ink)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(palette.elevatedBg)
                    .border(1.dp, palette.composerBorder, RoundedCornerShape(100.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppIcons.Search(Modifier.size(19.dp), color = palette.inkMuted)
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Cerca nelle chat",
                            style = TextStyle(fontSize = 15.5.sp),
                            color = palette.inkFaint
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 15.5.sp,
                            color = palette.ink,
                            fontFamily = FontFamily.Default
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .semantics { contentDescription = "Campo ricerca chat" }
                    )
                }
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = if (AppTheme.reduceMotion) fadeIn(ailaFadeSpec(AilaDuration.Quick))
                        else scaleIn(ailaExpressiveBounceSpring(damping = 0.62f, stiffness = 500f)) + fadeIn(ailaFadeSpec(AilaDuration.Quick)),
                    exit = if (AppTheme.reduceMotion) fadeOut(ailaFadeSpec(AilaDuration.Quick))
                        else scaleOut(ailaMoveSpec(AilaDuration.Quick)) + fadeOut(ailaFadeSpec(AilaDuration.Quick))
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .assistantPressScale(clearInteraction, pressedScale = 0.86f)
                            .then(
                                if (AppTheme.isGlass || AppTheme.isNothing) Modifier.clip(CircleShape)
                                else Modifier.ailaMorphClip(clearInteraction, pressedPercent = 28)
                            )
                            .assistantPressTint(clearInteraction, palette.pillBg)
                            .clickable(
                                interactionSource = clearInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = { query = "" }
                            )
                            .semantics { contentDescription = "Svuota ricerca" },
                        contentAlignment = Alignment.Center
                    ) {
                        AppIcons.Close(Modifier.size(17.dp), color = palette.inkMuted)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = if (trimmed.isEmpty()) "Nessuna chat salvata" else "Nessun risultato per \"$trimmed\"",
                    style = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.Medium),
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.id }) { conv ->
                    val rowInteraction = remember { MutableInteractionSource() }
                    val title = remember(conv) { conversationDisplayTitle(conv) }
                    val matchingSnippet = remember(conv, trimmed) {
                        if (trimmed.isEmpty() || title.contains(trimmed, ignoreCase = true)) null
                        else conv.messages.firstOrNull { it.text.contains(trimmed, ignoreCase = true) }
                            ?.text?.replace(WHITESPACE_REGEX, " ")?.trim()?.take(88)
                    }
                    val highlightedTitle = remember(title, trimmed, palette.ink) {
                        highlightSearchMatch(title, trimmed, palette.ink)
                    }
                    val highlightedSnippet = remember(matchingSnippet, trimmed, palette.inkMuted) {
                        matchingSnippet?.let { highlightSearchMatch(it, trimmed, palette.inkMuted) }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (AppTheme.liteEffects || AppTheme.reduceMotion) Modifier else Modifier.animateItem())
                            .then(if (AppTheme.liteEffects || AppTheme.reduceMotion) Modifier else Modifier.assistantPressScale(rowInteraction, pressedScale = 0.97f))
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.elevatedBg)
                            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                            .then(if (AppTheme.liteEffects || AppTheme.reduceMotion) Modifier else Modifier.assistantPressTint(rowInteraction, palette.pillBg))
                            .clickable(
                                interactionSource = rowInteraction,
                                indication = null
                            ) { onSelectConversation(conv) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = highlightedTitle,
                                style = TextStyle(fontSize = 15.5.sp, lineHeight = 21.sp),
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (highlightedSnippet != null) {
                                Text(
                                    text = highlightedSnippet,
                                    style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
                                    color = palette.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (conv.pinned) {
                                AssistantPinGlyph(Modifier.size(14.dp), color = palette.accent, filled = true)
                            }
                            Text(
                                text = remember(conv.updatedAtMillis) { assistantCompactTimeLabel(conv.updatedAtMillis) },
                                style = TextStyle(fontSize = 13.sp),
                                color = palette.inkFaint
                            )
                        }
                    }
                }
            }
        }
    }
}

private val WHITESPACE_REGEX = Regex("\\s+")

internal fun highlightSearchMatch(text: String, query: String, baseColor: Color): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    val lowerText = text.lowercase()
    val lowerQuery = query.lowercase()
    return buildAnnotatedString {
        var cursor = 0
        while (cursor < text.length) {
            val match = lowerText.indexOf(lowerQuery, cursor)
            if (match < 0) {
                append(text.substring(cursor))
                break
            }
            if (match > cursor) append(text.substring(cursor, match))
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor)) {
                append(text.substring(match, match + query.length))
            }
            cursor = match + query.length
        }
    }
}

// =================================================================================================
// Composer pulito stile Gemini mobile (1 pillola ampia: + | Chiedi ad AILA | Mic | Invia 48dp)
// =================================================================================================

@Composable
internal fun AssistantComposer(
    palette: AssistantSurfacePalette,
    draft: String,
    onDraftChange: (String) -> Unit,
    isThinking: Boolean,
    isIncognito: Boolean,
    hasMessages: Boolean,
    rotatingPlaceholders: List<String>,
    attachedFiles: List<AssistantAttachedFile>,
    onRemoveAttachedFile: (String) -> Unit,
    onOpenAttachedFile: (AssistantAttachedFile) -> Unit,
    attachmentError: String?,
    onOpenAttachments: (() -> Unit)?,
    onStartVoice: (() -> Unit)?,
    onSend: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val hasDraft = draft.isNotBlank() || attachedFiles.isNotEmpty()
    val canSend = hasDraft && !isThinking
    val placeholderText = if (isIncognito) "Chiedi in incognito" else "Chiedi ad AILA"
    var placeholderIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(hasMessages, draft.isEmpty(), AppTheme.reduceMotion, AppTheme.liteEffects) {
        if (hasMessages || draft.isNotEmpty() || AppTheme.reduceMotion || AppTheme.liteEffects || rotatingPlaceholders.isEmpty()) {
            placeholderIndex = -1
            return@LaunchedEffect
        }
        while (true) {
            delay(3600)
            placeholderIndex = (placeholderIndex + 1) % rotatingPlaceholders.size
        }
    }

    val sendInteraction = remember { MutableInteractionSource() }
    val sendShape = ailaMorphShape(sendInteraction)
    val sendBg by animateColorAsState(
        targetValue = if (canSend) palette.accent else palette.pillBg,
        animationSpec = tween(if (AppTheme.reduceMotion) 60 else 160),
        label = "assistantSendBg"
    )
    val sendFg by animateColorAsState(
        targetValue = if (canSend) palette.onAccent else palette.inkFaint,
        animationSpec = tween(if (AppTheme.reduceMotion) 60 else 160),
        label = "assistantSendFg"
    )
    val sendScale by animateFloatAsState(
        targetValue = if (canSend) 1f else 0.90f,
        animationSpec = ailaExpressiveBounceSpring(damping = 0.56f, stiffness = 500f),
        label = "assistantSendScale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp)
            .padding(top = 6.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (attachedFiles.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                attachedFiles.forEach { file ->
                    val isAudio = file.service.equals("AUDIO", ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .widthIn(min = 180.dp, max = 256.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.elevatedBg)
                            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                            .clickable { onOpenAttachedFile(file) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isAudio) {
                            AssistantMicGlyph(Modifier.size(18.dp), color = palette.accent)
                        } else {
                            AppIcons.Document(Modifier.size(18.dp), color = palette.accent)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAudio) "Messaggio vocale" else file.name,
                                style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isAudio) "Vocale pronto per l'invio" else "Pronto per l'invio",
                                style = TextStyle(fontSize = 11.5.sp),
                                color = palette.inkFaint
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !isThinking) { onRemoveAttachedFile(file.localId) }
                                .semantics { contentDescription = "Rimuovi allegato ${file.name}" },
                            contentAlignment = Alignment.Center
                        ) {
                            AppIcons.Close(Modifier.size(15.dp), color = palette.inkMuted)
                        }
                    }
                }
            }
        }

        attachmentError?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = palette.dangerInk,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        val shape = RoundedCornerShape(30.dp)
        val borderBrush = if (focused && !AppTheme.isNothing) {
            Brush.linearGradient(listOf(AilaAssistantViolet, AilaAssistantBlue, AilaAssistantTeal))
        } else {
            SolidColor(palette.composerBorder)
        }

        // Pillola unica elegante stile Gemini mobile (1 BasicTextField fisso, tasti grandi 48dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (AppTheme.liteEffects) Modifier
                    else Modifier.shadow(
                        elevation = if (AppTheme.isDarkMode || AppTheme.isNothing) 8.dp else 4.dp,
                        shape = shape,
                        ambientColor = palette.accent.copy(alpha = 0.22f),
                        spotColor = palette.accent.copy(alpha = 0.22f)
                    )
                )
                .clip(shape)
                .background(palette.composerBg)
                .border(if (focused) 1.5.dp else 1.dp, borderBrush, shape)
                .then(
                    if (AppTheme.liteEffects || AppTheme.reduceMotion) Modifier
                    else Modifier.animateContentSize(ailaSpatialSpring())
                )
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onOpenAttachments != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenAttachments)
                        .semantics { contentDescription = "Menu allegati" },
                    contentAlignment = Alignment.Center
                ) {
                    AppIcons.Plus(Modifier.size(23.dp), color = palette.ink)
                }
            } else {
                Spacer(Modifier.width(10.dp))
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (draft.isEmpty()) {
                    Crossfade(
                        targetState = placeholderIndex,
                        animationSpec = ailaFadeSpec(AilaDuration.Slow),
                        label = "assistantPlaceholder"
                    ) { idx ->
                        Text(
                            text = if (idx < 0 || rotatingPlaceholders.isEmpty()) placeholderText
                            else rotatingPlaceholders[idx],
                            style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
                            color = palette.inkFaint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    maxLines = 5,
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        color = palette.ink,
                        fontFamily = FontFamily.Default
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                )
            }

            if (onStartVoice != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isThinking, role = Role.Button, onClick = onStartVoice)
                        .semantics { contentDescription = "Registra vocale" },
                    contentAlignment = Alignment.Center
                ) {
                    AssistantMicGlyph(Modifier.size(22.dp), color = palette.inkMuted)
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        scaleX = sendScale
                        scaleY = sendScale
                    }
                    .clip(sendShape)
                    .background(sendBg)
                    .clickable(
                        interactionSource = sendInteraction,
                        indication = null,
                        enabled = canSend,
                        role = Role.Button,
                        onClick = onSend
                    )
                    .semantics { contentDescription = "Invia" },
                contentAlignment = Alignment.Center
            ) {
                AppIcons.ArrowUp(Modifier.size(21.dp), color = sendFg)
            }
        }
    }
}

// =================================================================================================
// Toast fluttuante "Risposta pronta"
// =================================================================================================

@Composable
internal fun AssistantFinishedToast(
    conversation: AssistantConversation?,
    palette: AssistantSurfacePalette,
    onOpen: (AssistantConversation) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(conversation?.id) {
        if (conversation != null) {
            delay(5000)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = conversation != null,
        enter = fadeIn(ailaFadeSpec(AilaDuration.Quick)) + slideInVertically(ailaSpatialSpring()) { it / 2 },
        exit = fadeOut(ailaFadeSpec(AilaDuration.Quick)) + slideOutVertically(ailaSpatialSpring()) { it / 2 },
        modifier = modifier
    ) {
        conversation?.let { conv ->
            Column(
                modifier = Modifier
                    .widthIn(min = 190.dp, max = 270.dp)
                    .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = palette.accent.copy(alpha = 0.2f))
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.elevatedBg)
                    .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .clickable(role = Role.Button) {
                        onOpen(conv)
                        onDismiss()
                    }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    AilaLogoTile(size = 17.dp)
                    Text(
                        text = conversationDisplayTitle(conv),
                        style = TextStyle(fontSize = 12.sp),
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Risposta pronta",
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.ink
                )
            }
        }
    }
}

internal fun conversationDisplayTitle(conversation: AssistantConversation): String =
    conversation.messages.firstOrNull { it.author == AssistantAuthor.USER }?.text
        ?.takeIf { it.startsWith("Prepara gli eventi da inserire nel calendario:") }
        ?.removePrefix("Prepara gli eventi da inserire nel calendario:")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: conversation.title

internal fun assistantCompactTimeLabel(atMillis: Long): String {
    val diffMillis = (circolareplus.platform.currentTimeMillis() - atMillis).coerceAtLeast(0L)
    val minutes = diffMillis / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1 -> "ora"
        minutes < 60 -> "${minutes}m"
        hours < 24 -> "${hours}h"
        else -> "${days}g"
    }
}
