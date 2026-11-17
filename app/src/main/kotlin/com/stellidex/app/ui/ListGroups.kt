package com.stellidex.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.stellidex.app.R

/*
 * Grupperade listor som i Androids egna inställningar (Material 3 Expressive): rader som hänger
 * ihop, med rundade ytterhörn och en smal glipa emellan.
 */

/** En grupp rader. [content] får formen för rad nummer i (av [count]). */
@Composable
fun ListGroup(count: Int, modifier: Modifier = Modifier, content: @Composable ColumnScope.(shapes: @Composable (Int) -> ListItemShapes) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        content { index -> ListItemDefaults.segmentedShapes(index = index, count = count) }
    }
}

/** Radernas färg: ljusare än ytan de ligger på. */
@Composable
fun listRowColors() = ListItemDefaults.segmentedColors(containerColor = raisedContainer())

/** Rubrik ovanför en grupp. */
@Composable
fun ListGroupHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
    )
}

/** Rubriken i ett bottenark. */
@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
    )
}

/** Ikonen först i en rad. */
@Composable
fun RowIcon(icon: Int, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
}

/** En rad med strömbrytare (bock i kulan när den är på, som i Androids inställningar). */
@Composable
fun SwitchRow(
    icon: Int?,
    label: String,
    checked: Boolean,
    shapes: ListItemShapes,
    supporting: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = shapes,
        colors = listRowColors(),
        leadingContent = icon?.let { { RowIcon(it) } },
        supportingContent = supporting?.let { { Text(it) } },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                thumbContent = if (checked) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
                } else null,
            )
        },
        content = { Text(label) },
    )
}
