package com.stellidex.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBoxScope
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Materials rullgardinsmeny (ExposedDropdownMenu), med nattläget rätt.
 *
 * Menyn öppnas i ett eget popup-fönster, utanför sidans filtrerade lager. Därför som i arken
 * (Sheets.kt), och varje pixel färgas exakt en gång:
 *  - menyns yta får nattschemats färg ([toNight]);
 *  - raderna ritas med vanliga färger genom nattfiltret ([nightRenderEffect]).
 */
@Composable
fun ExposedDropdownMenuBoxScope.StellidexDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val night = LocalNightMode.current
    val container = MenuDefaults.containerColor
    val filter = remember(night) { nightRenderEffect(if (night) 1f else 0f) }
    ExposedDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        containerColor = if (night) container.toNight() else container,
    ) {
        Column(Modifier.graphicsLayer { renderEffect = filter }, content = content)
    }
}
