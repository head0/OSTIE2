package ostie.app

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ostie.core.Colours
import ostie.core.Fields
import ostie.core.ItineraryKind
import ostie.core.Kinds
import ostie.core.MapObject
import ostie.core.Missions
import ostie.core.ObjectId
import ostie.core.PlacedMeasures
import ostie.core.PointRings
import ostie.core.PointSector
import ostie.core.Session
import ostie.core.app.LibraryItem
import ostie.core.app.LibraryTab
import ostie.core.app.ReadoutItem
import ostie.core.app.SkyPill
import ostie.core.app.libraryItems
import ostie.core.app.placesOf
import ostie.core.grid.CoordinateFormat
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import ostie.core.map.LayerList
import ostie.core.map.MapLayer
import ostie.core.map.MapLayers
import ostie.core.map.MapPanelLine
import ostie.core.map.mapPanelLines
import ostie.core.paste.PasteObjects
import ostie.core.paste.PasteReader
import ostie.core.paste.PasteResult
import ostie.core.sky.nextHuntingOffset

/** The screens of the short menu (block I2), each one step from the one it goes back to. */
sealed interface LibraryScreen {
    data object Menu : LibraryScreen

    data class Lists(
        val tab: LibraryTab,
    ) : LibraryScreen

    /** `back` is the list it was opened from; `null` when it came from the wheel, and Back closes it. */
    data class Sheet(
        val id: ObjectId,
        val tab: LibraryTab,
        val back: Lists?,
    ) : LibraryScreen

    data class Rename(
        val sheet: Sheet,
        val text: String,
    ) : LibraryScreen

    /** The question before deleting: line 0 is Cancel, line 1 Delete. */
    data class Confirm(
        val sheet: Sheet,
    ) : LibraryScreen

    /** The Map panel (block I3): the view, the photo's percent, grid, relief, contours. */
    data object Layers : LibraryScreen

    /** Settings (block I4): theme, position format, grid, over the lock screen, volume keys, about. */
    data object Settings : LibraryScreen

    /** *What is shown on the map*, under Settings. */
    data object Shown : LibraryScreen

    /** The screen that explains the app (D-114): at first start, or from Settings (`fromSettings`). */
    data class Explain(
        val fromSettings: Boolean,
    ) : LibraryScreen

    /** A page of text opened from a line of Settings. */
    data class Note(
        val line: SettingLine,
    ) : LibraryScreen

    /** The position of `place` in every format (F-23): A copies the one selected, X makes it the one shown. */
    data class Formats(
        val place: LatLon,
    ) : LibraryScreen

    /** *Send or paste* (block X1): `back` is the short menu or the list it was opened from. */
    data class Exchange(
        val back: LibraryScreen,
    ) : LibraryScreen

    /** The elements to tick, then the last line sends them. */
    data class Choose(
        val ticked: Set<ObjectId>,
        val exchange: Exchange,
    ) : LibraryScreen

    /** The text made and copied. Empty `pieces`: too long, choose fewer. */
    data class Sent(
        val pieces: List<String>,
        val exchange: Exchange?,
        /** The mission sent by *Send the mission* (F6c): back goes to it, there being no exchange. */
        val mission: ObjectId? = null,
    ) : LibraryScreen

    /** What a paste gave; `preview` once every piece is there. `exchange` is `null` for a text shared to OSTIE. */
    data class Paste(
        val result: PasteResult,
        val preview: PasteObjects.Preview?,
        val exchange: Exchange?,
    ) : LibraryScreen

    /** What was just added, for one *Undo*. */
    data class Added(
        val ids: List<ObjectId>,
    ) : LibraryScreen
}

/**
 * The short menu, the lists of my points and tracks and the sheet of each (block I2, D-64 point 8).
 * Works by touch and with keys only (F-05): arrows walk the lines, left and right the tabs, A does,
 * X opens or closes the eye of a line, B goes back one screen. What it does to the map, MainActivity
 * does through [Host].
 */
