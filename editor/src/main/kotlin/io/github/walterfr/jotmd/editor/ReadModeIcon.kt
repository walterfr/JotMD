package io.github.walterfr.jotmd.editor

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Ícone vetorial em formato de olho para alternar o modo leitura sem dependências extras.
 * Olho arredondado (curvas cúbicas, pontas suaves, grade 24x24); pupila vazada em edição,
 * preenchida quando o modo leitura está ativo.
 */
@Composable
fun ReadModeIcon(
    isReadMode: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val s = minOf(size.width, size.height) / 24f
        val ox = (size.width - 24f * s) / 2f
        val oy = (size.height - 24f * s) / 2f
        fun x(v: Float) = ox + v * s
        fun y(v: Float) = oy + v * s
        val strokePx = 1.75.dp.toPx()
        val eyePath = Path().apply {
            moveTo(x(1.5f), y(12f))
            cubicTo(x(3.2f), y(7.6f), x(7.3f), y(5f), x(12f), y(5f))
            cubicTo(x(16.7f), y(5f), x(20.8f), y(7.6f), x(22.5f), y(12f))
            cubicTo(x(20.8f), y(16.4f), x(16.7f), y(19f), x(12f), y(19f))
            cubicTo(x(7.3f), y(19f), x(3.2f), y(16.4f), x(1.5f), y(12f))
            close()
        }
        drawPath(
            path = eyePath,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val center = Offset(x(12f), y(12f))
        if (isReadMode) {
            drawCircle(color = tint, radius = 3.6f * s, center = center, style = Fill)
        } else {
            drawCircle(color = tint, radius = 3.3f * s, center = center, style = Stroke(width = strokePx))
        }
    }
}
