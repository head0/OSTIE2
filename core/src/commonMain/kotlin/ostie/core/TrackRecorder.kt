package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection

/**
 * Records where I go as a track of the session (F-02). The points are added to the track in
 * chunks (`docs/formats/session-file.md`): `save` is called after each chunk, `onChange` each
 * time the line to draw has changed.
 * The same on both phones; each gives it the fixes of its GPS.
 *
 * shortcut (Android): a track is recorded only while the app is on screen (the GPS stops in
 * onPause); recording with the phone in a pocket needs a foreground service. The iPhone records
 * in the background (iP7).
 */
class TrackRecorder(
    private val session: () -> Session,
    private val save: () -> Unit,
    private val onChange: () -> Unit,
) {
    /** The track being recorded, or `null`. */
    var id: ObjectId? = null
        private set
    val recording: Boolean get() = id != null

    /** The track being recorded. */
    val current: ObjectId? get() = id

    private var chunk = 0
    private var last: LatLon? = null
    private val pending = mutableListOf<LatLon>()

    /** Starts a new track, from `here` when the position is already known. */
    fun start(
        name: String,
        here: LatLon?,
    ) {
        id = session().createObject(Kinds.TRACK, mapOf(Fields.NAME to name))
        save()
        chunk = 0
        last = null
        here?.let(::record)
    }

    /** Goes on with a track that was being recorded before Android rebuilt the screen. */
    fun resume(track: ObjectId) {
        val found = session().state().objects[track]?.takeIf { it.kind == Kinds.TRACK } ?: return
        id = found.id
        chunk = LinePath.nextIndex(found.fields)
        last = LinePath.decode(found.fields).lastOrNull()
    }

    fun stop() {
        flush()
        id = null
        last = null
    }

    /** Keeps a GPS fix if I moved enough since the last one kept: standing still adds nothing. */
    fun record(fix: LatLon) {
        if (id == null) return
        val before = last
        if (before != null && UtmProjection.distanceMeters(before, fix) < MIN_METERS) return
        last = fix
        pending += fix
        if (pending.size >= CHUNK) flush() else onChange()
    }

    /** Writes the points not yet in the session as one more chunk of the track, and saves. */
    fun flush() {
        val track = id ?: return
        if (pending.isEmpty()) return
        session().update(track, mapOf(LinePath.field(chunk++) to LinePath.encode(pending)))
        pending.clear()
        save()
        onChange()
    }

    /** The track being recorded, up to its last point; `null` while none is, or before its second point (U4). */
    fun recordingLine(): List<LatLon>? =
        id
            ?.let { session().state().objects[it] }
            ?.let { LinePath.decode(it.fields) + pending }
            ?.takeIf { it.size >= 2 }

    /**
     * Every track of the session as a line, the one being recorded up to its last point; `lines(hidden + current)`
     * leaves that one out (U4).
     *
     * shortcut: rebuilt from the whole journal at each point kept; keep the lines in memory if a
     * long session makes this slow.
     */
    fun lines(hidden: Set<ObjectId> = emptySet()): List<List<LatLon>> =
        session()
            .state()
            .objects.values
            .filter { it.kind == Kinds.TRACK && it.id !in hidden }
            .map { LinePath.decode(it.fields) + if (it.id == id) pending else emptyList() }
            .filter { it.size >= 2 }

    private companion object {
        const val MIN_METERS = 10.0
        const val CHUNK = 20
    }
}
