package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DeepMidnightBottom
import com.example.ui.theme.DeepMidnightCenter
import com.example.ui.theme.DeepMidnightTop
import com.example.ui.theme.GlassBorderBright
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.GlassHighlightBottom
import com.example.ui.theme.GlassHighlightTop
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlowBlue
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.GlowEmerald

@Composable
fun LiquidGlassBackground(
  accentOrbColor: Color = GlowCyan,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(DeepMidnightTop, DeepMidnightCenter, DeepMidnightBottom)
          )
        )
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(accentOrbColor.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(size.width * 0.18f, size.height * 0.12f),
            radius = size.minDimension * 0.65f,
          ),
        radius = size.minDimension * 0.65f,
        center = Offset(size.width * 0.18f, size.height * 0.12f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(GlowBlue.copy(alpha = 0.18f), Color.Transparent),
            center = Offset(size.width * 0.88f, size.height * 0.45f),
            radius = size.minDimension * 0.6f,
          ),
        radius = size.minDimension * 0.6f,
        center = Offset(size.width * 0.88f, size.height * 0.45f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(GlowEmerald.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(size.width * 0.3f, size.height * 0.88f),
            radius = size.minDimension * 0.55f,
          ),
        radius = size.minDimension * 0.55f,
        center = Offset(size.width * 0.3f, size.height * 0.88f),
      )
    }
    content()
  }
}

@Composable
fun LiquidGlassCard(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(28.dp),
  tintColor: Color = GlassSurface,
  content: @Composable BoxScope.() -> Unit,
) {
  val glassBrush =
    Brush.linearGradient(
      colors = listOf(GlassHighlightTop.copy(alpha = 0.14f), tintColor, GlassHighlightBottom)
    )
  val borderBrush =
    Brush.linearGradient(
      colors = listOf(GlassBorderBright, GlassBorderSoft, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
    )

  Box(
    modifier =
      modifier
        .clip(shape)
        .background(glassBrush)
        .border(width = 1.dp, brush = borderBrush, shape = shape),
    content = content,
  )
}

@Composable
fun LiquidGlassCircleButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 76.dp,
  containerColor: Color = GlassSurface,
  borderColor: Color? = null,
  enabled: Boolean = true,
  content: @Composable BoxScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val fillBrush =
    Brush.verticalGradient(
      colors =
        listOf(
          containerColor.copy(alpha = (containerColor.alpha + 0.10f).coerceAtMost(1f)),
          containerColor,
        )
    )
  val rimBrush =
    if (borderColor != null) {
      Brush.linearGradient(listOf(borderColor, borderColor.copy(alpha = 0.45f)))
    } else {
      Brush.linearGradient(listOf(GlassBorderBright, GlassBorderSoft))
    }

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .size(size)
        .clip(CircleShape)
        .background(fillBrush)
        .border(width = 1.dp, brush = rimBrush, shape = CircleShape)
        .clickable(
          enabled = enabled,
          interactionSource = interactionSource,
          indication = ripple(bounded = true, color = Color.White),
          onClick = onClick,
        ),
    contentAlignment = Alignment.Center,
    content = content,
  )
}
