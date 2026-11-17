package com.stellidex.app.settings

import android.app.LocaleManager
import android.os.LocaleList
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stellidex.app.R
import com.stellidex.app.sky.SkyViewModel
import com.stellidex.app.ui.ListGroup
import com.stellidex.app.ui.ListGroupHeader
import com.stellidex.app.ui.RowIcon
import com.stellidex.app.ui.SkyThemes
import com.stellidex.app.ui.SwitchRow
import com.stellidex.app.ui.listRowColors
import com.stellidex.data.LocationSource

/**
 * Inställningarna som en vanlig Android-sida: stor rubrik som krymper när man rullar, och grupperade
 * listor med rundade ytterhörn (Material 3 Expressive).
 */
@Composable
fun SettingsPage(
    viewModel: SkyViewModel,
    onBack: () -> Unit,
    onAbout: () -> Unit,
    onAppearance: () -> Unit,
    onLocation: () -> Unit,
    /** Av medan ett ark ligger ovanpå sidan: då är det arket som bakåt stänger. */
    backEnabled: Boolean = true,
) {
    BackHandler(enabled = backEnabled, onBack = onBack)
    com.stellidex.app.ui.SurfaceSystemBars()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                Spacer(Modifier.height(8.dp))
                SkyGroup(viewModel, onLocation, onAppearance)
                ListGroupHeader(stringResource(R.string.settings_language))
                LanguageGroup()
                Spacer(Modifier.height(24.dp))
                ListGroup(count = 1) { shapes ->
                    SegmentedListItem(
                        onClick = onAbout,
                        shapes = shapes(0),
                        colors = listRowColors(),
                        leadingContent = { RowIcon(R.drawable.ic_info) },
                        content = { Text(stringResource(R.string.settings_about)) },
                    )
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

/** Nattläget, platsen och utseendet: det som ändrar himlen. */
@Composable
private fun SkyGroup(viewModel: SkyViewModel, onLocation: () -> Unit, onAppearance: () -> Unit) {
    val nightMode by viewModel.nightMode.collectAsStateWithLifecycle()
    val location by viewModel.location.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val place = when (location.source) {
        LocationSource.DEVICE -> stringResource(R.string.location_value_device)
        LocationSource.PLACE -> location.placeName.orEmpty()
        LocationSource.NONE -> stringResource(R.string.location_value_none)
    }
    ListGroup(count = 3) { shapes ->
        SwitchRow(
            R.drawable.ic_night,
            stringResource(R.string.settings_night_mode),
            nightMode,
            shapes(0),
            supporting = stringResource(R.string.settings_night_mode_summary),
        ) { viewModel.setNightMode(it) }
        SegmentedListItem(
            onClick = onLocation,
            shapes = shapes(1),
            colors = listRowColors(),
            leadingContent = { RowIcon(R.drawable.ic_location, tint = if (location.missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) },
            supportingContent = {
                Text(place, color = if (location.missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            },
            content = { Text(stringResource(R.string.settings_location)) },
        )
        SegmentedListItem(
            onClick = onAppearance,
            shapes = shapes(2),
            colors = listRowColors(),
            leadingContent = { RowIcon(R.drawable.ic_palette) },
            supportingContent = { Text(stringResource(SkyThemes.byId(appearance.themeId).nameRes)) },
            content = { Text(stringResource(R.string.settings_appearance)) },
        )
    }
}

/**
 * Språket: svenska eller engelska. Namnen står på sitt eget språk, så att man hittar rätt. Sidan står
 * kvar efter bytet, och texterna byts på plats.
 */
@Composable
private fun LanguageGroup() {
    val context = LocalContext.current
    val current = if (LocalConfiguration.current.locales[0].language == "sv") "sv" else "en"
    val options = listOf("sv" to "Svenska", "en" to "English")
    ListGroup(count = options.size) { shapes ->
        options.forEachIndexed { i, (code, name) ->
            SegmentedListItem(
                selected = code == current,
                onClick = {
                    // Texterna byts på plats, utan att skärmen startas om (configChanges i manifestet).
                    if (code != current) {
                        context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(code)
                    }
                },
                shapes = shapes(i),
                colors = listRowColors(),
                leadingContent = { RadioButton(selected = code == current, onClick = null) },
                content = { Text(name) },
            )
        }
    }
}
