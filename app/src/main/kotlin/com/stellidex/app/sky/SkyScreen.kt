package com.stellidex.app.sky

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalFloatingToolbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stellidex.app.R
import com.stellidex.render.FrameCamera
import com.stellidex.render.SkyGlView
import com.stellidex.render.SkyRenderer
import com.stellidex.sensors.HeadingQuality
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Appens huvudskärm: himlen kant-i-kant med ett tunt lager kontroller ovanpå.
 *
 * Lager nerifrån och upp: OpenGL-ytan → etiketter och sikte → gester → knappar, chips och kort.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SkyScreen(viewModel: SkyViewModel) {
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val renderer = remember {
        SkyRenderer(viewModel.stars, viewModel.constellations, viewModel.isNamedStar, viewModel.camera, density.density)
    }
    var glView by remember { mutableStateOf<SkyGlView?>(null) }

    val scene by viewModel.scene.collectAsStateWithLifecycle()
    val bodyLabels by viewModel.bodyLabels.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    val showLines by viewModel.showConstellationLines.collectAsStateWithLifecycle()
    val headingQuality by viewModel.headingQuality.collectAsStateWithLifecycle()
    val location by viewModel.location.collectAsStateWithLifecycle()

    LaunchedEffect(scene) { renderer.scene = scene }
    LaunchedEffect(showLines) { renderer.showConstellationLines = showLines }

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

    // Plats: fråga en gång vid start. Säger användaren nej visas himlen från standardplatsen.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { viewModel.refreshLocation() }
    }
    var askedForLocation by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (viewModel.hasLocationPermission()) {
            viewModel.refreshLocation()
        } else if (!askedForLocation) {
            askedForLocation = true
            permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    var showCalibration by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(headingQuality) {
        if (headingQuality == HeadingQuality.GOOD) showCalibration = false
    }

    val placedLabels = remember { ArrayList<PlacedLabel>() }
    val compassShort = stringArrayResource(R.array.compass_short).toList()
    val compassWords = stringArrayResource(R.array.compass_directions).toList()
    val topInsetPx = WindowInsets.safeDrawing.getTop(density)
    var showSettings by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        val landscape = maxWidth > maxHeight

        AndroidView(
            factory = { context -> SkyGlView(context, renderer).also { glView = it } },
            modifier = Modifier.fillMaxSize(),
        )

        SkyOverlay(
            renderer = renderer,
            constellationLabels = if (showLines) viewModel.constellationLabels else emptyList(),
            starLabels = viewModel.starLabels,
            bodyLabels = bodyLabels,
            andromedaLabel = viewModel.andromedaLabel,
            compassShort = compassShort,
            compassWords = compassWords,
            topInsetPx = topInsetPx,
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
                                viewModel.select(pick(down.position, camera, viewModel, bodyLabels, placedLabels, density.density))
                            }
                        }
                    }
                },
        )

        // --- Kontroller ovanpå himlen ---

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                // Lämnar plats åt väderstrecksvisningen högst upp (ritas i textlagret).
                .padding(top = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AnimatedVisibility(visible = following && headingQuality == HeadingQuality.POOR, enter = fadeIn(), exit = fadeOut()) {
                StatusChip(stringResource(R.string.chip_calibrate), R.drawable.ic_compass) { showCalibration = true }
            }
            AnimatedVisibility(visible = location.isDefault, enter = fadeIn(), exit = fadeOut()) {
                StatusChip(stringResource(R.string.chip_default_location), R.drawable.ic_location) {
                    if (viewModel.hasLocationPermission()) {
                        scope.launch { viewModel.refreshLocation() }
                    } else {
                        permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }
            }
        }

        val toolbarButtons: @Composable () -> Unit = {
            ToolbarToggle(
                checked = showLines,
                onCheckedChange = { viewModel.showConstellationLines.value = it },
                icon = R.drawable.ic_constellation,
                description = stringResource(R.string.action_constellations),
            )
            ToolbarToggle(
                checked = following,
                onCheckedChange = { if (it) viewModel.followDevice() },
                icon = R.drawable.ic_compass,
                description = stringResource(R.string.action_follow_device),
            )
            IconButton(onClick = { showSettings = true }) {
                Icon(
                    painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.action_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (landscape) {
            VerticalFloatingToolbar(
                expanded = true,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .safeDrawingPadding()
                    .padding(end = 12.dp),
            ) { toolbarButtons() }
        } else {
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = 12.dp),
            ) { toolbarButtons() }
        }

        // Objektkortet: glider upp nerifrån på telefon, in från sidan på bred skärm.
        val spatial = spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.8f, stiffness = 380f)
        val shown = selection
        if (wide) {
            AnimatedVisibility(
                visible = shown != null,
                enter = slideInHorizontally(spatial) { -it } + fadeIn(),
                exit = slideOutHorizontally(spatial) { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .safeDrawingPadding()
                    .padding(20.dp),
            ) {
                rememberLast(shown)?.let { ObjectCard(it, onClose = { viewModel.select(null) }, modifier = Modifier.width(380.dp)) }
            }
        } else {
            AnimatedVisibility(
                visible = shown != null,
                enter = slideInVertically(spatial) { it } + fadeIn(),
                exit = slideOutVertically(spatial) { it } + fadeOut(),
                modifier = Modifier
                    .align(if (landscape) Alignment.BottomStart else Alignment.BottomCenter)
                    .safeDrawingPadding()
                    // I stående läge ligger kortet ovanför verktygsraden.
                    .padding(start = 12.dp, end = 12.dp, bottom = if (landscape) 12.dp else 88.dp),
            ) {
                rememberLast(shown)?.let {
                    ObjectCard(
                        it,
                        onClose = { viewModel.select(null) },
                        modifier = if (landscape) Modifier.width(360.dp) else Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showCalibration) {
        CalibrationSheet(onDismiss = { showCalibration = false })
    }
    if (showSettings) {
        SettingsSheet(onDismiss = { showSettings = false })
    }
}

/** Behåller senaste värdet som inte var null, så att kortets innehåll finns kvar medan det animeras bort. */
@Composable
private fun <T : Any> rememberLast(value: T?): T? {
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    return last
}

@Composable
private fun StatusChip(text: String, icon: Int, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(text) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.padding(start = 2.dp)) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
            labelColor = MaterialTheme.colorScheme.onSurface,
            leadingIconContentColor = MaterialTheme.colorScheme.primary,
        ),
        border = null,
    )
}

@Composable
private fun ToolbarToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, icon: Int, description: String) {
    FilledIconToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        // Diskret: påslaget läge visas med bärnstensfärgad ikon på svagt tonad botten, inte en fylld knapp.
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            checkedContentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        Icon(painterResource(icon), contentDescription = description)
    }
}

