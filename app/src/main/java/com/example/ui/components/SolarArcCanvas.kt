package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.model.DailyZmanim
import com.example.util.TimeFormatters
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun SolarArcCanvas(
    dailyZmanim: DailyZmanim,
    nowMillis: Long,
    use24Hour: Boolean,
    modifier: Modifier = Modifier
) {
    val progress = dailyZmanim.sunProgress(nowMillis)
    val gold = MaterialTheme.colorScheme.primary
    val coral = MaterialTheme.colorScheme.tertiary
    val teal = MaterialTheme.colorScheme.secondary
    val outline = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            val w = size.width
            val h = size.height
            val padX = 24.dp.toPx()
            val horizonY = h * 0.78f
            val peakY = h * 0.16f
            val arcWidth = (w - padX * 2f).coerceAtLeast(1f)

            // Subtle horizon guide
            drawLine(
                color = outline.copy(alpha = 0.65f),
                start = Offset(padX * 0.5f, horizonY),
                end = Offset(w - padX * 0.5f, horizonY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )

            // Full solar trajectory arc (dimmed track)
            val trackPath = Path()
            val segments = 64
            for (i in 0..segments) {
                val u = i.toFloat() / segments.toFloat()
                val x = padX + arcWidth * u
                val y = horizonY - (horizonY - peakY) * sin(PI * u).toFloat()
                if (i == 0) trackPath.moveTo(x, y) else trackPath.lineTo(x, y)
            }
            drawPath(
                path = trackPath,
                color = outline.copy(alpha = 0.5f),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Elapsed solar progress arc (warm gradient fill + stroke)
            if (progress > 0.01f) {
                val activePath = Path()
                val activeFill = Path()
                val steps = (segments * progress).toInt().coerceAtLeast(2)
                for (i in 0..steps) {
                    val u = (i.toFloat() / steps.toFloat()) * progress
                    val x = padX + arcWidth * u
                    val y = horizonY - (horizonY - peakY) * sin(PI * u).toFloat()
                    if (i == 0) {
                        activePath.moveTo(x, y)
                        activeFill.moveTo(x, horizonY)
                        activeFill.lineTo(x, y)
                    } else {
                        activePath.lineTo(x, y)
                        activeFill.lineTo(x, y)
                    }
                }
                val endX = padX + arcWidth * progress
                activeFill.lineTo(endX, horizonY)
                activeFill.close()

                drawPath(
                    path = activeFill,
                    brush = Brush.verticalGradient(
                        colors = listOf(gold.copy(alpha = 0.24f), Color.Transparent),
                        startY = peakY,
                        endY = horizonY
                    )
                )
                drawPath(
                    path = activePath,
                    brush = Brush.horizontalGradient(listOf(teal, gold, coral)),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Key Zmanim tick markers along the arc (Netz, Chatzot, Shkiah)
            val tickFractions = listOf(0.12f, 0.50f, 0.88f)
            tickFractions.forEach { frac ->
                val tx = padX + arcWidth * frac
                val ty = horizonY - (horizonY - peakY) * sin(PI * frac).toFloat()
                drawCircle(
                    color = outline,
                    radius = 3.dp.toPx(),
                    center = Offset(tx, ty)
                )
            }

            // Luminous sun marker at live progress
            val sunX = padX + arcWidth * progress
            val sunY = horizonY - (horizonY - peakY) * sin(PI * progress).toFloat()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(gold.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(sunX, sunY),
                    radius = 18.dp.toPx()
                ),
                radius = 18.dp.toPx(),
                center = Offset(sunX, sunY)
            )
            drawCircle(
                color = gold,
                radius = 6.dp.toPx(),
                center = Offset(sunX, sunY)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = 2.5.dp.toPx(),
                center = Offset(sunX, sunY)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ArcTimeLegend(
                label = "Alot",
                time = TimeFormatters.formatMillisTime(dailyZmanim.alotMillis, use24Hour)
            )
            ArcTimeLegend(
                label = "Netz",
                time = TimeFormatters.formatMillisTime(dailyZmanim.sunriseMillis, use24Hour)
            )
            ArcTimeLegend(
                label = "Chatzot",
                time = TimeFormatters.formatMillisTime(dailyZmanim.solarNoonMillis, use24Hour)
            )
            ArcTimeLegend(
                label = "Shkiah",
                time = TimeFormatters.formatMillisTime(dailyZmanim.sunsetMillis, use24Hour)
            )
            ArcTimeLegend(
                label = "Tzait",
                time = TimeFormatters.formatMillisTime(dailyZmanim.tzaitMillis, use24Hour)
            )
        }
    }
}

@Composable
private fun ArcTimeLegend(label: String, time: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = time,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
