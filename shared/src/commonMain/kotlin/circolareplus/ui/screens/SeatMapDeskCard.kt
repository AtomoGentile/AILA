package circolareplus.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import circolareplus.algorithms.DeskAssignment
import circolareplus.design.AppTheme
import circolareplus.design.ailaGlassSurface
import circolareplus.design.ailaDeskLabel
import circolareplus.design.ailaDeskBadge
import circolareplus.domain.model.User

private val DeskShapeDefault = RoundedCornerShape(16.dp)
private val DeskShapeFocused = RoundedCornerShape(26.dp)
private val DeskBadgeShape = RoundedCornerShape(50)

/**
 * Un banco della mappa, in sola lettura: usato dalla mappa pubblicata e dall'anteprima delle
 * proposte, così i due posti in cui si guarda una disposizione si vedono uguali.
 *
 * Ogni posto ha il suo numero (1, 2, 3) e il banco da trio porta anche l'etichetta "TRIO": prima
 * il terzo posto era solo una riga in più con lo stesso aspetto delle altre, e a colpo d'occhio un
 * trio non si distingueva da una coppia.
 *
 * [showThirdSeat] è deciso dalla disposizione intera e non dal singolo banco: in una mappa da
 * trii l'ultimo banco può avere due soli occupanti, ma il posto vuoto va comunque disegnato.
 */
@Composable
fun SeatMapDeskCard(
    desk: DeskAssignment,
    studentsMap: Map<String, User>,
    showThirdSeat: Boolean,
    modifier: Modifier = Modifier,
    focusedStudentId: String? = null,
    showSeatNumbers: Boolean = true,
    canFocus: Boolean = focusedStudentId != null,
    isFocusedDesk: Boolean = focusedStudentId != null && (
        desk.studentAId == focusedStudentId ||
            desk.studentBId == focusedStudentId ||
            (showThirdSeat && desk.studentCId == focusedStudentId)
        ),
    focusedSeatIndex: Int = when {
        focusedStudentId == null -> -1
        desk.studentAId == focusedStudentId -> 0
        desk.studentBId == focusedStudentId -> 1
        showThirdSeat && desk.studentCId == focusedStudentId -> 2
        else -> -1
    }
) {
    if (AppTheme.isNothing) {
        val effectiveFocusedId = focusedStudentId ?: when (focusedSeatIndex) {
            0 -> desk.studentAId
            1 -> desk.studentBId
            2 -> if (showThirdSeat) desk.studentCId else null
            else -> null
        }
        NothingDeskCard(desk, studentsMap, showThirdSeat, effectiveFocusedId, showSeatNumbers, modifier)
        return
    }
    val glass = AppTheme.isGlass
    val animateFocus = canFocus && !AppTheme.liteEffects && !AppTheme.reduceMotion

    // Forme statiche: evita di riallocare RoundedCornerShape a ogni fotogramma durante l'evidenziazione.
    val shape = when {
        glass -> if (AppTheme.SmallElementRadius == 14.dp) DeskShapeDefault else RoundedCornerShape(AppTheme.SmallElementRadius + 2.dp)
        isFocusedDesk -> DeskShapeFocused
        else -> DeskShapeDefault
    }

    // Il banco evidenziato cambia colore in dissolvenza e fa un piccolo "salto" di scala: prima
    // passava al giallo di colpo e, in una griglia piena, era facile non accorgersene.
    // Le animazioni girano solo per il tema attivo e quando il banco può davvero essere evidenziato.
    val targetContainerColor = when {
        glass -> Color.Transparent
        isFocusedDesk -> AppTheme.DeskFocused
        else -> AppTheme.DeskFloor
    }
    val containerColor = if (!glass && animateFocus) {
        animateColorAsState(
            targetValue = targetContainerColor,
            animationSpec = circolareplus.design.ailaColorSpec(),
            label = "deskBg"
        ).value
    } else targetContainerColor

    val targetBorderColor = if (isFocusedDesk) AppTheme.TintAmberInk else AppTheme.FieldOutline
    val borderColor = if (glass && animateFocus) {
        animateColorAsState(
            targetValue = targetBorderColor,
            animationSpec = circolareplus.design.ailaColorSpec(),
            label = "deskBorder"
        ).value
    } else targetBorderColor

    val targetGlassTint = if (isFocusedDesk) AppTheme.TintAmber.copy(alpha = 0.6f) else Color.Transparent
    val glassTint = if (glass && animateFocus) {
        animateColorAsState(
            targetValue = targetGlassTint,
            animationSpec = circolareplus.design.ailaColorSpec(),
            label = "deskGlassTint"
        ).value
    } else targetGlassTint

    val targetScale = if (isFocusedDesk) 1.06f else 1f
    val focusScaleState = if (animateFocus) {
        animateFloatAsState(
            targetValue = targetScale,
            animationSpec = circolareplus.design.ailaBouncySpring(),
            label = "deskScale"
        )
    } else null

    val scaleModifier = when {
        focusScaleState != null -> Modifier.graphicsLayer {
            val s = focusScaleState.value
            scaleX = s
            scaleY = s
        }
        isFocusedDesk -> Modifier.graphicsLayer {
            scaleX = targetScale
            scaleY = targetScale
        }
        else -> Modifier
    }

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = AppTheme.CardElevation),
        modifier = modifier
            .then(scaleModifier)
            .then(
                if (glass) Modifier
                    .ailaGlassSurface(shape, tint = glassTint)
                    .then(if (isFocusedDesk) Modifier.border(2.dp, borderColor, shape) else Modifier)
                else Modifier
            )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = AppTheme.Space8, vertical = AppTheme.Space8)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "F${desk.row + 1}C${desk.column + 1}",
                    style = MaterialTheme.typography.ailaDeskLabel,
                    color = AppTheme.TextMuted
                )
                if (showThirdSeat) {
                    Text(
                        text = "TRIO",
                        style = MaterialTheme.typography.ailaDeskBadge,
                        color = AppTheme.TintBlueInk,
                        modifier = Modifier
                            .clip(DeskBadgeShape)
                            .background(AppTheme.TintBlue)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }

            val seatCount = if (showThirdSeat) 3 else 2
            for (index in 0 until seatCount) {
                val studentId = when (index) {
                    0 -> desk.studentAId
                    1 -> desk.studentBId
                    else -> desk.studentCId
                }
                if (index > 0) {
                    // Material: spazio invece delle righe divisorie.
                    if (glass) HorizontalDivider(
                        modifier = Modifier.padding(vertical = 3.dp),
                        color = AppTheme.Hairline
                    ) else Spacer(modifier = Modifier.height(5.dp))
                }
                val student = studentId?.let { studentsMap[it] }
                SeatRow(
                    number = index + 1,
                    name = student?.firstName,
                    surname = student?.lastName,
                    isFocused = index == focusedSeatIndex,
                    showNumber = showSeatNumbers
                )
            }
        }
    }
}

