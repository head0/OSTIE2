package ostie.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.drawable.BitmapDrawable
import android.hardware.GeomagneticField
import android.hardware.input.InputManager
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.maps.widgets.CompassView
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection
import ostie.core.Colours
import ostie.core.Fields
import ostie.core.Following
import ostie.core.ItineraryKind
import ostie.core.Kinds
import ostie.core.LinePath
import ostie.core.MapObject
import ostie.core.Missions
import ostie.core.ObjectId
import ostie.core.PlacedMeasures
import ostie.core.PointEdits
import ostie.core.PointRings
import ostie.core.PointSector
import ostie.core.PointSymbols
import ostie.core.Sector
import ostie.core.Session
import ostie.core.Shapes
import ostie.core.TrackRecorder
import ostie.core.app.Explain
import ostie.core.app.LastView
import ostie.core.app.Numbers
import ostie.core.app.PathRelief
import ostie.core.app.ReadoutItem
import ostie.core.app.SkyPill
import ostie.core.app.Walking
import ostie.core.app.length
import ostie.core.design.MapColours
import ostie.core.grid.AngleUnit
import ostie.core.grid.CoordinateFormat
import ostie.core.grid.LatLon
import ostie.core.grid.RangeRings
import ostie.core.grid.Readout
import ostie.core.grid.UtmProjection
import ostie.core.map.ChooserState
import ostie.core.map.LayerList
import ostie.core.map.MapFile
import ostie.core.map.MapInfo
import ostie.core.map.MapLayers
import ostie.core.map.MapStyle
import ostie.core.map.OpenSources
import ostie.core.map.Slope
import ostie.core.map.SourceFile
import ostie.core.map.Terrain
import ostie.core.module.BuiltinModules
import ostie.core.search.Hit
import ostie.core.search.Place
import ostie.core.search.Search
import ostie.core.sky.DEFAULT_HUNTING_OFFSET
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * The only screen of V0.1 so far: the map, the current session, and the physical buttons
 * wired to the module registry.
 *
 * The session is used from the main thread only (D-21).
 */
class MainActivity : ComponentActivity() {
    private lateinit var mapView: MapView
    private var map: MapLibreMap? = null

    /** The session and the track being recorded outlive the screen (B2). */
    private val keeper by lazy { TrackService.keeper(this) }
    private val session: Session get() = keeper.session
    private val registry = BuiltinModules.registry()
    private var position by mutableStateOf<MapPosition?>(null)
    private var search by mutableStateOf<SearchState?>(null)
    private var coordinateFormat by mutableStateOf(CoordinateFormat.MGRS)

    // Read from the preferences in onCreate, like the format.
    private var readoutChoice by mutableStateOf(ReadoutChoice(AngleUnit.DEGREES, emptySet()))
    private var myLocation by mutableStateOf<LatLon?>(null)
    private var sky by mutableStateOf(SkyChoice(emptySet(), DEFAULT_HUNTING_OFFSET))

    // Where the sun and moon are computed, to about a kilometre so as not to compute at every movement.
    private var skyPlace by mutableStateOf<SkyPlace?>(null)
    private var navTarget by mutableStateOf<LatLon?>(null)

    /** The mission being followed (F6a); its file keeps it across a kill of the process. */
    private val follower by lazy {
        Follower(File(filesDir, "following"), {
            session
        }, ::alongPath, { at, day -> library.missions.dark(at, day) }, ::magneticBearing)
    }

    /** Where the top of the screen points, in degrees from magnetic north; `null` without a compass. */
    private var heading by mutableStateOf<Int?>(null)

    /** Map work waits for OSTIE to be on screen (audit, finding 4); its waits are logged for the S7. */
    private val onScreen = OnScreen { Log.i(TAG, it) }

    private val maps by lazy { MapFiles(this) }
    private val stack by lazy { MapStack(maps) }

