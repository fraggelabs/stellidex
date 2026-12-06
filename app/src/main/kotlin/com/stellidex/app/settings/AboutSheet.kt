package com.stellidex.app.settings

import com.stellidex.app.ui.shrinkOut
import com.stellidex.app.ui.expandIn
import com.stellidex.app.ui.Spacing
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stellidex.app.R
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.StellidexSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Om Stellidex: var himlen kommer ifrån, vad appen gör med ens uppgifter och licenstexterna.
 *
 * Materials modala bottenark (ui/Sheets.kt) över inställningarna, inte en egen sida. Varje källa står bredvid ikonen och färgen för det den ritar, som en
 * teckenförklaring till himlen: stjärnorna i stjärnvitt, planeterna i guld, satelliterna i isblått.
 */
@Composable
fun AboutSheet(
    visible: Boolean,
    onClose: () -> Unit,
) {
    StellidexSheet(visible, onDismissRequest = onClose) {
        AboutContent(onClose)
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.AboutContent(onClose: () -> Unit) {
        Header(onClose)
        Section(stringResource(R.string.about_sources))
        Source(R.drawable.ic_star, SkyColors.Star, R.string.about_stars, R.string.about_stars_body, "CC BY-NC 3.0 IGO" to "https://creativecommons.org/licenses/by-nc/3.0/igo/")
        Source(R.drawable.ic_constellation, SkyColors.Constellation, R.string.about_lines, R.string.about_lines_body, "CC BY-SA" to "https://stellarium.org/")
        Source(R.drawable.ic_label, MaterialTheme.colorScheme.onSurfaceVariant, R.string.about_names, R.string.about_names_body)
        Source(R.drawable.ic_planet, SkyColors.Wanderer, R.string.about_bodies, R.string.about_bodies_body, "Solar System Scope, CC BY 4.0" to "https://creativecommons.org/licenses/by/4.0/")
        Source(R.drawable.ic_satellite, SkyColors.Satellite, R.string.about_satellites, R.string.about_satellites_body)
        Source(R.drawable.ic_location, MaterialTheme.colorScheme.primary, R.string.about_places, R.string.about_places_body, "GeoNames, CC BY 4.0" to "https://creativecommons.org/licenses/by/4.0/")
        Source(R.drawable.ic_galaxy, SkyColors.Star, R.string.about_milky_way, R.string.about_milky_way_body, "ESA, Gaia DPAC" to "https://www.cosmos.esa.int/web/gaia-users/license")
        Source(R.drawable.ic_nebula, MaterialTheme.colorScheme.primary, R.string.about_messier, R.string.about_messier_body)
        Source(R.drawable.ic_camera, MaterialTheme.colorScheme.primary, R.string.about_clouds, R.string.about_clouds_body, "MET Norway, CC BY 4.0" to "https://api.met.no/doc/License")

        Section(stringResource(R.string.about_privacy))
        Paragraph(stringResource(R.string.about_privacy_location))
        Paragraph(stringResource(R.string.about_privacy_network))
        Paragraph(stringResource(R.string.about_privacy_none))

        Section(stringResource(R.string.about_licenses))
        Paragraph(stringResource(R.string.about_licenses_body))
        Spacer(Modifier.height(Spacing.s))
        LicenseText(stringResource(R.string.about_license_gpl), "GNU General Public License v3.0", "licenses/gpl-3.0.txt")
        LicenseText(stringResource(R.string.about_license_apache), "Apache License 2.0", "licenses/apache-2.0.txt")
        LicenseText(stringResource(R.string.about_license_mit), "MIT License", "licenses/mit-astronomy-engine.txt")
}

/** Rubriken: appens namn, version, kort beskrivning, upphovsperson och länk till källkod/hemsida. */
@Composable
private fun Header(onClose: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text("Stellidex", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(R.string.about_version, version),
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        androidx.compose.material3.IconButton(onClick = onClose) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
        }
    }
    Text(
        stringResource(R.string.about_tagline),
        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp),
    )
    Text(
        stringResource(R.string.about_author),
        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = Spacing.s),
    )
    Row(
        Modifier.padding(start = 24.dp, end = 24.dp, top = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        LinkChip(stringResource(R.string.about_website_label), PROJECT_URL)
    }
}

private const val PROJECT_URL = "https://github.com/fraggelabs/stellidex"

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
        color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 4.dp),
    )
}

@Composable
private fun Paragraph(text: String) {
    Text(
        text,
        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = Spacing.s),
    )
}

/** En källa: ikonen, namnet, vad den ger och (om den har en) licensen som länk. */
@Composable
private fun Source(icon: Int, @Suppress("UNUSED_PARAMETER") tint: Color, title: Int, body: Int, link: Pair<String, String>? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(painterResource(icon), contentDescription = null, tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
            Text(stringResource(body), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
            if (link != null) LinkChip(link.first, link.second)
        }
    }
}

@Composable
private fun LinkChip(label: String, url: String) {
    val uriHandler = LocalUriHandler.current
    androidx.compose.material3.AssistChip(
        onClick = { if (url.startsWith("https://")) runCatching { uriHandler.openUri(url) } },
        label = { Text(label) },
        modifier = Modifier.padding(top = 4.dp),
    )
}

/** En licenstext som fälls ut på plats när man trycker på raden. */
@Composable
private fun LicenseText(usedBy: String, name: String, asset: String) {
    val context = LocalContext.current
    var open by rememberSaveable(asset) { mutableStateOf(false) }
    var text by remember(asset) { mutableStateOf<String?>(null) }
    LaunchedEffect(open) {
        if (open && text == null) {
            text = withContext(Dispatchers.IO) { runCatching { context.assets.open(asset).bufferedReader().use { reflow(it.readText()) } }.getOrNull() }
        }
    }
    val turn by animateFloatAsState(if (open) 180f else 0f, androidx.compose.material3.MaterialTheme.motionScheme.fastSpatialSpec(), label = "pil")
    androidx.compose.material3.Surface(
        onClick = { open = !open },
        shape = androidx.compose.material3.MaterialTheme.shapes.large,
        color = com.stellidex.app.ui.raisedContainer(),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
    ) {
      Column {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
                Text(usedBy, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                painterResource(R.drawable.ic_back),
                contentDescription = null,
                tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).rotate(-90f + turn),
            )
        }
        AnimatedVisibility(visible = open && text != null, enter = expandIn(), exit = shrinkOut()) {
            Text(
                text.orEmpty().trim(),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
      }
    }
}

/**
 * Licensfilerna har fasta radbrytningar för 80 tecken. På en smal skärm ger det taggiga rader, så
 * styckena får flyta: enkla radbrytningar blir mellanslag, tomma rader (styckesgränser) behålls.
 */
private fun reflow(text: String): String =
    text.replace("\r\n", "\n")
        .split(Regex("\n[ \t]*\n"))
        .joinToString("\n\n") { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.replace(Regex(" {2,}"), " ").trim() }
        .trim()

