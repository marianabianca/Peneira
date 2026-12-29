package br.pessoal.galeria

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

private const val PressOpacity = .08f
private const val HoverOpacity = .04f

@Immutable
internal data class HomeColors(
    val canvas: Color, val panel: Color, val ink: Color, val muted: Color,
    val accent: Color, val onAccent: Color, val skeleton: Color
)

internal val LocalHome = staticCompositionLocalOf<HomeColors> { error("Missing home colors") }

private fun Color.contrast(other: Color): Float {
    val a = luminance() + .05f
    val b = other.luminance() + .05f
    return maxOf(a, b) / minOf(a, b)
}

@Composable
internal fun homeColors(dark: Boolean): HomeColors {
    val scheme = MaterialTheme.colorScheme
    return remember(dark, scheme) {
        val lightInk = Color(0xFFF8F7FB)
        val darkInk = Color(0xFF19181E)
        val canvas = if (dark) Color(0xFF131316) else Color(0xFFFAF9FC)
        val panel = if (dark) Color(0xFF242429) else Color(0xFFEDECF1)
        // Keep wallpaper colors only when both text and filled controls are legible.
        val ink = if (dark) lightInk else darkInk
        val pressedPanel = ink.copy(alpha = PressOpacity).compositeOver(panel)
        val pressedButton = scheme.onPrimary.copy(alpha = PressOpacity).compositeOver(scheme.primary)
        val useDynamic = scheme.primary.contrast(canvas) >= 4.5f &&
            scheme.primary.contrast(panel) >= 4.5f && scheme.primary.contrast(pressedPanel) >= 4.5f &&
            scheme.onPrimary.contrast(scheme.primary) >= 4.5f &&
            scheme.onPrimary.contrast(pressedButton) >= 4.5f
        val accent = if (useDynamic) scheme.primary
            else if (dark) Color(0xFFCFB9FF) else Color(0xFF604292)
        HomeColors(
            canvas, panel, ink,
            if (dark) Color(0xFFBEBCC7) else Color(0xFF595762),
            accent, if (useDynamic) scheme.onPrimary else if (dark) darkInk else lightInk,
            if (dark) Color(0xFF424248) else Color(0xFFD4D2DB)
        )
    }
}

// Major third, based on 16 sp. Body leading 1.5, headings 1.15–1.2.
internal object HomeType {
    val note = TextStyle(fontSize = 12.8.sp, lineHeight = 19.2.sp)
    val overline = note.copy(fontWeight = FontWeight.SemiBold, letterSpacing = .05.em)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 24.sp)
    val label = body.copy(fontWeight = FontWeight.Medium)
    val title = TextStyle(fontSize = 20.sp, lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-.02).em)
    val brand = title.copy(fontSize = 25.sp, lineHeight = 30.sp,
        fontWeight = FontWeight.Bold, letterSpacing = (-.03).em)
    val metric = brand.copy(fontSize = 39.sp, lineHeight = 45.sp)
}

internal val HomeShape = RoundedCornerShape(28.dp)

@Composable
internal fun Modifier.homeClick(
    shape: Shape = RoundedCornerShape(16.dp),
    enabled: Boolean = true,
    filled: Boolean = false,
    label: String? = null,
    role: Role = Role.Button,
    action: () -> Unit
): Modifier {
    val c = LocalHome.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val hovered by source.collectIsHoveredAsState()
    val foreground = if (filled) c.onAccent else c.ink
    val base = if (filled) (if (enabled) c.accent else c.panel) else Color.Transparent
    val tint by animateColorAsState(when {
        !enabled -> base
        pressed -> foreground.copy(alpha = PressOpacity).compositeOver(base)
        hovered -> foreground.copy(alpha = HoverOpacity).compositeOver(base)
        else -> base
    }, tween(100), label = "Interação")
    return this.clip(shape).background(tint)
        .then(if (enabled && focused) Modifier.border(2.dp, foreground, shape) else Modifier)
        .clickable(interactionSource = source, indication = null, enabled = enabled,
            onClickLabel = label, role = role, onClick = action)
}

// Measure the actual line even while its content is unavailable.
@Composable
internal fun Modifier.loadingLine(loading: Boolean, width: Dp): Modifier {
    if (!loading) return this
    val color = LocalHome.current.skeleton
    return this.clearAndSetSemantics {}.drawWithContent {
        drawRoundRect(color, Offset(0f, size.height * .16f),
            Size(minOf(width.toPx(), size.width), size.height * .68f), CornerRadius(8.dp.toPx()))
    }
}
