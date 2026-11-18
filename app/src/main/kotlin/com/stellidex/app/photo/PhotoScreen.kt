package com.stellidex.app.photo

import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import com.stellidex.app.ui.Spacing
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stellidex.app.R
import com.stellidex.app.ui.nightRenderEffect
import com.stellidex.astro.MilkyWayPart
import com.stellidex.astro.NightPlan
import com.stellidex.astro.Exposure
import com.stellidex.data.CloudForecast
import com.stellidex.data.CloudHour
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Fotografläget, första delen: ”I natt”. Svarar på frågan om det lönar sig att gå ut och fotografera
 * himlen i natt, och när: det bästa mörka fönstret står stort, nattens tidslinje visar mörkret och
 * månen, och raderna under ger månen, Vintergatan och skymningarna.
 */
@Composable
fun PhotoScreen(viewModel: PhotoViewModel, onClose: () -> Unit, onShowOnSky: (String) -> Unit = {}, onShowPass: (Long) -> Unit = {}) {
    val night by viewModel.night.collectAsStateWithLifecycle()
    val nightMode by viewModel.nightMode.collectAsStateWithLifecycle()
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val camera by viewModel.camera.collectAsStateWithLifecycle()
    val clouds by viewModel.clouds.collectAsStateWithLifecycle()
    val moonMonth by viewModel.moonMonth.collectAsStateWithLifecycle()
    val alerts by viewModel.alertsEnabled.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val eventAlerts by viewModel.eventAlerts.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { android.text.format.DateFormat.getTimeFormat(context) }
    val time: (Long) -> String = { timeFormat.format(java.util.Date(it)) }
    val tabLabels = listOf(
        stringResource(R.string.photo_tab_tonight),
        stringResource(R.string.photo_tab_targets),
        stringResource(R.string.photo_tab_moon),
        stringResource(R.string.photo_tab_camera),
        stringResource(R.string.photo_tab_events),
    )
    val red by animateFloatAsState(if (nightMode) 1f else 0f, androidx.compose.material3.MaterialTheme.motionScheme.slowEffectsSpec(), label = "natt")
    // Flikbytet och nattbytet: schemats fjädrar (läget glider, opaciteten tonar).
    val slideSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val fadeInSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val fadeOutSpec = androidx.compose.material3.MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val filter = remember(red) { nightRenderEffect(red) }

    // Markören för "nu" flyttas en gång i minuten.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }

    com.stellidex.app.ui.SurfaceSystemBars()
    val perNight = tab == PhotoTab.TONIGHT || tab == PhotoTab.TARGETS
    val scroll = androidx.compose.material3.TopAppBarDefaults.pinnedScrollBehavior()
    // Navigeringsraden längst ner på telefon (compact), navigeringsrälsen till vänster från medium.
    val sizeClass = androidx.compose.material3.adaptive.currentWindowAdaptiveInfo().windowSizeClass
    val rail = sizeClass.isWidthAtLeastBreakpoint(androidx.window.core.layout.WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val selectTab = { i: Int -> viewModel.selectTab(PhotoTab.entries[i]) }
    androidx.compose.foundation.layout.Row(
        Modifier
            .fillMaxSize()
            .graphicsLayer { renderEffect = filter }
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surface),
    ) {
    if (rail) PhotoRail(tabLabels, tab.ordinal, onSelect = selectTab)
    androidx.compose.material3.Scaffold(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            // Rälsen har redan tagit kanten till vänster (systemfält och kamerahål).
            .then(if (rail) Modifier.consumeWindowInsets(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Start)) else Modifier)
            .nestedScroll(scroll.nestedScrollConnection),
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        topBar = { Header(night, onClose, onStep = viewModel::step, showNights = perNight, titleOverride = if (perNight) null else tabLabels[tab.ordinal], scroll = scroll) },
        bottomBar = { if (!rail) PhotoTabs(tabLabels, tab.ordinal, onSelect = selectTab) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            val current = night ?: return@Column
            // Flikarna glider åt det håll man byter, nätterna likaså.
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    (slideInHorizontally(slideSpec) { if (forward) it / 8 else -it / 8 } + fadeIn(fadeInSpec))
                        .togetherWith(slideOutHorizontally(slideSpec) { if (forward) -it / 8 else it / 8 } + fadeOut(fadeOutSpec))
                },
                label = "flik",
            ) { shownTab ->
                when (shownTab) {
                    PhotoTab.TONIGHT, PhotoTab.TARGETS -> AnimatedContent(
                        targetState = current,
                        transitionSpec = { fadeIn(fadeInSpec).togetherWith(fadeOut(fadeOutSpec)) },
                        contentKey = { it.offset to it.plan.date },
                        label = "natt",
                    ) { shown ->
                        if (shownTab == PhotoTab.TONIGHT) NightContent(shown, now, clouds, alerts, viewModel::setAlerts)
                        else TargetsTab(shown, Exposure.preset(camera.bodyId), viewModel.names, time, onShowOnSky)
                    }
                    PhotoTab.MOON -> MoonTab(moonMonth, time)
                    PhotoTab.CAMERA -> CameraTab(camera, viewModel::updateCamera, moonIllumination = current.tonightMoonIllumination)
                    PhotoTab.EVENTS -> EventsTab(events, now, time, eventAlerts, viewModel::setEventAlert, onShowPass)
                }
            }
        }
    }
    }
}

