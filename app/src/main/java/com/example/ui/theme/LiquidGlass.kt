package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Liquid glass surface: a translucent pane with a warm specular highlight, a cool counter light, a
 * slowly travelling caustic band and a bright rim. Falls back to a flat card when glass is off.
 */
@Composable
fun Modifier.liquidGlass(
  shape: Shape,
  baseColor: Color,
  borderColor: Color,
  enabled: Boolean = true,
  animate: Boolean = true,
): Modifier {
  if (!enabled) {
    return this.background(baseColor, shape).border(1.dp, borderColor, shape)
  }

  val phase =
    if (animate) {
      val transition = rememberInfiniteTransition(label = "liquid-glass")
      val animated by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 9_000, easing = LinearEasing),
              repeatMode = RepeatMode.Restart,
            ),
          label = "liquid-glass-phase",
        )
      animated
    } else {
      0.32f
    }

  return this.clip(shape).drawBehind {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@drawBehind

    drawRect(
      brush =
        Brush.verticalGradient(
          colors =
            listOf(
              baseColor.lighten(0.10f),
              baseColor,
              baseColor.darken(0.06f),
            )
        )
    )

    // Warm specular bloom, top-left: light bending through the pane.
    drawRect(
      brush =
        Brush.radialGradient(
          colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
          center = Offset(w * 0.10f, h * 0.02f),
          radius = maxOf(w, h) * 0.70f,
        )
    )

    // Cool counter light, bottom-right, so the pane is not flat.
    drawRect(
      brush =
        Brush.radialGradient(
          colors = listOf(BrandBlue.copy(alpha = 0.12f), Color.Transparent),
          center = Offset(w * 1.02f, h * 1.06f),
          radius = maxOf(w, h) * 0.85f,
        )
    )

    // Caustic band drifting across the pane: the "liquid" part of the effect.
    val bandWidth = w * 0.55f
    val travel = (w + bandWidth * 2f) * phase - bandWidth
    drawRect(
      brush =
        Brush.linearGradient(
          colors =
            listOf(
              Color.Transparent,
              Color.White.copy(alpha = 0.07f),
              Color.Transparent,
            ),
          start = Offset(travel, -h * 0.25f),
          end = Offset(travel + bandWidth, h * 1.25f),
        )
    )

    val outline = shape.createOutline(size, layoutDirection, this)
    val borderPath = Path().apply { addOutline(outline) }
    drawPath(
      path = borderPath,
      brush =
        Brush.linearGradient(
          colors =
            listOf(
              Color.White.copy(alpha = 0.42f),
              borderColor,
              borderColor.copy(alpha = 0.18f),
              Color.White.copy(alpha = 0.28f),
            ),
          start = Offset(0f, 0f),
          end = Offset(w, h),
        ),
      style = Stroke(width = 1.dp.toPx()),
    )

    // Inner top edge: the apparent thickness of the glass.
    drawLine(
      brush =
        Brush.horizontalGradient(
          listOf(
            Color.White.copy(alpha = 0f),
            Color.White.copy(alpha = 0.34f),
            Color.White.copy(alpha = 0f),
          )
        ),
      start = Offset(w * 0.06f, 1.5.dp.toPx()),
      end = Offset(w * 0.94f, 1.5.dp.toPx()),
      strokeWidth = 1.dp.toPx(),
    )
  }
}

/** Ambient backdrop behind the drawer: deep glass with two slow coloured blobs. */
@Composable
fun LiquidBackdrop(modifier: Modifier = Modifier, dark: Boolean = true) {
  val transition = rememberInfiniteTransition(label = "liquid-backdrop")
  val drift by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 18_000, easing = LinearEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "liquid-backdrop-drift",
    )

  val top = if (dark) Color(0xFF070A11) else Color(0xFFE2E8F2)
  val bottom = if (dark) Color(0xFF05070C) else Color(0xFFD6DFEC)
  val blobA = if (dark) Color(0xFF2A3D8F) else Color(0xFFB9C9F0)
  val blobB = if (dark) Color(0xFF124E5C) else Color(0xFFC6E6EA)

  Box(
    modifier.drawBehind {
      drawRect(Brush.verticalGradient(listOf(top, bottom)))
      drawRect(
        Brush.radialGradient(
          colors = listOf(blobA.copy(alpha = if (dark) 0.35f else 0.55f), Color.Transparent),
          center = Offset(size.width * (0.15f + drift * 0.12f), size.height * 0.10f),
          radius = size.maxDimension * 0.75f,
        )
      )
      drawRect(
        Brush.radialGradient(
          colors = listOf(blobB.copy(alpha = if (dark) 0.30f else 0.50f), Color.Transparent),
          center = Offset(size.width * (0.95f - drift * 0.10f), size.height * 0.95f),
          radius = size.maxDimension * 0.70f,
        )
      )
    }
  ) {}
}

private fun Color.lighten(amount: Float): Color =
  copy(
    red = red + (1f - red) * amount,
    green = green + (1f - green) * amount,
    blue = blue + (1f - blue) * amount,
  )

private fun Color.darken(amount: Float): Color =
  copy(red = red * (1f - amount), green = green * (1f - amount), blue = blue * (1f - amount))
