package com.stellidex.app.settings

import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.bringIntoViewRequester
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.sky.JellyButton
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyShapes
import com.stellidex.app.ui.jelly
import com.stellidex.app.ui.jellyPress
import com.stellidex.catalog.Place
import com.stellidex.catalog.PlaceMatch
import com.stellidex.data.LocationSource
import com.stellidex.data.UserLocation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Plats: telefonens plats eller en ort ur ortlistan. Samma ark öppnas från inställningarna och från
 * kortet på himlen när appen inte vet var man är.
 */
@Composable
fun BoxScope.LocationSheet(
    visible: Boolean,
    topInset: Dp,
    location: UserLocation,
    hasPermission: () -> Boolean,
    useDevice: suspend () -> Boolean,
    search: suspend (String) -> List<PlaceMatch>,
    onPlace: (Place) -> Unit,
    onClose: () -> Unit,
) {
    // Rubriken och stängknappen står still: när fältet rullas fram ovanför tangentbordet följer de inte med upp.
    JellySheet(visible, topInset, onClose, header = {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, top = 14.dp), verticalAlignment = Alignment.Top) {
            Text(
                stringResource(R.string.location_title),
                fontFamily = Nunito, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface,
                modifier = Modifier.weight(1f).padding(top = 14.dp),
            )
            JellyButton(R.drawable.ic_close, stringResource(R.string.action_close), onClick = onClose, size = 44.dp)
        }
    }) {
        // Medan man skriver en ort går förklaringen och knappen undan, så att förslagen och fältet
        // ryms ovanför tangentbordet.
        var typing by remember { mutableStateOf(false) }
        // Ett tryck på den valda orten sätter markören i sökfältet, för att byta ort.
        val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
        androidx.compose.animation.AnimatedVisibility(
            visible = !typing,
            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
        ) {
            Column {
                Text(
                    stringResource(R.string.location_why),
                    fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, color = SkyColors.OnSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
                )
                if (location.source == LocationSource.PLACE && location.placeName != null) {
                    Text(
                        stringResource(R.string.location_chosen),
                        fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = SkyColors.Muted,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 2.dp),
                    )
                    Box(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp).popOnChange(location.placeName)) {
                        PlaceCard(location.placeName!!, location.placeRegion.orEmpty(), location.placeCountry.orEmpty(), chosen = true, onClick = { searchFocus.requestFocus() }, action = stringResource(R.string.location_change))
                    }
                }
                DeviceLocationButton(location, hasPermission, useDevice, onDone = {}, modifier = Modifier.padding(horizontal = 18.dp), showStatus = true)
            }
        }

        Text(
            stringResource(when { typing -> R.string.location_choose_place; location.source == LocationSource.PLACE -> R.string.location_change_place; else -> R.string.location_or_place }),
            fontFamily = Nunito, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 10.dp),
        )
        var query by remember { mutableStateOf("") }
        var results by remember { mutableStateOf<List<PlaceMatch>>(emptyList()) }
        var searchedFor by remember { mutableStateOf("") }
        // Ortlistan läses in redan när arket öppnas, så att första sökningen går fort.
        LaunchedEffect(visible) { if (visible) search("") }
        LaunchedEffect(query) {
            delay(120) // vänta tills man skrivit klart en bokstav eller två
            results = if (query.isBlank()) emptyList() else search(query)
            searchedFor = query
        }
        val focus = LocalFocusManager.current
        // Fältet hålls i bild ovanför tangentbordet när förslagen ändras.
        val fieldInView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
        LaunchedEffect(results, typing) { if (typing) { delay(80); fieldInView.bringIntoView() } }
        Column(Modifier.padding(horizontal = 18.dp)) {
            if (query.isNotBlank() && results.isEmpty() && searchedFor == query) {
                Text(stringResource(R.string.location_no_match), fontFamily = Nunito, fontSize = 15.sp, color = SkyColors.Muted, modifier = Modifier.padding(6.dp))
            }
            results.take(SHOWN_PLACES).asReversed().forEach { match ->
                PlaceRow(match, chosen = location.source == LocationSource.PLACE && location.placeName == match.place.name) { onPlace(match.place); query = ""; focus.clearFocus() }
            }
            if (results.isNotEmpty() || (query.isNotBlank() && searchedFor == query)) androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
        }
        Row(
            Modifier
                .padding(horizontal = 18.dp)
                .fillMaxWidth()
                .height(50.dp)
                .jelly(CircleShape, top = androidx.compose.ui.graphics.lerp(SkyColors.Dusk, SkyColors.JellyBottom, 0.5f), bottom = SkyColors.JellyBottom, recessed = true)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = SkyColors.Muted, modifier = Modifier.size(20.dp))
            Box(Modifier.padding(start = 10.dp).weight(1f)) {
                if (query.isEmpty()) Text(stringResource(R.string.location_search_hint), fontFamily = Nunito, fontSize = 16.sp, color = SkyColors.Muted)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(600), color = SkyColors.OnSurface),
                    cursorBrush = SolidColor(SkyColors.Aurora),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocus)
                        .onFocusChanged { typing = it.isFocused }
                        .bringIntoViewRequester(fieldInView),
                )
            }
        }
        Text(
            stringResource(R.string.location_source),
            fontFamily = Nunito, fontSize = 13.sp, lineHeight = 18.sp, color = SkyColors.Muted,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp),
        )
    }
}