@Composable
private fun Header(night: PhotoNight?, onClose: () -> Unit, onStep: (Int) -> Unit, showNights: Boolean, titleOverride: String? = null, scroll: androidx.compose.material3.TopAppBarScrollBehavior) {
    val locale = LocalConfiguration.current.locales[0]
    val title = when {
        titleOverride != null -> titleOverride
        night == null -> ""
        night.offset == 0 -> stringResource(R.string.photo_tonight)
        else -> night.plan.date.format(DateTimeFormatter.ofPattern("EEE d MMM", locale)).replaceFirstChar { it.titlecase(locale) }
    }
    androidx.compose.material3.TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1)
                night?.placeName?.let { Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
            }
        },
        navigationIcon = {
            androidx.compose.material3.IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
            }
        },
        actions = {
            // Bläddra mellan nätter: bara i flikarna som gäller en natt.
            if (showNights) {
                androidx.compose.material3.IconButton(onClick = { onStep(-1) }, enabled = (night?.offset ?: 0) > 0) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.photo_prev_night))
                }
                androidx.compose.material3.IconButton(onClick = { onStep(1) }) {
                    Icon(painterResource(R.drawable.ic_next), contentDescription = stringResource(R.string.photo_next_night))
                }
            }
        },
        // Samma yta när innehållet rullar under, som på inställningssidan: annars blir raden en
        // ljusare panel bredvid rälsen, som behåller sidans färg.
        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
            scrolledContainerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        ),
        scrollBehavior = scroll,
    )
}

@Composable
private fun NightContent(night: PhotoNight, now: Long, clouds: CloudForecast?, alerts: Boolean, onAlerts: (Boolean) -> Unit) {
    val plan = night.plan
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { android.text.format.DateFormat.getTimeFormat(context) }
    fun time(millis: Long): String = timeFormat.format(java.util.Date(millis))
    val dayFormat = remember(locale) { DateTimeFormatter.ofPattern("d MMMM", locale) }
    fun day(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dayFormat)

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        Answer(night, ::time, dayFormat)
        // Molnen under svaret: klart eller inte under den bästa tiden (eller natten, om den saknas).
        val (from, to) = remember(plan) { timelineRange(plan) }
        val hours = (clouds as? CloudForecast.Hours)?.hours?.filter { it.timeMillis > from && it.timeMillis <= to + 3_600_000L }
        val covered = hours != null && hours.isNotEmpty() && hours.last().timeMillis >= (plan.sunriseMillis ?: to)
        Text(
            cloudSentence(clouds, hours.takeIf { covered }, plan, ::time),
            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.s),
        )
        Spacer(Modifier.height(20.dp))

        // Nattens tidslinje: sidans enda djärva del.
        androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
          Column(Modifier.padding(start = 16.dp, end = 16.dp, top = Spacing.l, bottom = Spacing.m)) {
            val hourFormat = remember(locale) {
                DateTimeFormatter.ofPattern(if (android.text.format.DateFormat.is24HourFormat(context)) "H" else "h a", locale)
            }
            NightTimeline(
                plan, now, formatTime = ::time,
                formatHour = { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(hourFormat) },
                clouds = hours.takeIf { covered },
            )
          }
        }
        Spacer(Modifier.height(12.dp))

        // Två spalter från Materials brytpunkt medium (plattan, telefonen liggande).
        Box(Modifier.fillMaxWidth()) {
            val twoColumns = androidx.compose.material3.adaptive.currentWindowAdaptiveInfo().windowSizeClass
                .isWidthAtLeastBreakpoint(androidx.window.core.layout.WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
            val moon: @Composable () -> Unit = { MoonRow(plan, night.nextNewMoonMillis, ::time, ::day) }
            val milkyWay: @Composable () -> Unit = { MilkyWayRow(plan, ::time) }
            val twilight: @Composable () -> Unit = { TwilightRows(plan, ::time) }
            if (twoColumns) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f)) { moon(); milkyWay() }
                    Column(Modifier.weight(1f)) { twilight() }
                }
            } else {
                Column { moon(); milkyWay(); twilight() }
            }
        }
        Spacer(Modifier.height(12.dp))
        AlertsCard(alerts, onAlerts)
        Spacer(Modifier.height(32.dp))
    }
}

