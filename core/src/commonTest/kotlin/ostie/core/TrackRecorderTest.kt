package ostie.core

import ostie.core.app.length
import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F-02: a track recorded in chunks of the session, the same way on both phones. */
class TrackRecorderTest {
    private val hugo = AuthorId("hugo")
    private val session =
        run {
            var t = 1_000L
            Session.create("Ernz valley", hugo, HybridClock(hugo) { t++ })
        }
    private var saves = 0
    private var changes = 0
    private val recorder = TrackRecorder({ session }, { saves++ }, { changes++ })

    // About 11 m north at each step, in whole micro-degrees as the session file keeps them.
    private fun step(i: Int) = LatLon((49_800_000 + i * 100) / 1e6, 6.30)

    private fun points(): List<LatLon> =
        LinePath.decode(
            session
                .state()
                .objects
                .getValue(recorder.id!!)
                .fields,
        )

    @Test
    fun F02_startingATrackSavesItAtOnce() {
        recorder.start("Track 1", step(0))
        assertTrue(recorder.recording)
        assertEquals(1, saves)
        assertEquals(Kinds.TRACK, session.state().objects[recorder.id]?.kind)
        assertEquals(
            "Track 1",
            session
                .state()
                .objects[recorder.id]
                ?.fields
                ?.get(Fields.NAME),
        )
    }

    @Test
    fun F02_standingStillAddsNothing() {
        recorder.start("Track 1", step(0))
        recorder.record(LatLon(49.80003, 6.30)) // about 3 m away
        recorder.record(step(1))
        recorder.stop()
        assertEquals(
            listOf(step(0), step(1)),
            LinePath.decode(
                session
                    .state()
                    .objects.values
                    .single()
                    .fields,
            ),
        )
    }

    @Test
    fun U4_theTrackBeingRecordedIsDrawnApartFromTheSavedOnes() {
        recorder.start("Track 1", null)
        repeat(3) { recorder.record(step(it)) }
        val id = recorder.id!!
        assertEquals(3, recorder.recordingLine()?.size)
        assertTrue(recorder.lines(setOf(id)).isEmpty(), "the saved ones leave it out")
        recorder.stop()
        assertEquals(null, recorder.recordingLine(), "once stopped it is a saved track")
        assertEquals(1, recorder.lines().size)
    }

    @Test
    fun F02_pointsAreSavedEveryTwentyAndAtTheStop() {
        recorder.start("Track 1", null)
        repeat(20) { recorder.record(step(it)) }
        assertEquals(2, saves, "the start, then the first chunk")
        assertEquals(20, points().size)
        recorder.record(step(20))
        assertEquals(20, points().size, "the next point waits for its chunk")
        assertEquals(21, recorder.lines().single().size, "but it is drawn already")
        val id = recorder.id
        recorder.stop()
        assertFalse(recorder.recording)
        assertNull(recorder.id)
        assertEquals(
            21,
            LinePath
                .decode(
                    session
                        .state()
                        .objects
                        .getValue(id!!)
                        .fields,
                ).size,
        )
        assertEquals(3, saves)
        assertEquals(
            20 * 11.1,
            length(
                LinePath.decode(
                    session
                        .state()
                        .objects
                        .getValue(id)
                        .fields,
                ),
            ),
            1.0,
        )
    }

    @Test
    fun F02_aTrackGoesOnAfterTheScreenWasRebuilt() {
        recorder.start("Track 1", null)
        repeat(20) { recorder.record(step(it)) }
        val id = recorder.id!!
        val again = TrackRecorder({ session }, { saves++ }, { changes++ })
        again.resume(id)
        again.record(step(20))
        again.stop()
        assertEquals(
            (0..20).map(::step),
            LinePath.decode(
                session
                    .state()
                    .objects
                    .getValue(id)
                    .fields,
            ),
        )
    }
}
