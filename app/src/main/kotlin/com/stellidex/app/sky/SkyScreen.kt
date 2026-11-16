package com.stellidex.app.sky

import androidx.compose.foundation.layout.widthIn
import com.stellidex.app.ui.jelly
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer

import kotlinx.coroutines.delay

import kotlinx.coroutines.flow.collectLatest

import androidx.compose.animation.core.spring

import androidx.compose.animation.core.Animatable

import androidx.compose.foundation.layout.systemBarsPadding

import androidx.compose.runtime.derivedStateOf
import com.stellidex.app.settings.SettingsPanelContent
import com.stellidex.app.settings.AboutSheet
import com.stellidex.app.settings.AppearanceSheet
import com.stellidex.app.settings.LocationSheet
import com.stellidex.app.settings.MissingLocationCard
import com.stellidex.app.settings.PremiumSheet
import com.stellidex.app.ui.SkyColors
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stellidex.app.R
import com.stellidex.app.ui.SkyShapes
import com.stellidex.astro.RAD_TO_DEG
import com.stellidex.astro.SkyCalculator
import com.stellidex.render.FrameCamera
import com.stellidex.render.SkyGlView
import com.stellidex.render.SkyRenderer
import com.stellidex.sensors.HeadingQuality
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * Appens huvudskärm: himlen kant-i-kant med några få runda knappar i hörnen, som i Google Maps.
 *
 *  - Uppe till vänster: kompassen (vart man tittar, och följ telefonen). Uppe till höger: sök.
 *  - Nere till vänster: inställningar. Nere till höger: filter.
 *  - Snabbåtgärderna fälls ut som gelé ur sina knappar (se [JellyPopout]).
 *  - Stjärnbilden mitt i bild tonas upp mjukt medan man rör telefonen.
 *  - Trycker man på något glider ett ark upp med det viktigaste; drar man arket uppåt kommer all fakta.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
