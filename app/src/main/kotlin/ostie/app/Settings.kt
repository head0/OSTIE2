package ostie.app

import androidx.annotation.StringRes
import ostie.core.app.ReadoutItem
import ostie.core.app.SkyPill
import ostie.core.grid.AngleUnit
import ostie.core.grid.CoordinateFormat

/**
 * Settings (block I4): what has no other home. Each value stays where it was saved before: the theme and
 * over the lock screen in their small files, the grid in its file, the format, the angles and what the
 * readout shows in the preferences.
 */
data class AppSettings(
    val theme: Theme,
    val format: CoordinateFormat,
    val grid: Boolean,
    val overLock: Boolean,
    val angles: AngleUnit,
    val readout: Set<ReadoutItem>,
    val pills: Set<SkyPill>,
    /** Minutes before sunrise and after sunset, for the light for hunting. */
    val huntingOffset: Int,
)

/** One line of Settings, top to bottom. */
sealed interface SettingLine {
    data class ThemeLine(
        val theme: Theme,
    ) : SettingLine

    data class Format(
        val format: CoordinateFormat,
    ) : SettingLine

    data class Angles(
        val unit: AngleUnit,
    ) : SettingLine

    data object Grid : SettingLine

    /** The page *What is shown on the map* (D-76). */
    data object Shown : SettingLine

    data object OverLock : SettingLine

    /** A page of text: what the volume keys do. There is nothing to choose. */
    data object VolumeKeys : SettingLine

    data object About : SettingLine

    /** The screen that explains the app (D-114), shown again. */
    data object Explain : SettingLine
}

fun settingLines(): List<SettingLine> =
    Theme.entries.map(SettingLine::ThemeLine) +
        CoordinateFormat.entries.map(SettingLine::Format) +
        AngleUnit.entries.map(SettingLine::Angles) +
        listOf(
            SettingLine.Grid,
            SettingLine.Shown,
            SettingLine.OverLock,
            SettingLine.VolumeKeys,
            SettingLine.About,
            SettingLine.Explain,
        )

@StringRes
fun formatLabel(f: CoordinateFormat): Int =
    when (f) {
        CoordinateFormat.MGRS -> R.string.format_mgrs
        CoordinateFormat.DECIMAL -> R.string.format_decimal
        CoordinateFormat.DMS -> R.string.format_dms
    }

@StringRes
fun angleLabel(unit: AngleUnit): Int =
    when (unit) {
        AngleUnit.DEGREES -> R.string.angles_degrees
        AngleUnit.MILS -> R.string.angles_mils
    }

@StringRes
fun readoutLabel(item: ReadoutItem): Int =
    when (item) {
        ReadoutItem.ALTITUDE -> R.string.shown_altitude
        ReadoutItem.FROM_ME -> R.string.shown_from_me
        ReadoutItem.BACK_BEARING -> R.string.shown_back_bearing
        ReadoutItem.SLOPE -> R.string.shown_slope
    }

@StringRes
fun pillLabel(pill: SkyPill): Int =
    when (pill) {
        SkyPill.SUNRISE -> R.string.sky_sunrise
        SkyPill.SUNSET -> R.string.sky_sunset
        SkyPill.END_OF_DAYLIGHT -> R.string.sky_dusk
        SkyPill.HUNTING_LIGHT -> R.string.sky_hunting
        SkyPill.MOON -> R.string.sky_moon
    }

@StringRes
fun settingLabel(line: SettingLine): Int =
    when (line) {
        is SettingLine.ThemeLine -> line.theme.label
        is SettingLine.Format -> formatLabel(line.format)
        is SettingLine.Angles -> angleLabel(line.unit)
        SettingLine.Grid -> R.string.menu_grid
        SettingLine.Shown -> R.string.shown_on_map
        SettingLine.OverLock -> R.string.menu_lock_screen
        SettingLine.VolumeKeys -> R.string.volume_keys
        SettingLine.About -> R.string.about
        SettingLine.Explain -> R.string.how_ostie_works
    }
