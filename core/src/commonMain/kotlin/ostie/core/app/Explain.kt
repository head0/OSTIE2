package ostie.core.app

/**
 * The screen that explains the app (D-114), the same on both phones: an ordered list of sections. A section is a
 * title and a few short lines, written under the string keys [titleKey] and [bodyKey] in both languages (lines
 * separated by a line break). `covers` names what the section explains, so that a test can walk the app's real
 * lists of tools and menus and fail when one has no section: the screen cannot fall behind the app.
 *
 * Covered ids: a module action's own id (`BuiltinModules`), `wheel.<action>`, `menu.<short menu line>`,
 * `tab.<LibraryTab>`, `settings.<line of Settings>`, `screen.<part>` for what is on the map screen itself.
 */
data class ExplainSection(
    val key: String,
    val covers: Set<String>,
) {
    val titleKey: String get() = "explain_${key}_title"
    val bodyKey: String get() = "explain_${key}_body"
}

object Explain {
    /** The preference that says the screen was shown once (Android: with the other settings). */
    const val SEEN_KEY = "explain_seen"

    /** The eight actions of the wheel, as `WheelAction` names them (the app tests it against its own list). */
    private val WHEEL = listOf("POINT", "GO_THERE", "MEASURE", "LINE", "KEEP_MAP", "AREA", "TRACK", "COPY_POSITION")

    val sections =
        listOf(
            ExplainSection(
                "screen",
                setOf(
                    "screen.crosshair",
                    "screen.readout",
                    "screen.zoom",
                    "screen.compass",
                    "navigation.recenter",
                    "navigation.position-formats",
                ),
            ),
            ExplainSection("wheel", WHEEL.map { "wheel.$it" }.toSet()),
            ExplainSection(
                "points",
                setOf(
                    "notebook.drop-point",
                    "notebook.point-symbol",
                    "navigation.navigate",
                    "menu.MY_THINGS",
                    "tab.POINTS",
                ),
            ),
            ExplainSection("shapes", setOf("tab.SHAPES")),
            ExplainSection("measures", setOf("navigation.measure", "navigation.measure-place", "tab.MEASURES")),
            ExplainSection("tracks", setOf("notebook.track", "tab.TRACKS")),
            ExplainSection("missions", setOf("menu.MISSIONS")),
            ExplainSection("search", setOf("navigation.search")),
            ExplainSection(
                "maps",
                setOf(
                    "navigation.choose-map",
                    "navigation.map-panel",
                    "navigation.next-view",
                    "navigation.next-map",
                    "navigation.grid",
                    "menu.MY_MAPS",
                ),
            ),
            ExplainSection("send", setOf("menu.SEND_PASTE")),
            ExplainSection("menu", setOf("navigation.menu", "menu.ALL_ACTIONS")),
            ExplainSection(
                "settings",
                setOf(
                    "navigation.settings",
                    "navigation.lock-screen",
                    "navigation.north-lock",
                    "menu.SETTINGS",
                    "settings.ThemeLine",
                    "settings.Format",
                    "settings.Angles",
                    "settings.Grid",
                    "settings.Shown",
                    "settings.OverLock",
                    "settings.Explain",
                ),
            ),
            ExplainSection("keys", setOf("settings.VolumeKeys", "settings.About")),
        )

    val covered: Set<String> get() = sections.flatMap { it.covers }.toSet()
}