@Composable
private fun SeatRow(number: Int, name: String?, isFocused: Boolean, showNumber: Boolean = true, surname: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Almeno 15dp e non fisso: col testo di sistema ingrandito il numero usciva dal cerchio.
        // Material: numero del posto in un cerchio primario pieno (vuoto = solo contorno).
        val expressive = !AppTheme.isGlass
        if (showNumber) Box(
            modifier = Modifier
                .sizeIn(minWidth = if (expressive) 17.dp else 15.dp, minHeight = if (expressive) 17.dp else 15.dp)
                .clip(CircleShape)
                .then(
                    when {
                        expressive && name != null -> Modifier.background(AppTheme.PrimaryBlue)
                        expressive -> Modifier.border(1.dp, AppTheme.TextFaint, CircleShape)
                        else -> Modifier.background(if (name == null) AppTheme.TintSlate else AppTheme.TintBlue)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number.toString(),
                modifier = Modifier.padding(horizontal = 3.dp),
                // Prima 8sp in Glass e 9 in Material: ora 9 in entrambi, il cerchio cresce col testo.
                style = MaterialTheme.typography.ailaDeskBadge,
                color = when {
                    expressive && name != null -> Color.White
                    name == null -> AppTheme.TextFaint
                    else -> AppTheme.TintBlueInk
                }
            )
        }
        if (showNumber) Spacer(modifier = Modifier.width(5.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name ?: "Vuoto",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Normal,
                color = if (name == null) AppTheme.TextFaint else AppTheme.TextDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!surname.isNullOrBlank()) Text(
                text = surname,
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
