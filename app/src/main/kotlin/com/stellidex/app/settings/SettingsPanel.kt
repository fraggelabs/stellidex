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
import androidx.compose.foundation.layout.ColumnScope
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
import com.stellidex.app.ui.jellyPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import com.stellidex.data.LocationRepository
import com.stellidex.data.LocationSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Inställningar: rött nattläge, plats och språk.
 *
 * Plats: telefonens plats, eller en ort man söker fram (sökningen sker helt offline).
 *
 * Språk: appen startar på telefonens språk (svenska om telefonen är på svenska, annars engelska).
 * Väljer man ett språk här kommer systemet ihåg det och startar om skärmen med det nya språket
 * (Androids inbyggda stöd för språk per app, Android 13+).
 */
/**
 * Inställningspanelens innehåll. Panelen fälls ut ur knappen nere till vänster, precis som filtret
 * ur sin knapp. Inställningarna hålls medvetet få, så att panelen förblir liten och lugn.
 */
@Composable
fun ColumnScope.SettingsPanelContent(viewModel: SkyViewModel, onDismiss: () -> Unit, onAbout: () -> Unit, onAppearance: () -> Unit = {}, onLocation: () -> Unit = {}) {
    Text(
        stringResource(R.string.settings_title),
        fontFamily = Nunito,
        fontSize = 20.sp,
        fontWeight = FontWeight(800),
        color = SkyColors.OnSurface,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 2.dp),
    )
    // Nattläget först: det är det man behöver snabbast när man står ute i mörkret.
    val nightMode by viewModel.nightMode.collectAsStateWithLifecycle()
    com.stellidex.app.sky.JellyToggleRow(R.drawable.ic_night, stringResource(R.string.settings_night_mode), nightMode) {
        viewModel.setNightMode(!nightMode)
    }
    Separator()
    LocationRow(viewModel, onLocation)
    Separator()
    LanguageSection(onDismiss)
    Separator()
    PageRow(R.drawable.ic_palette, stringResource(R.string.settings_appearance), SkyColors.Aurora, onAppearance)
    PageRow(R.drawable.ic_info, stringResource(R.string.settings_about), SkyColors.Muted, onAbout)
}

/**
 * Skiljelinjen mellan grupperna: samma svaga, rundade linje som mellan fotolägets flikar, så att
 * nattläget, platsen, språket och sidorna blir egna block.
 */
@Composable
private fun Separator() {
    Box(
        Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(SkyColors.Muted.copy(alpha = 0.35f), RoundedCornerShape(1.dp)),
    )
}

/** En rad som öppnar en egen sida, som Om Stellidex. */
@Composable
private fun PageRow(icon: Int, label: String, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .jellyPress(interaction, strength = 0.3f)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(700), color = SkyColors.OnSurface)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontFamily = Nunito,
        fontSize = 15.sp,
        fontWeight = FontWeight(800),
        color = SkyColors.Muted,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 0.dp),
    )
}

@Composable
private fun RadioRow(selected: Boolean, title: String, subtitle: String? = null, onClick: () -> Unit) {
    // Ingen grå Android-markering vid tryck: raden svarar som gelé i stället – raden trycks lite,
    // valrutan tydligt.
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .jellyPress(interaction, strength = 0.3f)
            .selectable(selected = selected, interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp).jellyPress(interaction, strength = 1.6f))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Platsen som en rad: var himlen räknas ifrån, och ett tryck öppnar platsarket. */
@Composable
private fun LocationRow(viewModel: SkyViewModel, onClick: () -> Unit) {
    val location by viewModel.location.collectAsStateWithLifecycle()
    val value = when (location.source) {
        LocationSource.DEVICE -> stringResource(R.string.location_value_device)
        LocationSource.PLACE -> location.placeName ?: ""
        LocationSource.NONE -> stringResource(R.string.location_value_none)
    }
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .jellyPress(interaction, strength = 0.3f)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(painterResource(R.drawable.ic_location), contentDescription = null, tint = if (location.missing) SkyColors.Wanderer else SkyColors.Aurora, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_location), fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(700), color = SkyColors.OnSurface)
            Text(value, fontFamily = Nunito, fontSize = 14.sp, color = if (location.missing) SkyColors.Wanderer else SkyColors.Muted, maxLines = 1)
        }
        Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = SkyColors.Muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun LanguageSection(onDismiss: () -> Unit) {
    val context = LocalContext.current
    // Språket appen visas på just nu – oavsett om det kommer från telefonen eller ett tidigare val.
    val current = if (LocalConfiguration.current.locales[0].language == "sv") "sv" else "en"
    // Språkens namn skrivs på sitt eget språk, så att man hittar rätt även om man hamnat fel.
    val options = listOf("sv" to "Svenska", "en" to "English")
    val scope = rememberCoroutineScope()

    SectionTitle(stringResource(R.string.settings_language))
    Column(Modifier.selectableGroup()) {
        options.forEach { (code, name) ->
            RadioRow(selected = code == current, title = name) {
                // Språkbytet startar om skärmen; vänta tills valrutan hunnit studsa.
                scope.launch {
                    delay(160)
                    onDismiss()
                    if (code != current) {
                        context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(code)
                    }
                }
            }
        }
    }
}
