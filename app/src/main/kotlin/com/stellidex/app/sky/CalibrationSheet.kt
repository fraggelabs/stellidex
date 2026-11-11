package com.stellidex.app.sky

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stellidex.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Förklarar hur man kalibrerar kompassen: rör telefonen i en liggande åtta. Rutan stänger sig själv
 * när sensorn rapporterar att noggrannheten är bra igen (det sköter [SkyScreen]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FigureEightAnimation(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp),
            )
            Text(stringResource(R.string.calibration_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.calibration_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.close))
            }
        }
    }
}

/** En liten telefon som åker runt i en liggande åtta. */
@Composable
private fun FigureEightAnimation(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "åtta")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 2600, easing = LinearEasing), RepeatMode.Restart),
        label = "fas",
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val phoneColor = MaterialTheme.colorScheme.primary

    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val a = minOf(size.width * 0.36f, size.height * 0.95f)

        // Lemniskata (liggande åtta): x = a·cos t / (1 + sin² t), y = a·sin t·cos t / (1 + sin² t)
        fun pointAt(t: Float): Offset {
            val denominator = 1f + sin(t) * sin(t)
            return center + Offset(a * cos(t) / denominator, a * sin(t) * cos(t) / denominator)
        }

        val path = Path()
        val steps = 120
        for (i in 0..steps) {
            val p = pointAt((2 * PI * i / steps).toFloat())
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, trackColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

        val position = pointAt(phase)
        val ahead = pointAt(phase + 0.05f)
        val heading = Math.toDegrees(kotlin.math.atan2((ahead.y - position.y).toDouble(), (ahead.x - position.x).toDouble())).toFloat()
        val phone = Size(18.dp.toPx(), 32.dp.toPx())
        rotate(heading + 90f, pivot = position) {
            drawRoundRect(
                color = phoneColor,
                topLeft = position - Offset(phone.width / 2f, phone.height / 2f),
                size = phone,
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
    }
}
