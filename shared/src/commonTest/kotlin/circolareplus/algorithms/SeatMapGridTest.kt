package circolareplus.algorithms

import circolareplus.ui.screens.deskGridCells
import circolareplus.ui.screens.deskIndexUnderPointer
import circolareplus.ui.screens.DeskBounds
import circolareplus.platform.SeatMapPerspective
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SeatMapGridTest {
    @Test
    fun dropTargetsUseOnlyVisibleBoundsAndIgnoreReleasesOutsideTheMap() {
        val layout = listOf(DeskAssignment(0, 0, "a", "b"), DeskAssignment(0, 1, "c", "d"))
        val cells = deskGridCells(layout).second
        val bounds = mapOf(0 to DeskBounds(Offset(10f, 100f), IntSize(80, 100)),
            1 to DeskBounds(Offset(110f, 100f), IntSize(80, 100)))
        assertEquals(1, deskIndexUnderPointer(Offset(150f, 140f), bounds, listOf(1), cells, 0f))
        assertNull(deskIndexUnderPointer(Offset(30f, 140f), bounds, listOf(1), cells, 0f))
        assertNull(deskIndexUnderPointer(Offset(400f, 400f), bounds, listOf(0, 1), cells, 12f))
        // Una cella parzialmente tagliata non è un bersaglio sopra il bordo del viewport.
        assertNull(deskIndexUnderPointer(Offset(30f, 110f), bounds, listOf(0, 1), cells, 12f,
            DeskBounds(Offset(0f, 140f), IntSize(200, 200))))
    }

    @Test
    fun keepsMiddleHoleAndRightDeskAtTheirPhysicalColumns() {
        val layout = listOf(DeskAssignment(0, 0, "a", "b"), DeskAssignment(0, 1, "c", "d"),
            DeskAssignment(0, 2, "e", "f"), DeskAssignment(3, 0, "g", "h"), DeskAssignment(3, 2, "i", "j"))
        val (columns, cells) = deskGridCells(layout)
        assertEquals(3, columns)
        assertEquals(12, cells.size)
        assertNull(cells[10])
        assertEquals(2, cells[11]?.value?.column)
        assertEquals("i", cells[11]?.value?.studentAId)
    }

    @Test
    fun resizeKeepsChosenHoleAndMixedDesks() {
        val slots = listOf(SeatMapOptimizer.DeskSlot(0, 0, 2), SeatMapOptimizer.DeskSlot(0, 1, 0),
            SeatMapOptimizer.DeskSlot(0, 2, 3))
        val grown = SeatMapOptimizer.resizeDeskSlots(slots, 2, 4, 2)
        assertEquals(0, grown.first { it.row == 0 && it.column == 1 }.seats)
        assertEquals(3, grown.first { it.row == 0 && it.column == 2 }.seats)
        assertEquals(0, grown.first { it.row == 0 && it.column == 3 }.seats)
        assertEquals(4, grown.count { it.row == 1 })
    }

    @Test
    fun teacherPerspectiveRotates180PreservingHolesAndOriginalIndices() {
        // 2x3 layout with a missing desk at (1, 2)
        val layout = listOf(
            DeskAssignment(0, 0, "a", "b"),
            DeskAssignment(0, 1, "c", "d"),
            DeskAssignment(0, 2, "e", "f"),
            DeskAssignment(1, 0, "g", "h"),
            DeskAssignment(1, 1, "i", "j")
        )
        val (columns, cells) = deskGridCells(layout, SeatMapPerspective.TEACHER)
        assertEquals(3, columns)
        assertEquals(6, cells.size)
        // Student back-right hole (1, 2) becomes top-left (index 0) from teacher POV
        assertNull(cells[0])
        assertEquals(1 to 1, cells[1]?.value?.let { it.row to it.column })
        assertEquals(4, cells[1]?.index)
        assertEquals(1 to 0, cells[2]?.value?.let { it.row to it.column })
        assertEquals(3, cells[2]?.index)
        // Student front row (row 0) moves to bottom row, columns reversed: C3, C2, C1
        assertEquals(0 to 2, cells[3]?.value?.let { it.row to it.column })
        assertEquals(2, cells[3]?.index)
        assertEquals(0 to 1, cells[4]?.value?.let { it.row to it.column })
        assertEquals(1, cells[4]?.index)
        assertEquals(0 to 0, cells[5]?.value?.let { it.row to it.column })
        assertEquals(0, cells[5]?.index)
    }
}
