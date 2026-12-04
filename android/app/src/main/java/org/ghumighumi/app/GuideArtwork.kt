package org.ghumighumi.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.unit.dp

/** Decorative illustration; it is not a map or a representation of local conditions. */
@Composable
internal fun GuideArtwork(modifier: Modifier = Modifier) {
    val corner = RoundedCornerShape(28.dp)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val sky = if (dark) listOf(Color(0xFF1A3631), Color(0xFF34423A)) else listOf(Color(0xFFD6ECE1), Color(0xFFF8E4C7))
    val sun = if (dark) Color(0xFFC79470) else Color(0xFFE7A77E)
    val far = if (dark) Color(0xFF4D776B) else Color(0xFF8EB7A8)
    val middle = if (dark) Color(0xFF315A4D) else Color(0xFF3E7765)
    val near = if (dark) Color(0xFF1B4035) else Color(0xFF245344)
    Canvas(modifier.height(176.dp).fillMaxWidth().clip(corner).background(
        Brush.verticalGradient(sky), corner)) {
        drawCircle(sun, radius = size.height * .15f, center = Offset(size.width * .76f, size.height * .28f))
        fun ridge(color: Color, points: List<Offset>) {
            val path = Path().apply {
                moveTo(0f, size.height)
                points.forEach { lineTo(it.x * size.width, it.y * size.height) }
                lineTo(size.width, size.height); close()
            }
            drawPath(path, color, style = Fill)
        }
        ridge(far, listOf(Offset(0f, .75f), Offset(.26f, .25f), Offset(.5f, .77f), Offset(.72f, .38f), Offset(1f, .76f)))
        ridge(middle, listOf(Offset(0f, .88f), Offset(.2f, .62f), Offset(.38f, .88f), Offset(.62f, .52f), Offset(1f, .9f)))
        ridge(near, listOf(Offset(0f, .98f), Offset(.24f, .82f), Offset(.48f, .98f), Offset(.8f, .76f), Offset(1f, .93f)))
    }
}
