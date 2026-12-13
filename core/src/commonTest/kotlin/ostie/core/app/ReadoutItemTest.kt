package ostie.core.app

import kotlin.test.Test
import kotlin.test.assertEquals

class ReadoutItemTest {
    @Test
    fun onlyWhatWasAlwaysThereIsShownUntilChosen() {
        assertEquals(
            listOf(ReadoutItem.ALTITUDE, ReadoutItem.FROM_ME),
            ReadoutItem.entries.filter { it.shown(null) },
        )
        assertEquals(true, ReadoutItem.SLOPE.shown(true))
        assertEquals(false, ReadoutItem.ALTITUDE.shown(false))
    }
}
