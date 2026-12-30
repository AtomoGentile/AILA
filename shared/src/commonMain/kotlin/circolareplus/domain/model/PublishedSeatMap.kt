package circolareplus.domain.model

import androidx.compose.runtime.Immutable
import circolareplus.algorithms.DeskAssignment

/** Una disposizione registrata dal server esclusivamente al momento della pubblicazione. */
@Immutable
data class PublishedSeatMap(
    val id: String,
    val mapIndex: Int,
    val publishedAt: String,
    val assignments: List<DeskAssignment>
)