    /** A gamepad is connected (D-59): the letters of its buttons are shown on the screen only then. */
    private var gamepad by mutableStateOf(false)
    private val deviceListener =
        object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                gamepad = gamepadConnected()
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                gamepad = gamepadConnected()
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                gamepad = gamepadConnected()
            }
        }

    override fun onDestroy() {
        keeper.onSaveFailed = {}
        (getSystemService(INPUT_SERVICE) as InputManager).unregisterInputDeviceListener(deviceListener)
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Numbers on screen take the decimal mark of the language of the words (U3): 1,9 km in French.
        Numbers.decimalMark = getString(R.string.decimal_mark).first()
        SymbolIcons.resources = resources
        MapLibre.getInstance(this)
        // The unreadable file stays on the phone: say so rather than start again without a word.
        if (keeper.unreadable > 0) toast(getString(R.string.session_unreadable))
        keeper.unreadable = 0
        keeper.onSaveFailed = { runOnUiThread { toast(getString(R.string.session_save_failed)) } }
        restore(savedInstanceState)
        readoutChoice =
            ReadoutChoice(
                AngleUnit.read(prefs.getString(ANGLES_KEY, null)),
                ReadoutItem.entries
                    .filter { it.shown(if (prefs.contains(it.key)) prefs.getBoolean(it.key, false) else null) }
                    .toSet(),
            )
        sky =
            SkyChoice(
                SkyPill.entries.filter { prefs.getBoolean(it.key, false) }.toSet(),
                prefs.getInt(HUNTING_OFFSET_KEY, DEFAULT_HUNTING_OFFSET),
            )
        coordinateFormat =
            CoordinateFormat.entries.firstOrNull { it.name == prefs.getString(FORMAT_KEY, null) }
                ?: CoordinateFormat.MGRS

        applyLockScreen()
        Look.palette = palette(themeSetting.theme)
        paintBars()
        mapView = MapView(this)
        mapView.onCreate(savedInstanceState)
        lifecycle.addObserver(MapViewLifecycle(mapView))
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = onScreen.set(true)

                override fun onStop(owner: LifecycleOwner) = onScreen.set(false)
            },
        )
        mapView.getMapAsync(::onMapReady)

        gamepad = gamepadConnected()
        (getSystemService(INPUT_SERVICE) as InputManager).registerInputDeviceListener(deviceListener, null)
        // The frame of *Keep this area* follows the cut shown in My maps.
        lifecycleScope.launch {
            snapshotFlow { (mapsPanel.state as? ChooserState.Cutting)?.area }.collect {
                map?.style?.getSourceAs<GeoJsonSource>(FRAME_SOURCE)?.setGeoJson(keepFrame())
            }
        }
        // The map narrows beside a side panel (block I3): the grid numbers follow its new edges.
        mapView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateGrid() }

        // Following goes on after the process was killed (F6a): the banner comes back with the first fix.
        follower.onGone = {
            toast(getString(R.string.follow_gone), Toast.LENGTH_LONG)
            followChanged()
        }
        follower.restore()
        followUpdate()
        setContent {
            CompositionLocalProvider(LocalGamepad provides gamepad) {
                MapScreen(
                    mapView,
                    position,
                    mapsPanel,
                    search = search,
                    onOpenSearch = ::openSearch,
                    onQuery = ::setQuery,
                    onSelectHit = ::selectHit,
                    onGoToHit = ::goToHit,
                    onCloseSearch = { search = null },
                    nav = navInfo(),
                    follow = follower.info,
                    followArrow = follower.info?.bearing?.let { b -> heading?.let { h -> (b - h).toFloat() } },
                    followTucked = follower.tucked,
                    onTuckFollow = { follower.tucked = !follower.tucked },
                    onOpenFollow = { library.show(MissionScreen.Following, 0) },
                    onRecenter = ::recenter,
                    onOpenFormats = ::openFormats,
                    measure = measure,
                    terrain = terrain,
                    onPlaceMeasure = { placeMeasure(it) },
                    onStopMeasure = { toggleMeasure() },
                    menuGroups = menuGroups(),
                    menuLines = menu?.let { menuActions().map { menuLine(it, menuState()) } },
                    menuSelected = menu ?: 0,
                    onOpenMenu = ::openMenu,
                    onChooseMenu = ::chooseMenu,
                    onCloseMenu = { menu = null },
                    symbols = symbols,
                    onSelectSymbol = { symbols = symbols?.copy(selected = it) },
                    onGlyph = { if (it.length <= MAX_GLYPH) symbols = symbols?.copy(glyph = it) },
                    onChooseSymbol = ::chooseSymbol,
                    onDeletePoint = ::deletePoint,
                    onCloseSymbols = { symbols = null },
                    fromMe = fromMe,
                    readout = readoutChoice,
                    sky = sky,
                    skyPlace = skyPlace,
                    wheel = wheel,
                    onOpenWheel = { openWheel(keys = false) },
                    onChooseWheel = ::chooseWheel,
                    onCloseWheel = { wheel = null },
                    onZoom = { by -> map?.animateCamera(CameraUpdateFactory.zoomBy(by)) },
                    onOpenMaps = ::openLayers,
                    onPanelsMeasured = ::panelsMeasured,
                    library = library,
                    draw = draw,
                    formatPlace = { coordinateFormat.format(it) },
                    fromMeTo = ::fromMeTo,
                    walk = ::walkMinutes,
                    along = ::alongPath,
                )
            }
        }
        // After setContent, which replaces whatever the window held.
        addContentView(keyCatcher, ViewGroup.LayoutParams(1, 1))
        installOpenedMap(intent)
        pasteSharedText(intent)
    }

    /** OSTIE was asked to open a file while already running ("Open with OSTIE"). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        installOpenedMap(intent)
        pasteSharedText(intent)
    }

    /** A text shared to OSTIE from a messaging app (block X1): read like a paste, its preview shown. */
    private fun pasteSharedText(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        setIntent(Intent())
        closePanels()
        keyCatcher.requestFocus()
        library.pasteText(text)
    }

    // --- Maps (F-01, D-23) ---

    private fun installOpenedMap(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        // Handled once: the same intent comes back if Android restarts the app.
        setIntent(Intent())
        installMap(uri)
    }

    // Any file type: Android knows no type for map files, the app checks what it is given.
    private val pickMap =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) installMap(uri) }

    private fun installMap(uri: Uri) {
        lifecycleScope.launch {
            // A map source file (C7a) is a small text file; a map is not text.
            val start = withContext(Dispatchers.IO) { maps.readStart(uri, SourceFile.MAX_BYTES + 1) }
            if (start != null) {
                when (MapFile.opened(start)) {
                    MapFile.Opened.SOURCE -> return@launch addSourceFile(start)
                    // An MBTiles file (C7b) is an SQLite database.
                    MapFile.Opened.MBTILES -> return@launch importMbtiles(uri)
                    MapFile.Opened.MAP -> Unit
                }
            }
            toast(getString(R.string.map_copying))
            val result = withContext(Dispatchers.IO) { maps.install(uri) }
            when (result) {
                MapFiles.InstallResult.INSTALLED -> {
                    toast(getString(R.string.map_installed))
                    loadStyle(moveToMap = true)
                }
                MapFiles.InstallResult.NOT_A_MAP -> toast(getString(R.string.not_a_map))
                MapFiles.InstallResult.DAMAGED -> toast(getString(R.string.map_damaged))
                MapFiles.InstallResult.FAILED -> toast(getString(R.string.map_copy_failed))
            }
        }
    }

    /**
     * C7a, for everyone since D-72. The answer shows in the Maps screen, where a long message is read
     * whole (a toast cuts it at two lines).
     */
    private fun addSourceFile(bytes: ByteArray) {
        closePanels()
        keyCatcher.requestFocus()
        when (val read = SourceFile.read(bytes)) {
            is SourceFile.Result.Bad -> mapsPanel.open(getString(sourceProblem(read.problem)))
            is SourceFile.Result.Good -> mapsPanel.addFromFile(read.source)
        }
    }

    /** C7b, for everyone since D-72, like a source file. */
    private fun importMbtiles(uri: Uri) {
        closePanels()
        keyCatcher.requestFocus()
        mapsPanel.importMbtiles(uri)
    }

    private fun sourceProblem(problem: SourceFile.Problem) =
        when (problem) {
            SourceFile.Problem.TOO_LARGE -> R.string.source_file_too_large
            SourceFile.Problem.FORBIDDEN -> R.string.source_file_forbidden
            SourceFile.Problem.NOT_A_SOURCE -> R.string.source_file_not_a_source
            SourceFile.Problem.NO_NAME -> R.string.source_file_no_name
            SourceFile.Problem.NO_ADDRESS -> R.string.source_file_no_address
            SourceFile.Problem.BAD_ADDRESS -> R.string.source_file_bad_address
            SourceFile.Problem.BAD_ZOOMS -> R.string.source_file_bad_zooms
        }

    /**
     * Draws the world map, the installed maps on top of it (D-53), then the points. With `moveToMap`,
     * also frames the upper map, or a wide view when there is none; otherwise the view stays where
     * the user left it.
     */
    private suspend fun loadStyle(moveToMap: Boolean) {
        moveWanted = moveWanted || moveToMap
        // Not cancelled with its caller (the Maps screen closing): a skipped older change relies on it.
        lifecycleScope.launch { mapChanges.run { drawMaps() } }.join()
    }

    /** One drawing at a time, the last asked for wins (audit, finding 8): the order drawn is the order listed. */
    private val mapChanges = LatestOnly()

    /** A drawing skipped for a newer one passes its framing on. Main thread only. */
    private var moveWanted = false

    private suspend fun drawMaps() {
        onScreen.await("Drawing the maps")
        val m = map ?: return
        drawnLater?.cancel()
        val style =
            withContext(Dispatchers.IO) {
                // Written each time, so that its date is the start of this drawing.
                drawing.writeText("")
                val template = assets.open("map/style.json").bufferedReader().use { it.readText() }
                val contoursLayers = assets.open("map/contours-layers.json").bufferedReader().use { it.readText() }
                val night = assets.open("map/night.json").bufferedReader().use { it.readText() }
                val world = maps.world()
                // The altitudes are read from the same files the hillshade is drawn from.
                stack.load()
                // What was read of the relief may be out of date: a region downloaded since fills a gap.
                synchronized(walks) { walks.clear() }
                // A source of images met for the first time gets its line in the Map panel (D-104).
                val sourced = stack.sourced
                layersSetting.list = layersSetting.list.withSources(sourced.filter { !it.map.vector }.map { it.source })
                val installed = layersSetting.list.arranged(sourced)
                if (world == null && installed.isEmpty()) {
                    null
                } else {
                    MapStyle.compose(
                        template,
                        world?.absolutePath,
                        installed,
                        contoursLayers,
                        viewSetting.relief,
                        viewSetting.contours,
                        themeSetting.theme.map,
                        night,
                    )
                }
            }
        // The screen may have gone off while the files were read.
        onScreen.await("Drawing the maps")
        if (style == null) toast(getString(R.string.no_map_found))
        m.setStyle(Style.Builder().fromJson(style ?: EMPTY_STYLE)) {
            it.addGrid()
            updateGrid()
            // Tracks, then the lines and areas drawn by hand, then the points on top (block L1).
            it.addTracks(TRACKS_SOURCE, trackFeatures())
            it.addShapes(SHAPES_SOURCE, shapeFeatures(shapes(), ways(), follower.info?.line))
            it.addShapes(DRAFT_SOURCE, draftFeatures(draw.state))
            it.addShapes(EDIT_LIVE_SOURCE, editLiveFeatures(draw.state, crosshair()))
            it.addSectors(SECTORS_SOURCE, sectorsNow(), resources.displayMetrics.density)
            it.addPointRings(RINGS_SOURCE, ringFeatures(pois()))
            it.addPlacedMeasures(PLACED_SOURCE, placedNow())
            it.addPoints(POINTS_SOURCE, pois(), resources.displayMetrics.density)
            it.addLine(
                FRAME_SOURCE,
                MapColours.FRAME,
                MapColours.FRAME_WIDTH,
                keepFrame(),
                arrayOf(MapColours.FRAME_DASH, MapColours.FRAME_GAP),
            )
            it.addMeasure(MEASURE_SOURCE)
            updateMeasure()
            it.addLine(
                FOLLOW_SOURCE,
                MapColours.FOLLOW_GUIDE,
                MapColours.FOLLOW_GUIDE_WIDTH,
                lineFeatures(listOfNotNull(follower.info?.guide?.takeIf { g -> g.size > 1 })),
                arrayOf(MapColours.WAY_DASH, MapColours.WAY_GAP),
            )
            it.addTarget(TARGET_SOURCE, navTarget)
            it.addMe(ME_SOURCE, resources.displayMetrics.density)
            moveMe()
            // The new style is on screen: the files of the maps it no longer reads can go.
            lifecycleScope.launch(Dispatchers.IO) { maps.removeRetired() }
            drawnLater =
                lifecycleScope.launch {
                    delay(DRAWING_MS)
                    // On this thread: a deletion that came later would remove the mark of the next drawing.
                    drawing.delete()
                }
        }
        if (moveWanted) {
            moveWanted = false
            moveTo(stack.topInfo)
        }
    }

    // --- Safe start (D-63) ---

    /**
     * Present from the moment the maps are read until they are drawn: the map library may crash the
     * whole app on a map file, beyond reach (audit, finding 2). Still there at the next start, after
     * a crash, it means the drawing killed OSTIE.
     */
    private val drawing by lazy { File(filesDir, "drawing") }

    /**
     * Removes [drawing] a while after the style is up. The map library opens every map file at once,
     * when the style loads. It never says "all drawn": a few glyph ranges the style asks for are not
     * in the app, so the map is never complete, and never idle.
     */
    private var drawnLater: Job? = null

    /**
     * Once per process: if the previous one crashed while drawing, the map added last is left out
     * (D-63). A start the user cut short (closed from the recent apps, stopped from the settings)
     * is not a crash: nothing is left out. Returns the name of the map left out, or `null`.
     */
    private fun leaveOutAfterCrash(): String? {
        if (safeStartDone) return null
        safeStartDone = true
        val unfinished = drawing.exists()
        val exit =
            (getSystemService(ACTIVITY_SERVICE) as ActivityManager)
                .getHistoricalProcessExitReasons(packageName, 0, 1)
                .firstOrNull()
        val crashed =
            exit != null &&
                exit.reason in listOf(ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE) &&
                exit.timestamp >= drawing.lastModified()
        return maps.leaveOutAfterCrash(unfinished, crashed)
    }

    private fun moveTo(region: MapInfo?) {
        val m = map ?: return
        if (region == null) {
            m.cameraPosition = WIDE_VIEW
            updatePosition()
            return
        }
        val frame = region.frame
        if (frame == null) {
            // A map of one point or one line: no rectangle to frame (D-63).
            val centre = LatLng(region.centre.lat, region.centre.lon)
            m.cameraPosition =
                CameraPosition
                    .Builder()
                    .target(centre)
                    .zoom(region.maxZoom.toDouble())
                    .build()
        } else {
            val (southWest, northEast) = frame
            val bounds = LatLngBounds.from(northEast.lat, northEast.lon, southWest.lat, southWest.lon)
            m.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, FRAME_PADDING_PX))
        }
        updatePosition()
    }

    // --- Map chooser (D-23) ---

    /**
     * An invisible view that holds the focus while a panel is open. After a touch, Android uses
     * the first arrow key to find a view to focus and swallows it; with the focus already held,
     * that first press reaches the panel.
     */
    private val keyCatcher by lazy {
        View(this).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            defaultFocusHighlightEnabled = false
        }
    }

    /** One panel at a time: every panel that opens starts here. */
    private fun closePanels() {
        mapsPanel.close()
        search = null
        menu = null
        symbols = null
        wheel = null
        library.close()
        draw.finish()
    }

    /** The Maps screen (D-29): its list, its steps and its downloads live in [MapsController]. */
    private val mapsPanel by lazy {
        MapsController(
            this,
            maps,
            ::seenArea,
            { pickMap.launch(arrayOf("*/*")) },
            onInstalled = { notice ->
                // A cut with holes says so, and long enough to be read (D-63, audit finding 6).
                if (notice == null) toast(getString(R.string.map_installed)) else toast(notice, Toast.LENGTH_LONG)
                loadStyle(moveToMap = true)
            },
            onChanged = { loadStyle(moveToMap = false) },
            onScreen = onScreen,
        )
    }

    /** Volume − (D-59): the top map goes under the others, so each map comes up in turn. */
    private fun nextMapOnTop() {
        lifecycleScope.launch {
            val name = withContext(Dispatchers.IO) { maps.nextOnTop() }
            if (name == null) {
                toast(getString(R.string.map_only_one))
            } else {
                loadStyle(moveToMap = false)
                // Replaces the previous one: after fast presses the message names the map on top now, not one queued behind.
                mapOnTopToast?.cancel()
                mapOnTopToast =
                    Toast
                        .makeText(
                            this@MainActivity,
                            getString(R.string.map_next_on_top, name),
                            Toast.LENGTH_SHORT,
                        ).also {
                            it.show()
                        }
            }
        }
    }

    private var mapOnTopToast: Toast? = null

    private fun openChooser() {
        closePanels()
        keyCatcher.requestFocus()
        mapsPanel.open()
    }

    /** What the map shows now: the area a map source is cut to (F-25). */
    private fun seenArea(): SeenArea? {
        val m = map ?: return null
        val seen = m.projection.visibleRegion.latLngBounds
        return runCatching {
            SeenArea(
                LatLon(seen.latitudeSouth, seen.longitudeWest),
                LatLon(seen.latitudeNorth, seen.longitudeEast),
                m.cameraPosition.zoom,
            )
        }.getOrNull()
    }

    // --- Search and go to (F-21) ---

    private fun openSearch() {
        closePanels()
        // Opened again each time: the maps, and their names, may have changed since.
        stack.openNames()
        search = SearchState(hits = find(""))
    }

    private fun setQuery(query: String) {
        search = SearchState(query, find(query))
    }

    /** The place under the crosshair. */
    private fun crosshair(): LatLon? {
        val target = map?.cameraPosition?.target?.wrap() ?: return null
        return runCatching { LatLon(target.latitude, target.longitude) }.getOrNull()
    }

    /**
     * Coordinates read from `query`, the user's own points, then the places, streets and addresses
     * of the region map, measured from the centre of the view.
     */
    private fun find(query: String): List<Hit> {
        val near = crosshair() ?: return emptyList()
        val places =
            session
                .state()
                .objects.values
                .filter { it.kind == Kinds.POI }
                .mapNotNull { o -> runCatching { Place(o.name!!, LatLon(o.lat!!, o.lon!!)) }.getOrNull() }
        // shortcut: the names file is read on the main thread, a few milliseconds per key typed;
        // move it off if typing ever stutters on a slow phone.
        val named = stack.findNames(query, near, MAX_HITS)
        return (Search.find(query, near, places) + named).take(MAX_HITS)
    }

    private fun selectHit(index: Int) {
        val state = search ?: return
        if (state.hits.isNotEmpty()) search = state.copy(selected = index.coerceIn(0, state.hits.lastIndex))
    }

    /** Centres the map on the result, under the crosshair, and closes the search. */
    private fun goToHit(index: Int) {
        val hit = search?.hits?.getOrNull(index) ?: return
        search = null
        goTo(hit.position)
    }

    private fun goTo(place: LatLon) {
        val m = map ?: return
        val zoom = maxOf(m.cameraPosition.zoom, GO_TO_MIN_ZOOM)
        m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(place.lat, place.lon), zoom))
    }

    // --- Coordinate formats (F-23) ---

    private val prefs by lazy { getSharedPreferences("ostie", MODE_PRIVATE) }

    /** The position under the crosshair in every format, in the panel of the short menu (block I4). */
    private fun openFormats() {
        val place = crosshair() ?: return
        closePanels()
        keyCatcher.requestFocus()
        library.openFormats(place)
    }

    /** What Settings shows: each value read where it is saved. */
    private fun appSettings() =
        AppSettings(
            themeSetting.theme,
            coordinateFormat,
            gridSetting.shown,
            lockScreenSetting.on,
            readoutChoice.angles,
            readoutChoice.items,
            sky.pills,
            sky.huntingOffset,
        )

    private fun setAppSettings(a: AppSettings) {
        if (a.theme != themeSetting.theme) {
            themeSetting.theme = a.theme
            Look.palette = palette(a.theme)
            paintBars()
            paintCompass()
            // The map has its own night colours (D-77): drawn again, where it is, with what is on it.
            lifecycleScope.launch { loadStyle(false) }
        }
        if (a.format != coordinateFormat) {
            coordinateFormat = a.format
            prefs.edit().putString(FORMAT_KEY, coordinateFormat.name).apply()
            updatePosition()
        }
        if (a.angles != readoutChoice.angles || a.readout != readoutChoice.items) {
            readoutChoice = ReadoutChoice(a.angles, a.readout)
            prefs
                .edit()
                .putString(ANGLES_KEY, a.angles.name)
                .apply { ReadoutItem.entries.forEach { putBoolean(it.key, it in a.readout) } }
                .apply()
            // The slope is only read while it is shown.
            updatePosition()
        }
        if (a.pills != sky.pills || a.huntingOffset != sky.huntingOffset) {
            sky = SkyChoice(a.pills, a.huntingOffset)
            prefs
                .edit()
                .putInt(HUNTING_OFFSET_KEY, a.huntingOffset)
                .apply { SkyPill.entries.forEach { putBoolean(it.key, it in a.pills) } }
                .apply()
        }
        if (a.grid != gridSetting.shown) toggleGrid()
        if (a.overLock != lockScreenSetting.on) {
            lockScreenSetting.on = a.overLock
            applyLockScreen()
        }
    }

    private fun copyText(text: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("OSTIE", text))
        toast(getString(R.string.position_copied, text))
    }

    // --- My position (F-02) and navigation to a point (F-04) ---

    private val locationManager by lazy { getSystemService(LocationManager::class.java) }
    private val askLocation =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startLocation()
            // Refused: the mission's track name must not stay for the next track started by hand.
            if (!granted) trackName = null
            // A track waiting for the position goes on off screen too.
            if (granted) {
                if (trackWhenAllowed) {
                    toggleTrack()
                } else {
                    recordOffScreen()
                }
            }
            trackWhenAllowed = false
        }
    private val onLocation =
        LocationListener { fix ->
            val first = myLocation == null
            myLocation = runCatching { LatLon(fix.latitude, fix.longitude) }.getOrNull()
            moveMe()
            // The compass starts with the first fix, for the wedge of my position (U4).
            if (first) updateCompass()
            updateFromMe()
            myLocation?.let(track::record)
            followUpdate()
        }

    private val compass by lazy {
        Compass(this) {
            if (it != heading) {
                heading = it
                moveMe()
            }
        }
    }

    /**
     * My position, with its wedge turned to true north: the compass gives the magnetic heading, the World Magnetic
     * Model the declination (U4).
     */
    private fun moveMe() {
        val me = myLocation
        val trueHeading =
            if (me == null) {
                null
            } else {
                heading?.let { (it + declination(me) + 360.0) % 360.0 }
            }
        map?.style?.getSourceAs<GeoJsonSource>(ME_SOURCE)?.setGeoJson(meFeature(me, trueHeading))
    }

    private fun hasLocationPermission() =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** GPS only: nothing is asked from the network (offline, and nothing leaves the phone). */
    @SuppressLint("MissingPermission")
    private fun startLocation() {
        if (!hasLocationPermission()) return
        // A device without GPS has no such provider: the app then simply has no position.
        runCatching { locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, onLocation) }
    }

    /** The compass runs while the app is on screen with a fix, for my position's wedge, or while guiding (U4). */
    private fun updateCompass() = compass.run(navTarget != null || myLocation != null)

    private fun recenter() {
        if (!hasLocationPermission()) {
            askLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }
        val me = myLocation
        if (me == null) toast(getString(R.string.waiting_gps)) else goTo(me)
    }

    /** Starts navigating to the place under the crosshair, or stops. */
    private fun toggleNavigation() = navigateTo(if (navTarget == null) crosshair() else null)

    /** Navigates to `place`, or stops when it is `null`. */
    private fun navigateTo(place: LatLon?) {
        navTarget = place
        moveDot(TARGET_SOURCE, navTarget)
        updateCompass()
        if (navTarget != null && !hasLocationPermission()) {
            askLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    /**
     * Distance, magnetic bearing (true bearing minus the declination of the World Magnetic Model,
     * computed offline) and the arrow's angle on screen.
     */
    private fun navInfo(): NavInfo? {
        val target = navTarget ?: return null
        val me = myLocation ?: return NavInfo()
        val magnetic = magneticBearing(me, target)
        return NavInfo(
            UtmProjection.distanceMeters(me, target),
            magnetic,
            heading?.let { (magnetic - it).toFloat() },
            walkMinutes(listOf(me, target)),
        )
    }

    /** The last paths read, by their path rounded to about 10 m: a path is read once, not each frame. */
    private val walks = LinkedHashMap<List<Pair<Int, Int>>, PathRelief.Along?>()

    /** When a path found outside the relief was read: such a `null` is read again after [NO_RELIEF_RETRY_MS], the files may not have been ready. */
    private val noRelief = HashMap<List<Pair<Int, Int>>, Long>()

    /**
     * Climb, descent and profile along [path], read on the path itself (F7, `PathRelief`); `null` where the relief does not cover
     * the whole way. May run off the main thread (a track's sheet).
     */
    private fun alongPath(path: List<LatLon>): PathRelief.Along? {
        val key = path.map { (it.lat * 10_000).roundToInt() to (it.lon * 10_000).roundToInt() }
        val now = System.currentTimeMillis()
        synchronized(walks) {
            if (key in walks &&
                (walks[key] != null || now - (noRelief[key] ?: 0L) < NO_RELIEF_RETRY_MS)
            ) {
                return walks[key]
            }
        }
        val read = PathRelief.along(path, stack::elevation)
        synchronized(walks) {
            if (walks.size >= WALKS_KEPT) walks.remove(walks.keys.first())
            walks[key] = read
            if (read == null) noRelief[key] = now else noRelief.remove(key)
        }
        return read
    }

    /**
     * Minutes to walk along [places] by the hiking clubs' rule (F3, `Walking`), with the climb read from the relief;
     * one place alone is the way from me to it. `null` without a fix or where the relief does not cover the whole
     * way: no time rather than a wrong one.
     */
    private fun walkMinutes(places: List<LatLon>): Int? {
        val path = if (places.size == 1) listOf(myLocation ?: return null, places.single()) else places
        val along = alongPath(path) ?: return null
        return Walking.minutes(along.lengthMeters, along.climb)
    }

    /** True bearing minus the declination of the World Magnetic Model at `from`, computed offline. */
    private fun magneticBearing(
        from: LatLon,
        to: LatLon,
    ): Double = (UtmProjection.bearingDegrees(from, to) - declination(from) + 360) % 360

    /** East of true north is positive, from the World Magnetic Model, computed offline. */
    private fun declination(at: LatLon): Float =
        GeomagneticField(at.lat.toFloat(), at.lon.toFloat(), 0f, System.currentTimeMillis()).declination

    // --- Measure (F-19) ---

    // The measure being made lives on the screen only. *Place* (F8) makes it an object of the session.
    private var measureFrom: LatLon? = null

    /** The point under the crosshair when the measure started: offered, never taken, as a tie (D-111). */
    private var measureTie: ObjectId? = null
    private var measure by mutableStateOf<MeasureInfo?>(null)

    /** Starts measuring from the place under the crosshair, or stops. */
    private fun toggleMeasure() {
        val starting = measureFrom == null
        measureFrom = if (starting) crosshair() else null
        measureTie = if (starting) pointUnderCrosshair()?.id else null
        updateMeasure()
        updateTerrain()
    }

    /**
     * *Place the measure* (F8): it stays on the map with its circles, the running one ends and a new one can start at
     * once. From the start to the crosshair, or circles only round the start when they are the same place. With [tie],
     * its start is the point it started on.
     */
    private fun placeMeasure(tie: Boolean = false) {
        val from = measureFrom ?: return toast(getString(R.string.measure_first))
        val to = crosshair()
        val long = to != null && UtmProjection.distanceMeters(from, to) >= 1
        val name = getString(R.string.placed_measure_name, PlacedMeasures.nextNumber(session.state().objects.values))
        val id = PlacedMeasures.place(session, from, to.takeIf { long }, PlacedMeasures.autoCircles(autoStep()), name)
        measureTie?.takeIf { tie }?.let { PlacedMeasures.tie(session, id, it) }
        saveSession()
        toggleMeasure()
        refreshMeasures()
        toast(getString(R.string.measure_placed, name))
    }

    /** The measures placed and shown, as the map draws them. */
    private fun placedNow(): FeatureCollection {
        val objects = session.state().objects
        return placedFeatures(objects.values.filter { it.kind == Kinds.MEASURE && it.id !in library.hidden }, objects)
    }

    private fun refreshMeasures() {
        map?.style?.getSourceAs<GeoJsonSource>(PLACED_SOURCE)?.setGeoJson(placedNow())
    }

    /** Round distances, close enough that two rings at least fit on the screen. */
    private fun autoStep(): Double {
        val visible = map?.projection?.visibleRegion?.latLngBounds ?: return DEFAULT_RING_STEP_M
        return RangeRings.step((visible.latitudeNorth - visible.latitudeSouth) * METERS_PER_DEGREE / 4)
    }

    // --- Relief (D-19): altitude, elevation profile, line of sight ---

    private var terrain by mutableStateOf<TerrainInfo?>(null)

    /**
     * The ground along the measure: profile, height gain and loss, line of sight. Worked out when
     * the map stops moving, not at every frame of a drag: it reads several tiles.
     */
    private fun updateTerrain() {
        val from = measureFrom
        val to = crosshair()
        val elevations = if (from == null || to == null) null else stack.profile(from, to, PROFILE_SAMPLES)
        terrain =
            if (from == null || to == null || elevations == null) {
                null
            } else {
                val length = UtmProjection.distanceMeters(from, to)
                TerrainInfo(elevations, Terrain.climb(elevations), Terrain.lineOfSight(elevations, length))
            }
    }

    /** The line from the starting point to the crosshair, and range rings around the starting point. */
    private fun updateMeasure() {
        val from = measureFrom
        val to = crosshair()
        val lines =
            if (from == null || to == null || map?.projection == null) {
                measure = null
                emptyList()
            } else {
                val step = autoStep()
                measure =
                    MeasureInfo(
                        UtmProjection.distanceMeters(from, to),
                        magneticBearing(from, to),
                        step,
                        measureTie?.let { session.state().objects[it] }?.let { it.name.orEmpty().ifBlank { "·" } },
                    )
                (1..RINGS).map { RangeRings.ring(from, it * step) } + listOf(listOf(from, to))
            }
        map?.style?.getSourceAs<GeoJsonSource>(MEASURE_SOURCE)?.setGeoJson(
            measureFeatures(lines.lastOrNull(), lines.dropLast(1)),
        )
    }

    // --- My track (F-02) ---

    private val track: TrackRecorder get() = keeper.track

    /** The track starts once the position is allowed, without a second press. */
    private var trackWhenAllowed = false

    /** The name the next track takes: the mission's, when *Start* began it (F6a). */
    private var trackName: String? = null

    // --- Following a mission (F6a) ---

    /** Works the banner out from the last fix and draws the line to the way again. */
    private fun followUpdate() {
        if (follower.state == null) return
        val before = follower.info?.guide
        follower.update(myLocation, System.currentTimeMillis())
        if (follower.info?.guide != before) {
            map
                ?.style
                ?.getSourceAs<GeoJsonSource>(FOLLOW_SOURCE)
                ?.setGeoJson(lineFeatures(listOfNotNull(follower.info?.guide?.takeIf { g -> g.size > 1 })))
        }
    }

    private fun followChanged() {
        followUpdate()
        refreshShapes()
    }

    /** *Start*: follows the main itinerary, and records the track under the mission's name and the date. */
    private fun startMission(id: ObjectId) {
        val name = library.missions.mission(id)?.name ?: return
        if (!follower.start(id, System.currentTimeMillis())) return
        val named =
            getString(R.string.follow_track_name, name, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date()))
        if (track.recording) {
            track.id?.let { session.update(it, mapOf(Fields.NAME to named)) }
        } else {
            trackName = named
            toggleTrack()
        }
        library.close()
        follower.tucked = false
        updateCompass()
        followChanged()
        toast(getString(R.string.follow_started, name))
    }

    /** Ends the mission: the track is kept, and the summary shown. */
    private fun endMission() {
        val s = follower.state ?: return
        val name =
            follower
                .way()
                ?.first
                ?.name
                .orEmpty()
        val now = System.currentTimeMillis()
        val walked = track.recordingLine()?.let { Following.length(it) }
        val saved = track.current?.let { session.state().objects[it]?.name }
        if (track.recording) {
            keeper.stop()
            stopService(Intent(this, TrackService::class.java))
        }
        follower.end()
        followChanged()
        library.show(MissionScreen.Done(name, walked, ((now - s.startedAt) / MINUTE_MS).toInt(), now, saved), 0)
    }

    /** Starts recording where I go, as a new track of the session, or stops. */
    private fun toggleTrack() {
        if (track.recording) {
            keeper.stop()
            stopService(Intent(this, TrackService::class.java))
            toast(getString(R.string.track_stopped))
            return
        }
        if (!hasLocationPermission()) {
            toast(getString(R.string.track_location_why), Toast.LENGTH_LONG)
            trackWhenAllowed = true
            askLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }
        val count =
            session
                .state()
                .objects.values
                .count { it.kind == Kinds.TRACK } + 1
        keeper.start(trackName ?: getString(R.string.track_name, count), myLocation)
        trackName = null
        // Toasts wait for each other: while asking, only the reason, shown with the question.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            toast(getString(R.string.track_notification_why), Toast.LENGTH_LONG)
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            toast(getString(R.string.track_started))
            recordOffScreen()
        }
    }

    // Refused, Android still runs the service and lists it in its task manager, only without the notification.
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) toast(getString(R.string.track_started))
            if (!granted) toast(getString(R.string.track_no_notification), Toast.LENGTH_LONG)
            recordOffScreen()
        }

    /** The track goes on with the screen off (B2); if Android refuses, it records on screen only, as before. */
    private fun recordOffScreen() {
        when (keeper.offScreen(hasLocationPermission())) {
            TrackKeeper.OffScreen.SERVICE ->
                runCatching { startForegroundService(Intent(this, TrackService::class.java)) }
                    .onFailure { toast(getString(R.string.track_screen_on_only), Toast.LENGTH_LONG) }
            TrackKeeper.OffScreen.NO_POSITION -> toast(getString(R.string.track_no_position), Toast.LENGTH_LONG)
            TrackKeeper.OffScreen.NOTHING -> Unit
        }
    }

    private fun refreshTracks() {
        map?.style?.getSourceAs<GeoJsonSource>(TRACKS_SOURCE)?.setGeoJson(trackFeatures())
    }

    /** The saved tracks and the one being recorded, unless its eye is off. */
    private fun trackFeatures(): FeatureCollection {
        val hidden = library.hidden
        val recording = track.current?.takeIf { it !in hidden }?.let { track.recordingLine() }
        return trackFeatures(track.lines(hidden + setOfNotNull(track.current)), recording)
    }

    // --- Menu: every action of the app (F-05, D-44) ---

    /** The selected line, or `null` while the menu is closed. */
    private var menu by mutableStateOf<Int?>(null)

    private fun menuState() =
        MenuState(
            navigating = navTarget != null,
            measuring = measureFrom != null,
            tracking = track.recording,
            grid = gridSetting.shown,
            lockScreen = lockScreenSetting.on,
            northLock = northLock.on,
        )

    // --- Grid (F-15, D-48) ---

    private val gridSetting by lazy { GridSetting(filesDir) }
    private val viewSetting by lazy { MapViewSetting(filesDir) }
    private val layersSetting by lazy { MapLayersSetting(filesDir, { viewSetting.mode }, { seeThroughOwn.percent }) }
    private val lockScreenSetting by lazy { LockScreenSetting(filesDir) }
    private val seeThroughOwn by lazy { SeeThroughOwnSetting(filesDir) }
    private val themeSetting by lazy { ThemeSetting(filesDir) }

    /** Applies D-56 to the window now. No keep-screen-on flag: the screen still switches off. */
    private fun applyLockScreen() = setShowWhenLocked(lockScreenSetting.on)

    // The corner of the screen the panels cover; the grid numbers keep out of it (D-58).
    private var panelsRight = 0
    private var panelsBottom = 0

    private fun panelsMeasured(
        right: Int,
        bottom: Int,
    ) {
        if (right == panelsRight && bottom == panelsBottom) return
        panelsRight = right
        panelsBottom = bottom
        updateGrid()
    }

    private fun updateGrid() {
        map?.drawGrid(mapView.width, mapView.height, gridSetting.shown, panelsRight, panelsBottom)
    }

    private fun toggleGrid() {
        gridSetting.shown = !gridSetting.shown
        updateGrid()
    }

    /** The short menu (block I2); the menu of every action (D-59) is one line of it. */
    private fun openMenu(line: Int = 0) {
        closePanels()
        keyCatcher.requestFocus()
        library.openMenu(line)
    }

    private fun openAllActions() {
        closePanels()
        keyCatcher.requestFocus()
        menu = 0
    }

    // --- My points and tracks (block I2) ---

    private val library: LibraryController by lazy {
        LibraryController(
            { session },
            object : LibraryController.Host {
                override fun crosshair() = this@MainActivity.crosshair()

                override fun bearing(
                    from: LatLon,
                    to: LatLon,
                ) = magneticBearing(from, to)

                override fun openMaps() = openChooser()

                override fun settings() = appSettings()

                override fun setSettings(s: AppSettings) = setAppSettings(s)

                override fun copyText(text: String) = this@MainActivity.copyText(text)

                override fun version(): String = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

                override fun openAllActions() = this@MainActivity.openAllActions()

                override fun goThere(place: LatLon) = navigateTo(place)

                override fun seeOnMap(places: List<LatLon>) = showOnMap(places)

                override fun changeSymbol(point: MapObject) = openSymbols(point = point)

                override fun copy(place: LatLon) = copyPlace(place)

                override fun rename(
                    o: MapObject,
                    name: String,
                ) {
                    if (o.kind == Kinds.POI) {
                        points.update(o.id, mapOf(Fields.NAME to name))
                    } else {
                        session.update(o.id, mapOf(Fields.NAME to name))
                        saveSession()
                    }
                    refreshPoints()
                }

                override fun recolour(
                    o: MapObject,
                    colour: String,
                ) {
                    session.update(o.id, mapOf(Fields.COLOUR to colour))
                    saveSession()
                    refreshShapes()
                }

                override fun delete(o: MapObject) {
                    if (o.kind == Kinds.POI) {
                        points.delete(o.id)
                        refreshPoints()
                        toast(getString(R.string.point_deleted))
                    } else if (o.kind == Kinds.MEASURE) {
                        session.delete(o.id)
                        saveSession()
                        refreshMeasures()
                        toast(getString(R.string.measure_deleted, o.name.orEmpty()))
                    } else if (o.kind == Kinds.LINE || o.kind == Kinds.AREA) {
                        session.delete(o.id)
                        saveSession()
                        refreshShapes()
                        toast(getString(R.string.shape_deleted, o.name.orEmpty()))
                    } else {
                        if (track.current == o.id) track.stop()
                        session.delete(o.id)
                        saveSession()
                        refreshTracks()
                        toast(getString(R.string.track_deleted))
                    }
                }

                override fun setCircles(
                    o: MapObject,
                    circles: List<Int>,
                ) {
                    session.update(o.id, mapOf(Fields.RINGS to PointRings.write(circles)))
                    saveSession()
                    refreshMeasures()
                }

                override fun autoStep() = this@MainActivity.autoStep()

                override fun tieMeasure(o: MapObject) {
                    val point = pointUnderCrosshair() ?: return toast(getString(R.string.measure_no_point))
                    PlacedMeasures.tie(session, o.id, point.id)
                    saveSession()
                    refreshMeasures()
                    toast(getString(R.string.measure_tied, point.name.orEmpty()))
                }

                override fun untieMeasure(o: MapObject) {
                    PlacedMeasures.untie(session, o.id)
                    saveSession()
                    refreshMeasures()
                }

                override fun drawSector(point: MapObject) = startSector(point)

                override fun movePoint(point: MapObject) = startMove(point)

                override fun editPoints(shape: MapObject) = startEdit(shape)

                override fun setRings(
                    o: MapObject,
                    rings: List<Int>,
                ) {
                    session.update(o.id, mapOf(Fields.RINGS to PointRings.write(rings)))
                    saveSession()
                    refreshPoints()
                }

                override fun hiddenChanged() {
                    refreshPoints()
                    refreshTracks()
                    refreshShapes()
                    refreshMeasures()
                }

                override fun layers() =
                    MapLayers(
                        viewSetting.mode,
                        seeThroughOwn.percent,
                        gridSetting.shown,
                        viewSetting.relief,
                        viewSetting.contours,
                        false,
                    )

                override fun setLayers(l: MapLayers) = this@MainActivity.setLayers(l)

                override fun layerList() = layersSetting.list

                override fun onScreen() = this@MainActivity.onScreen()

                override fun layerName(key: String) = this@MainActivity.layerName(key)

                override fun setLayerList(l: LayerList) = this@MainActivity.setLayerList(l)

                override fun keepArea() = this@MainActivity.keepArea()

                override fun copyMessages(text: String) =
                    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("OSTIE", text))

                override fun shareText(text: String) =
                    startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                            getString(R.string.share_in_a_message),
                        ),
                    )

                override fun clipboardText(): String? =
                    getSystemService(ClipboardManager::class.java)
                        .primaryClip
                        ?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)
                        ?.coerceToText(this@MainActivity)
                        ?.toString()

                override fun objectsChanged() {
                    saveSession()
                    refreshPoints()
                    refreshTracks()
                    refreshShapes()
                }

                override fun drawItinerary(
                    mission: ObjectId,
                    kind: ItineraryKind,
                ) {
                    val name =
                        library.missions
                            .mission(mission)
                            ?.name
                            .orEmpty()
                    startDrawing(Kinds.LINE, drawTitleOf(kind), "$name – ${getString(kindOf(kind))}") { line ->
                        if (line != null) {
                            Missions.add(session, mission, kind, line)
                            saveSession()
                        }
                        reopen { library.missions.open(mission) }
                    }
                }

                override fun editItinerary(
                    mission: ObjectId,
                    line: MapObject,
                ) = startEdit(line) { reopen { library.missions.openWay(mission, line.id) } }

                override val follower: Follower get() = this@MainActivity.follower

                override fun startMission(mission: ObjectId) = this@MainActivity.startMission(mission)

                override fun endMission() = this@MainActivity.endMission()

                override fun followChanged() = this@MainActivity.followChanged()

                override fun mapsCover(place: LatLon) = stack.covers(place)

                override fun text(
                    id: Int,
                    vararg args: Any,
                ) = getString(id, *args)

                override fun say(text: String) = toast(text)
            },
        )
    }

    // --- The Map panel and the views of the maps (block I3) ---

    private fun openLayers() {
        closePanels()
        keyCatcher.requestFocus()
        library.openLayers()
    }

    private fun openSettings() {
        closePanels()
        keyCatcher.requestFocus()
        library.openSettings()
    }

    /**
     * Volume − short (D-104): map on top, then the photos on top, then the map's lines on top, said in a short message;
     * without a photo on the screen, why not.
     */
    private fun nextViewOfMaps() {
        val on = onScreen()
        val next = layersSetting.list.next(on)
        if (next == null) {
            toast(getString(R.string.no_photo))
            return
        }
        setLayerList(next)
        val top = next.listed(on).first { it.shown }.key
        toast(getString(R.string.on_top_now, layerName(top)))
    }

    /** The sources of images whose maps cross the screen now; all of them before the map is up. */
    private fun onScreen(): Set<String> {
        val sourced = stack.sourced
        val box = map?.projection?.visibleRegion?.latLngBounds ?: return sourced.map { it.source }.toSet()
        return LayerList.onScreen(
            sourced,
            LatLon(box.latitudeSouth, box.longitudeWest),
            LatLon(box.latitudeNorth, box.longitudeEast),
        )
    }

    /** The name of a line of the Map panel: *Map*, *Map lines*, or the source of its images in the phone's words. */
    private fun layerName(key: String): String =
        when (key) {
            LayerList.MAP -> getString(R.string.layer_map)
            LayerList.LINES -> getString(R.string.layer_map_lines)
            // An open source by its plain name, a source of the user's by its own name, an imported file by its map's.
            else ->
                OpenSources.all.find { LayerList.imagesKey(it.source.name) == key }?.let { o ->
                    o.nameRes?.let(::getString) ?: o.source.name
                } ?: stack.imagesOf(key)?.let { it.source ?: it.name } ?: key
        }

    private fun setLayerList(l: LayerList) {
        if (l == layersSetting.list) return
        layersSetting.list = l
        lifecycleScope.launch { loadStyle(moveToMap = false) }
    }

    private fun setLayers(l: MapLayers) {
        val before = library.layers()
        viewSetting.relief = l.relief
        viewSetting.contours = l.contours
        if (l.grid != gridSetting.shown) toggleGrid()
        if (l.copy(grid = before.grid) != before) lifecycleScope.launch { loadStyle(moveToMap = false) }
    }

    /** *Keep this area offline*, from the wheel or the Map panel: My maps, straight to the cut with one source. */
    private fun keepArea() {
        closePanels()
        keyCatcher.requestFocus()
        mapsPanel.keepArea()
    }

    /** The frame of the area about to be kept, while My maps shows how much it is. */
    private fun keepFrame(): FeatureCollection {
        val area = (mapsPanel.state as? ChooserState.Cutting)?.area ?: return lineFeatures(emptyList())
        val sw = area.southWest
        val ne = area.northEast
        return lineFeatures(listOf(listOf(sw, LatLon(sw.lat, ne.lon), ne, LatLon(ne.lat, sw.lon), sw)))
    }

    /** Distance and magnetic bearing from me to `place`, `null` without a fix. */
    private fun fromMeTo(place: LatLon): Pair<Double, Double>? {
        val me = myLocation ?: return null
        return UtmProjection.distanceMeters(me, place) to magneticBearing(me, place)
    }

    /** The whole of a track on the screen, or a point under the crosshair. */
    private fun showOnMap(places: List<LatLon>) {
        val m = map ?: return
        if (places.size == 1 || length(places) < SEE_MIN_METERS) return goTo(places.first())
        val bounds = LatLngBounds.fromLatLngs(places.map { LatLng(it.lat, it.lon) })
        m.animateCamera(
            CameraUpdateFactory.newLatLngBounds(bounds, (SEE_PADDING_DP * resources.displayMetrics.density).toInt()),
        )
    }

    private fun copyPlace(place: LatLon) = copyText(coordinateFormat.format(place))

    // --- Points with a symbol (F-03, D-14) ---

    private var symbols by mutableStateOf<SymbolsState?>(null)

    // The panel opens on the symbol chosen last; Volume + always drops a plain point. A symbol is
    // always a conscious choice: a forgotten setting must not fill the map with threats (Hugo, 16/11).
    private var lastSymbol = PointSymbols.POINT
    private var lastGlyph = ""

    /**
     * Opens the symbols: for the point under the crosshair if there is one, else for a new point, with
     * the last symbol chosen or, from the wheel, the plain point (D-71).
     */
    private fun openSymbols(
        plain: Boolean = false,
        point: MapObject? = pointUnderCrosshair(),
    ) {
        closePanels()
        keyCatcher.requestFocus()
        val symbol =
            when {
                point != null -> point.fields[Fields.SYMBOL] ?: PointSymbols.POINT
                plain -> PointSymbols.POINT
                else -> lastSymbol
            }
        symbols =
            SymbolsState(
                selected = SYMBOL_CHOICES.indexOf(symbol).coerceAtLeast(0),
                glyph = if (point == null) lastGlyph else point.fields[Fields.GLYPH].orEmpty(),
                target = point?.id,
                targetName = point?.name,
            )
    }

    /** The point drawn under the crosshair, within a finger's width. */
    private fun pointUnderCrosshair(): MapObject? {
        val m = map ?: return null
        val centre = m.projection.toScreenLocation(m.cameraPosition.target ?: return null)
        val reach = POINT_REACH_DP * resources.displayMetrics.density
        return pois()
            .mapNotNull { o ->
                val lat = o.lat ?: return@mapNotNull null
                val lon = o.lon ?: return@mapNotNull null
                val at = m.projection.toScreenLocation(LatLng(lat, lon))
                o to hypot(at.x - centre.x, at.y - centre.y)
            }.filter { it.second <= reach }
            .minByOrNull { it.second }
            ?.first
    }

    /** Drops a point with the selected symbol, or gives that symbol to the point under the crosshair. */
    private fun chooseSymbol() {
        val state = symbols ?: return
        val symbol = SYMBOL_CHOICES[state.selected]
        val glyph = if (symbol == PointSymbols.CUSTOM) state.glyph.trim() else ""
        // A custom symbol with nothing typed yet: stay here.
        if (symbol == PointSymbols.CUSTOM && glyph.isEmpty()) return
        symbols = null
        lastSymbol = symbol
        lastGlyph = glyph
        if (state.target == null) {
            dropPointAtCenter(PointSymbols.fields(symbol, glyph, change = false))
        } else {
            points.update(state.target, PointSymbols.fields(symbol, glyph, change = true))
            refreshPoints()
        }
    }

    private fun deletePoint() {
        val target = symbols?.target ?: return
        symbols = null
        points.delete(target)
        refreshPoints()
        toast(getString(R.string.point_deleted))
    }

    private fun handleSymbolsKey(keyCode: Int): Boolean {
        val state = symbols ?: return false

        fun move(by: Int) {
            symbols = state.copy(selected = (state.selected + by).coerceIn(0, SYMBOL_CHOICES.lastIndex))
        }
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_VOLUME_UP -> move(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_VOLUME_DOWN -> move(1)
            KeyEvent.KEYCODE_DPAD_UP ->
                symbols =
                    state.copy(
                        selected =
                            PointSymbols.move(
                                state.selected,
                                -1,
                                symbolColumns(resources.configuration.screenWidthDp),
                            ),
                    )
            KeyEvent.KEYCODE_DPAD_DOWN ->
                symbols =
                    state.copy(
                        selected =
                            PointSymbols.move(
                                state.selected,
                                1,
                                symbolColumns(resources.configuration.screenWidthDp),
                            ),
                    )
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> chooseSymbol()
            KeyEvent.KEYCODE_BUTTON_X -> deletePoint()
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> symbols = null
            else -> return false
        }
        return true
    }

    // --- The action wheel (D-71, block I1) ---

    /** Open while not `null`. */
    private var wheel by mutableStateOf<WheelState?>(null)

    private fun openWheel(keys: Boolean) {
        closePanels()
        keyCatcher.requestFocus()
        wheel =
            WheelState(
                keys = keys,
                onPoint = pointUnderCrosshair() != null,
                navigating = navTarget != null,
                measuring = measureFrom != null,
                tracking = track.recording,
            )
    }

    private fun chooseWheel(action: WheelAction) {
        wheel = null
        when (action) {
            // On a point, its sheet (D-64, point 8); elsewhere, a new point.
            WheelAction.POINT -> {
                val point = pointUnderCrosshair()
                if (point == null) {
                    openSymbols(plain = true)
                } else {
                    closePanels()
                    keyCatcher.requestFocus()
                    library.openSheet(point)
                }
            }
            WheelAction.GO_THERE -> toggleNavigation()
            // A measure running: the ruler places it (F8); stopping it without is in All actions.
            WheelAction.MEASURE -> if (measureFrom != null) placeMeasure() else toggleMeasure()
            WheelAction.LINE -> if (measureFrom != null) keepMeasureAsLine() else startDrawing(Kinds.LINE)
            WheelAction.AREA -> startDrawing(Kinds.AREA)
            WheelAction.KEEP_MAP -> keepArea()
            WheelAction.TRACK -> toggleTrack()
            WheelAction.COPY_POSITION -> crosshair()?.let(::copyPlace)
        }
    }

    private fun handleWheelKey(
        keyCode: Int,
        repeat: Int,
    ): Boolean {
        val state = wheel ?: return false
        // Volume + still held after the long press that opened the wheel must not spin it.
        if (repeat > 0) return true
        when (val key = wheelKey(keyCode, state.selected) ?: return false) {
            is WheelKey.Select -> wheel = state.copy(selected = key.index, keys = true)
            // A finger opened it: the first key shows the selection before anything is chosen.
            WheelKey.Confirm ->
                if (state.keys) {
                    chooseWheel(WheelAction.entries[state.selected])
                } else {
                    wheel =
                        state.copy(keys = true)
                }
            WheelKey.Close -> wheel = null
        }
        return true
    }

    // Distance and magnetic bearing from me to the crosshair, for the readout.
    private var fromMe by mutableStateOf<Pair<Double, Double>?>(null)

    private fun updateFromMe() {
        val me = myLocation
        val here = crosshair()
        // The phone's position when it has one, the crosshair's place otherwise (ADR 0009).
        skyPlace = (me ?: here)?.let { SkyPlace(rounded(it), atMe = me != null) }
        fromMe =
            if (me == null || here == null) {
                null
            } else {
                UtmProjection.distanceMeters(me, here) to magneticBearing(me, here)
            }
    }

    private fun chooseMenu(index: Int) {
        val action = menuActions().getOrNull(index) ?: return
        menu = null
        perform(action)
    }

    private fun handleMenuKey(keyCode: Int): Boolean {
        val selected = menu ?: return false
        val actions = menuActions()
        val last = actions.lastIndex
        val groups = menuGroups()
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> menu = menuAcross(groups, selected, -1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> menu = menuAcross(groups, selected, +1)
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_VOLUME_UP -> menu = (selected - 1).coerceAtLeast(0)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN -> menu = (selected + 1).coerceAtMost(last)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> chooseMenu(selected)
            // Back to the short menu it was opened from; Menu closes everything.
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> openMenu(ShortMenuLine.ALL_ACTIONS.ordinal)
            KeyEvent.KEYCODE_BUTTON_START -> menu = null
            else -> return false
        }
        return true
    }

    // --- Physical buttons (F-05) ---

    /**
     * The chooser and the position panel take their keys before the views do: Compose would
     * otherwise use the arrows to move its own focus, and they would never select a line.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (mapsPanel.state == null &&
            menu == null &&
            symbols == null &&
            wheel == null &&
            library.screen == null &&
            draw.state == null
        ) {
            return super.dispatchKeyEvent(event)
        }
        // Keys act when pressed; their release is swallowed so it does not click what Compose has focused.
        if (event.action != KeyEvent.ACTION_DOWN) return true
        val key = event.keyCode
        val handled =
            handleWheelKey(key, event.repeatCount) ||
                mapsPanel.handleKey(key) ||
                library.handleKey(key) ||
                draw.handleKey(key) ||
                handleMenuKey(key)
        return handled || handleSymbolsKey(key) || super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        // The search panel handles its own keys; a button it let through must not act on the map behind.
        if (search != null) return KeyMapping.buttonFor(keyCode) != null || super.onKeyDown(keyCode, event)
        when (keyCode) {
            // Short or long: known when the key comes back up, or when Android says it is held (D-71).
            KeyEvent.KEYCODE_VOLUME_UP -> {
                if (event.repeatCount == 0) event.startTracking()
                return true
            }
            // Volume −: short, the next view; long, the Map panel (D-64, point 7). Known when it comes back up.
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (event.repeatCount == 0) event.startTracking()
                return true
            }
            // The centre of the direction pad opens the wheel: the arrows then drive it (D-64, point 9).
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (event.repeatCount == 0) openWheel(keys = true)
                return true
            }
        }
        val button = KeyMapping.buttonFor(keyCode) ?: return super.onKeyDown(keyCode, event)
        val action = registry.bindings(isGroup = false)[button] ?: return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) perform(action.id)
        return true
    }

    override fun onKeyLongPress(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (search != null) return super.onKeyLongPress(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> if (volumeUp(longPress = true) == VolumeUp.OPEN_WHEEL) openWheel(keys = true)
            KeyEvent.KEYCODE_VOLUME_DOWN -> openLayers()
            else -> return super.onKeyLongPress(keyCode, event)
        }
        return true
    }

    override fun onKeyUp(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        val volume = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (!volume || search != null) return super.onKeyUp(keyCode, event)
        // A long press already acted: Android marks its release as cancelled.
        if (!event.isTracking || event.isCanceled) return true
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            nextViewOfMaps()
        } else if (volumeUp(longPress = false) == VolumeUp.DROP_POINT) {
            dropPointAtCenter()
        }
        return true
    }

    private fun perform(actionId: String) {
        when (actionId) {
            BuiltinModules.DROP_POINT -> dropPointAtCenter()
            BuiltinModules.NEXT_MAP -> nextMapOnTop()
            BuiltinModules.RECENTER -> recenter()
            BuiltinModules.NAVIGATE -> toggleNavigation()
            BuiltinModules.CHOOSE_MAP -> openChooser()
            BuiltinModules.SEARCH -> openSearch()
            BuiltinModules.POSITION_FORMATS -> openFormats()
            BuiltinModules.MEASURE -> toggleMeasure()
            BuiltinModules.MEASURE_PLACE -> placeMeasure()
            BuiltinModules.TRACK -> toggleTrack()
            BuiltinModules.POINT_SYMBOL -> openSymbols()
            BuiltinModules.MENU -> openMenu()
            BuiltinModules.GRID -> toggleGrid()
            BuiltinModules.SETTINGS -> openSettings()
            BuiltinModules.NEXT_VIEW -> nextViewOfMaps()
            BuiltinModules.MAP_PANEL -> openLayers()
            BuiltinModules.NORTH_LOCK -> toggleNorthLock()
            BuiltinModules.LOCK_SCREEN -> {
                lockScreenSetting.on = !lockScreenSetting.on
                applyLockScreen()
                if (lockScreenSetting.on) Toast.makeText(this, R.string.lock_screen_warning, Toast.LENGTH_LONG).show()
            }
            // Every action the registry binds is handled above.
            else -> Unit
        }
    }

    /** Drops a point under the crosshair: a plain one, unless the symbol panel gives its fields. */
    private fun dropPointAtCenter(symbol: Map<String, String> = emptyMap()): ObjectId? {
        val target = map?.cameraPosition?.target ?: return null
        val count =
            session
                .state()
                .objects.values
                .count { it.kind == Kinds.POI } + 1
        val id =
            points.drop(
                mapOf(
                    Fields.NAME to getString(R.string.point_name, count),
                    Fields.LAT to target.latitude.toString(),
                    Fields.LON to target.longitude.toString(),
                ) + symbol,
            )
        refreshPoints()
        val where = positionAt(target, map?.projection?.visibleRegion?.latLngBounds)
        val text = listOfNotNull(where?.short, where?.full).joinToString(" · ")
        toast(getString(R.string.point_dropped, count, text))
        return id
    }

    // --- Position under the crosshair (F-03, F-15) ---

    /** [settled]: the map has stopped. */
    private fun updatePosition(settled: Boolean = false) {
        val m = map ?: return
        val target = m.cameraPosition.target ?: return
        position = positionAt(target, m.projection.visibleRegion.latLngBounds)
        updateFromMe()
        updateMeasure()
        if (draw.state?.sector == true) {
            draw.aim()
            map?.style?.getSourceAs<GeoJsonSource>(SECTORS_SOURCE)?.setGeoJson(sectorsNow())
        }
        if (draw.state?.edit != null) {
            // The search runs at most every 50 ms as the map moves, and once more when it stops; a key looks again.
            val now = SystemClock.uptimeMillis()
            if (settled || now - lastEditAim >= EDIT_AIM_MS) {
                lastEditAim = now
                draw.aim()
            }
            map
                ?.style
                ?.getSourceAs<GeoJsonSource>(
                    EDIT_LIVE_SOURCE,
                )?.setGeoJson(editLiveFeatures(draw.state, crosshair()))
        }
    }

    private var lastEditAim = 0L

    /** The readout of `target` (`Readout.at`), with its altitude; `null` where MGRS does not exist. */
    private fun positionAt(
        target: LatLng,
        visible: LatLngBounds?,
    ): MapPosition? {
        val p = target.wrap()
        val here = runCatching { LatLon(p.latitude, p.longitude) }.getOrNull() ?: return null
        val corners =
            visible?.let {
                // A corner beyond the poles throws: the short reference is then left out, as when ambiguous.
                runCatching {
                    listOf(
                        LatLon(it.latitudeNorth, it.longitudeWest),
                        LatLon(it.latitudeNorth, it.longitudeEast),
                        LatLon(it.latitudeSouth, it.longitudeWest),
                        LatLon(it.latitudeSouth, it.longitudeEast),
                    )
                }.getOrNull()
            }
        val readout = Readout.at(here, corners, coordinateFormat) ?: return null
        // shortcut: the altitude is read on the main thread, one cached tile at a time;
        // move it off if panning stutters.
        val altitude = stack.elevation(here)?.roundToInt()
        val slope = if (ReadoutItem.SLOPE in readoutChoice.items) Slope.at(here, stack::elevation) else null
        return MapPosition(readout.full, readout.shortRef, altitude, slope)
    }

    // --- Map ---

    private fun onMapReady(m: MapLibreMap) {
        map = m
        m.addOnCameraMoveListener { updatePosition() }
        m.addOnCameraIdleListener { updatePosition(settled = true) }
        m.addOnCameraIdleListener(::updateTerrain)
        // When the map stops, not at every frame of a drag.
        m.addOnCameraIdleListener(::updateGrid)
        // A long press on the map brings the crosshair there and opens the wheel (D-71).
        m.addOnMapLongClickListener { at ->
            if (mapsPanel.state == null && search == null && menu == null && symbols == null) {
                m.moveCamera(CameraUpdateFactory.newLatLng(at))
                openWheel(keys = false)
            }
            true
        }
        // No MapLibre logo nor credit button on the map (D-90): the credits are in Settings › About and the README.
        m.uiSettings.isLogoEnabled = false
        m.uiSettings.isAttributionEnabled = false
        paintCompass()
        applyNorthLock(turnToNorth = false)
        // OSTIE opens where it was left (Hugo, 13/12/2026); the upper map is framed only the first time.
        val last = LastView.read(prefs.getString(LastView.KEY, null))
        last?.let {
            m.cameraPosition =
                CameraPosition
                    .Builder()
                    .target(LatLng(it.lat, it.lon))
                    .zoom(it.zoom)
                    .bearing(if (northLock.on) 0.0 else it.bearing)
                    .build()
        }
        lifecycleScope.launch {
            val leftOut = withContext(Dispatchers.IO) { leaveOutAfterCrash() }
            loadStyle(moveToMap = last == null)
            leftOut?.let { toast(getString(R.string.map_left_out, it), Toast.LENGTH_LONG) }
            // First launch, or no region map yet: offer one right away (D-23).
            // The first start, and a phone that updates: the screen that explains the app once (D-114); the first
            // map is offered when it is closed, so the download is one press further.
            if (!prefs.getBoolean(Explain.SEEN_KEY, false)) {
                prefs.edit().putBoolean(Explain.SEEN_KEY, true).apply()
                library.afterExplain = { if (stack.installed.isEmpty()) openChooser() }
                library.show(LibraryScreen.Explain(fromSettings = false), 0)
            } else if (stack.installed.isEmpty()) {
                openChooser()
            }
        }
    }

    private fun moveDot(
        id: String,
        at: LatLon?,
    ) {
        map?.style?.getSourceAs<GeoJsonSource>(id)?.setGeoJson(dotFeature(at))
    }

    /** The points of the session. */
    private fun pois(): List<MapObject> =
        session
            .state()
            .objects.values
            .filter { it.kind == Kinds.POI && it.id !in library.hidden }

    // --- Lines and areas drawn by hand (F-20, block L1) ---

    private val draw: DrawController by lazy {
        DrawController(
            { session },
            object : DrawController.Host {
                override fun crosshair() = this@MainActivity.crosshair()

                override fun pan(
                    dx: Int,
                    dy: Int,
                ) {
                    val m = map ?: return
                    val step = PAN_STEP_DP * resources.displayMetrics.density
                    val centre = m.projection.toScreenLocation(m.cameraPosition.target ?: return)
                    // moveCamera, not scrollBy: the position readout and the grid follow a camera move only.
                    val to = m.projection.fromScreenLocation(PointF(centre.x + dx * step, centre.y + dy * step))
                    m.moveCamera(CameraUpdateFactory.newLatLng(to))
                }

                override fun changed() {
                    // Saved once, when the drawing ends; each point only redraws.
                    if (draw.state == null) saveSession()
                    refreshShapes()
                }

                override fun newName(kind: String) = shapeName(kind)

                override fun reach(): Double {
                    val m = map ?: return 0.0
                    val target = m.cameraPosition.target ?: return 0.0
                    // Measured on the screen itself, from the crosshair to a point the reach away.
                    val centre = m.projection.toScreenLocation(target)
                    val off = PointF(centre.x + EDIT_REACH_DP * resources.displayMetrics.density, centre.y)
                    val there = m.projection.fromScreenLocation(off)
                    return UtmProjection.distanceMeters(
                        LatLon(target.latitude, target.longitude),
                        LatLon(there.latitude, there.longitude),
                    )
                }

                override fun say(text: Int) = toast(getString(text), Toast.LENGTH_SHORT)

                override fun bearing(
                    from: LatLon,
                    to: LatLon,
                ) = magneticBearing(from, to)

                override fun movePoint(
                    point: ObjectId,
                    to: LatLon,
                ) {
                    points.update(point, mapOf(Fields.LAT to to.lat.toString(), Fields.LON to to.lon.toString()))
                    refreshPoints()
                }

                override fun setSector(
                    point: ObjectId,
                    sector: Sector?,
                ) {
                    session.update(point, mapOf(Fields.SECTOR to PointSector.write(sector)))
                    saveSession()
                    refreshPoints()
                }
            },
        )
    }

    /** "Line 3", "Area 2": one more than the shapes of that kind in the session. */
    private fun shapeName(kind: String): String {
        val count =
            session
                .state()
                .objects.values
                .count { it.kind == kind } + 1
        return getString(if (kind == Kinds.AREA) R.string.new_area_name else R.string.new_line_name, count)
    }

    /** *Keep as a line* (block L1): the measure, from its start to the crosshair, becomes a line; the measure ends. */
    private fun keepMeasureAsLine() {
        val from = measureFrom ?: return
        val to = crosshair() ?: return
        if (UtmProjection.distanceMeters(from, to) < 1) return toast(getString(R.string.draw_line_needs))
        val name = shapeName(Kinds.LINE)
        Shapes.save(session, Kinds.LINE, name, Colours.DEFAULT, listOf(from, to))
        saveSession()
        toggleMeasure()
        refreshShapes()
        toast(getString(R.string.kept_as_line, name))
    }

    private fun startDrawing(
        kind: String,
        @StringRes title: Int? = null,
        name: String? = null,
        then: ((ObjectId?) -> Unit)? = null,
    ) {
        closePanels()
        keyCatcher.requestFocus()
        draw.start(kind, title, name, then)
    }

    /**
     * F5: the mission's screen comes back once a drawing or an edit started from it ends, unless that end came from
     * opening another panel: one panel at a time.
     */
    private fun reopen(open: () -> Unit) =
        mapView.post {
            if (library.screen == null &&
                draw.state == null &&
                menu == null &&
                search == null &&
                symbols == null &&
                wheel == null &&
                mapsPanel.state == null
            ) {
                open()
            }
        }

    private fun shapes(): List<MapObject> =
        session
            .state()
            .objects.values
            // The shape being edited is drawn by the drawing layer, as it is now.
            .filter {
                (it.kind == Kinds.LINE || it.kind == Kinds.AREA) &&
                    it.id !in library.hidden &&
                    it.id != draw.state?.editOf
            }

    /** The kind each line has in the missions; a line that is a main somewhere is drawn as a main. */
    private fun ways(): Map<ObjectId, ItineraryKind> =
        Missions
            .all(session.state().objects)
            .flatMap { m -> m.itineraries.map { it.line to it.kind } }
            .sortedByDescending { it.second.ordinal }
            .toMap()

    private fun refreshShapes() {
        val style = map?.style ?: return
        style
            .getSourceAs<GeoJsonSource>(
                SHAPES_SOURCE,
            )?.setGeoJson(shapeFeatures(shapes(), ways(), follower.info?.line))
        style.getSourceAs<GeoJsonSource>(FOLLOW_SOURCE)?.setGeoJson(
            lineFeatures(
                listOfNotNull(
                    follower.info?.guide?.takeIf { g ->
                        g.size >
                            1
                    },
                ),
            ),
        )
        style.getSourceAs<GeoJsonSource>(DRAFT_SOURCE)?.setGeoJson(draftFeatures(draw.state))
        style.getSourceAs<GeoJsonSource>(EDIT_LIVE_SOURCE)?.setGeoJson(editLiveFeatures(draw.state, crosshair()))
        style.getSourceAs<GeoJsonSource>(SECTORS_SOURCE)?.setGeoJson(sectorsNow())
    }

    /** The sectors kept on the points, and the one being set at the crosshair (F4). */
    private fun sectorsNow(): FeatureCollection {
        val d = draw.state?.takeIf { it.sector }
        // The point's own sector gives way to the one being set.
        val points = pois().filter { it.id != d?.sectorOf }
        return sectorFeatures(points, d?.stand, draw.sectorNow(), crosshair().takeIf { d != null })
    }

    /** F9: the map goes to the line or area, its points edited at the crosshair (D-109). */
    private fun startEdit(
        o: MapObject,
        then: ((ObjectId?) -> Unit)? = null,
    ) {
        closePanels()
        keyCatcher.requestFocus()
        val points = LinePath.decode(o.fields)
        showOnMap(points)
        draw.startEdit(o, then)
        // The panel narrows the map once it is drawn: frame the shape again in what is left of it.
        mapView.addOnLayoutChangeListener(
            object : View.OnLayoutChangeListener {
                override fun onLayoutChange(
                    v: View,
                    l: Int,
                    t: Int,
                    r: Int,
                    b: Int,
                    oldL: Int,
                    oldT: Int,
                    oldR: Int,
                    oldB: Int,
                ) {
                    v.removeOnLayoutChangeListener(this)
                    if (draw.state?.editOf == o.id) showOnMap(points)
                }
            },
        )
    }

    /** F4: the sector of a point is set from where it stands, as a line is drawn (D-98). */
    private fun startSector(point: MapObject) {
        val stand = runCatching { LatLon(point.lat ?: return, point.lon ?: return) }.getOrNull() ?: return
        closePanels()
        keyCatcher.requestFocus()
        map?.moveCamera(CameraUpdateFactory.newLatLng(LatLng(stand.lat, stand.lon)))
        draw.startSector(point.id, stand)
    }

    /**
     * The phone's own bars take the panels' colour, with light icons: no light band above the map at night
     * (Hugo, 13/12/2026).
     */
    private fun paintBars() {
        val colour = Look.palette.panel.toArgb()
        window.statusBarColor = colour
        window.navigationBarColor = colour
        val light =
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        // Through the decor view, which makes it: in onCreate the window has none yet.
        window.decorView.windowInsetsController?.setSystemBarsAppearance(0, light)
    }

    private val northLock by lazy { NorthLockSetting(filesDir) }

    private fun toggleNorthLock() {
        northLock.on = !northLock.on
        applyNorthLock(turnToNorth = true)
        toast(getString(if (northLock.on) R.string.north_locked else R.string.north_unlocked), Toast.LENGTH_SHORT)
    }

    /**
     * Locked: no two-finger turn and the map goes back to north. The compass is always on screen (MapLibre would hide
     * it facing north), so that there is something to press: a long press locks or unlocks, a short one keeps its effect.
     */
    private fun applyNorthLock(turnToNorth: Boolean) {
        val m = map ?: return
        m.uiSettings.isRotateGesturesEnabled = !northLock.on
        m.uiSettings.setCompassFadeFacingNorth(false)
        if (northLock.on && turnToNorth) m.animateCamera(CameraUpdateFactory.bearingTo(0.0))
        if (northLock.on && !turnToNorth) m.moveCamera(CameraUpdateFactory.bearingTo(0.0))
        paintCompass()
        (0 until mapView.childCount)
            .map(mapView::getChildAt)
            .filterIsInstance<CompassView>()
            .firstOrNull()
            ?.setOnLongClickListener {
                toggleNorthLock()
                true
            }
    }

    /** The map's compass, in the theme's colours, with a ring when locked: a touch turns the map to north. */
    private fun paintCompass() {
        val m = map ?: return
        val size = (COMPASS_DP * resources.displayMetrics.density).toInt()
        val r = size / 2f
        val image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun half(tip: Float) =
            Path().apply {
                moveTo(r, tip)
                lineTo(r * 1.3f, r)
                lineTo(r * 0.7f, r)
                close()
            }
        paint.color = Look.palette.panel.toArgb()
        canvas.drawCircle(r, r, r, paint)
        paint.color = Look.palette.ink.toArgb()
        canvas.drawPath(half(r * 0.25f), paint)
        paint.color = Look.palette.muted.toArgb()
        canvas.drawPath(half(r * 1.75f), paint)
        if (northLock.on) {
            // Locked: a ring in the accent round the needle.
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = r * 0.16f
            paint.color = Look.palette.accent.toArgb()
            canvas.drawCircle(r, r, r - paint.strokeWidth / 2, paint)
        }
        m.uiSettings.setCompassImage(BitmapDrawable(resources, image))
    }

    /** The map is taken to the point; it goes where the crosshair is when *Put it here* is pressed. */
    private fun startMove(point: MapObject) {
        val lat = point.lat ?: return
        val lon = point.lon ?: return
        closePanels()
        keyCatcher.requestFocus()
        map?.moveCamera(CameraUpdateFactory.newLatLng(LatLng(lat, lon)))
        draw.startMove(point.id)
    }

    private fun refreshPoints() {
        val density = resources.displayMetrics.density
        // A tied measure follows its point.
        refreshMeasures()
        map?.style?.let {
            it.getSourceAs<GeoJsonSource>(RINGS_SOURCE)?.setGeoJson(ringFeatures(pois()))
            it.getSourceAs<GeoJsonSource>(SECTORS_SOURCE)?.setGeoJson(sectorsNow())
            it.getSourceAs<GeoJsonSource>(POINTS_SOURCE)?.setGeoJson(it.pointFeatures(pois(), density))
        }
    }

    // --- Session (F-16): full local backup, until the storage question is settled ---

    /** Every change the user makes to a point is saved at once (audit, finding 3). */
    private val points by lazy { PointEdits({ session }, ::saveSession) }

    /** Queues a save: the file is written off the main thread, saves one after the other. */
    private fun saveSession() {
        keeper.save()
    }

    private fun toast(
        text: String,
        length: Int = Toast.LENGTH_SHORT,
    ) = Toast.makeText(this, text, length).show()

    override fun onResume() {
        super.onResume()
        startLocation()
        updateCompass()
        // Back on screen: the whole track, with what was recorded off screen, and the service again if Android
        // ended it (process killed and not restarted).
        keeper.onChange = ::refreshTracks
        refreshTracks()
        recordOffScreen()
    }

    override fun onPause() {
        locationManager.removeUpdates(onLocation)
        compass.run(false)
        // Off screen the map is not redrawn at each point.
        keeper.onChange = {}
        track.flush()
        saveSession()
        map?.cameraPosition?.let { c ->
            c.target?.let {
                prefs
                    .edit()
                    .putString(
                        LastView.KEY,
                        LastView(it.latitude, it.longitude, c.zoom, c.bearing).write(),
                    ).apply()
            }
        }
        super.onPause()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView.onLowMemory()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView.onSaveInstanceState(outState)
        // Android rebuilds the screen on its own (dark mode, language, text size, split screen):
        // what was going on must go on, not stop without a word. The track is kept by the keeper.
        measureFrom?.let { outState.putDoubleArray(MEASURE_KEY, doubleArrayOf(it.lat, it.lon)) }
        measureTie?.let { outState.putString(MEASURE_TIE_KEY, it.value) }
        navTarget?.let { outState.putDoubleArray(TARGET_KEY, doubleArrayOf(it.lat, it.lon)) }
    }

    /** Picks up the measure and the navigation target after a rebuild. */
    private fun restore(saved: Bundle?) {
        saved ?: return

        fun place(key: String) = saved.getDoubleArray(key)?.let { runCatching { LatLon(it[0], it[1]) }.getOrNull() }
        measureFrom = place(MEASURE_KEY)
        measureTie = saved.getString(MEASURE_TIE_KEY)?.let(::ObjectId)
        navTarget = place(TARGET_KEY)
    }

    private companion object {
        const val TAG = "OSTIE"
        const val POINTS_SOURCE = "ostie-points"
        const val RINGS_SOURCE = "ostie-point-rings"
        const val SECTORS_SOURCE = "ostie-point-sectors"

        const val WALKS_KEPT = 16
        private const val NO_RELIEF_RETRY_MS = 10_000L
        const val POINT_REACH_DP = 24

        // See on the map: a track shorter than this is shown like a point; the margin around a longer one.
        const val SEE_MIN_METERS = 30.0
        const val SEE_PADDING_DP = 48

        const val MAX_GLYPH = 8
        const val ME_SOURCE = "ostie-me"
        const val MEASURE_SOURCE = "ostie-measure"
        const val PLACED_SOURCE = "ostie-placed-measures"
        const val PROFILE_SAMPLES = 120
        const val TRACKS_SOURCE = "ostie-tracks"
        const val SHAPES_SOURCE = "ostie-shapes"
        const val DRAFT_SOURCE = "ostie-drawing"
        const val EDIT_LIVE_SOURCE = "ostie-edit-live"
        const val EDIT_AIM_MS = 50

        /** F9: how far from the crosshair a point or a side is still chosen: half a finger. */
        const val EDIT_REACH_DP = 24

        /** How far one arrow press moves the map while drawing: a fine step, held keys repeat. */
        const val PAN_STEP_DP = 24f
        const val FRAME_SOURCE = "ostie-keep-frame"
        const val RINGS = 4
        const val DEFAULT_RING_STEP_M = 100.0
        const val METERS_PER_DEGREE = 111_320.0
        const val TARGET_SOURCE = "ostie-target"
        const val FOLLOW_SOURCE = "ostie-follow"
        private const val MINUTE_MS = 60_000L
        const val FRAME_PADDING_PX = 32
        const val MAX_HITS = 20
        const val COMPASS_DP = 44
        const val FORMAT_KEY = "coordinate-format"
        const val ANGLES_KEY = "angles"
        const val HUNTING_OFFSET_KEY = "huntingOffset"
        const val MEASURE_KEY = "measure-from"
        const val MEASURE_TIE_KEY = "measure-tie"
        const val TARGET_KEY = "nav-target"

        // How long after the style is up a crash still counts as one of the drawing (D-63).
        const val DRAWING_MS = 10_000L

        // The safe start looks at the previous process once, not at each rotation of the screen.
        private var safeStartDone = false

        // Going to a result from a wide view zooms in to about 1 km squares; a closer view is kept.
        const val GO_TO_MIN_ZOOM = 13.0

        // Without a region map: Europe, where every catalogue region is for now. To revisit when the
        // first-launch choice shows the catalogue (it can frame the regions on offer instead).
        val WIDE_VIEW: CameraPosition =
            CameraPosition
                .Builder()
                .target(LatLng(48.0, 8.0))
                .zoom(3.0)
                .build()
        const val EMPTY_STYLE =
            """{"version":8,"sources":{},"layers":[{"id":"background","type":"background","paint":{"background-color":"${MapColours.NO_MAP}"}}]}"""
    }
}

/** MapView has its own lifecycle calls; this forwards the activity's to it. */
private class MapViewLifecycle(
    private val mapView: MapView,
) : DefaultLifecycleObserver {
    override fun onStart(owner: LifecycleOwner) = mapView.onStart()

    override fun onResume(owner: LifecycleOwner) = mapView.onResume()

    override fun onPause(owner: LifecycleOwner) = mapView.onPause()

    override fun onStop(owner: LifecycleOwner) = mapView.onStop()

    override fun onDestroy(owner: LifecycleOwner) = mapView.onDestroy()
}

/** Where the choice of showing a readout is saved. */
private val ReadoutItem.key: String get() = "shown-$name"

private val SkyPill.key: String get() = "pill-$name"

private fun rounded(p: LatLon) = LatLon(round(p.lat * 100) / 100, round(p.lon * 100) / 100)
