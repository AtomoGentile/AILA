package circolareplus.design

import circolareplus.util.CivilDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChristmasThemeTest {
    @AfterTest
    fun tearDown() {
        AppTheme.uiStyle = UiStyle.AUTO
        AppTheme.christmasSeasonOverride = null
        AppTheme.isDarkMode = false
    }

    @Test
    fun christmasSeasonMatchesDecemberThroughEpiphany() {
        assertFalse(isChristmasSeason(CivilDate(2026, 11, 30)))
        assertTrue(isChristmasSeason(CivilDate(2026, 12, 1)))
        assertTrue(isChristmasSeason(CivilDate(2026, 12, 22)))
        assertTrue(isChristmasSeason(CivilDate(2026, 12, 25)))
        assertTrue(isChristmasSeason(CivilDate(2027, 1, 6)))
        assertFalse(isChristmasSeason(CivilDate(2027, 1, 7)))
        assertFalse(isChristmasSeason(CivilDate(2026, 6, 15)))
    }

    @Test
    fun activatesOnlyWhenUiStyleIsAutoAndSeasonIsActive() {
        AppTheme.christmasSeasonOverride = true

        AppTheme.uiStyle = UiStyle.AUTO
        assertTrue(AppTheme.isChristmas)
        assertEquals(ChristmasPalette.RedLight, AppTheme.PrimaryBlue)

        AppTheme.uiStyle = UiStyle.EXPRESSIVE
        assertFalse(AppTheme.isChristmas)

        AppTheme.uiStyle = UiStyle.GLASS
        assertFalse(AppTheme.isChristmas)

        AppTheme.uiStyle = UiStyle.NOTHING
        assertFalse(AppTheme.isChristmas)

        AppTheme.uiStyle = UiStyle.AUTO
        AppTheme.christmasSeasonOverride = false
        assertFalse(AppTheme.isChristmas)
    }
}
