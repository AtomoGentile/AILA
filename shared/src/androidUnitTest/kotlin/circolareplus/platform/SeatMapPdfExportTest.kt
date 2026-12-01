package circolareplus.platform

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import circolareplus.algorithms.DeskAssignment
import circolareplus.domain.model.User
import java.io.File
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SeatMapPdfExportTest {
    @Test fun printedPageKeepsDateClearOfTitleDescenders() {
        val students = (1..12).associate { id ->
            "$id" to User("$id", "Studente $id", "Esempio", "student$id")
        }
        val desks = (0 until 6).map { index ->
            DeskAssignment(index / 3, index % 3, "${index * 2 + 1}", "${index * 2 + 2}")
        }
        val bitmap = Bitmap.createBitmap(1684, 1190, Bitmap.Config.ARGB_8888)
        var titleBottom: Float? = null
        var subtitleTop: Float? = null
        val canvas = object : Canvas(bitmap) {
            override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                val bounds = Rect()
                paint.getTextBounds(text, 0, text.length, bounds)
                if (text == "Mappa Posti") titleBottom = y + bounds.bottom
                if (text.startsWith("Generata il")) subtitleTop = y + bounds.top
                super.drawText(text, x, y, paint)
            }
        }
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.scale(2f, 2f)
        // Exactly the drawing commands used on PdfDocument.Page.canvas in production.
        drawSeatMapPage(canvas, desks, students)
        val directory = File(System.getProperty("aila.ui.screenshots") ?: "build/ui-screenshots").apply { mkdirs() }
        File(directory, "seat-map-print-preview.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
        assertTrue((subtitleTop ?: error("Missing date")) - (titleBottom ?: error("Missing title")) >= 6f,
            "The printed date must have clear space below the title")
    }

    @Test fun teacherPerspectiveFlipsGrid180AndPlacesBoardAtBottom() {
        val students = (1..12).associate { id ->
            "$id" to User("$id", "Studente $id", "Esempio", "student$id")
        }
        val desks = (0 until 6).map { index ->
            DeskAssignment(index / 3, index % 3, "${index * 2 + 1}", "${index * 2 + 2}")
        }
        val bitmap = Bitmap.createBitmap(1684, 1190, Bitmap.Config.ARGB_8888)
        val positions = mutableMapOf<String, Pair<Float, Float>>()
        val canvas = object : Canvas(bitmap) {
            override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                positions[text] = x to y
                super.drawText(text, x, y, paint)
            }
        }
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.scale(2f, 2f)
        drawSeatMapPage(canvas, desks, students, SeatMapPerspective.TEACHER)
        bitmap.recycle()

        val board = positions["LAVAGNA & CATTEDRA"] ?: error("Missing board banner")
        val f1c1 = positions["F1 · C1"] ?: error("Missing F1 · C1")
        val f2c3 = positions["F2 · C3"] ?: error("Missing F2 · C3")

        // Teacher view: F2 · C3 (back-right from student POV) is top-left; F1 · C1 (front-left) is bottom-right.
        assertTrue(f2c3.first < f1c1.first, "F2 · C3 must be left of F1 · C1 from teacher POV")
        assertTrue(f2c3.second < f1c1.second, "F2 · C3 must be above F1 · C1 from teacher POV")
        // Board & cattedra must sit below all desks.
        assertTrue(board.second > f1c1.second, "Board banner must appear below front-row desks in teacher POV")
        assertTrue(positions.containsKey("VISTA PROF"), "Header must clearly label VISTA PROF")
    }
}