class LibraryController(
    private val session: () -> Session,
    private val host: Host,
) {
    interface Host {
        fun crosshair(): LatLon?

        /** Magnetic bearing, in degrees. */
        fun bearing(
            from: LatLon,
            to: LatLon,
        ): Double

        fun openMaps()

        /** The mission being followed, when this host follows missions (F6a). */
        val follower: Follower? get() = null

        /** *Start* on a mission: following it, with the track recording. */
        fun startMission(mission: ObjectId) {}

        /** The mission ends: the track is kept and the summary shown. */
        fun endMission() {}

        /** The itinerary or the way changed: the banner and the map are drawn again. */
        fun followChanged() {}

        fun openAllActions()

        fun goThere(place: LatLon)

        fun seeOnMap(places: List<LatLon>)

        fun changeSymbol(point: MapObject)

        fun copy(place: LatLon)

        fun rename(
            o: MapObject,
            name: String,
        )

        fun delete(o: MapObject)

        /** A line's or an area's new colour, one of the format's (block L1). */
        fun recolour(
            o: MapObject,
            colour: String,
        )

        /** The rings kept on a point (F3): radii in metres, none when empty. */
        fun setRings(
            o: MapObject,
            rings: List<Int>,
        )

        /** The circles of a placed measure (F8): radii in metres. */
        fun setCircles(
            o: MapObject,
            circles: List<Int>,
        )

        /** The automatic spacing of the running measure at this view, in metres: the last set of circles offered. */
        fun autoStep(): Double

        /** F8: the measure is tied to the point under the crosshair, the panel closed. */
        fun tieMeasure(o: MapObject)

        /** F8: the measure stays where it is, no longer following a point. */
        fun untieMeasure(o: MapObject)

        /** F9: the points of this line or area are edited at the crosshair, the panel closed. */
        fun editPoints(shape: MapObject)

        /** F4: the sector of this point is set at the crosshair, the panel closed. */
        fun drawSector(point: MapObject)

        /** The point is moved to the crosshair, the panel closed. */
        fun movePoint(point: MapObject)

        /** The eye of an object changed: draw the map again. */
        fun hiddenChanged()

        /** What the Map panel shows, and a change made in it. */
        fun layers(): MapLayers

        fun setLayers(l: MapLayers)

        /** The list of layers (D-104), the sources of images on the screen now, a line's name, and a change. */
        fun layerList(): LayerList

        fun onScreen(): Set<String>

        fun layerName(key: String): String

        fun setLayerList(l: LayerList)

        /** *Keep this area offline*: cut what the screen shows out of a source. */
        fun keepArea()

        /** Settings, and a change made in them. */
        fun settings(): AppSettings

        fun setSettings(s: AppSettings)

        /** Puts a text on the clipboard, ready to paste in a message. */
        fun copyText(text: String)

        fun version(): String

        /** Puts the text to paste on the clipboard; the screen says it, no toast. */
        fun copyMessages(text: String)

        /** Offers a text to Android's share sheet: any messaging app. */
        fun shareText(text: String)

        fun clipboardText(): String?

        /** Objects were added or removed by a paste or its undo: save and draw again. */
        fun objectsChanged()

        /** F5: a line drawn at the crosshair becomes an itinerary of [kind]; the mission opens again after. */
        fun drawItinerary(
            mission: ObjectId,
            kind: ItineraryKind,
        )

        /** F5: the points of an itinerary edited at the crosshair (F9); its sheet opens again after. */
        fun editItinerary(
            mission: ObjectId,
            line: MapObject,
        )

        /** Whether an installed map covers [place]. */
        fun mapsCover(place: LatLon): Boolean

        fun text(
            @StringRes id: Int,
            vararg args: Any,
        ): String

        /** A short message, as a toast. */
        fun say(text: String)
    }

    var screen by mutableStateOf<LibraryScreen?>(null)
        private set
    var selected by mutableStateOf(0)
        private set

    /** Menu › Missions (F5). */
    val missions = MissionController(session, this, host)

    /**
     * The objects whose eye is closed. Kept in memory only, until Hugo says whether it is stored
     * (open question in the pull request of block I2): after a restart everything shows again.
     */
    var hidden by mutableStateOf(emptySet<ObjectId>())
        private set

    fun openMenu(line: Int = 0) = show(LibraryScreen.Menu, line)

    /** The Map panel, on its top layer. */
    fun openLayers() = show(LibraryScreen.Layers, 0)

    // The settings behind the Map panel are files, not Compose state: this redraws it after a change.
    private var changes by mutableStateOf(0)

    fun layers(): MapLayers = changes.let { host.layers() }

    /** The layers listed now, top first (D-104). */
    fun listedLayers(): List<MapLayer> = changes.let { host.layerList().listed(host.onScreen()) }

    fun panelLines(): List<MapPanelLine> = mapPanelLines(listedLayers())

    fun layerName(key: String): String = host.layerName(key)

    private fun changeLayers(f: (LayerList) -> LayerList) {
        host.setLayerList(f(host.layerList()))
        changes++
    }

    /** The listed layer at [from] dragged to [to]; the keys stay on it. */
    fun moveLayer(
        from: Int,
        to: Int,
    ) {
        changeLayers { it.moved(host.onScreen(), from, to) }
        selected = to
    }

    /** The box of a layer: shown or hidden. */
    fun toggleLayer(line: Int) {
        selected = line
        val layer = listedLayers().getOrNull(line) ?: return
        changeLayers { it.shown(layer.key, !layer.shown) }
    }

    /** Left and right on a layer, or its − and + buttons: how much of it is seen, by 10 %, from 10 % to 100 %. */
    fun percent(
        by: Int,
        line: Int = selected,
    ) {
        selected = line
        val layer = listedLayers().getOrNull(line) ?: return
        changeLayers { it.percent(layer.key, by) }
    }

    fun settings(): AppSettings = changes.let { host.settings() }

    fun crosshair(): LatLon? = host.crosshair()

    fun version(): String = host.version()

    /**
     * The sector of a point as the sheet shows it: its two edges as magnetic bearings, and its range; null for none.
     * The field keeps true north; the magnetic bearing of true north at the point turns it (D-98).
     */
    fun sectorEdges(o: MapObject): Triple<Double, Double, Int>? {
        val s = PointSector.read(o.fields[Fields.SECTOR]) ?: return null
        val at = placesOf(o).firstOrNull() ?: return null
        val north = host.bearing(at, UtmProjection.destination(at, 0.0, 1000.0))
        return Triple((s.from + north) % 360, (s.to + north) % 360, s.range)
    }

    private fun setSettings(a: AppSettings) {
        host.setSettings(a)
        changes++
    }

    /** Settings, on the theme in use. */
    fun openSettings() =
        show(LibraryScreen.Settings, settingLines().indexOf(SettingLine.ThemeLine(host.settings().theme)))

    /** The position formats of a place, on the format the app shows. */
    fun openFormats(place: LatLon) = show(LibraryScreen.Formats(place), host.settings().format.ordinal)

    /** Touching a line that is only chosen, not done: a format before Copy or Show. */
    fun select(index: Int) {
        selected = index
    }

    /** Copies the position in the selected format, and closes. */
    fun copyFormat() {
        val s = screen as? LibraryScreen.Formats ?: return
        val format = CoordinateFormat.entries.getOrNull(selected) ?: return
        close()
        host.copyText(format.format(s.place))
    }

    /** Makes the selected format the one the app shows, and closes. */
    fun showFormat() {
        if (screen !is LibraryScreen.Formats) return
        val format = CoordinateFormat.entries.getOrNull(selected) ?: return
        close()
        setSettings(host.settings().copy(format = format))
    }

    private fun setLayers(l: MapLayers) {
        host.setLayers(l)
        changes++
    }

    /** The sheet of a point, from the wheel: Back closes it. */
    fun openSheet(point: MapObject) = show(LibraryScreen.Sheet(point.id, LibraryTab.POINTS, back = null))

    /** What to do once the explaining screen of the first start is closed: the first map is offered then. */
    var afterExplain: (() -> Unit)? = null

    fun close() {
        val explaining = screen is LibraryScreen.Explain
        screen = null
        if (explaining) afterExplain?.also { afterExplain = null }?.invoke()
    }

    /** Read in a screen: a change made from the sheet (a colour) draws it again. */
    fun objectOf(id: ObjectId): MapObject? = changes.let { session().state().objects[id] }

    fun objects(): Map<ObjectId, MapObject> = changes.let { session().state().objects }

    fun hasPlacedMeasures(): Boolean =
        session()
            .state()
            .objects.values
            .any { it.kind == Kinds.MEASURE }

    fun items(tab: LibraryTab): List<LibraryItem> {
        val from = host.crosshair() ?: return emptyList()
        return libraryItems(session().state().objects.values, tab, from, host::bearing, hidden)
    }

    fun actions(o: MapObject): List<SheetAction> =
        sheetActions(
            LibraryTab.of(o.kind),
            session().mayDecide(o.id),
            tied = PlacedMeasures.tiedTo(o, session().state().objects) != null,
        )

    /** Touching a line: it is selected, then done. */
    fun choose(index: Int) {
        selected = index
        confirm()
    }

    fun setTab(tab: LibraryTab) = show(LibraryScreen.Lists(tab))

    fun setName(text: String) {
        (screen as? MissionScreen.Rename)?.let { return missions.setName(it, text) }
        val s = screen as? LibraryScreen.Rename ?: return
        screen = s.copy(text = text)
    }

    /** The eye of a line of the list: `index` past the objects is *Hide all* or *Show all*. */
    fun eye(index: Int) {
        val s = screen as? LibraryScreen.Lists ?: return
        val items = items(s.tab)
        selected = index
        hidden =
            when {
                index < items.size -> toggled(hidden, items[index].id)
                items.any { it.shown } -> hidden + items.map { it.id }
                else -> hidden - items.map { it.id }.toSet()
            }
        host.hiddenChanged()
    }

    fun back() {
        when (val s = screen) {
            null -> Unit
            LibraryScreen.Menu -> close()
            is LibraryScreen.Lists -> show(LibraryScreen.Menu, ShortMenuLine.MY_THINGS.ordinal)
            is LibraryScreen.Sheet -> backFrom(s)
            is LibraryScreen.Rename -> showSheet(s.sheet, SheetAction.RENAME)
            is LibraryScreen.Confirm -> showSheet(s.sheet, SheetAction.DELETE)
            LibraryScreen.Layers -> close()
            LibraryScreen.Settings -> show(LibraryScreen.Menu, ShortMenuLine.SETTINGS.ordinal)
            is LibraryScreen.Note -> show(LibraryScreen.Settings, settingLines().indexOf(s.line))
            is LibraryScreen.Explain ->
                if (s.fromSettings) {
                    show(
                        LibraryScreen.Settings,
                        settingLines().indexOf(SettingLine.Explain),
                    )
                } else {
                    close()
                }
            LibraryScreen.Shown -> show(LibraryScreen.Settings, settingLines().indexOf(SettingLine.Shown))
            is LibraryScreen.Formats -> close()
            is LibraryScreen.Exchange ->
                show(
                    s.back,
                    if (s.back ==
                        LibraryScreen.Menu
                    ) {
                        ShortMenuLine.SEND_PASTE.ordinal
                    } else {
                        0
                    },
                )
            is LibraryScreen.Choose -> show(s.exchange, ExchangeLine.CHOOSE.ordinal)
            is LibraryScreen.Sent ->
                s.exchange?.let { show(it, ExchangeLine.SEND_EVERYTHING.ordinal) }
                    ?: s.mission?.let(missions::backToSend) ?: close()
            is LibraryScreen.Paste -> s.exchange?.let { show(it, ExchangeLine.PASTE.ordinal) } ?: close()
            is LibraryScreen.Added -> close()
            is MissionScreen -> missions.back(s)
        }
    }

    fun confirm() {
        when (val s = screen) {
            null -> Unit
            LibraryScreen.Menu ->
                when (ShortMenuLine.entries.getOrNull(selected)) {
                    ShortMenuLine.MISSIONS -> show(missions.entry())
                    ShortMenuLine.MY_THINGS -> show(LibraryScreen.Lists(LibraryTab.POINTS))
                    ShortMenuLine.SEND_PASTE -> show(LibraryScreen.Exchange(LibraryScreen.Menu))
                    ShortMenuLine.MY_MAPS -> host.openMaps()
                    ShortMenuLine.SETTINGS -> openSettings()
                    ShortMenuLine.ALL_ACTIONS -> host.openAllActions()
                    null -> Unit
                }
            is LibraryScreen.Lists -> {
                val items = items(s.tab)
                if (selected < items.size) {
                    show(LibraryScreen.Sheet(items[selected].id, s.tab, back = s))
                } else if (selected == listRows(items.size) - 1) {
                    show(LibraryScreen.Exchange(s))
                } else {
                    eye(selected)
                }
            }
            is LibraryScreen.Sheet -> act(s)
            is LibraryScreen.Rename -> {
                val o = objectOf(s.sheet.id) ?: return back()
                val name = s.text.trim()
                if (name.isEmpty()) return
                host.rename(o, name)
                showSheet(s.sheet, SheetAction.RENAME)
            }
            LibraryScreen.Layers -> {
                val l = host.layers()
                when (panelLines().getOrNull(selected)) {
                    is MapPanelLine.Layer -> toggleLayer(selected)
                    MapPanelLine.Grid -> setLayers(l.copy(grid = !l.grid))
                    MapPanelLine.Relief -> setLayers(l.copy(relief = !l.relief))
                    MapPanelLine.Contours -> setLayers(l.copy(contours = !l.contours))
                    MapPanelLine.KeepArea -> host.keepArea()
                    MapPanelLine.AllMyMaps -> host.openMaps()
                    null -> Unit
                }
            }
            LibraryScreen.Settings -> {
                val a = host.settings()
                when (val line = settingLines().getOrNull(selected)) {
                    is SettingLine.ThemeLine -> setSettings(a.copy(theme = line.theme))
                    is SettingLine.Format -> setSettings(a.copy(format = line.format))
                    is SettingLine.Angles -> setSettings(a.copy(angles = line.unit))
                    SettingLine.Grid -> setSettings(a.copy(grid = !a.grid))
                    SettingLine.Shown -> show(LibraryScreen.Shown)
                    SettingLine.OverLock -> setSettings(a.copy(overLock = !a.overLock))
                    SettingLine.VolumeKeys, SettingLine.About -> show(LibraryScreen.Note(line))
                    SettingLine.Explain -> show(LibraryScreen.Explain(fromSettings = true))
                    null -> Unit
                }
            }
            is LibraryScreen.Note -> Unit
            // The one line is the button: confirm closes it.
            is LibraryScreen.Explain -> back()
            LibraryScreen.Shown -> {
                val a = host.settings()
                val item = ReadoutItem.entries.getOrNull(selected)
                if (item != null) {
                    setSettings(a.copy(readout = if (item in a.readout) a.readout - item else a.readout + item))
                    return
                }
                // Then the pills, then the offset of the light for hunting.
                val index = selected - ReadoutItem.entries.size
                val pill = SkyPill.entries.getOrNull(index)
                if (pill != null) {
                    setSettings(a.copy(pills = if (pill in a.pills) a.pills - pill else a.pills + pill))
                } else if (index == SkyPill.entries.size) {
                    setSettings(a.copy(huntingOffset = nextHuntingOffset(a.huntingOffset)))
                }
            }
            is LibraryScreen.Formats -> copyFormat()
            is LibraryScreen.Exchange ->
                when (ExchangeLine.entries.getOrNull(selected)) {
                    ExchangeLine.SEND_EVERYTHING -> send(sendable(), s)
                    ExchangeLine.CHOOSE -> show(LibraryScreen.Choose(emptySet(), s))
                    ExchangeLine.PASTE -> paste(host.clipboardText(), s)
                    null -> Unit
                }
            is LibraryScreen.Choose -> {
                val all = sendable()
                if (selected < all.size) {
                    screen = s.copy(ticked = toggled(s.ticked, all[selected].id))
                } else {
                    send(all.filter { it.id in s.ticked }, s.exchange)
                }
            }
            is LibraryScreen.Sent ->
                when (selected) {
                    0 -> host.shareText(s.pieces.joinToString("\n"))
                    1 -> host.copyMessages(s.pieces.joinToString("\n"))
                    else -> s.pieces.getOrNull(selected - 2)?.let(host::copyMessages)
                }
            is LibraryScreen.Paste -> {
                val preview = s.preview
                when {
                    preview == null -> if (selected == 0) paste(host.clipboardText(), s.exchange) else back()
                    preview.toAdd.isEmpty() || selected == 2 -> back()
                    selected == 0 -> {
                        val ids = PasteObjects.add(session(), preview.toAdd)
                        host.objectsChanged()
                        show(LibraryScreen.Added(ids))
                    }
                    selected == 1 ->
                        host.seeOnMap(
                            preview.toAdd.flatMap { e ->
                                e.points +
                                    e.mission
                                        ?.itineraries
                                        .orEmpty()
                                        .flatMap { it.second.points }
                            },
                        )
                }
            }
            is LibraryScreen.Added -> {
                if (selected == 0) {
                    s.ids.forEach { id -> if (session().state().objects.containsKey(id)) session().delete(id) }
                    host.objectsChanged()
                }
                close()
            }
            is MissionScreen -> missions.confirm(s)
            is LibraryScreen.Confirm -> {
                if (selected == 0) return back()
                objectOf(s.sheet.id)?.let(host::delete)
                hidden = hidden - s.sheet.id
                backFrom(s.sheet)
            }
        }
    }

    /** Returns `false` for a key it leaves to the views: the letters typed in Rename. */
    fun handleKey(keyCode: Int): Boolean {
        val s = screen ?: return false
        val key = listKey(keyCode) ?: return false
        if ((s is LibraryScreen.Rename || s is MissionScreen.Rename) &&
            key !is ListKey.Confirm &&
            key !is ListKey.Back &&
            key !is ListKey.Close
        ) {
            return true
        }
        // A page of text has no line to select: up and down scroll it.
        if (key is ListKey.Move && (s is LibraryScreen.Explain || s is LibraryScreen.Note)) {
            textScroll += key.by
            return true
        }
        when (key) {
            is ListKey.Move -> selected = (selected + key.by).coerceIn(0, (rows(s) - 1).coerceAtLeast(0))
            is ListKey.Tab ->
                when (s) {
                    is LibraryScreen.Lists ->
                        setTab(
                            LibraryTab.entries[(s.tab.ordinal + key.by).mod(LibraryTab.entries.size)],
                        )
                    is LibraryScreen.Confirm -> selected = (selected + key.by).coerceIn(0, 1)
                    LibraryScreen.Layers -> percent(key.by)
                    is MissionScreen -> missions.tab(s, key.by)
                    else -> Unit
                }
            ListKey.Confirm -> confirm()
            ListKey.Eye ->
                when (s) {
                    is LibraryScreen.Formats -> showFormat()
                    is LibraryScreen.Sent -> shareSelected()
                    is LibraryScreen.Choose -> confirm()
                    else -> eye(selected)
                }
            ListKey.Back -> back()
            ListKey.Close -> close()
        }
        return true
    }

    private fun act(s: LibraryScreen.Sheet) {
        val o = objectOf(s.id) ?: return back()
        val places = placesOf(o, session().state().objects)
        when (actions(o).getOrNull(selected)) {
            SheetAction.GO_THERE ->
                places.firstOrNull()?.let {
                    close()
                    host.goThere(it)
                }
            SheetAction.SEE_ON_MAP ->
                if (places.isNotEmpty()) {
                    close()
                    host.seeOnMap(places)
                }
            SheetAction.SYMBOL -> {
                close()
                host.changeSymbol(o)
            }
            SheetAction.RENAME -> show(LibraryScreen.Rename(s, o.name.orEmpty()))
            SheetAction.COLOUR -> {
                host.recolour(o, Colours.all[(Colours.all.indexOf(o.colour) + 1) % Colours.all.size])
                changes++
            }
            SheetAction.CIRCLES -> {
                host.setCircles(o, PlacedMeasures.nextCircles(PlacedMeasures.rings(o), host.autoStep()))
                changes++
            }
            SheetAction.TIE -> {
                close()
                host.tieMeasure(o)
            }
            SheetAction.UNTIE -> {
                host.untieMeasure(o)
                changes++
            }
            SheetAction.COPY_POSITION -> places.firstOrNull()?.let(host::copy)
            SheetAction.RINGS -> {
                val now = PointRings.choices.indexOf(PointRings.read(o.fields[Fields.RINGS]))
                host.setRings(o, PointRings.choices[(now + 1) % PointRings.choices.size])
                changes++
            }
            SheetAction.SECTOR -> {
                close()
                host.drawSector(o)
            }
            SheetAction.MOVE -> {
                close()
                host.movePoint(o)
            }
            SheetAction.EDIT_POINTS -> {
                close()
                host.editPoints(o)
            }
            SheetAction.ON_MAP -> {
                hidden = toggled(hidden, o.id)
                host.hiddenChanged()
            }
            SheetAction.DELETE -> show(LibraryScreen.Confirm(s))
            null -> Unit
        }
    }

    private fun backFrom(sheet: LibraryScreen.Sheet) {
        val list = sheet.back ?: return close()
        show(list, items(list.tab).indexOfFirst { it.id == sheet.id }.coerceAtLeast(0))
    }

    private fun showSheet(
        sheet: LibraryScreen.Sheet,
        line: SheetAction,
    ) {
        val o = objectOf(sheet.id) ?: return backFrom(sheet)
        show(sheet, actions(o).indexOf(line).coerceAtLeast(0))
    }

    internal fun show(
        to: LibraryScreen,
        line: Int = 0,
    ) {
        screen = to
        selected = line
        textScroll = 0
    }

    /** Net steps that up and down made on a page of text (Explain, About): the page scrolls by that many. */
    var textScroll by mutableStateOf(0)
        private set

    /** How many lines the arrows walk on this screen. */
    private fun rows(s: LibraryScreen): Int =
        when (s) {
            LibraryScreen.Menu -> ShortMenuLine.entries.size
            is LibraryScreen.Lists -> listRows(items(s.tab).size)
            is LibraryScreen.Sheet -> objectOf(s.id)?.let { actions(it).size } ?: 0
            is LibraryScreen.Rename -> 0
            is LibraryScreen.Confirm -> 2
            LibraryScreen.Layers -> panelLines().size
            LibraryScreen.Settings -> settingLines().size
            is LibraryScreen.Note -> 0
            is LibraryScreen.Explain -> 1
            LibraryScreen.Shown -> ReadoutItem.entries.size + SkyPill.entries.size + 1
            is LibraryScreen.Formats -> CoordinateFormat.entries.size
            is LibraryScreen.Exchange -> ExchangeLine.entries.size
            is LibraryScreen.Choose -> sendable().size + 1
            is LibraryScreen.Sent -> if (s.pieces.isEmpty()) 0 else 2 + if (s.pieces.size > 1) s.pieces.size else 0
            is LibraryScreen.Paste ->
                when {
                    s.preview == null -> 2
                    s.preview.toAdd.isEmpty() -> 1
                    else -> 3
                }
            is LibraryScreen.Added -> 2
            is MissionScreen -> missions.rows(s)
        }

    /** The objects of a list, then *Hide all* when there is one, then *Send or paste*. */
    private fun listRows(objects: Int): Int = if (objects == 0) 1 else objects + 2

    // --- Send or paste (block X1, ADR 0006) ---

    private val reader = PasteReader()

    /** What a text can carry, in the order of the lists: points, lines and areas, tracks. Notes stay. */
    fun sendable(): List<MapObject> {
        val objects = session().state().objects
        val listed =
            listOf(LibraryTab.POINTS, LibraryTab.SHAPES, LibraryTab.TRACKS)
                .flatMap { items(it) }
                .mapNotNull { objects[it.id] }
                .ifEmpty { objects.values.toList() }
        return listed.filter { PasteObjects.element(it) != null }
    }

    /** Offers the selected message alone to the share sheet: X, or the share button of its line. */
    fun shareSelected() {
        val s = screen as? LibraryScreen.Sent ?: return
        s.pieces.getOrNull(selected - 2)?.let(host::shareText)
    }

    /** *Send the mission* (F6c): its text, copied as *Send or paste* does, with its lines and the points beside them. */
    fun sendMission(id: ObjectId) {
        val objects = session().state().objects
        val mission = objects[id]?.let { Missions.read(it, objects) } ?: return
        val pieces = PasteObjects.text(PasteObjects.forMission(mission, objects.values))
        if (pieces.isNotEmpty()) host.copyMessages(pieces.joinToString("\n"))
        show(LibraryScreen.Sent(pieces, null, id))
    }

    private fun send(
        objects: List<MapObject>,
        exchange: LibraryScreen.Exchange,
    ) {
        if (objects.isEmpty()) return
        val pieces = PasteObjects.text(objects)
        if (pieces.isNotEmpty()) host.copyMessages(pieces.joinToString("\n"))
        show(LibraryScreen.Sent(pieces, exchange))
    }

    /**
     * Reads a pasted text, from the clipboard or shared to OSTIE. The pieces found are kept until
     * the text is whole, so they can come one message at a time.
     */
    fun pasteText(text: String?) = paste(text ?: host.clipboardText(), null)

    private fun paste(
        text: String?,
        exchange: LibraryScreen.Exchange?,
    ) {
        val result = reader.paste(text.orEmpty())
        val preview =
            (result as? PasteResult.Complete)?.let {
                PasteObjects.preview(it.elements, session().state().objects.values)
            }
        show(LibraryScreen.Paste(result, preview, exchange))
    }

    private fun toggled(
        set: Set<ObjectId>,
        id: ObjectId,
    ) = if (id in set) set - id else set + id
}
