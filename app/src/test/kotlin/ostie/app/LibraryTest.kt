package ostie.app

import android.view.KeyEvent
import ostie.core.AuthorId
import ostie.core.Colours
import ostie.core.Fields
import ostie.core.HybridClock
import ostie.core.ItineraryKind
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.MapObject
import ostie.core.Missions
import ostie.core.Session
import ostie.core.Shapes
import ostie.core.app.LibraryTab
import ostie.core.app.ReadoutItem
import ostie.core.app.SkyPill
import ostie.core.app.libraryItems
import ostie.core.grid.AngleUnit
import ostie.core.grid.CoordinateFormat
import ostie.core.grid.LatLon
import ostie.core.map.LayerList
import ostie.core.map.MapLayers
import ostie.core.map.MapViewMode
import ostie.core.paste.PasteFormat
import ostie.core.paste.PasteReader
import ostie.core.paste.PasteResult
import ostie.core.sky.DEFAULT_HUNTING_OFFSET
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Block I2 (D-64, point 8): the short menu, the lists of my points and my tracks, the sheet of each. */
class LibraryTest {
    private val hugo = AuthorId("hugo")
    private val session =
        run {
            var t = 1_000L
            Session.create("Ernz valley", hugo, HybridClock(hugo) { t++ })
        }
    private val crosshair = LatLon(49.80, 6.30)

    private fun point(
        name: String,
        lat: Double,
        lon: Double,
    ) = session.createObject(
        Kinds.POI,
        mapOf(Fields.NAME to name, Fields.LAT to lat.toString(), Fields.LON to lon.toString()),
    )

    private fun items(
        tab: LibraryTab,
        hidden: Set<ostie.core.ObjectId> = emptySet(),
    ) = libraryItems(session.state().objects.values, tab, crosshair, { _, _ -> 45.0 }, hidden)

    @Test
    fun theShortMenuLeadsToMyThingsMyMapsAndEveryOtherAction() {
        assertEquals(
            listOf("Missions", "My points and tracks", "Send or paste", "My maps", "Settings", "All actions"),
            ShortMenuLine.entries.map { textOf(it.label) },
        )
        assertEquals(
            listOf(
                "Missions",
                "Mes points et traces",
                "Envoyer ou coller",
                "Mes cartes",
                "Réglages",
                "Toutes les actions",
            ),
            ShortMenuLine.entries.map { textOf(it.label, "values-fr") },
        )
    }

    @Test
    fun inLandscapeTheShortMenuFitsTheSmallestScreenWithoutGoingUnderTheTouchMinimum() {
        val s = ostie.core.design.Size
        val height = 2 * s.SHORT_MENU_GAP + s.SHORT_MENU_HEADER + ShortMenuLine.entries.size * s.SHORT_MENU_LINE
        assertTrue(
            height <= s.SMALLEST_LANDSCAPE,
            "the short menu takes $height dp, the S7 has ${s.SMALLEST_LANDSCAPE}",
        )
        assertTrue(s.SHORT_MENU_LINE >= s.BUTTON && s.SHORT_MENU_HEADER >= s.BUTTON, "gloves")
    }

    @Test
    fun aPointSheetOffersTheActionsOfTheMockUp() {
        assertEquals(
            listOf(
                "Go there",
                "See on the map",
                "Change the symbol",
                "Rings",
                "Sector",
                "Rename",
                "Move",
                "Copy the position",
                "On the map",
                "Delete",
            ),
            sheetActions(LibraryTab.POINTS, canDelete = true).map { textOf(it.label) },
        )
        assertEquals(
            listOf("On the map", "See on the map", "Rename", "Delete"),
            sheetActions(LibraryTab.TRACKS, canDelete = true).map { textOf(it.label) },
        )
        // F9: a line or an area has its points edited; a recorded track does not.
        assertTrue(SheetAction.EDIT_POINTS in sheetActions(LibraryTab.SHAPES, canDelete = true))
        assertFalse(SheetAction.EDIT_POINTS in sheetActions(LibraryTab.TRACKS, canDelete = true))
        // Only its creator deletes an object (D-42): no line that would refuse.
        assertFalse(SheetAction.DELETE in sheetActions(LibraryTab.POINTS, canDelete = false))
        for (action in SheetAction.entries) assertTrue(textOf(action.label, "values-fr")!!.isNotBlank())
    }

