package com.stellidex.app.sky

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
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
 *  - Uppe till vänster: kompassen (vart man tittar). Uppe till höger: filter och meny.
 *  - Nere till höger: följ telefonen.
 *  - Stjärnbilden mitt i bild tonas upp mjukt medan man rör telefonen.
 *  - Trycker man på något glider ett ark upp med det viktigaste; drar man arket uppåt kommer all fakta.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkyScreen(viewModel: SkyViewModel, onOpenSettings: () -> Unit) {
    val density = LocalDensity.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val renderer = remember {
        SkyRenderer(viewModel.stars, viewModel.constellations, viewModel.isNamedStar, viewModel.camera, density.density)
    }
    var glView by remember { mutableStateOf<SkyGlView?>(null) }

    val scene by viewModel.scene.collectAsStateWithLifecycle()
    val bodyLabels by viewModel.bodyLabels.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    val layers by viewModel.layers.collectAsStateWithLifecycle()
    val headingQuality by viewModel.headingQuality.collectAsStateWithLifecycle()
    val location by viewModel.location.collectAsStateWithLifecycle()

    LaunchedEffect(scene) { renderer.scene = scene }
    LaunchedEffect(layers) {
        renderer.showConstellationLines = layers.constellationLines
        renderer.showStars = layers.stars
        renderer.showSolarSystem = layers.solarSystem
        renderer.showGalaxy = layers.galaxy
    }

    // Skärmens rotation behövs för att tolka sensorerna rätt (se DeviceOrientationSource).
    val configuration = LocalConfiguration.current
    LaunchedEffect(configuration) {
        viewModel.orientation.displayRotation = view.display?.rotation ?: 0
    }

    // Sensorer och ritning är bara igång medan appen syns – annars drar de batteri i onödan.
    LifecycleResumeEffect(glView) {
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

    // Plats vid start: har användaren valt en ort själv används den. Annars telefonens plats –
    // vi frågar om behörighet en gång. Säger användaren nej visas himlen från standardplatsen.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { viewModel.useDeviceLocation() }
    }
    var askedForLocation by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (viewModel.isManualLocation()) return@LaunchedEffect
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
    // Var knapparna sitter på skärmen, så att panelerna kan växa ut ur dem.
    var layersAnchor by remember { mutableStateOf<Rect?>(null) }
    var calibrationAnchor by remember { mutableStateOf<Rect?>(null) }

    val placedLabels = remember { ArrayList<PlacedLabel>() }
    val compassShort = stringArrayResource(R.array.compass_short).toList()
    val compassWords = stringArrayResource(R.array.compass_directions).toList()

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
    LaunchedEffect(centerConstellation, layers.constellationLines) {
        renderer.highlightedConstellation = if (layers.constellationLines) centerConstellation else -1
    }

    // Arket: dolt när inget är valt, kort när något är valt, helt uppdraget för all fakta.
    val sheetState = rememberStandardBottomSheetState(initialValue = SheetValue.Hidden, skipHiddenState = false)
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    var peekHeight by remember { mutableStateOf(220.dp) }
    val navBar = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    LaunchedEffect(selection?.obj) {
        if (selection != null) sheetState.partialExpand() else sheetState.hide()
    }
    // Drar man ner arket helt avmarkeras objektet.
    LaunchedEffect(Unit) {
        snapshotFlow { sheetState.currentValue }.collect { value ->
            if (value == SheetValue.Hidden && viewModel.selection.value != null) viewModel.select(null)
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
        sheetShadowElevation = 16.dp,
        sheetDragHandle = null,
        sheetMaxWidth = 640.dp,
        containerColor = Color.Black,
        sheetContent = {
            val details = rememberLast(selection)
            if (details != null) {
                ObjectSheetContent(details, onClose = { viewModel.select(null) }, onPeekHeight = { peekHeight = it })
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                factory = { context -> SkyGlView(context, renderer).also { glView = it } },
                modifier = Modifier.fillMaxSize(),
            )

            SkyOverlay(
                renderer = renderer,
                layers = layers,
                constellationLabels = viewModel.constellationLabels,
                starLabels = viewModel.starLabels,
                bodyLabels = bodyLabels,
                andromedaLabel = viewModel.andromedaLabel,
                compassShort = compassShort,
                selection = selection,
                placed = placedLabels,
            )

            // Gester: tryck = välj, ett finger = dra runt himlen, två fingrar = zooma / finjustera kompassen.
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        val slop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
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

                            if (!moved && maxPointers == 1) {
                                val camera = renderer.frameCamera
                                if (camera != null) {
                                    // Ett tryck på ett namn väljer alltid det namnets objekt, annars det
                                    // som ligger närmast fingret. Tom himmel stänger arket.
                                    val tapped = placedLabels.firstOrNull { it.obj !is SkyObject.ConstellationFigure && it.bounds.contains(down.position) }?.obj
                                        ?: findNearest(down.position, camera, viewModel, bodyLabels, layers.solarSystem, layers.stars, layers.galaxy, density.density)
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
                anchor = layersAnchor,
                anchorRadius = 26.dp,
                direction = PopoutDirection.LEFT,
                onDismiss = { showLayers = false },
            ) {
                LayersPanelContent(layers, onChange = viewModel::updateLayers)
            }
            JellyPopout(
                visible = showCalibration,
                anchor = calibrationAnchor,
                anchorRadius = 20.dp,
                direction = PopoutDirection.DOWN,
                onDismiss = { showCalibration = false },
            ) {
                CalibrationPanelContent(onDismiss = { showCalibration = false })
            }

            // --- Knappar ovanpå himlen ---

            // Uppe till vänster: kompassen, som också börjar följa telefonen när man trycker på den.
            // Den tonas bort medan filterpanelen är öppen, eftersom panelen breder ut sig dit.
            AnimatedVisibility(
                visible = !showLayers,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopStart),
            ) {
            Column(
                modifier = Modifier
                    .safeDrawingPadding()
                    .padding(start = 16.dp, top = 8.dp, end = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompassButton(
                    headingDeg = heading,
                    word = compassWords[((heading / 45f).roundToInt() % 8 + 8) % 8].replaceFirstChar { it.uppercase() },
                    following = following,
                    description = stringResource(R.string.action_follow_device),
                    onClick = { viewModel.followDevice() },
                )
                AnimatedVisibility(visible = following && headingQuality == HeadingQuality.POOR, enter = fadeIn(), exit = fadeOut()) {
                    StatusPill(
                        stringResource(R.string.chip_calibrate),
                        R.drawable.ic_compass,
                        onClick = { showLayers = false; showCalibration = !showCalibration },
                        merged = showCalibration,
                        modifier = Modifier.onGloballyPositioned { calibrationAnchor = it.boundsInRoot() },
                    )
                }
                AnimatedVisibility(visible = location.isDefault, enter = fadeIn(), exit = fadeOut()) {
                    StatusPill(stringResource(R.string.chip_default_location), R.drawable.ic_location, onClick = onOpenSettings)
                }
            }
            }

            // Uppe till höger: filter (en snabbåtgärd som fälls ut ur knappen).
            JellyButton(
                R.drawable.ic_layers,
                stringResource(R.string.action_layers),
                onClick = { showCalibration = false; showLayers = !showLayers },
                merged = showLayers,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(end = 16.dp, top = 6.dp)
                    .onGloballyPositioned { layersAnchor = it.boundsInRoot() },
            )

            // Nere till vänster: inställningar – en egen sida, eftersom de blir många.
            AnimatedVisibility(
                visible = selection == null,
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f),
                modifier = Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(start = 16.dp, bottom = 16.dp),
            ) {
                JellyButton(R.drawable.ic_settings, stringResource(R.string.action_settings), onClick = onOpenSettings)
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
 * Det objekt som ligger närmast en punkt på skärmen. Prioritet: sol/måne/planet → galaxen →
 * närmaste stjärna (ljusa stjärnor får företräde). Bara det som faktiskt visas räknas.
 */
private fun findNearest(
    at: Offset,
    camera: FrameCamera,
    viewModel: SkyViewModel,
    bodyLabels: List<SkyLabel>,
    solarSystem: Boolean,
    stars: Boolean,
    galaxy: Boolean,
    density: Float,
): SkyObject? {
    if (solarSystem) {
        val body = bodyLabels.minByOrNull { distanceDp(it, at, camera, density) }
        if (body != null && distanceDp(body, at, camera, density) < BODY_TOUCH_RADIUS_DP) return body.obj
    }
    val andromeda = viewModel.andromedaLabel
    if (galaxy && distanceDp(andromeda, at, camera, density) < BODY_TOUCH_RADIUS_DP) return andromeda.obj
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

private const val BODY_TOUCH_RADIUS_DP = 34f
private const val STAR_TOUCH_RADIUS_DP = 26f
