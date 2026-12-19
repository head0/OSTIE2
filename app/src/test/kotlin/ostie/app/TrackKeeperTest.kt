package ostie.app

import ostie.core.AuthorId
import ostie.core.HybridClock
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.Session
import ostie.core.grid.LatLon
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** B2: a track goes on when Android kills the process while it is recorded with the screen off. */
class TrackKeeperTest {
    private val hugo = AuthorId("hugo")
    private val dir: File = Files.createTempDirectory("keeper").toFile()
    private var t = 1_000L
    private val clock = HybridClock(hugo) { t++ }

    // A new keeper reads the files again, as the process Android starts again after killing the old one.
    private fun keeper() =
        TrackKeeper(File(dir, "sessions").apply { mkdirs() }, File(dir, "recording"), hugo, clock) {
            Session.create("Ernz valley", hugo, clock)
        }

    // About 11 m north at each step, in whole micro-degrees as the session file keeps them.
    private fun step(i: Int) = LatLon((49_800_000 + i * 100) / 1e6, 6.30)

    private fun tracks(keeper: TrackKeeper) =
        keeper.session
            .state()
            .objects.values
            .filter { it.kind == Kinds.TRACK }

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun B2_aKilledProcessGoesOnWithTheSameTrackAndKeepsWhatWasWritten() {
        val first = keeper()
        first.start("Track 1", step(0))
        (1..24).forEach { first.track.record(step(it)) } // 0 to 19 written as one chunk, 20 to 24 not yet
        val id = first.track.id

        val second = keeper() // killed without a word: no flush, no stop
        assertTrue(second.track.recording)
        assertEquals(id, second.track.id)
        (30..33).forEach { second.track.record(step(it)) }
        second.stop()

        val third = keeper()
        assertFalse(third.track.recording)
        val track = tracks(third).single() // no second track
        assertEquals(id, track.id)
        assertEquals((0..19).map(::step) + (30..33).map(::step), LinePath.decode(track.fields))
    }

    @Test
    fun B2_aStoppedTrackIsNotPickedUpAgain() {
        val first = keeper()
        first.start("Track 1", step(0))
        first.track.record(step(1))
        first.stop()

        val second = keeper()
        assertFalse(second.track.recording)
        assertEquals(listOf(step(0), step(1)), LinePath.decode(tracks(second).single().fields))
    }

    @Test
    fun B2_aTrackNoLongerInTheSessionIsForgotten() {
        keeper().run {
            start("Track 1", step(0))
            save().get() // the file is written off the main thread: wait for it before removing it
        }
        File(dir, "sessions").listFiles()!!.forEach { it.delete() } // e.g. a session file removed by hand

        val second = keeper()
        assertFalse(second.track.recording)
        assertFalse(File(dir, "recording").exists())
    }

    @Test
    fun B2_withoutThePositionNoServiceStartsAndTheTrackWaits() {
        val first = keeper()
        assertEquals(TrackKeeper.OffScreen.NOTHING, first.offScreen(position = true))
        first.start("Track 1", step(0))
        assertEquals(TrackKeeper.OffScreen.SERVICE, first.offScreen(position = true))

        // The position taken away in the settings: Android ends the app, which comes back without it.
        val second = keeper()
        assertEquals(TrackKeeper.OffScreen.NO_POSITION, second.offScreen(position = false))
        assertEquals(first.track.id, second.track.id, "the same track, waiting")

        second.stop() // Stop still works
        assertEquals(TrackKeeper.OffScreen.NOTHING, second.offScreen(position = false))
        assertFalse(keeper().track.recording)
        assertEquals(1, tracks(keeper()).size)
    }

    @Test
    fun B2_theWordsOfTheBackgroundTrackExistInBothLanguages() {
        listOf(
            R.string.track_no_position,
            R.string.track_location_why,
            R.string.track_notification_why,
            R.string.track_no_notification,
            R.string.track_screen_on_only,
            R.string.track_channel,
            R.string.track_notification_title,
            R.string.track_notification_text,
        ).forEach { id ->
            assertNotNull(textOf(id), "English $id")
            assertNotNull(textOf(id, "values-fr"), "French $id")
        }
    }
}
