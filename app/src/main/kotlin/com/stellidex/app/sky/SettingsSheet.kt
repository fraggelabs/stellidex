package com.stellidex.app.sky

import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.stellidex.app.R

/**
 * Inställningar. Än så länge bara språk; fler val (t.ex. plats) läggs till här.
 *
 * Appen startar på telefonens språk (svenska om telefonen är på svenska, annars engelska).
 * Väljer man ett språk här kommer systemet ihåg det och startar om skärmen med det nya språket
 * (Androids inbyggda stöd för språk per app, Android 13+). Samma val finns också under
 * Inställningar > Appar > Stellidex > Språk i telefonen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    // Språket appen visas på just nu – oavsett om det kommer från telefonen eller ett tidigare val.
    val current = if (LocalConfiguration.current.locales[0].language == "sv") "sv" else "en"

    // Språkens namn skrivs på sitt eget språk, så att man hittar rätt även om man hamnat fel.
    val options = listOf("sv" to "Svenska", "en" to "English")

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Text(
                stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 28.dp),
            )
            Text(
                stringResource(R.string.settings_language),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 4.dp),
            )
            Column(Modifier.selectableGroup()) {
                options.forEach { (code, name) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = code == current,
                                role = Role.RadioButton,
                                onClick = {
                                    onDismiss()
                                    if (code != current) {
                                        context.getSystemService(LocaleManager::class.java).applicationLocales =
                                            LocaleList.forLanguageTags(code)
                                    }
                                },
                            )
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = code == current, onClick = null, modifier = Modifier.padding(12.dp))
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