/**
 * Notiser om klara nätter: en strömbrytare och vad den gör. Behörigheten att visa notiser frågas
 * först när man slår på dem; säger man nej förblir de avslagna.
 */
@Composable
private fun AlertsCard(on: Boolean, onChange: (Boolean) -> Unit) {
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) onChange(true) }
    val context = LocalContext.current
    com.stellidex.app.ui.ListGroup(count = 1) { shapes ->
        com.stellidex.app.ui.SwitchRow(R.drawable.ic_star, stringResource(R.string.alerts_toggle), on, shapes(0), supporting = stringResource(R.string.alerts_explain)) {
            when {
                on -> onChange(false)
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED -> onChange(true)
                else -> permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

/** Nattens svar: när det är bäst att fotografera, eller ärligt att det inte blir mörkt. */
@Composable
private fun Answer(night: PhotoNight, time: (Long) -> String, dayFormat: DateTimeFormatter) {
    val plan = night.plan
    val best = plan.bestWindow
    val dark = plan.darkWindow
    // Rubriken säger vad tiden är bäst till; raden under tiden säger varför.
    val purpose = stringResource(R.string.photo_purpose)
    val (label, value, color) = when {
        best != null -> Triple(purpose, "${time(best.startMillis)}–${time(best.endMillis)}", MaterialTheme.colorScheme.primary)
        dark != null -> Triple(purpose, "${time(dark.startMillis)}–${time(dark.endMillis)}", MaterialTheme.colorScheme.onSurface)
        else -> Triple(
            stringResource(R.string.photo_no_dark),
            night.nextDarkNight?.let { stringResource(R.string.photo_next_dark, it.format(dayFormat)) } ?: stringResource(R.string.photo_next_dark_none),
            MaterialTheme.colorScheme.onSurface,
        )
    }
    Text(label, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        value,
        // Ett klockslagsintervall står stort; blir det långt (12-timmarsklocka) krymper det, så att
        // det aldrig bryts på två rader.
        style = when {
            best == null && dark == null -> MaterialTheme.typography.headlineLarge
            value.length > 13 -> MaterialTheme.typography.displaySmall
            else -> MaterialTheme.typography.displayMedium
        },
        maxLines = if (best != null || dark != null) 1 else 3,
        softWrap = best == null && dark == null,
        color = color,
    )
    val why = when {
        best != null -> {
            val moonDuring = plan.samples.any { it.timeMillis in best.startMillis..best.endMillis && it.moonUp }
            stringResource(if (moonDuring) R.string.photo_best_faint else R.string.photo_best_title)
        }
        dark != null -> stringResource(R.string.photo_dark_moon)
        else -> null
    }
    why?.let { Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.xs)) }
    if (dark == null) {
        Text(
            stringResource(R.string.photo_darkest, time(plan.darkestMillis), abs(plan.darkestSunAltitudeDeg).roundToInt()),
            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.s),
        )
    }
}

/**
 * Molnen i en mening: under den bästa tiden (eller hela natten om den saknas) – klart, mulet, när det
 * är klart, eller växlande. Ärligt när prognos saknas.
 */
@Composable
private fun cloudSentence(clouds: CloudForecast?, hours: List<CloudHour>?, plan: NightPlan, time: (Long) -> String): String {
    return when {
        clouds == null -> stringResource(R.string.photo_clouds_loading)
        clouds is CloudForecast.OutOfArea -> stringResource(R.string.photo_clouds_out_of_area)
        clouds is CloudForecast.Offline -> stringResource(R.string.photo_clouds_offline)
        hours == null -> stringResource(R.string.photo_clouds_too_far)
        else -> {
            val window = plan.bestWindow ?: plan.darkWindow
            val start = window?.startMillis ?: plan.sunsetMillis ?: plan.startMillis
            val end = window?.endMillis ?: plan.sunriseMillis ?: plan.endMillis
            // Timmarna som överlappar fönstret (varje värde gäller timmen fram till sin tid).
            val during = hours.filter { it.timeMillis > start && it.timeMillis - 3_600_000L < end }
            val runs = cloudRuns(during)
            when {
                during.isEmpty() -> stringResource(R.string.photo_clouds_too_far)
                during.all { it.total <= 2 } -> stringResource(R.string.photo_clouds_clear_all)
                during.all { it.total >= 6 } -> stringResource(R.string.photo_clouds_overcast_all)
                else -> {
                    val clear = runs.filter { it.third == 0 }.maxByOrNull { it.second - it.first }
                    if (clear != null && clear.second - clear.first >= 2 * 3_600_000L) {
                        stringResource(R.string.photo_clouds_clear_from, time(maxOf(clear.first, start)), time(minOf(clear.second, end)))
                    } else {
                        stringResource(R.string.photo_clouds_mixed)
                    }
                }
            }
        }
    }
}

