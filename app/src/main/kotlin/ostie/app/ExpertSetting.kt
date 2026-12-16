package ostie.app

import ostie.core.map.SeeThrough
import java.io.File

/*
 * Expert mode (D-51) is gone since block I3 (D-72): its file `expert-mode`, if any, is left on the
 * phone and no longer read. What it hid is there for everyone.
 */

/**
 * Whether OSTIE shows over the lock screen (D-56): off by default, kept after a restart. A setting for
 * everyone since D-72; its saved value is the one chosen while expert mode existed.
 */
class LockScreenSetting(
    dir: File,
) {
    private val flag = File(dir, "over-lock-screen")

    // Read once: the screen asks at every redraw (audit, finding 9).
    var on: Boolean = flag.exists()
        set(value) {
            if (value) flag.createNewFile() else flag.delete()
            field = value
        }
}

/**
 * The value of the fourth see-through step of an image map (D-55), in percent: one for the whole app,
 * kept after a restart. 50 % until the user changes it.
 */
class SeeThroughOwnSetting(
    dir: File,
) {
    private val file = File(dir, "see-through-own")

    var percent: Int =
        file
            .takeIf { it.exists() }
            ?.readText()
            ?.trim()
            ?.toIntOrNull() ?: SeeThrough.OWN_DEFAULT
        set(value) {
            file.writeText(value.toString())
            field = value
        }
}

/** North lock (D-108): the map stays with north up the screen, until unlocked; kept after a restart. */
class NorthLockSetting(
    dir: File,
) {
    private val flag = File(dir, "north-lock")

    var on: Boolean = flag.exists()
        set(value) {
            if (value) flag.createNewFile() else flag.delete()
            field = value
        }
}