/**
 * Vad tryckte användaren på? Prioritet: sol/måne/planet → galaxen → närmaste stjärna (ljusa stjärnor
 * får företräde) → ett stjärnbildsnamn. null = tom himmel.
 */
private fun pick(
    tap: Offset,
    camera: FrameCamera,
    viewModel: SkyViewModel,
    bodyLabels: List<SkyLabel>,
    placedLabels: List<PlacedLabel>,
    density: Float,
): SkyObject? {
    val point = FloatArray(2)
    fun distanceDp(): Float = Offset(point[0] - tap.x, point[1] - tap.y).getDistance() / density

    var best: SkyObject? = null
    var bestDistance = BODY_TOUCH_RADIUS_DP
    for (body in bodyLabels) {
        if (!camera.projectEquatorial(body.x, body.y, body.z, point)) continue
        val distance = distanceDp()
        if (distance < bestDistance) {
            bestDistance = distance
            best = body.obj
        }
    }
    if (best != null) return best

    val andromeda = viewModel.andromedaLabel
    if (camera.projectEquatorial(andromeda.x, andromeda.y, andromeda.z, point) && distanceDp() < BODY_TOUCH_RADIUS_DP) {
        return andromeda.obj
    }

    // Stjärnor: närmast vinner, men en ljus stjärna "drar till sig" trycket från svaga grannar.
    val stars = viewModel.stars
    val limit = SkyRenderer.limitingMagnitude(camera.fovDeg)
    var bestScore = Float.MAX_VALUE
    for (i in 0 until stars.size) {
        // Bara stjärnor som faktiskt ritas går att trycka på: namngivna, och ljusa nog för aktuell zoom.
        if (!viewModel.isNamedStar[i]) continue
        if (stars.magnitude[i] > limit && !viewModel.isFigureStar[i]) continue
        val ra = Math.toRadians(stars.raDeg[i].toDouble())
        val dec = Math.toRadians(stars.decDeg[i].toDouble())
        val cosDec = kotlin.math.cos(dec)
        if (!camera.projectEquatorial((cosDec * kotlin.math.cos(ra)).toFloat(), (cosDec * kotlin.math.sin(ra)).toFloat(), kotlin.math.sin(dec).toFloat(), point)) continue
        val distance = distanceDp()
        if (distance > STAR_TOUCH_RADIUS_DP) continue
        val score = distance - (limit - stars.magnitude[i]) * 3f
        if (score < bestScore) {
            bestScore = score
            best = SkyObject.Star(i)
        }
    }
    if (best != null) return best

    return placedLabels.firstOrNull { it.obj is SkyObject.ConstellationFigure && it.bounds.contains(tap) }?.obj
}

private const val BODY_TOUCH_RADIUS_DP = 34f
private const val STAR_TOUCH_RADIUS_DP = 26f
