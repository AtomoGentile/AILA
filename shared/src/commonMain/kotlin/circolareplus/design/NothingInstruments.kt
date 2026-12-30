package circolareplus.design

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Original seven-dot symbols: shared by launcher shortcuts and navigation. */
enum class NothingSymbol(val rows: List<String>) {
    HOME(listOf("0001000","0011100","0111110","1101011","0100010","0101010","0111110")),
    CALENDAR(listOf("0100010","1111111","1000001","1111111","1010101","1000001","1111111")),
    DOCUMENT(listOf("1111100","1000110","1010101","1000001","1011101","1000001","1111111")),
    CHAT(listOf("0111110","1100011","1010101","1100011","0111110","0011000","0010000")),
    SEAT(listOf("0111110","0100010","0111110","0100010","1111111","1000001","1000001")),
    POLL(listOf("0000010","0000010","0010010","0010010","1010010","1010010","1111111"))
}

@Composable
fun NothingDotIcon(symbol: NothingSymbol, modifier: Modifier, color: Color = AppTheme.TextDark) {
    Spacer(
        modifier.drawWithCache {
            val cell = size.minDimension / 9f
            val origin = Offset((size.width - cell * 6f) / 2f, (size.height - cell * 6f) / 2f)
            val diameter = cell * 0.62f
            val points = buildList {
                symbol.rows.forEachIndexed { y, row ->
                    row.forEachIndexed { x, c ->
                        if (c == '1') add(origin + Offset(x * cell, y * cell))
                    }
                }
            }
            onDrawBehind {
                if (points.isNotEmpty()) {
                    drawPoints(
                        points = points,
                        pointMode = PointMode.Points,
                        color = color,
                        strokeWidth = diameter,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    )
}

/** Instrument dial, expressed in dots instead of another outlined card. */
@Composable
fun NothingDial(
    modifier: Modifier,
    progress: Float = 1f,
    ink: Color = AppTheme.TextDark,
    track: Color = AppTheme.FieldOutline,
    accent: Color = AppTheme.PrimaryBlue
) {
    Spacer(
        modifier.drawWithCache {
            val radius = size.minDimension * 0.46f
            val center = Offset(size.width / 2f, size.height / 2f)
            val majorStroke = size.minDimension * 0.020f
            val minorStroke = size.minDimension * 0.009f
            val activeMajor = ArrayList<Offset>()
            val inactiveMajor = ArrayList<Offset>()
            val activeMinor = ArrayList<Offset>()
            val inactiveMinor = ArrayList<Offset>()
            repeat(60) { i ->
                val a = (i * 6 - 90) * PI.toFloat() / 180f
                val point = center + Offset(cos(a), sin(a)) * radius
                val isActive = i / 60f < progress
                if (i % 5 == 0) {
                    if (isActive) activeMajor.add(point) else inactiveMajor.add(point)
                } else {
                    if (isActive) activeMinor.add(point) else inactiveMinor.add(point)
                }
            }
            val angle = (-90f + 360f * progress) * PI.toFloat() / 180f
            val dir = Offset(cos(angle), sin(angle))
            val needleStart = center + dir * (radius * 0.82f)
            val needleEnd = center + dir * (radius * 1.09f)
            val needleStroke = size.minDimension * 0.022f
            onDrawBehind {
                if (inactiveMinor.isNotEmpty()) drawPoints(inactiveMinor, PointMode.Points, track, minorStroke, StrokeCap.Round)
                if (activeMinor.isNotEmpty()) drawPoints(activeMinor, PointMode.Points, ink, minorStroke, StrokeCap.Round)
                if (inactiveMajor.isNotEmpty()) drawPoints(inactiveMajor, PointMode.Points, track, majorStroke, StrokeCap.Round)
                if (activeMajor.isNotEmpty()) drawPoints(activeMajor, PointMode.Points, ink, majorStroke, StrokeCap.Round)
                drawLine(accent, needleStart, needleEnd, needleStroke, StrokeCap.Round)
            }
        }
    )
}