/** En rad: rubriken till vänster, värdena under varandra till höger. */
@Composable
private fun InfoRow(title: String, lines: List<String>, lead: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Column(Modifier.width(112.dp)) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
            lead?.let { Box(Modifier.padding(top = Spacing.s)) { it() } }
        }
        Column(Modifier.weight(1f).widthIn(max = 480.dp)) {
            lines.forEach { Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun MoonRow(plan: NightPlan, nextNewMoon: Long?, time: (Long) -> String, day: (Long) -> String) {
    val anyUp = plan.samples.any { it.moonUp }
    val allUp = plan.samples.all { it.moonUp }
    val lines = buildList {
        add(stringResource(R.string.photo_moon_lit, (plan.moonIllumination * 100).roundToInt()))
        when {
            allUp -> add(stringResource(R.string.photo_moon_up_all))
            !anyUp -> add(stringResource(R.string.photo_moon_down_all))
            else -> {
                plan.moonRiseMillis?.let { add(stringResource(R.string.photo_moon_rises, time(it))) }
                plan.moonSetMillis?.let { add(stringResource(R.string.photo_moon_sets, time(it))) }
            }
        }
        nextNewMoon?.let { add(stringResource(R.string.photo_new_moon, day(it))) }
    }
    InfoRow(stringResource(R.string.photo_moon), lines) { MoonPhase(plan.moonPhaseDeg, plan.moonIllumination) }
}

@Composable
private fun MilkyWayRow(plan: NightPlan, time: (Long) -> String) {
    val directions = stringArrayResource(R.array.compass_directions)
    val mw = plan.milkyWay
    val lines = if (mw == null) {
        listOf(stringResource(R.string.photo_mw_none))
    } else {
        val where = directions[((mw.azimuthDeg / 45.0).roundToInt() % 8 + 8) % 8]
        listOf(
            stringResource(if (mw.part == MilkyWayPart.CORE) R.string.photo_mw_core else R.string.photo_mw_cygnus),
            stringResource(R.string.photo_mw_peak, time(mw.peakMillis), mw.altitudeDeg.roundToInt(), where),
        )
    }
    InfoRow(stringResource(R.string.photo_milky_way), lines)
}

@Composable
private fun TwilightRows(plan: NightPlan, time: (Long) -> String) {
    // Bara det en fotograf planerar efter: när solen går ner och upp, och när det är helt mörkt.
    val evening = buildList {
        plan.sunsetMillis?.let { add(stringResource(R.string.photo_sunset, time(it))) }
        add(plan.astronomicalDuskMillis?.let { stringResource(R.string.photo_dark_from, time(it)) } ?: stringResource(R.string.photo_never_dark))
    }
    val morning = buildList {
        plan.astronomicalDawnMillis?.let { add(stringResource(R.string.photo_dark_until, time(it))) }
        plan.sunriseMillis?.let { add(stringResource(R.string.photo_sunrise, time(it))) }
    }
    InfoRow(stringResource(R.string.photo_evening), evening)
    if (morning.isNotEmpty()) InfoRow(stringResource(R.string.photo_morning), morning)
}

/** Månens fas som en liten skiva: den belysta delen i guld, resten mörk. */
@Composable
internal fun MoonPhase(phaseDeg: Double, illumination: Double, diameter: androidx.compose.ui.unit.Dp = 28.dp) {
    val cs = MaterialTheme.colorScheme
    // Den mörka delen syns mot kortet i båda temana; den belysta har månens guld, som på himlen.
    val unlit = cs.surfaceContainerHighest
    val litColor = com.stellidex.app.ui.SkyColors.Wanderer
    Canvas(Modifier.size(diameter)) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(unlit, r, c)
        val waxing = phaseDeg < 180.0
        // Den belysta halvan (höger när månen växer, vänster när den avtar)...
        val half = Path().apply {
            addArc(Rect(c, r), if (waxing) -90f else 90f, 180f)
            close()
        }
        // ...plus eller minus en ellips som är skuggans kant.
        val rx = r * abs(cos(Math.toRadians(phaseDeg))).toFloat()
        val ellipse = Path().apply { addOval(Rect(c.x - rx, c.y - r, c.x + rx, c.y + r)) }
        val lit = Path().apply {
            op(half, ellipse, if (illumination > 0.5) PathOperation.Union else PathOperation.Difference)
        }
        drawPath(lit, litColor)
    }
}