    @Test
    fun theKeysWalkTheLinesAndTheTabs() {
        assertEquals(ListKey.Move(-1), listKey(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(ListKey.Move(1), listKey(KeyEvent.KEYCODE_VOLUME_DOWN))
        assertEquals(ListKey.Tab(1), listKey(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(ListKey.Tab(-1), listKey(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(ListKey.Confirm, listKey(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(ListKey.Confirm, listKey(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(ListKey.Eye, listKey(KeyEvent.KEYCODE_BUTTON_X))
        assertEquals(ListKey.Back, listKey(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(ListKey.Back, listKey(KeyEvent.KEYCODE_BACK))
        assertEquals(ListKey.Close, listKey(KeyEvent.KEYCODE_BUTTON_START))
        assertNull(listKey(KeyEvent.KEYCODE_A))
    }

    @Test
    fun theTextsOfTheListsAreInBothLanguages() {
        for (id in listOf(
            R.string.tab_points,
            R.string.tab_tracks,
            R.string.nothing_yet,
            R.string.hide_all,
            R.string.show_all,
            R.string.distance_over_bearing,
            R.string.measure_length,
            R.string.measure_surface,
            R.string.measure_area,
            R.string.decimal_mark,
            R.string.delete_for_good,
            R.string.state_yes,
            R.string.state_no,
        )) {
            assertTrue(textOf(id)!!.isNotBlank())
            assertTrue(textOf(id, "values-fr")!!.isNotBlank())
        }
    }

    private val did = mutableListOf<String>()
    private val photos = LayerList.imagesKey("BD ORTHO")
    private var listNow = LayerList.fromView(MapViewMode.MAP, 50).withSources(listOf(photos))
    private var layersNow =
        MapLayers(MapViewMode.MAP, alpha = 50, grid = true, relief = true, contours = true, hasPhoto = true)
    private val lib =
        LibraryController(
            { session },
            object : LibraryController.Host {
                override fun crosshair() = crosshair

                override fun bearing(
                    from: LatLon,
                    to: LatLon,
                ) = 0.0

                override fun openMaps() {
                    did += "maps"
                }

                override fun openAllActions() {
                    did += "all"
                }

                override fun goThere(place: LatLon) {
                    did += "go"
                }

                override fun seeOnMap(places: List<LatLon>) {
                    did += "see"
                }

                override fun changeSymbol(point: MapObject) {
                    did += "symbol"
                }

                override fun copy(place: LatLon) {
                    did += "copy"
                }

                override fun rename(
                    o: MapObject,
                    name: String,
                ) {
                    session.update(o.id, mapOf(Fields.NAME to name))
                }

                override fun delete(o: MapObject) {
                    session.delete(o.id)
                }

                override fun recolour(
                    o: MapObject,
                    colour: String,
                ) {
                    session.update(o.id, mapOf(Fields.COLOUR to colour))
                }

                override fun setRings(
                    o: MapObject,
                    rings: List<Int>,
                ) {
                    session.update(o.id, mapOf(Fields.RINGS to ostie.core.PointRings.write(rings)))
                }

                override fun setCircles(
                    o: MapObject,
                    circles: List<Int>,
                ) {
                    session.update(o.id, mapOf(Fields.RINGS to ostie.core.PointRings.write(circles)))
                }

                override fun autoStep() = 250.0

                override fun tieMeasure(o: MapObject) {
                    did += "tie"
                }

                override fun untieMeasure(o: MapObject) {
                    ostie.core.PlacedMeasures.untie(session, o.id)
                }

                override fun drawSector(point: MapObject) {
                    did += "sector"
                }

                override fun movePoint(point: MapObject) {
                    did += "move"
                }

                override fun editPoints(shape: MapObject) {
                    did += "edit"
                }

                override fun hiddenChanged() {
                    did += "redraw"
                }

                override fun layers() = layersNow

                override fun setLayers(l: MapLayers) {
                    layersNow = l
                }

                override fun layerList() = listNow

                override fun onScreen() = setOf(photos)

                override fun layerName(key: String) = key

                override fun setLayerList(l: LayerList) {
                    listNow = l
                }

                override fun keepArea() {
                    did += "keep"
                }

                override fun settings() = settingsNow

                override fun setSettings(s: AppSettings) {
                    settingsNow = s
                }

                override fun copyText(text: String) {
                    did += "copied $text"
                }

                override fun version() = "0.1.0-dev"

                override fun copyMessages(text: String) {
                    did += "copied $text"
                }

                override fun shareText(text: String) {
                    did += "shared $text"
                }

                override fun clipboardText() = clipboard

                override fun objectsChanged() {
                    did += "changed"
                }

                override fun drawItinerary(
                    mission: ostie.core.ObjectId,
                    kind: ostie.core.ItineraryKind,
                ) {
                    did += "draw $kind"
                }

                override fun editItinerary(
                    mission: ostie.core.ObjectId,
                    line: MapObject,
                ) {
                    did += "edit ${line.name}"
                }

                override fun mapsCover(place: LatLon) = true

                override fun text(
                    id: Int,
                    vararg args: Any,
                ) = "Mission ${args.firstOrNull()}"

                override fun say(text: String) {
                    did += "said $text"
                }
            },
        )

    private var clipboard: String? = null

    private var settingsNow =
        AppSettings(
            Theme.DAY,
            CoordinateFormat.MGRS,
            grid = true,
            overLock = false,
            AngleUnit.DEGREES,
            setOf(ReadoutItem.ALTITUDE, ReadoutItem.FROM_ME),
            emptySet(),
            DEFAULT_HUNTING_OFFSET,
        )

    private fun keys(vararg codes: Int) = codes.forEach { lib.handleKey(it) }

    @Test
    fun D111_standLeavesBothMenusAndEveryPointKeepsItsRingsAndSector() {
        assertEquals(6, ShortMenuLine.entries.size)
        assertTrue(menuActions().none { it.contains("hunt") })
        val o = point("Point 1", 49.801, 6.30).let { session.state().objects.getValue(it) }
        assertTrue(lib.actions(o).containsAll(listOf(SheetAction.RINGS, SheetAction.SECTOR)))
    }

    @Test
    fun F8_aPlacedMeasureHasItsOwnListAndASheetWithoutTouch() {
        val seat = point("Seat", 49.801, 6.30)
        val m =
            ostie.core.PlacedMeasures.place(
                session,
                LatLon(49.80, 6.30),
                LatLon(49.81, 6.30),
                listOf(100, 200),
                "Measure 1",
            )
        // Left and right walk the tabs: points, tracks, lines, measures.
        lib.setTab(LibraryTab.SHAPES)
        keys(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(LibraryTab.MEASURES, (lib.screen as LibraryScreen.Lists).tab)
        assertEquals(listOf(m), lib.items(LibraryTab.MEASURES).map { it.id })
        assertEquals(listOf(seat), lib.items(LibraryTab.POINTS).map { it.id })

        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        val o = lib.objectOf(m)!!
        assertEquals(
            listOf(
                SheetAction.SEE_ON_MAP,
                SheetAction.CIRCLES,
                SheetAction.TIE,
                SheetAction.RENAME,
                SheetAction.ON_MAP,
                SheetAction.DELETE,
            ),
            lib.actions(o),
        )
        // Circles: each press the next set; Tie asks the host for the point at the crosshair; Untie after a tie.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("100 200 300", lib.objectOf(m)!!.fields[Fields.RINGS])
        ostie.core.PlacedMeasures.tie(session, m, seat)
        assertEquals(SheetAction.UNTIE, lib.actions(lib.objectOf(m)!!)[2])
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertNull(lib.objectOf(m)!!.fields[Fields.TIED])
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("tie"), did)
    }

    @Test
    fun F3_eachPressOnRingsGivesTheNextAndKeepsThemOnThePoint() {
        val stand = point("Big oak", 49.801, 6.30)
        lib.openMenu(ShortMenuLine.MY_THINGS.ordinal)
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_CENTER)
        // Rings is the fourth line of a point's sheet.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            "50 100",
            session
                .state()
                .objects[stand]
                ?.fields
                ?.get(Fields.RINGS),
        )
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            "100 200",
            session
                .state()
                .objects[stand]
                ?.fields
                ?.get(Fields.RINGS),
        )
        // After the last choice, none: the field is emptied, so the point has no rings.
        repeat(ostie.core.PointRings.choices.size - 2) { keys(KeyEvent.KEYCODE_DPAD_CENTER) }
        assertEquals(
            "",
            session
                .state()
                .objects[stand]
                ?.fields
                ?.get(Fields.RINGS)
                .orEmpty(),
        )
    }

    @Test
    fun withKeysOnlyAPointIsFoundRenamedAndDeleted() {
        val near = point("Near", 49.801, 6.30)
        val far = point("Far", 49.90, 6.30)
        lib.openMenu(ShortMenuLine.MY_THINGS.ordinal)
        // My points and tracks, then the second point of the list, then its sheet.
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(LibraryScreen.Sheet(far, LibraryTab.POINTS, LibraryScreen.Lists(LibraryTab.POINTS)), lib.screen)

        // Rename is the sixth line; letters are left to the text field.
        keys(
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
        assertFalse(lib.handleKey(KeyEvent.KEYCODE_A))
        lib.setName("  Summit ")
        keys(KeyEvent.KEYCODE_ENTER)
        assertEquals("Summit", session.state().objects[far]?.name)
        assertTrue(lib.screen is LibraryScreen.Sheet)

        // Delete, the last line: the question opens on Cancel, so a slip of A deletes nothing.
        repeat(5) { keys(KeyEvent.KEYCODE_DPAD_DOWN) }
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(far in session.state().objects)
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER)
        assertFalse(far in session.state().objects)
        assertEquals(LibraryScreen.Lists(LibraryTab.POINTS), lib.screen)

        // Back twice: the short menu, then the map.
        keys(KeyEvent.KEYCODE_BACK)
        assertEquals(LibraryScreen.Menu, lib.screen)
        assertEquals(ShortMenuLine.MY_THINGS.ordinal, lib.selected)
        keys(KeyEvent.KEYCODE_BUTTON_B)
        assertNull(lib.screen)
        assertTrue(near in session.state().objects)
    }

    @Test
    fun theEyeHidesOneObjectOrAllOfThem() {
        val a = point("A", 49.801, 6.30)
        val b = point("B", 49.802, 6.30)
        lib.openMenu(ShortMenuLine.MY_THINGS.ordinal)
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_X)
        assertEquals(setOf(a), lib.hidden)
        // The line after the objects hides all of them, then shows them all again.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(setOf(a, b), lib.hidden)
        keys(KeyEvent.KEYCODE_BUTTON_X)
        assertEquals(emptySet(), lib.hidden)
        assertEquals(3, did.count { it == "redraw" })
        // Right goes to the tracks.
        keys(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(LibraryScreen.Lists(LibraryTab.TRACKS), lib.screen)
    }

    @Test
    fun theShortMenuOpensMyMapsAndTheMenuOfAllActions() {
        lib.openMenu(ShortMenuLine.MY_MAPS.ordinal)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        lib.openMenu(ShortMenuLine.ALL_ACTIONS.ordinal)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("maps", "all"), did)
    }

    @Test
    fun I3_theMapPanelWithKeysOnly() {
        lib.openLayers()
        assertEquals(LibraryScreen.Layers, lib.screen)
        // Map, Map lines, the photos: a press on a layer shows or hides it, left and right change its percent.
        assertEquals(listOf(LayerList.MAP, LayerList.LINES, photos), lib.listedLayers().map { it.key })
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(listNow.layers.first { it.key == LayerList.LINES }.shown)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(80, listNow.layers.first { it.key == photos }.percent)
        repeat(5) { keys(KeyEvent.KEYCODE_DPAD_RIGHT) }
        assertEquals(100, listNow.layers.first { it.key == photos }.percent)
        // The handle: the photos dragged to the top; the keys stay on them.
        lib.moveLayer(2, 0)
        assertEquals(listOf(photos, LayerList.MAP, LayerList.LINES), lib.listedLayers().map { it.key })
        assertEquals(0, lib.selected)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)
        // Grid, relief, contours: yes or no at each press.
        keys(
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
        assertFalse(layersNow.grid)
        assertFalse(layersNow.relief)
        assertTrue(layersNow.contours)
        // Keep this area, All my maps.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("keep", "maps"), did)
        keys(KeyEvent.KEYCODE_BACK)
        assertNull(lib.screen)
    }

    @Test
    fun I4_settingsWithKeysOnly() {
        lib.openMenu(ShortMenuLine.MY_THINGS.ordinal)
        // Settings is three lines under My points and tracks; it opens on the theme in use.
        keys(
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
        assertEquals(LibraryScreen.Settings, lib.screen)
        assertEquals(0, lib.selected)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(Theme.NIGHT, settingsNow.theme)
        // The position formats come after the three themes.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(CoordinateFormat.DECIMAL, settingsNow.format)
        // The angles come after the three formats: mils is the second.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        // Grid: yes or no at each press.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        // What is shown on the map, a page of its own: the slope, its fourth line, is switched on.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(LibraryScreen.Shown, lib.screen)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        // Sunrise is the first pill, under the readout; the offset of the light for hunting is last.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        repeat(SkyPill.entries.size) { keys(KeyEvent.KEYCODE_DPAD_DOWN) }
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BACK)
        // Back on the line it was opened from; over the lock screen is the next one.
        assertEquals(settingLines().indexOf(SettingLine.Shown), lib.selected)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            AppSettings(
                Theme.NIGHT,
                CoordinateFormat.DECIMAL,
                grid = false,
                overLock = true,
                AngleUnit.MILS,
                setOf(ReadoutItem.ALTITUDE, ReadoutItem.FROM_ME, ReadoutItem.SLOPE),
                setOf(SkyPill.SUNRISE),
                90,
            ),
            settingsNow,
        )
        // The volume keys and About are pages of text; Back comes back to their line.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(LibraryScreen.Note(SettingLine.VolumeKeys), lib.screen)
        keys(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(LibraryScreen.Note(SettingLine.About), lib.screen)
        keys(KeyEvent.KEYCODE_BACK)
        assertEquals(settingLines().indexOf(SettingLine.About), lib.selected)
        keys(KeyEvent.KEYCODE_BACK)
        assertEquals(LibraryScreen.Menu, lib.screen)
        assertEquals(ShortMenuLine.SETTINGS.ordinal, lib.selected)
    }

    @Test
    fun I4_everySettingIsWordedInBothLanguages() {
        for (dir in listOf("values", "values-fr")) {
            for (line in settingLines()) assertTrue(textOf(settingLabel(line), dir)!!.isNotBlank(), "$line in $dir")
            for (item in ReadoutItem.entries) {
                assertTrue(
                    textOf(readoutLabel(item), dir)!!.isNotBlank(),
                    "$item in $dir",
                )
            }
            for (pill in SkyPill.entries) assertTrue(textOf(pillLabel(pill), dir)!!.isNotBlank(), "$pill in $dir")
            // Over the lock screen keeps, next to its line, what it gives away.
            assertTrue(textOf(R.string.lock_screen_warning, dir)!!.isNotBlank())
            assertTrue(textOf(R.string.volume_keys_text, dir)!!.contains("Volume −"))
        }
    }

    @Test
    fun I4_thePositionFormatsWithKeysOnly() {
        val place = LatLon(49.61160, 6.13190)
        lib.openFormats(place)
        assertEquals(LibraryScreen.Formats(place), lib.screen)
        // A copies the selected format and closes.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("copied 49.61160, 6.13190"), did)
        assertNull(lib.screen)
        // X makes it the format the app shows.
        settingsNow = settingsNow.copy(format = CoordinateFormat.DECIMAL)
        lib.openFormats(place)
        assertEquals(CoordinateFormat.DECIMAL.ordinal, lib.selected)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_X)
        assertEquals(CoordinateFormat.DMS, settingsNow.format)
        assertNull(lib.screen)
        // A finger selects a line without copying it.
        lib.openFormats(place)
        lib.select(0)
        assertEquals(LibraryScreen.Formats(place), lib.screen)
        assertEquals(0, lib.selected)
    }

    private fun shape(
        kind: String,
        name: String,
        vararg places: LatLon,
    ) = Shapes.save(session, kind, name, Colours.RED, places.toList())

    @Test
    fun L1b_linesAndAreasHaveTheirOwnTabWithLengthAndSurface() {
        val line = shape(Kinds.LINE, "Line 1", LatLon(49.801, 6.30), LatLon(49.802, 6.30))
        val area = shape(Kinds.AREA, "Area 1", LatLon(49.81, 6.30), LatLon(49.82, 6.30), LatLon(49.82, 6.31))
        point("Point 1", 49.80, 6.30)
        session.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Track 1"))

        assertEquals(
            listOf(LibraryTab.POINTS, LibraryTab.TRACKS, LibraryTab.SHAPES, LibraryTab.MEASURES),
            LibraryTab.entries,
        )
        val list = items(LibraryTab.SHAPES)
        assertEquals(listOf(line, area), list.map { it.id })
        assertEquals(111.0, list[0].length!!, 1.0)
        assertNull(list[0].surface)
        // An area: its outline, closing side included, and its surface.
        assertTrue(list[1].length!! > 2_000)
        assertEquals(1_112.0 * 720.0 / 2, list[1].surface!!, 10_000.0)
        assertEquals(Colours.RED, list[1].colour)
        // Nothing else lists them.
        assertEquals(emptyList(), items(LibraryTab.POINTS).filter { it.id == line || it.id == area })
        assertTrue(
            textOf(R.string.tab_shapes)!!.isNotBlank() && textOf(R.string.tab_shapes, "values-fr")!!.isNotBlank(),
        )
    }

    @Test
    fun L1b_theSheetOfALineOrAnArea() {
        assertEquals(
            listOf("See on the map", "Rename", "Colour", "Edit the points", "On the map", "Delete"),
            sheetActions(LibraryTab.SHAPES, canDelete = true).map { textOf(it.label) },
        )
        assertFalse(SheetAction.DELETE in sheetActions(LibraryTab.SHAPES, canDelete = false))
    }

    @Test
    fun L1b_withKeysOnlyALineIsRecolouredHiddenRenamedAndDeleted() {
        val line = shape(Kinds.LINE, "Line 1", LatLon(49.801, 6.30), LatLon(49.802, 6.30))
        lib.openMenu(ShortMenuLine.MY_THINGS.ordinal)
        // My points and tracks, right twice to Lines and areas, its first line; Colour is the third line.
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(LibraryScreen.Lists(LibraryTab.SHAPES), lib.screen)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(LibraryScreen.Sheet(line, LibraryTab.SHAPES, LibraryScreen.Lists(LibraryTab.SHAPES)), lib.screen)
        keys(
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
        assertEquals(
            Colours.YELLOW,
            session
                .state()
                .objects
                .getValue(line)
                .colour,
        )
        // Past Edit the points, On the map: no.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(setOf(line), lib.hidden)
        // Delete, with the same question as a point.
        keys(
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
        assertFalse(line in session.state().objects)
        assertEquals(LibraryScreen.Lists(LibraryTab.SHAPES), lib.screen)
    }

    // --- Block X1b: send and paste mission elements as a text (F-30, ADR 0006) ---

    private fun copied(): String = did.last { it.startsWith("copied ") }.removePrefix("copied ")

    private fun readBack(text: String): List<String> =
        (PasteReader().paste(text) as PasteResult.Complete).elements.map { it.name }

    @Test
    fun X1_sendEverythingCopiesTheTextAndSaysHowManyMessages() {
        point("Near", 49.801, 6.30)
        point("Far", 49.90, 6.30)
        shape(Kinds.LINE, "Montée", LatLon(49.8, 6.3), LatLon(49.801, 6.301))
        val track = session.createObject(Kinds.TRACK, mapOf(Fields.NAME to "Trace"))
        session.update(
            track,
            mapOf(LinePath.field(0) to LinePath.encode(listOf(LatLon(49.8, 6.3), LatLon(49.81, 6.31)))),
        )
        session.createObject(Kinds.NOTE, mapOf(Fields.NOTE to "Stays here"))
        lib.openMenu(ShortMenuLine.SEND_PASTE.ordinal)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(LibraryScreen.Exchange(LibraryScreen.Menu), lib.screen)
        assertEquals(4, lib.sendable().size)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        val sent = lib.screen as LibraryScreen.Sent
        assertEquals(sent.pieces.joinToString("\n"), copied())
        assertEquals(setOf("Near", "Far", "Montée", "Trace"), readBack(copied()).toSet())
        // Share the whole text, then each message alone: A copies it, X shares it.
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("shared ${copied()}", did.last())
        if (sent.pieces.size > 1) {
            keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_X)
            assertEquals("shared ${sent.pieces[0]}", did.last())
        }
        keys(KeyEvent.KEYCODE_BACK)
        assertEquals(LibraryScreen.Exchange(LibraryScreen.Menu), lib.screen)
    }

    @Test
    fun X1_theNumberOfMessagesIsSaidInWords() {
        assertEquals("1 message", messagesText(1, "values"))
        assertEquals("2 messages", messagesText(2, "values"))
        assertEquals("1 message", messagesText(1, "values-fr"))
        assertEquals("2 messages", messagesText(2, "values-fr"))
        for (id in listOf(
            R.string.send_paste,
            R.string.send_everything,
            R.string.choose_what_to_send,
            R.string.paste_a_text,
        )) {
            assertTrue(textOf(id)!!.isNotBlank())
            assertTrue(textOf(id, "values-fr")!!.isNotBlank())
        }
    }

    @Test
    fun X1_chooseWhatToSendWithKeysOnly() {
        point("Near", 49.801, 6.30)
        point("Far", 49.90, 6.30)
        lib.openMenu(ShortMenuLine.SEND_PASTE.ordinal)
        keys(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(lib.screen is LibraryScreen.Choose)
        // The second line is ticked with A, then the last line sends what is ticked.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        repeat(3) { keys(KeyEvent.KEYCODE_DPAD_DOWN) }
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(lib.screen is LibraryScreen.Sent)
        assertEquals(listOf("Far"), readBack(copied()))
    }

    @Test
    fun X1_theListsLeadToSendOrPaste() {
        point("A", 49.801, 6.30)
        lib.openMenu(ShortMenuLine.MY_THINGS.ordinal)
        // One object, Hide all, then Send or paste.
        keys(
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
        assertEquals(LibraryScreen.Exchange(LibraryScreen.Lists(LibraryTab.POINTS)), lib.screen)
        keys(KeyEvent.KEYCODE_BACK)
        assertEquals(LibraryScreen.Lists(LibraryTab.POINTS), lib.screen)
    }

    @Test
    fun X1_pasteInTheWrongOrderAMissingPieceThenAddAndUndo() {
        val other =
            run {
                var t = 1L
                Session.create("Other", AuthorId("ami"), HybridClock(AuthorId("ami")) { t++ })
            }
        repeat(12) {
            other.createObject(
                Kinds.POI,
                mapOf(
                    Fields.NAME to "Point numéro $it",
                    Fields.LAT to "49.8$it",
                    Fields.LON to "6.3$it",
                ),
            )
        }
        val pieces =
            PasteFormat.write(
                other
                    .state()
                    .objects.values
                    .mapNotNull {
                        ostie.core.paste.PasteObjects
                            .element(it)
                    },
            )
        assertTrue(pieces.size >= 2)
        val mine = point("Point numéro 0", 49.80, 6.30)

        // Every piece but the first, last one first.
        clipboard = "Voilà : " + pieces.drop(1).reversed().joinToString("\n")
        lib.openMenu(ShortMenuLine.SEND_PASTE.ordinal)
        keys(
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
        val waiting = (lib.screen as LibraryScreen.Paste).result
        assertEquals(PasteResult.Waiting(pieces.size, missing = listOf(1), damaged = emptyList()), waiting)

        // The missing piece, then Paste again.
        clipboard = pieces.first()
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        val preview = (lib.screen as LibraryScreen.Paste).preview!!
        assertEquals(11, preview.toAdd.size)
        assertEquals(listOf("Point numéro 0"), preview.already.map { it.name })

        // Add: the phone is the creator of what it added; Undo takes it all back.
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        val added = (lib.screen as LibraryScreen.Added).ids
        assertEquals(12, session.state().objects.size)
        assertTrue(added.all { session.mayDecide(it) })
        assertTrue("changed" in did)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            listOf(mine),
            session
                .state()
                .objects.keys
                .toList(),
        )
        assertNull(lib.screen)
    }

    @Test
    fun X1_aTextSharedToOstieOpensItsPreview() {
        val text =
            PasteFormat.write(
                listOf(ostie.core.paste.PasteElement(Kinds.POI, "Source", listOf(LatLon(49.8, 6.3)))),
            )
        lib.pasteText(text.single())
        val s = lib.screen as LibraryScreen.Paste
        assertEquals(listOf("Source"), s.preview!!.toAdd.map { it.name })
        // Nothing on the clipboard: said, nothing added.
        clipboard = "Rendez-vous à 8 h"
        lib.pasteText(null)
        assertEquals(PasteResult.NothingFound, (lib.screen as LibraryScreen.Paste).result)
    }

    private fun messagesText(
        n: Int,
        dir: String,
    ): String {
        val xml = java.io.File("src/main/res/$dir/strings.xml").readText()
        val block =
            Regex(
                """<plurals name="messages">(.*?)</plurals>""",
                RegexOption.DOT_MATCHES_ALL,
            ).find(xml)!!.groupValues[1]
        val quantity = if (n == 1) "one" else "other"
        return Regex(
            """<item quantity="$quantity">([^<]*)</item>""",
        ).find(block)!!.groupValues[1].replace("%1\$d", "$n")
    }

    @Test
    fun F5_aMissionIsPreparedWithKeysOnly() {
        val up = Shapes.save(session, Kinds.LINE, "Up", Colours.RED, listOf(LatLon(49.80, 6.30), LatLon(49.81, 6.30)))
        val farm =
            Shapes.save(
                session,
                Kinds.LINE,
                "Farm",
                Colours.RED,
                listOf(LatLon(49.81, 6.30), LatLon(49.81, 6.31)),
            )
        // Missions is the first line of the short menu; a new mission opens on its first line.
        lib.openMenu()
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(MissionScreen.All, lib.screen)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        val m = lib.missions.all().single()
        assertEquals("Mission 1", m.name)
        assertEquals(MissionScreen.Open(m.id), lib.screen)

        // Add an itinerary starts on Main; Draw it at the crosshair hands over to the map.
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(MissionScreen.Add(m.id, ostie.core.ItineraryKind.MAIN), lib.screen)
        repeat(3) { keys(KeyEvent.KEYCODE_DPAD_DOWN) }
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("draw MAIN", did.last())
        assertNull(lib.screen)
        ostie.core.Missions.add(session, m.id, ostie.core.ItineraryKind.MAIN, up)

        // Then a return taken from my lines: the kind, then *Take one of my lines*, then the line.
        lib.missions.open(m.id)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(MissionScreen.Add(m.id, ostie.core.ItineraryKind.RETURN), lib.screen)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(farm), lib.missions.lineChoices(m.id).map { it.id })
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        val now = lib.missions.mission(m.id)!!
        assertEquals(listOf(up, farm), now.itineraries.map { it.line })
        assertEquals(MissionScreen.Open(m.id), lib.screen)
        assertEquals(lib.missions.lines(now).indexOf(MissionLine.AddWay), lib.selected)

        // The day of leaving: right is a day later; the pace, each press the next.
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
        val leave = lib.missions.mission(m.id)!!.leave!!
        keys(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(leave - 24 * 3_600_000L, lib.missions.mission(m.id)!!.leave, "a day, summer time aside")
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(ostie.core.Pace.FAST, lib.missions.mission(m.id)!!.pace)

        // The main's sheet: its kind, reversed, its points edited at the crosshair.
        lib.missions.open(m.id)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(MissionScreen.Sheet(m.id, up), lib.screen)
        keys(
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
        assertEquals(
            49.81,
            LinePath
                .decode(
                    session
                        .state()
                        .objects
                        .getValue(up)
                        .fields,
                ).first()
                .lat,
            1e-9,
        )
        keys(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("edit Up", did.last())

        // Before you go is the last row, the button under the list; Back comes to it again.
        lib.missions.open(m.id)
        repeat(20) { keys(KeyEvent.KEYCODE_DPAD_DOWN) }
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(MissionScreen.BeforeYouGo(m.id), lib.screen)
        keys(KeyEvent.KEYCODE_BACK)
        assertEquals(MissionScreen.Open(m.id), lib.screen)

        // Delete asks first, on Cancel; the lines stay.
        keys(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(MissionScreen.Delete(m.id), lib.screen)
        keys(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(lib.missions.all().isEmpty())
        assertTrue(up in session.state().objects && farm in session.state().objects)
        assertEquals(MissionScreen.All, lib.screen)
    }

    @Test
    fun G1_theExplainingScreenIsALineOfSettingsAndConfirmGoesBackThere() {
        lib.openSettings()
        lib.show(LibraryScreen.Settings, settingLines().indexOf(SettingLine.Explain))
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(LibraryScreen.Explain(fromSettings = true), lib.screen)
        keys(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(LibraryScreen.Settings, lib.screen)
        assertEquals(settingLines().indexOf(SettingLine.Explain), lib.selected)
    }

    @Test
    fun G1_upAndDownScrollAPageOfTextInsteadOfSelecting() {
        lib.show(LibraryScreen.Explain(fromSettings = false), 0)
        keys(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(1, lib.textScroll)
        assertEquals(0, lib.selected)
        lib.show(LibraryScreen.Note(SettingLine.About), 0)
        assertEquals(0, lib.textScroll)
        keys(KeyEvent.KEYCODE_VOLUME_DOWN)
        assertEquals(1, lib.textScroll)
        assertEquals(LibraryScreen.Note(SettingLine.About), lib.screen)
    }

    @Test
    fun G1_atFirstStartClosingTheScreenOffersTheFirstMapOnce() {
        var offered = 0
        lib.afterExplain = { offered++ }
        lib.show(LibraryScreen.Explain(fromSettings = false), 0)
        keys(KeyEvent.KEYCODE_BACK)
        assertEquals(null, lib.screen)
        assertEquals(1, offered)
        lib.show(LibraryScreen.Explain(fromSettings = false), 0)
        lib.close()
        assertEquals(1, offered)
    }

    @Test
    fun F6c_sendTheMissionCopiesItsTextAndBackGoesToTheMission() {
        val up = shape(Kinds.LINE, "Up", LatLon(49.80, 6.30), LatLon(49.81, 6.30))
        val back = shape(Kinds.LINE, "Back", LatLon(49.81, 6.30), LatLon(49.80, 6.30))
        val m = Missions.create(session, "Mission 1")
        Missions.add(session, m, ItineraryKind.MAIN, up)
        Missions.add(session, m, ItineraryKind.RETURN, back)
        lib.sendMission(m)
        val sent = lib.screen as LibraryScreen.Sent
        assertEquals(sent.pieces.joinToString("\n"), copied())
        val elements = (PasteReader().paste(copied()) as PasteResult.Complete).elements
        assertEquals(setOf("Up", "Back", "Mission 1"), elements.map { it.name }.toSet())
        assertEquals(
            listOf(ItineraryKind.MAIN, ItineraryKind.RETURN),
            elements
                .last()
                .mission
                ?.itineraries
                ?.map { it.first },
        )
        lib.back()
        assertEquals(MissionScreen.Open(m), lib.screen)
    }
}
