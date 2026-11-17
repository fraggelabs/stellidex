package com.stellidex.app.settings

import com.stellidex.app.ui.Spacing
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.input.clearText
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.bringIntoViewRequester
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stellidex.app.R
import com.stellidex.app.ui.StellidexSheet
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
fun LocationSheet(
    visible: Boolean,
    location: UserLocation,
    hasPermission: () -> Boolean,
    useDevice: suspend () -> Boolean,
    search: suspend (String) -> List<PlaceMatch>,
    onPlace: (Place) -> Unit,
    onClose: () -> Unit,
    lightBehindStatusBar: Boolean = false,
) {
    // Rubriken och stängknappen står still: när fältet rullas fram ovanför tangentbordet följer de inte med upp.
    StellidexSheet(visible, onDismissRequest = onClose, lightBehindStatusBar = lightBehindStatusBar, header = {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.location_title), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            androidx.compose.material3.IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
            }
        }
    }) {
        // Medan man skriver en ort går förklaringen och knappen undan, så att förslagen och fältet
        // ryms ovanför tangentbordet.
        var typing by remember { mutableStateOf(false) }
        // Ett tryck på den valda orten sätter markören i sökfältet, för att byta ort.
        val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
        androidx.compose.animation.AnimatedVisibility(
            visible = !typing,
            enter = com.stellidex.app.ui.expandIn(),
            exit = com.stellidex.app.ui.shrinkOut(),
        ) {
            Column {
                Text(
                    stringResource(R.string.location_why),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
                )
                if (location.source == LocationSource.PLACE && location.placeName != null) {
                    Text(
                        stringResource(R.string.location_chosen),
                        style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                    )
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                        PlaceCard(location.placeName!!, location.placeRegion.orEmpty(), location.placeCountry.orEmpty(), chosen = true, onClick = { searchFocus.requestFocus() }, action = stringResource(R.string.location_change))
                    }
                }
                DeviceLocationButton(location, hasPermission, useDevice, onDone = {}, modifier = Modifier.padding(horizontal = 16.dp), showStatus = true)
            }
        }

        Text(
            stringResource(when { typing -> R.string.location_choose_place; location.source == LocationSource.PLACE -> R.string.location_change_place; else -> R.string.location_or_place }),
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp),
        )
        val field = androidx.compose.foundation.text.input.rememberTextFieldState()
        val query = field.text.toString()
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
        Column(Modifier.padding(horizontal = 16.dp)) {
            if (query.isNotBlank() && results.isEmpty() && searchedFor == query) {
                Text(stringResource(R.string.location_no_match), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
            }
            results.take(SHOWN_PLACES).asReversed().forEach { match ->
                PlaceRow(match, chosen = location.source == LocationSource.PLACE && location.placeName == match.place.name) { onPlace(match.place); field.clearText(); focus.clearFocus() }
            }
            if (results.isNotEmpty() || (query.isNotBlank() && searchedFor == query)) androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
        }
        // Materials sökfält.
        androidx.compose.material3.SearchBarDefaults.InputField(
            textFieldState = field,
            searchBarState = androidx.compose.material3.rememberSearchBarState(),
            onSearch = { focus.clearFocus() },
            placeholder = { Text(stringResource(R.string.location_search_hint)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            colors = com.stellidex.app.ui.searchFieldColors(),
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .focusRequester(searchFocus)
                .onFocusChanged { typing = it.isFocused }
                .bringIntoViewRequester(fieldInView),
        )
        Text(
            stringResource(R.string.location_source),
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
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

/** En ort: namnet, länet och landet. Den valda orten har en kant i primärfärgen. */
@Composable
private fun PlaceCard(name: String, region: String, countryCode: String, chosen: Boolean, onClick: (() -> Unit)?, action: String? = null) {
    val country = remember(countryCode) { if (countryCode.isBlank()) "" else Locale("", countryCode).getDisplayCountry(Locale.getDefault()) }
    androidx.compose.material3.Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        shape = androidx.compose.material3.MaterialTheme.shapes.large,
        color = com.stellidex.app.ui.raisedContainer(),
        border = if (chosen) androidx.compose.foundation.BorderStroke(2.dp, androidx.compose.material3.MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = Spacing.l, vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(painterResource(R.drawable.ic_location), contentDescription = null, tint = if (chosen) androidx.compose.material3.MaterialTheme.colorScheme.primary else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Text(name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(
                listOf(region, country).filter { it.isNotBlank() }.joinToString(", "),
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            // Den valda orten säger "Byt"; förslagen har en pil.
            if (action != null) Text(action, style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
            else if (onClick != null) Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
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
    Column(modifier) {
        androidx.compose.material3.Button(
            onClick = {
                failed = false
                when {
                    fetching -> Unit
                    hasPermission() -> fetch()
                    // Har man sagt nej frågar Android inte igen: öppna appens inställningar i stället.
                    denied -> openAppSettings()
                    else -> { askedAt = android.os.SystemClock.elapsedRealtime(); launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                }
            },
            colors = if (off) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.errorContainer, contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onErrorContainer)
            else androidx.compose.material3.ButtonDefaults.buttonColors(),
            modifier = Modifier.fillMaxWidth().height(if (compact) 48.dp else 56.dp),
        ) {
            Icon(painterResource(R.drawable.ic_my_direction), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                stringResource(when { fetching -> R.string.location_device_fetching; active -> R.string.location_device_active; off -> R.string.location_device_unused; else -> R.string.location_device }),
                modifier = Modifier.padding(start = 8.dp),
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
        if (note != null) Text(note, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = if (failed || denied) androidx.compose.material3.MaterialTheme.colorScheme.error else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, top = 8.dp))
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
    androidx.compose.material3.ElevatedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.location_missing_title), style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.location_missing_body), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            DeviceLocationButton(location, hasPermission, useDevice, onDone = {}, compact = true)
            androidx.compose.material3.FilledTonalButton(onClick = onChoosePlace, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.location_choose_place))
            }
        }
    }
}