/** Svarar Android snabbare än så på frågan om plats visades ingen fråga (man har sagt nej för gott). */
private const val INSTANT_ANSWER_MS = 350L

/** Så många förslag som visas ovanför fältet (fler ryms inte ovanför tangentbordet). */
private const val SHOWN_PLACES = 4

@Composable
private fun PlaceRow(match: PlaceMatch, chosen: Boolean, onClick: () -> Unit) {
    Box(Modifier.padding(vertical = 4.dp)) {
        PlaceCard(match.displayName, match.place.region, match.place.countryCode, chosen, onClick)
    }
}

/** En ort som gelékort: namnet, länet och landet. Den valda orten har en mint kant och ingen pil. */
@Composable
private fun PlaceCard(name: String, region: String, countryCode: String, chosen: Boolean, onClick: (() -> Unit)?, action: String? = null) {
    val interaction = remember { MutableInteractionSource() }
    val country = remember(countryCode) { if (countryCode.isBlank()) "" else Locale("", countryCode).getDisplayCountry(Locale.getDefault()) }
    val shape = RoundedCornerShape(SkyShapes.Inner)
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .then(if (onClick != null) Modifier.jellyPress(interaction, strength = 0.4f) else Modifier)
            .jelly(shape, elevation = 6.dp, sheen = false)
            .then(if (chosen) Modifier.border(2.dp, SkyColors.Aurora, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(R.drawable.ic_location), contentDescription = null, tint = if (chosen) SkyColors.Aurora else SkyColors.Muted, modifier = Modifier.size(20.dp))
        Text(name, fontFamily = Nunito, fontSize = 17.sp, fontWeight = FontWeight(800), color = if (chosen) SkyColors.Aurora else SkyColors.OnSurface, maxLines = 1)
        Text(
            listOf(region, country).filter { it.isNotBlank() }.joinToString(", "),
            fontFamily = Nunito, fontSize = 14.sp, color = SkyColors.Muted, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        // Den valda orten säger "Byt"; förslagen har en pil.
        if (action != null) Text(action, fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = SkyColors.Muted)
        else if (onClick != null) Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = SkyColors.Muted, modifier = Modifier.size(16.dp))
    }
}

/**
 * "Använd telefonens plats": frågar om behörighet (eller öppnar appens inställningar om man sagt nej
 * för gott) och hämtar platsen. Säger till om platstjänsten inte ger något.
 */