/** [onOpenPhoto] får fotoknappens mitt (i fönstret), så att fotoläget kan svälla ut ur den. */
fun SkyScreen(viewModel: SkyViewModel, paused: Boolean = false, onOpenPhoto: (Offset) -> Unit = {}) {
    val density = LocalDensity.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val renderer = remember {
        SkyRenderer(viewModel.stars, viewModel.constellations, viewModel.isNamedStar, viewModel.camera, density.density) {
            // Vintergatans bild (NASA SVS Deep Star Maps 2020), läses på grafiktråden när himlen startar.
            view.context.applicationContext.assets.open("textures/milkyway.jpg").use { android.graphics.BitmapFactory.decodeStream(it) }
        }
    }
    var glView by remember { mutableStateOf<SkyGlView?>(null) }
    val touching = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    val scene by viewModel.scene.collectAsStateWithLifecycle()
    val bodyLabels by viewModel.bodyLabels.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    val layers by viewModel.layers.collectAsStateWithLifecycle()
    val headingQuality by viewModel.headingQuality.collectAsStateWithLifecycle()
    val location by viewModel.location.collectAsStateWithLifecycle()
    val satellites by viewModel.satellites.collectAsStateWithLifecycle()
    val currentSatellites by androidx.compose.runtime.rememberUpdatedState(satellites)
    val nightMode by viewModel.nightMode.collectAsStateWithLifecycle()

    LaunchedEffect(scene) { renderer.scene = scene }

    // Himlens egen tråd räknar ut kameran och ritar i takt med skärmen (se SkyGlView). När man styr
    // himlen med fingret (drag, nyp, finjustering) görs det i stället här, i samma bildruta som
    // fingrets rörelse kom in.
    LaunchedEffect(glView) {
        val gl = glView ?: return@LaunchedEffect
        gl.uiDriven = { touching.get() || !viewModel.camera.followDevice }
        while (true) withFrameNanos { time ->
            if (gl.uiDriven()) {
                renderer.requestFrame(time)
                gl.requestRender()
            }
        }
    }

    // "Fullt ritad": första bildrutan där himlen med stjärnor och namn faktiskt syns. Det är den
    // tiden kallstarten mäts mot (mål: under 2 s), inte när det första tomma fönstret visas.
    LaunchedEffect(Unit) {
        while (renderer.frameCamera == null || viewModel.scene.value == null) withFrameNanos { }
        withFrameNanos { } // och en bildruta till, så att namnen hunnit ritas ovanpå
        (view.context as? android.app.Activity)?.reportFullyDrawn()
    }
    // Rött nattläge: himlen görs röd i renderaren och allt ovanpå med ett färgfilter (se NightMode.kt).
    // Systemfältens vita ikoner går inte att färga röda, så de görs mörka: nästan osynliga mot den
    // svartröda himlen. (Att dölja fälten helt visar en vit systemruta första gången – fel i mörker.)
    val night by androidx.compose.animation.core.animateFloatAsState(
        if (nightMode) 1f else 0f,
        androidx.compose.animation.core.tween(350),
        label = "natt",
    )
    LaunchedEffect(night) { renderer.nightMode = night }
    // Temats himmel: zenit, horisont och linjer (och vita stjärnor i den färgkodade himlen).
    val skyPalette = com.stellidex.app.ui.ThemeState.current.sky
    LaunchedEffect(skyPalette) { renderer.palette = skyPalette }
    val nightFilter = remember(night) { com.stellidex.app.ui.nightRenderEffect(night) }
    val activityWindow = (view.context as? android.app.Activity)?.window
    LaunchedEffect(nightMode, activityWindow) {
        val window = activityWindow ?: return@LaunchedEffect
        val bars = androidx.core.view.WindowCompat.getInsetsController(window, view)
        window.isNavigationBarContrastEnforced = false // ingen ljus slöja bakom knapparna
        bars.isAppearanceLightStatusBars = nightMode
        bars.isAppearanceLightNavigationBars = nightMode
        // Batteriprocenten följer inte ikonfärgen på alla telefoner, så statusfältet döljs helt.
        bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (nightMode) bars.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        else bars.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
    }
    // Knapparna håller samma plats vare sig systemfälten syns eller inte.
    val barsInsets = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)

    LaunchedEffect(layers) {
        renderer.showConstellationLines = layers.constellationLines
        renderer.showStars = layers.stars
        renderer.showSolarSystem = layers.solarSystem
        renderer.showGalaxy = layers.galaxy
        renderer.showMilkyWay = layers.milkyWay
    }

    // Skärmens rotation behövs för att tolka sensorerna rätt (se DeviceOrientationSource).
    val configuration = LocalConfiguration.current
    LaunchedEffect(configuration) {
        viewModel.orientation.displayRotation = view.display?.rotation ?: 0
    }

    // Sensorer och ritning är bara igång medan appen syns – annars drar de batteri i onödan. Det
    // gäller också när fotoläget täcker himlen ([paused]); grafikminnet behålls, så den startar direkt.
    LifecycleResumeEffect(glView, paused) {
        if (paused) return@LifecycleResumeEffect onPauseOrDispose {}
        view.keepScreenOn = true
        viewModel.orientation.displayRotation = view.display?.rotation ?: 0
        viewModel.orientation.start()
        glView?.onResume()
        onPauseOrDispose {
            glView?.onPause()
            viewModel.orientation.stop()
            view.keepScreenOn = false
        }
    }

    // Plats vid start: telefonens plats – vi frågar om behörighet en gång. Säger användaren nej, eller
    // har valt bort den i inställningarna, visas himlen från en ungefärlig plats (tidszonen).
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { viewModel.useDeviceLocation() }
    }
    var askedForLocation by rememberSaveable { mutableStateOf(false) }
    // Tillbaka från Androids inställningar: har platsbehörigheten tagits bort märks det direkt.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.checkLocationPermission()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        if (viewModel.prefersPlace()) return@LaunchedEffect
        if (viewModel.hasLocationPermission()) {
            viewModel.useDeviceLocation()
        } else if (!askedForLocation) {
            askedForLocation = true
            permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    var showCalibration by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(headingQuality) {
        if (headingQuality == HeadingQuality.GOOD) showCalibration = false
    }
    var showLayers by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    var showLocation by rememberSaveable { mutableStateOf(false) }
    var showPremium by rememberSaveable { mutableStateOf(false) }
    val premium by viewModel.premium.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    var showTime by rememberSaveable { mutableStateOf(false) }
    val fixedTime by viewModel.fixedTime.collectAsStateWithLifecycle()
    // Bara en panel i taget.
    val openSettings = { showLayers = false; showCalibration = false; showSearch = false; showTime = false; showSettings = true }
    val openTime = { showLayers = false; showCalibration = false; showSearch = false; showSettings = false; showTime = true }
    // Var knapparna sitter på skärmen, så att panelerna kan växa ut ur dem.
    var layersAnchor by remember { mutableStateOf<Rect?>(null) }
    var calibrationAnchor by remember { mutableStateOf<Rect?>(null) }
    var settingsAnchor by remember { mutableStateOf<Rect?>(null) }
    var searchAnchor by remember { mutableStateOf<Rect?>(null) }
    var timeAnchor by remember { mutableStateOf<Rect?>(null) }
    // Sökknappen sitter uppe till höger och panelen fälls ut nedåt, så tangentbordet kommer aldrig
    // i vägen. Knapparna följer bara systemfälten, inte tangentbordet, så inget flyttar sig.
    val keyboard = LocalSoftwareKeyboardController.current
    // Knappen är en del av panelens gelé ända tills panelen är helt inne igen.
    val layersPopout = rememberPopoutState(showLayers)
    val calibrationPopout = rememberPopoutState(showCalibration)
    val settingsPopout = rememberPopoutState(showSettings)
    val searchPopout = rememberPopoutState(showSearch)
    val timePopout = rememberPopoutState(showTime)
    val timeMerged by remember { derivedStateOf { timePopout.mergeAmount } }
    val layersMerged by remember { derivedStateOf { layersPopout.mergeAmount } }
    val calibrationMerged by remember { derivedStateOf { calibrationPopout.mergeAmount } }
    val settingsMerged by remember { derivedStateOf { settingsPopout.mergeAmount } }
    val searchMerged by remember { derivedStateOf { searchPopout.mergeAmount } }
    LaunchedEffect(selection) { if (selection != null) { showSettings = false; showSearch = false; showTime = false } }

    val placedLabels = remember { ArrayList<PlacedLabel>() }
    val compassShort = stringArrayResource(R.array.compass_short).toList()

    // Varje bildruta: vilken stjärnbild ligger mitt i bild, och åt vilket väderstreck tittar vi?
    // Stjärnbilden avgörs av IAU:s officiella gränser, precis som i en stjärnatlas.
    var heading by remember { mutableFloatStateOf(0f) }
    var centerConstellation by remember { mutableIntStateOf(-1) }
    val indexByAbbreviation = remember { viewModel.constellations.withIndex().associate { it.value.abbreviation to it.index } }
    LaunchedEffect(Unit) {
        var lastLookup = 0L
        while (true) {
            val now = withFrameNanos { it }
            val camera = renderer.frameCamera ?: continue
            val h = camera.headingDeg()
            if (abs(h - heading) >= 1f) heading = h
            if (now - lastLookup > 100_000_000L) { // tio gånger i sekunden räcker
                lastLookup = now
                val f = camera.forwardEquatorial()
                val ra = (atan2(f[1].toDouble(), f[0].toDouble()) * RAD_TO_DEG + 360.0) % 360.0
                val dec = asin(f[2].coerceIn(-1f, 1f).toDouble()) * RAD_TO_DEG
                centerConstellation = indexByAbbreviation[SkyCalculator.constellationOf(ra, dec)] ?: -1
            }
        }
    }
    // Den valda stjärnbilden lyser upp var den än står; annars den som ligger mitt i bild.
    val selectedFigure = (selection?.obj as? SkyObject.ConstellationFigure)?.index
    LaunchedEffect(centerConstellation, selectedFigure, layers.constellationLines) {
        renderer.highlightedConstellation = if (layers.constellationLines) selectedFigure ?: centerConstellation else -1
    }

    // Arket: dolt när inget är valt, kort när något är valt, helt uppdraget för all fakta.
    val sheetState = rememberStandardBottomSheetState(initialValue = SheetValue.Hidden, skipHiddenState = false)
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    var peekHeight by remember { mutableStateOf(220.dp) }
    val navBar = with(density) { WindowInsets.navigationBarsIgnoringVisibility.getBottom(this).toDp() }

    // Bred, låg skärm (telefonen liggande, surfplattan liggande): faktakortet blir en panel vid
    // sidan, så att himlen och det man tryckt på syns bredvid. Stående behåller arket nerifrån.
    val windowSize = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val wide = with(density) { windowSize.width.toDp() >= 600.dp } && windowSize.width > windowSize.height
    val sidePanelWidth = with(density) { minOf(400.dp, windowSize.width.toDp() * 0.45f) }
    val currentWide by androidx.compose.runtime.rememberUpdatedState(wide)

    LaunchedEffect(selection?.obj, wide) {
        if (selection != null && !wide) sheetState.partialExpand() else sheetState.hide()
    }
    // Drar man ner arket helt avmarkeras objektet (inte när arket bara göms för sidopanelen).
    LaunchedEffect(Unit) {
        snapshotFlow { sheetState.currentValue }.collect { value ->
            if (value == SheetValue.Hidden && !currentWide && viewModel.selection.value != null) viewModel.select(null)
        }
    }
    // Arkets gelé-gung: en fjäder som räknas om varje bildruta och drivs av arkets acceleration.
    // När arket sätter fart släpar gelén efter (trycks ihop), när det bromsar fortsätter den (sträcks
    // ut) och svänger sedan mjukt tillbaka – vid öppning, stängning och när man drar upp det.
    val sheetJiggle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(sheetState) {
        var lastOffset = Float.NaN
        var lastVelocity = 0f
        var lastTime = 0L
        var stretch = 0f
        var stretchVelocity = 0f
        while (true) {
            withFrameNanos { now ->
                val offset = runCatching { sheetState.requireOffset() }.getOrDefault(Float.NaN)
                if (lastTime != 0L && !offset.isNaN() && !lastOffset.isNaN()) {
                    val dt = ((now - lastTime) / 1e9f).coerceIn(0.004f, 0.05f)
                    // Uppåt är positiv hastighet. Utjämnad, så att enstaka ojämna bildrutor inte rycker.
                    val velocity = lastVelocity + (-(offset - lastOffset) / dt - lastVelocity) * 0.45f
                    val acceleration = (velocity - lastVelocity) / dt
                    lastVelocity = velocity
                    val force = -SHEET_STIFFNESS * stretch - SHEET_DAMPING * stretchVelocity - acceleration / SHEET_ACCEL_FOR_FULL_STRETCH * SHEET_STIFFNESS
                    stretchVelocity += force * dt
                    stretch = (stretch + stretchVelocity * dt).coerceIn(-1f, 1f)
                    if (kotlin.math.abs(stretch) < 0.0005f && kotlin.math.abs(stretchVelocity) < 0.01f) {
                        stretch = 0f
                        stretchVelocity = 0f
                    }
                    if (sheetJiggle.floatValue != stretch) sheetJiggle.floatValue = stretch
                }
                lastOffset = offset
                lastTime = now
            }
        }
    }
    // Siktesläget: det som hamnar i ringen mitt i bild visas i arket. Ringen fäster först när man
    // hållit något i den en kort stund, så att arket inte fladdrar medan man sveper. När ringen är tom
    // en stund stängs arket. Medan arket är uppdraget byts inget – då läser man.
    var aiming by rememberSaveable { mutableStateOf(false) }
    val currentBodies by androidx.compose.runtime.rememberUpdatedState(bodyLabels)
    LaunchedEffect(aiming, layers) {
        if (!aiming) return@LaunchedEffect
        var candidate: SkyObject? = null
        var candidateSince = 0L
        var emptySince = 0L
        // Det man drog bort arket för fäster inte igen förrän det lämnat ringen.
        var dismissed: SkyObject? = null
        var shown: SkyObject? = viewModel.selection.value?.obj
        while (true) {
            delay(AIM_POLL_MS)
            val camera = renderer.frameCamera ?: continue
            if (sheetState.currentValue == SheetValue.Expanded || sheetState.targetValue == SheetValue.Expanded) continue
            val now = System.currentTimeMillis()
            val current = viewModel.selection.value?.obj
            if (shown != null && current == null) dismissed = shown // dragit ner arket
            shown = current
            val middle = Offset(camera.width / 2f, camera.height / 2f)
            val inRing = findNearest(middle, camera, viewModel, currentBodies, currentSatellites, layers.solarSystem, layers.stars, layers.galaxy, density.density)
            if (inRing != dismissed) dismissed = null
            val wanted = inRing?.takeIf { it != dismissed }
            if (wanted != candidate) {
                candidate = wanted
                candidateSince = now
            }
            if (wanted == null) {
                if (emptySince == 0L) emptySince = now
                if (current != null && now - emptySince > AIM_RELEASE_MS) {
                    viewModel.select(null)
                    shown = null
                }
            } else {
                emptySince = 0L
                if (wanted != current && now - candidateSince > AIM_DWELL_MS) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    viewModel.select(wanted)
                    shown = wanted
                }
            }
        }
    }

    BackHandler(enabled = selection != null) {
        if (sheetState.currentValue == SheetValue.Expanded) scope.launch { sheetState.partialExpand() } else viewModel.select(null)
    }

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = peekHeight + navBar,
        sheetShape = RoundedCornerShape(topStart = SkyShapes.Sheet, topEnd = SkyShapes.Sheet),
        sheetContainerColor = Color.Transparent,
        sheetShadowElevation = 0.dp, // arkets gelé ritar sin egen violetta skugga
        sheetDragHandle = null,
        sheetMaxWidth = 640.dp,
        containerColor = Color.Black,
        sheetContent = {
            val details = rememberLast(selection)
            if (details != null && !wide) {
                Box(
                    Modifier.graphicsLayer {
                        // Gelé: sträckt (högre och smalare) när arket far uppåt, hoptryckt när det far
                        // nedåt. Från nederkanten, så att det är överkanten som gungar.
                        val j = sheetJiggle.floatValue
                        scaleY = 1f + 0.035f * j
                        scaleX = 1f - 0.025f * j
                        renderEffect = nightFilter
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    },
                ) {
                    ObjectSheetContent(details, onClose = { viewModel.select(null) }, onPeekHeight = { peekHeight = it }, collapsed = sheetState.targetValue != SheetValue.Expanded)
                }
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                factory = { context -> SkyGlView(context, renderer).also { glView = it } },
                modifier = Modifier.fillMaxSize(),
            )

            // Allt ovanpå himlen ligger i ett eget lager, så att nattlägets filter tar allt på en gång.
            Box(Modifier.fillMaxSize().graphicsLayer { renderEffect = nightFilter }) {
            SkyOverlay(
                renderer = renderer,
                layers = layers,
                constellationLabels = viewModel.constellationLabels,
                starLabels = viewModel.starLabels,
                bodyLabels = bodyLabels,
                andromedaLabel = viewModel.andromedaLabel,
                deepSkyLabels = viewModel.deepSkyLabels,
                deepSkyTypes = viewModel.deepSkyTypes,
                skyNow = viewModel::skyNow,
                satellites = satellites,
                compassShort = compassShort,
                selection = selection,
                placed = placedLabels,
                aiming = aiming,
                // Pilen hålls fri från knapparna och, när något är valt, från faktaarket.
                guideInsets = with(density) {
                    GuideInsets(
                        left = 8.dp.toPx(),
                        top = (WindowInsets.statusBarsIgnoringVisibility.getTop(this).toDp() + 72.dp).toPx(),
                        right = (if (wide && selection != null) sidePanelWidth + PANEL_MARGIN * 2 else 8.dp).toPx(),
                        bottom = (navBar + if (selection != null && !wide) peekHeight else 80.dp).toPx(),
                    )
                },
            )

            // Gester: tryck = välj, ett finger = dra runt himlen, två fingrar = zooma / finjustera kompassen.
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        val slop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            touching.set(true)
                            var moved = false
                            var maxPointers = 1
                            var travelled = Offset.Zero
                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.count { it.pressed }
                                maxPointers = maxOf(maxPointers, pressed)
                                val pan = event.calculatePan()
                                val zoom = event.calculateZoom()
                                travelled += pan
                                if (!moved && (travelled.getDistance() > slop || (pressed > 1 && abs(zoom - 1f) > 0.01f))) {
                                    moved = true
                                }
                                val camera = renderer.frameCamera
                                if (moved && camera != null) {
                                    if (pressed >= 2) {
                                        viewModel.camera.zoom(zoom)
                                        if (viewModel.camera.followDevice) {
                                            viewModel.camera.adjustHeading(pan.x, camera)
                                        } else {
                                            viewModel.camera.pan(pan.x, pan.y, camera)
                                        }
                                    } else if (maxPointers == 1) {
                                        viewModel.camera.pan(pan.x, pan.y, camera)
                                        viewModel.onManualPan()
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                            touching.set(false)

                            // I siktesläget är det ringen som väljer, inte fingret.
                            if (!moved && maxPointers == 1 && !aiming) {
                                val camera = renderer.frameCamera
                                if (camera != null) {
                                    // Ett tryck på ett namn väljer alltid det namnets objekt, annars det
                                    // som ligger närmast fingret. Tom himmel stänger arket.
                                    val tapped = placedLabels.firstOrNull { it.obj !is SkyObject.ConstellationFigure && it.bounds.contains(down.position) }?.obj
                                        ?: findNearest(down.position, camera, viewModel, bodyLabels, satellites, layers.solarSystem, layers.stars, layers.galaxy, density.density)
                                        ?: placedLabels.firstOrNull { it.obj is SkyObject.ConstellationFigure && it.bounds.contains(down.position) }?.obj
                                    if (tapped != null) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                    viewModel.select(tapped)
                                }
                            }
                        }
                    },
            )

            // Snabbåtgärder som fälls ut ur sin knapp och sitter ihop med den (en i taget).
            JellyPopout(
                visible = showLayers,
                state = layersPopout,
                anchor = layersAnchor,
                anchorRadius = 26.dp,
                direction = PopoutDirection.ABOVE,
                onDismiss = { showLayers = false },
            ) {
                LayersPanelContent(layers, onChange = viewModel::updateLayers)
            }
            JellyPopout(
                visible = showCalibration,
                state = calibrationPopout,
                anchor = calibrationAnchor,
                anchorRadius = 20.dp,
                direction = PopoutDirection.UNDER_PILL,
                onDismiss = { showCalibration = false },
            ) {
                CalibrationPanelContent(onDismiss = { showCalibration = false })
            }
            JellyPopout(
                visible = showSettings,
                state = settingsPopout,
                anchor = settingsAnchor,
                anchorRadius = 26.dp,
                direction = PopoutDirection.ABOVE,
                onDismiss = { showSettings = false },
            ) {
                SettingsPanelContent(viewModel, onDismiss = { showSettings = false }, onAbout = { showSettings = false; showAbout = true }, onAppearance = { showSettings = false; showAppearance = true }, onLocation = { showSettings = false; showLocation = true })
            }
            JellyPopout(
                visible = showTime,
                state = timePopout,
                anchor = timeAnchor,
                anchorRadius = 22.dp,
                direction = PopoutDirection.BELOW,
                onDismiss = { showTime = false },
                width = 480.dp,
                wide = true,
            ) {
                TimePanelContent(fixedTime, location.geo, onChange = viewModel::setSkyTime)
            }
            JellyPopout(
                visible = showSearch,
                state = searchPopout,
                anchor = searchAnchor,
                anchorRadius = 26.dp,
                direction = PopoutDirection.BELOW,
                onDismiss = { keyboard?.hide(); showSearch = false },
                // En liten panel: bara förslagen och sökfältet.
                width = 300.dp,
            ) {
                // ISS går att söka fram när den visas (den flyttar sig, men namnet räcker här).
                val iss = satellites.firstOrNull { it.isIss }
                val targets = remember(bodyLabels, iss != null) {
                    listOfNotNull(iss?.let { SearchTarget(it.labelAt(viewModel.skyNow()), SkyColors.Satellite) }) +
                    bodyLabels.map { SearchTarget(it, SkyColors.Wanderer) } +
                        viewModel.starLabels.map { SearchTarget(it, SkyColors.Star) } +
                        viewModel.constellationLabels.map { SearchTarget(it, SkyColors.Constellation) } +
                        SearchTarget(viewModel.andromedaLabel, SkyColors.Star) +
                        viewModel.deepSkyLabels.map { SearchTarget(it, SkyColors.Star) }
                }
                SearchPanelContent(
                    targets = targets,
                    popular = popularTargets(targets),
                    onPick = { obj ->
                        keyboard?.hide()
                        showSearch = false
                        aiming = false // ett sökt objekt ska stå kvar, inte bytas av ringen
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        viewModel.select(obj)
                    },
                )
            }

            // --- Knappar ovanpå himlen ---

            // Uppe till vänster: kompassen, som också börjar följa telefonen när man trycker på den.
            // Den tonas bort medan sökpanelen är öppen, eftersom panelen breder ut sig dit.
            AnimatedVisibility(
                visible = !showSearch && !showTime,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopStart),
            ) {
            Column(
                modifier = Modifier
                    .windowInsetsPadding(barsInsets)
                    .padding(start = 16.dp, top = 8.dp, end = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CompassButton(
                        heading = { heading },
                        words = compassShort,
                        following = following,
                        description = stringResource(R.string.action_follow_device),
                        onClick = { viewModel.followDevice() },
                    )
                    // Siktesläget bredvid kompassen: man siktar med telefonen, så läget börjar följa den.
                    JellyButton(
                        R.drawable.ic_aim,
                        stringResource(R.string.action_aim),
                        onClick = {
                            aiming = !aiming
                            if (aiming) {
                                showLayers = false; showSettings = false; showCalibration = false
                                viewModel.select(null)
                                viewModel.followDevice()
                            } else {
                                viewModel.select(null)
                            }
                        },
                        active = aiming,
                        size = SECONDARY_BUTTON,
                    )
                }
                AnimatedVisibility(visible = following && headingQuality == HeadingQuality.POOR, enter = fadeIn(), exit = fadeOut()) {
                    StatusPill(
                        stringResource(R.string.chip_calibrate),
                        R.drawable.ic_compass,
                        onClick = { showLayers = false; showSearch = false; showCalibration = !showCalibration },
                        merged = calibrationMerged,
                        modifier = Modifier.onGloballyPositioned { calibrationAnchor = it.boundsInRoot() },
                    )
                }
                // Himlen visar en annan tid än nu: säg det, och ett tryck öppnar tidspanelen.
                AnimatedVisibility(visible = fixedTime != null && !showTime, enter = fadeIn(), exit = fadeOut()) {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val shownTime = fixedTime ?: 0L
                    val zone = java.time.ZoneId.systemDefault()
                    val sameDay = java.time.Instant.ofEpochMilli(shownTime).atZone(zone).toLocalDate() == java.time.LocalDate.now(zone)
                    val clock = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(shownTime))
                    val text = if (sameDay) stringResource(R.string.time_showing, clock)
                    else stringResource(R.string.time_showing_day, java.time.Instant.ofEpochMilli(shownTime).atZone(zone).format(java.time.format.DateTimeFormatter.ofPattern("EEE d/M", androidx.compose.ui.platform.LocalConfiguration.current.locales[0])).trimEnd('.'), clock)
                    StatusPill(text, R.drawable.ic_clock, onClick = { if (!showTime) openTime() })
                }
                // En ort man valt själv (inte telefonens plats): visa vilken, diskret, så att man vet
                // varifrån himlen räknas.
                AnimatedVisibility(visible = location.source == com.stellidex.data.LocationSource.PLACE && !showTime, enter = fadeIn(), exit = fadeOut()) {
                    StatusPill(location.placeName.orEmpty(), R.drawable.ic_location, onClick = { showLocation = true })
                }
            }
            }

            // Uppe till höger: hitta något på himlen. Panelen fälls ut nedåt, bort från tangentbordet,
            // så att den aldrig behöver flytta sig. Valet visas sedan med en pil på himlen.
            // På bred skärm går den undan medan faktapanelen ligger där.
            AnimatedVisibility(
                visible = !(wide && selection != null),
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(barsInsets)
                    .padding(end = 16.dp, top = 6.dp),
            ) {
                // Tiden bredvid sökningen, en aning mindre (som siktet vid kompassen). Den lyser mint
                // när himlen visar en annan tid än nu.
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AnimatedVisibility(visible = !showSearch, enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut() + scaleOut(targetScale = 0.8f)) {
                        JellyButton(
                            R.drawable.ic_clock,
                            stringResource(R.string.action_time),
                            onClick = { if (showTime) showTime = false else openTime() },
                            // Mint betyder här att himlen visar en annan tid än nu – inte att panelen är öppen.
                            active = fixedTime != null,
                            merged = timeMerged,
                            highlightWhenOpen = false,
                            size = SECONDARY_BUTTON,
                            modifier = Modifier.onGloballyPositioned { timeAnchor = it.boundsInRoot() },
                        )
                    }
                    // Medan tidspanelen är öppen ligger den under sökknappen: knappen tonas bort men behåller
                    // sin plats, så att klockknappen inte flyttar sig. Ett tryck där stänger tidspanelen.
                    val searchAlpha by androidx.compose.animation.core.animateFloatAsState(if (showTime) 0f else 1f, label = "sök")
                    JellyButton(
                        R.drawable.ic_search,
                        stringResource(R.string.action_search),
                        onClick = {
                            if (showTime) {
                                showTime = false
                            } else if (showSearch) {
                                keyboard?.hide(); showSearch = false
                            } else {
                                showLayers = false; showCalibration = false; showSettings = false; showTime = false; showSearch = true
                            }
                        },
                        merged = searchMerged,
                        modifier = Modifier.graphicsLayer { alpha = searchAlpha }.onGloballyPositioned { searchAnchor = it.boundsInRoot() },
                    )
                }
            }

            // Nere till vänster: inställningar, en panel som fälls ut snett uppåt ur knappen, och
            // bredvid den fotoläget – en aning mindre, som siktesläget bredvid kompassen.
            AnimatedVisibility(
                visible = selection == null && !showLayers, // ur vägen när filterpanelen breder ut sig hit
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f),
                modifier = Modifier.align(Alignment.BottomStart).windowInsetsPadding(barsInsets).padding(start = 16.dp, bottom = 16.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    JellyButton(
                        R.drawable.ic_settings,
                        stringResource(R.string.action_settings),
                        onClick = { if (showSettings) showSettings = false else openSettings() },
                        merged = settingsMerged,
                        modifier = Modifier.onGloballyPositioned { settingsAnchor = it.boundsInRoot() },
                    )
                    // Inställningspanelen breder ut sig över den här platsen, så knappen går undan då.
                    AnimatedVisibility(visible = !showSettings, enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut() + scaleOut(targetScale = 0.8f)) {
                        var photoCenter by remember { mutableStateOf(Offset.Zero) }
                        Box {
                            JellyButton(
                                R.drawable.ic_camera,
                                stringResource(R.string.action_photo),
                                onClick = { showSearch = false; showCalibration = false; if (premium) onOpenPhoto(photoCenter) else showPremium = true },
                                size = SECONDARY_BUTTON,
                                modifier = Modifier.onGloballyPositioned { photoCenter = it.boundsInRoot().center },
                            )
                            // Hänglåset, som på temana och ikonerna: fotoläget ingår i Premium.
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !premium,
                                enter = fadeIn() + scaleIn(initialScale = 0.6f),
                                exit = fadeOut() + scaleOut(targetScale = 0.6f),
                                modifier = Modifier.align(Alignment.TopEnd).then(Modifier.offset(x = 4.dp, y = (-4).dp)),
                            ) {
                                Box(
                                    Modifier
                                        .size(20.dp)
                                        .jelly(androidx.compose.foundation.shape.CircleShape, elevation = 3.dp, sheen = false),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(painterResource(R.drawable.ic_lock), contentDescription = stringResource(R.string.appearance_locked), tint = SkyColors.OnSurface, modifier = Modifier.size(11.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Nere till höger: filter, där tummen når strömbrytarna. Panelen fälls ut snett uppåt.
            AnimatedVisibility(
                visible = selection == null && !showSettings, // ur vägen när inställningspanelen breder ut sig hit
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f),
                modifier = Modifier.align(Alignment.BottomEnd).windowInsetsPadding(barsInsets).padding(end = 16.dp, bottom = 16.dp),
            ) {
                JellyButton(
                    R.drawable.ic_layers,
                    stringResource(R.string.action_layers),
                    onClick = {
                        if (showLayers) {
                            showLayers = false
                        } else {
                            showCalibration = false; showSettings = false; showSearch = false; showLayers = true
                        }
                    },
                    merged = layersMerged,
                    modifier = Modifier.onGloballyPositioned { layersAnchor = it.boundsInRoot() },
                )
            }

            // Faktakortet som sidopanel på bred skärm. Ovanpå knapparna, så att de dyker fram bakom
            // panelen när den glider ut i stället för att ligga över den.
            if (wide) {
                ObjectSidePanel(selection, barsInsets, sidePanelWidth, onClose = { viewModel.select(null) })
            }

            // Om Stellidex: ett ark över allt, inne i nattlagret så att det också blir rött.
            AboutSheet(
                visible = showAbout,
                topInset = with(density) { barsInsets.getTop(this).toDp() },
                onClose = { showAbout = false },
                premium = premium,
                onTestPremium = viewModel::setTestPremium,
            )
            AppearanceSheet(
                visible = showAppearance,
                topInset = with(density) { barsInsets.getTop(this).toDp() },
                themeId = appearance.themeId,
                iconId = appearance.iconId,
                premium = premium,
                onTheme = viewModel::setTheme,
                onIcon = viewModel::setIcon,
                onPremium = { showPremium = true },
                onClose = { showAppearance = false },
            )
            // Utan plats: ett kort över knapparna längst ner, tills man gett telefonens plats eller valt en ort.
            AnimatedVisibility(
                visible = location.missing && selection == null && !showSettings && !showLayers && !showSearch && !showTime,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(barsInsets)
                    .padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
                    .widthIn(max = 480.dp),
            ) {
                MissingLocationCard(location, viewModel::hasLocationPermission, viewModel::useDeviceLocation, onChoosePlace = { showLocation = true })
            }
            LocationSheet(
                visible = showLocation,
                topInset = with(density) { barsInsets.getTop(this).toDp() },
                location = location,
                hasPermission = viewModel::hasLocationPermission,
                useDevice = viewModel::useDeviceLocation,
                search = viewModel::searchPlaces,
                onPlace = viewModel::usePlace,
                onClose = { showLocation = false },
            )
            PremiumSheet(
                visible = showPremium,
                topInset = with(density) { barsInsets.getTop(this).toDp() },
                premium = premium,
                onClose = { showPremium = false },
            )
            }
        }
    }
}

/** Behåller senaste värdet som inte var null, så att innehållet finns kvar medan det animeras bort. */
@Composable
private fun <T : Any> rememberLast(value: T?): T? {
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    return last
}

private fun distanceDp(label: SkyLabel, to: Offset, camera: FrameCamera, density: Float): Float {
    val point = FloatArray(2)
    if (!camera.projectEquatorial(label.x, label.y, label.z, point)) return Float.MAX_VALUE
    return Offset(point[0] - to.x, point[1] - to.y).getDistance() / density
}

/**
 * Det objekt som ligger närmast en punkt på skärmen. Prioritet: sol/måne/planet → satellit → galaxen →
 * närmaste stjärna (ljusa stjärnor får företräde). Bara det som faktiskt visas räknas.
 */
private fun findNearest(
    at: Offset,
    camera: FrameCamera,
    viewModel: SkyViewModel,
    bodyLabels: List<SkyLabel>,
    satellites: List<SatelliteMark>,
    solarSystem: Boolean,
    stars: Boolean,
    galaxy: Boolean,
    density: Float,
): SkyObject? {
    if (solarSystem) {
        val body = bodyLabels.minByOrNull { distanceDp(it, at, camera, density) }
        if (body != null && distanceDp(body, at, camera, density) < BODY_TOUCH_RADIUS_DP) return body.obj
    }
    // Satelliter: ISS först, sedan den närmaste Starlink.
    if (satellites.isNotEmpty()) {
        val now = viewModel.skyNow()
        val nearest = satellites
            .map { it to distanceDp(it.labelAt(now), at, camera, density) }
            .filter { it.second < BODY_TOUCH_RADIUS_DP }
            .minByOrNull { (sat, distance) -> if (sat.isIss) distance - 1000f else distance }
        if (nearest != null) return nearest.first.obj
    }
    val andromeda = viewModel.andromedaLabel
    if (galaxy && distanceDp(andromeda, at, camera, density) < BODY_TOUCH_RADIUS_DP) return andromeda.obj
    if (galaxy) {
        // Messier-objekten: bara de som syns vid den här zoomen.
        val limit = deepSkyLimitMagnitude(camera.fovDeg)
        val dso = viewModel.deepSkyLabels
            .filter { it.magnitude <= limit }
            .minByOrNull { distanceDp(it, at, camera, density) }
        if (dso != null && distanceDp(dso, at, camera, density) < STAR_TOUCH_RADIUS_DP) return dso.obj
    }
    if (!stars) return null

    // Stjärnor: närmast vinner, men en ljus stjärna "drar till sig" från svaga grannar.
    val limit = SkyRenderer.limitingMagnitude(camera.fovDeg)
    var best: SkyLabel? = null
    var bestScore = Float.MAX_VALUE
    for (label in viewModel.starLabels) {
        val index = (label.obj as SkyObject.Star).index
        if (label.magnitude > limit && !viewModel.isFigureStar[index]) continue
        val distance = distanceDp(label, at, camera, density)
        if (distance > STAR_TOUCH_RADIUS_DP) continue
        val score = distance - (limit - label.magnitude) * 3f
        if (score < bestScore) {
            bestScore = score
            best = label
        }
    }
    return best?.obj
}

/** Siktesläget: hur ofta ringen tittar, hur länge något ska ligga i den, hur länge den får vara tom. */
private const val AIM_POLL_MS = 50L
private const val AIM_DWELL_MS = 350L
private const val AIM_RELEASE_MS = 700L

private const val BODY_TOUCH_RADIUS_DP = 34f
private const val STAR_TOUCH_RADIUS_DP = 26f

/** Arkets gelé: fjäderns styvhet och dämpning (ungefär fyra svängningar per sekund, dämpas snabbt). */
private const val SHEET_STIFFNESS = 650f
private const val SHEET_DAMPING = 2f * 0.5f * 25.5f

/** Hur kraftigt arket ska accelerera (pixlar per sekund²) för att gelén ska sträckas ut fullt. */
private const val SHEET_ACCEL_FOR_FULL_STRETCH = 90000f

/** Knappar som hör till en större granne (siktesläget vid kompassen, fotoläget vid inställningar). */
private val SECONDARY_BUTTON = 44.dp
