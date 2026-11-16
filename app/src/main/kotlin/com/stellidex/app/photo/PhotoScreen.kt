package com.stellidex.app.photo

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stellidex.app.R
import com.stellidex.app.sky.JellyButton
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyShapes
import com.stellidex.app.ui.jelly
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
    val red by animateFloatAsState(if (nightMode) 1f else 0f, label = "natt")
    val filter = remember(red) { nightRenderEffect(red) }

    // Markören för "nu" flyttas en gång i minuten.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { renderEffect = filter }
            .background(SkyColors.Dusk),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                .verticalScroll(rememberScrollState()),
        ) {
            val perNight = tab == PhotoTab.TONIGHT || tab == PhotoTab.TARGETS
            Header(night, onClose, onStep = viewModel::step, showNights = perNight, titleOverride = if (perNight) null else stringResource(R.string.action_photo))
            PhotoTabs(tabLabels, tab.ordinal, onSelect = { viewModel.selectTab(PhotoTab.entries[it]) }, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp))
            val current = night ?: return@Column
            // Flikarna glider åt det håll man byter, nätterna likaså.
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    (slideInHorizontally { if (forward) it / 8 else -it / 8 } + fadeIn())
                        .togetherWith(slideOutHorizontally { if (forward) -it / 8 else it / 8 } + fadeOut())
                },
                label = "flik",
            ) { shownTab ->
                when (shownTab) {
                    PhotoTab.TONIGHT, PhotoTab.TARGETS -> AnimatedContent(
                        targetState = current,
                        transitionSpec = { fadeIn(tween(220, delayMillis = 60)).togetherWith(fadeOut(tween(120))) },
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

@Composable
private fun Header(night: PhotoNight?, onClose: () -> Unit, onStep: (Int) -> Unit, showNights: Boolean, titleOverride: String? = null) {
    val locale = LocalConfiguration.current.locales[0]
    val title = when {
        titleOverride != null -> titleOverride
        night == null -> ""
        night.offset == 0 -> stringResource(R.string.photo_tonight)
        else -> night.plan.date.format(DateTimeFormatter.ofPattern("EEE d MMM", locale)).replaceFirstChar { it.titlecase(locale) }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        JellyButton(R.drawable.ic_close, stringResource(R.string.action_close), onClick = onClose, size = 48.dp)
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = Nunito, fontSize = 22.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface, maxLines = 1)
            night?.placeName?.let { Text(it, fontFamily = Nunito, fontSize = 14.sp, fontWeight = FontWeight(700), color = SkyColors.Muted, maxLines = 1) }
        }
        // Bläddra mellan nätter: bara i flikarna som gäller en natt.
        val canGoBack = (night?.offset ?: 0) > 0
        val shown by animateFloatAsState(if (showNights) 1f else 0f, label = "nätter")
        if (shown > 0f) {
            JellyButton(
                R.drawable.ic_back,
                stringResource(R.string.photo_prev_night),
                onClick = { if (canGoBack && showNights) onStep(-1) },
                size = 44.dp,
                modifier = Modifier.alpha(shown * if (canGoBack) 1f else 0.35f),
            )
            JellyButton(R.drawable.ic_next, stringResource(R.string.photo_next_night), onClick = { if (showNights) onStep(1) }, size = 44.dp, modifier = Modifier.alpha(shown))
        }
    }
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

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp))
        Answer(night, ::time, dayFormat)
        // Molnen under svaret: klart eller inte under den bästa tiden (eller natten, om den saknas).
        val (from, to) = remember(plan) { timelineRange(plan) }
        val hours = (clouds as? CloudForecast.Hours)?.hours?.filter { it.timeMillis > from && it.timeMillis <= to + 3_600_000L }
        val covered = hours != null && hours.isNotEmpty() && hours.last().timeMillis >= (plan.sunriseMillis ?: to)
        Text(
            cloudSentence(clouds, hours.takeIf { covered }, plan, ::time),
            fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight(700),
            color = SkyColors.OnSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(20.dp))

        // Nattens tidslinje: sidans enda djärva del.
        Column(
            Modifier
                .fillMaxWidth()
                .jelly(RoundedCornerShape(SkyShapes.Panel), elevation = 16.dp)
                .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
        ) {
            val hourFormat = remember(locale) {
                DateTimeFormatter.ofPattern(if (android.text.format.DateFormat.is24HourFormat(context)) "H" else "h a", locale)
            }
            NightTimeline(
                plan, now, formatTime = ::time,
                formatHour = { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(hourFormat) },
                clouds = hours.takeIf { covered },
            )
        }
        Spacer(Modifier.height(12.dp))

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 560.dp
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
    Column(
        Modifier
            .fillMaxWidth()
            .jelly(RoundedCornerShape(SkyShapes.Panel), elevation = 12.dp)
            .padding(vertical = 8.dp),
    ) {
        com.stellidex.app.sky.JellyToggleRow(R.drawable.ic_star, stringResource(R.string.alerts_toggle), on) {
            when {
                on -> onChange(false)
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED -> onChange(true)
                else -> permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        Text(
            stringResource(R.string.alerts_explain),
            fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.Muted,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
        )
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
        best != null -> Triple(purpose, "${time(best.startMillis)}–${time(best.endMillis)}", SkyColors.Aurora)
        dark != null -> Triple(purpose, "${time(dark.startMillis)}–${time(dark.endMillis)}", SkyColors.OnSurface)
        else -> Triple(
            stringResource(R.string.photo_no_dark),
            night.nextDarkNight?.let { stringResource(R.string.photo_next_dark, it.format(dayFormat)) } ?: stringResource(R.string.photo_next_dark_none),
            SkyColors.OnSurface,
        )
    }
    Text(label, fontFamily = Nunito, fontSize = 17.sp, fontWeight = FontWeight(700), color = SkyColors.OnSurfaceVariant)
    Text(
        value,
        fontFamily = Nunito,
        // Ett klockslagsintervall står stort; blir det långt (12-timmarsklocka) krymper det, så att
        // det aldrig bryts på två rader.
        fontSize = when { best == null && dark == null -> 30.sp; value.length > 13 -> 34.sp; else -> 44.sp },
        lineHeight = when { best == null && dark == null -> 36.sp; value.length > 13 -> 40.sp; else -> 50.sp },
        maxLines = if (best != null || dark != null) 1 else 3,
        softWrap = best == null && dark == null,
        fontWeight = FontWeight(800),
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
    why?.let { Text(it, fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, color = SkyColors.OnSurfaceVariant, modifier = Modifier.padding(top = 2.dp)) }
    if (dark == null) {
        Text(
            stringResource(R.string.photo_darkest, time(plan.darkestMillis), abs(plan.darkestSunAltitudeDeg).roundToInt()),
            fontFamily = Nunito,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = SkyColors.OnSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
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
            Text(title, fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
            lead?.let { Box(Modifier.padding(top = 6.dp)) { it() } }
        }
        Column(Modifier.weight(1f).widthIn(max = 480.dp)) {
            lines.forEach { Text(it, fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, color = SkyColors.OnSurfaceVariant) }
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
    Canvas(Modifier.size(diameter)) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(SkyColors.JellyBottom, r, c)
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
        drawPath(lit, SkyColors.Wanderer)
    }
}

