package ostie.app

import ostie.core.AuthorId
import ostie.core.HybridClock
import ostie.core.ObjectId
import ostie.core.Session
import ostie.core.TrackRecorder
import ostie.core.grid.LatLon
import java.io.File
import java.util.concurrent.Future

/**
 * The session, its file and the track recorder, one for the whole process (B2): the screen and [TrackService] share
 * them, so a track recorded with the screen off is the same track, in the same file, as on screen.
 *
 * The track being recorded is also written in [marker]: when Android kills the process and starts it again, the
 * keeper goes on with that track; the points already saved stay, the ones not yet in a chunk are lost.
 * Main thread only, like the session (D-21).
 */
class TrackKeeper(
    dir: File,
    private val marker: File,
    val me: AuthorId,
    val clock: HybridClock,
    newSession: () -> Session,
) {
    private val store = SessionStore(dir, me, clock)
    private val loaded = store.loadLatest()

    /** How many newer session files could not be read; the screen says so once, then sets it to 0. */
    var unreadable = loaded.unreadable
    val session: Session = loaded.session ?: newSession()

    /** Runs when the line to draw changed: the screen sets it while it is shown. */
    var onChange: () -> Unit = {}

    /** Runs on the writing thread when the file could not be written. */
    var onSaveFailed: () -> Unit = {}

    val track = TrackRecorder({ session }, { save() }, { onChange() })

    init {
        marker.takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            track.resume(ObjectId(it))
            if (!track.recording) marker.delete()
        }
    }

    /** Queues a save: the file is written off the main thread, saves one after the other. */
    fun save(): Future<*> = store.save(session) { onSaveFailed() }

    fun start(
        name: String,
        here: LatLon?,
    ) {
        track.start(name, here)
        track.id?.let { marker.writeText(it.value) }
    }

    fun stop() {
        track.stop()
        marker.delete()
    }

    /**
     * What a track needs off screen: the service, or nothing. Without the position (taken away in the phone's
     * settings, which also ends the app) no service starts; the track stays the same one, waiting, and Stop ends it.
     */
    fun offScreen(position: Boolean): OffScreen =
        when {
            !track.recording -> OffScreen.NOTHING
            position -> OffScreen.SERVICE
            else -> OffScreen.NO_POSITION
        }

    enum class OffScreen { NOTHING, SERVICE, NO_POSITION }
}
