package com.stellidex.app.settings

import android.Manifest
import android.app.LocaleManager
import android.content.Intent
import android.net.Uri
import android.os.LocaleList
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stellidex.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.stellidex.app.sky.JellyButton
import com.stellidex.app.sky.SkyViewModel
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyShapes
import com.stellidex.app.ui.jelly
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import com.stellidex.catalog.PlaceMatch
import com.stellidex.data.LocationSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Inställningar: plats och språk.
 *
 * Plats: telefonens plats, eller en ort man söker fram (sökningen sker helt offline).
 *
 * Språk: appen startar på telefonens språk (svenska om telefonen är på svenska, annars engelska).
 * Väljer man ett språk här kommer systemet ihåg det och startar om skärmen med det nya språket
 * (Androids inbyggda stöd för språk per app, Android 13+).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SkyViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    // Text utan egen färg ska bli ljus på den mörka sidan.
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides SkyColors.OnSurface) {
    Box(Modifier.fillMaxSize().background(SkyColors.Dusk), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                JellyButton(R.drawable.ic_back, stringResource(R.string.back), onClick = onBack)
                Text(stringResource(R.string.settings_title), fontFamily = Nunito, fontSize = 28.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
            }
            // Varje del ligger i sin egen gelé-yta, en nivå ner från knapparna.
            SettingsCard { LocationSection(viewModel, onDone = onBack) }
            SettingsCard { LanguageSection(onBack) }
            Spacer(Modifier.height(16.dp))
        }
    }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .jelly(RoundedCornerShape(SkyShapes.Panel), elevation = 12.dp)
            .padding(top = 4.dp, bottom = 12.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontFamily = Nunito,
        fontSize = 18.sp,
        fontWeight = FontWeight(800),
        color = SkyColors.OnSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 4.dp),
    )
}

@Composable
private fun RadioRow(selected: Boolean, title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LocationSection(viewModel: SkyViewModel, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val location by viewModel.location.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0]

    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scope.launch { viewModel.useDeviceLocation() }
        } else {
            permissionDenied = true
        }
    }

    SectionTitle(stringResource(R.string.settings_location))
    Column(Modifier.selectableGroup()) {
        RadioRow(
            selected = location.source == LocationSource.DEVICE,
            title = stringResource(R.string.location_device),
            subtitle = if (permissionDenied) stringResource(R.string.location_device_off) else null,
            onClick = {
                when {
                    viewModel.hasLocationPermission() -> scope.launch { viewModel.useDeviceLocation() }
                    // Har användaren sagt nej tidigare frågar Android inte igen – öppna appens inställningar.
                    permissionDenied -> context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                    else -> permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
        )
        if (location.source == LocationSource.MANUAL && location.placeName != null) {
            RadioRow(selected = true, title = location.placeName!!, onClick = {})
        }
    }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PlaceMatch>>(emptyList()) }
    // Vilken söktext [results] gäller. Första sökningen tar en stund (ortlistan läses in), och
    // "Ingen ort matchar" ska inte blinka till medan den pågår.
    var resultsFor by remember { mutableStateOf("") }
    LaunchedEffect(query) {
        if (query.isBlank()) {
            results = emptyList()
            resultsFor = query
            return@LaunchedEffect
        }
        delay(120) // vänta tills man slutat skriva en stund
        results = viewModel.searchPlaces(query)
        resultsFor = query
    }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(stringResource(R.string.location_search)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_location), contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    )

    if (query.isNotBlank() && resultsFor == query && results.isEmpty()) {
        Text(
            stringResource(R.string.location_no_results, query.trim()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
        )
    }
    if (results.isNotEmpty()) {
        // Panelen scrollar själv, så träffarna ligger i en vanlig kolumn (högst 25 st).
        Column {
            results.forEach { match ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.usePlace(match)
                            onDone()
                        }
                        .padding(horizontal = 28.dp, vertical = 10.dp),
                ) {
                    Text(match.displayName, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        placeDescription(match, language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    // GeoNames-licensen (CC BY 4.0) kräver att källan anges där namnen används.
    Text(
        stringResource(R.string.location_attribution),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp),
    )
}

/** "Västra Götaland, Sverige" – region och land på appens språk. */
private fun placeDescription(match: PlaceMatch, language: Locale): String {
    val country = Locale.Builder().setRegion(match.place.countryCode).build().getDisplayCountry(language)
    // Visas ett annat namn än ortens huvudnamn (t.ex. "Göteborg" för Gothenburg) är det redan tydligt nog.
    return listOf(match.place.region, country).filter { it.isNotBlank() }.joinToString(", ")
}

@Composable
private fun LanguageSection(onDismiss: () -> Unit) {
    val context = LocalContext.current
    // Språket appen visas på just nu – oavsett om det kommer från telefonen eller ett tidigare val.
    val current = if (LocalConfiguration.current.locales[0].language == "sv") "sv" else "en"
    // Språkens namn skrivs på sitt eget språk, så att man hittar rätt även om man hamnat fel.
    val options = listOf("sv" to "Svenska", "en" to "English")

    SectionTitle(stringResource(R.string.settings_language))
    Column(Modifier.selectableGroup()) {
        options.forEach { (code, name) ->
            RadioRow(selected = code == current, title = name) {
                onDismiss()
                if (code != current) {
                    context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(code)
                }
            }
        }
    }
}