@Composable
fun DeviceLocationButton(
    location: UserLocation,
    hasPermission: () -> Boolean,
    useDevice: suspend () -> Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    /** Visa läget: röd och "används inte" när telefonens plats inte används. */
    showStatus: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var fetching by remember { mutableStateOf(false) }
    fun fetch() = scope.launch {
        fetching = true
        val ok = useDevice()
        fetching = false
        if (ok) onDone() else failed = true
    }
    fun openAppSettings() = context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    var askedAt by remember { mutableStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        when {
            granted -> fetch()
            // Svaret kom direkt, utan att någon fråga visades: man har sagt nej för gott. Då går det
            // bara att slå på i Androids inställningar, så dit går vi på en gång.
            android.os.SystemClock.elapsedRealtime() - askedAt < INSTANT_ANSWER_MS -> openAppSettings()
            else -> denied = true
        }
    }
    val active = location.source == LocationSource.DEVICE && hasPermission()
    val off = showStatus && !active
    val interaction = remember { MutableInteractionSource() }
    val top = if (off) OFF_TOP else SkyColors.AuroraTop
    val bottom = if (off) OFF_BOTTOM else SkyColors.Aurora
    val onButton = if (off) androidx.compose.ui.graphics.Color.White else SkyColors.OnAurora
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .popOnChange(active, skipFirst = true)
                .height(if (compact) 46.dp else 52.dp)
                .jellyPress(interaction)
                .jelly(RoundedCornerShape(26.dp), top = top, bottom = bottom, elevation = 6.dp, sheen = false)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                    failed = false
                    when {
                        fetching -> Unit
                        hasPermission() -> fetch()
                        // Har man sagt nej frågar Android inte igen: öppna appens inställningar i stället.
                        denied -> openAppSettings()
                        else -> { askedAt = android.os.SystemClock.elapsedRealtime(); launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                    }
                }
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(painterResource(R.drawable.ic_my_direction), contentDescription = null, tint = onButton, modifier = Modifier.size(20.dp))
            Text(
                stringResource(when { fetching -> R.string.location_device_fetching; active -> R.string.location_device_active; off -> R.string.location_device_unused; else -> R.string.location_device }),
                fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(800), color = onButton,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        val note = when {
            failed -> stringResource(R.string.location_device_failed)
            denied -> stringResource(R.string.location_device_off)
            fetching -> null
            off && location.source == LocationSource.PLACE -> stringResource(R.string.location_device_tap_instead)
            off -> stringResource(R.string.location_device_tap)
            else -> null
        }
        if (note != null) Text(note, fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = if (failed || denied) SkyColors.Wanderer else SkyColors.OnSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
    }
}

/** Kortet på himlen när appen inte vet var man är: telefonens plats eller en ort. */
@Composable
fun MissingLocationCard(
    location: UserLocation,
    hasPermission: () -> Boolean,
    useDevice: suspend () -> Boolean,
    onChoosePlace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .jelly(RoundedCornerShape(SkyShapes.Panel), elevation = 18.dp)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(stringResource(R.string.location_missing_title), fontFamily = Nunito, fontSize = 19.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
        Text(stringResource(R.string.location_missing_body), fontFamily = Nunito, fontSize = 15.sp, lineHeight = 22.sp, color = SkyColors.OnSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        DeviceLocationButton(location, hasPermission, useDevice, onDone = {}, compact = true)
        val interaction = remember { MutableInteractionSource() }
        Box(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(46.dp)
                .jellyPress(interaction)
                .jelly(RoundedCornerShape(23.dp), elevation = 6.dp, sheen = false)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onChoosePlace),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.location_choose_place), fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
        }
    }
}

/** Röd gelé för "telefonens plats används inte" (nattlägets filter gör den röd ändå). */
private val OFF_TOP = androidx.compose.ui.graphics.Color(0xFFE88A83)
private val OFF_BOTTOM = androidx.compose.ui.graphics.Color(0xFFC0514B)

/**
 * En liten gelé-studs när [key] ändras (inte första gången): bekräftar att ett val gick igenom, t.ex.
 * att den nya orten nu är vald eller att telefonens plats används.
 */
private fun Modifier.popOnChange(key: Any?, skipFirst: Boolean = true): Modifier = composed {
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first && skipFirst) { first = false; return@LaunchedEffect }
        first = false
        scale.snapTo(0.94f)
        scale.animateTo(1f, com.stellidex.app.ui.SkyMotion.wobble())
    }
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}
