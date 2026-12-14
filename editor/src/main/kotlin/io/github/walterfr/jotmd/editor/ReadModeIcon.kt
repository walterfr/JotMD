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
 * Contorno + pupila vazada em edição; pupila preenchida quando o modo leitura está ativo.
 */
@Composable
fun ReadModeIcon(
    isReadMode: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.75.dp.toPx()
        val eyePath = Path().apply {
            moveTo(w * 0.08f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.14f, w * 0.92f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.86f, w * 0.08f, h * 0.50f)
            close()
        }
        drawPath(
            path = eyePath,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val center = Offset(w * 0.50f, h * 0.50f)
        if (isReadMode) {
            drawCircle(
                color = tint,
                radius = h * 0.17f,
                center = center,
                style = Fill,
            )
        } else {
            drawCircle(
                color = tint,
                radius = h * 0.16f,
                center = center,
                style = Stroke(width = strokePx * 0.9f),
            )
        }
    }
}
