package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGemiColors
import com.example.ui.theme.liquidGlass

/**
 * Live "reasoning" panel shown while think mode is on. It streams the model's thought summary when
 * the backend provides one and otherwise shows the current phase, so the user always sees progress.
 */
@Composable
fun ThinkingPanel(
  trace: String,
  isSpanish: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = LocalGemiColors.current
  var expanded by remember { mutableStateOf(false) }
  val shape = RoundedCornerShape(14.dp)

  val pulse by
    rememberInfiniteTransition(label = "thinking").animateFloat(
      initialValue = 0.35f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
      label = "thinking-pulse",
    )

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .liquidGlass(
          shape = shape,
          baseColor = colors.cardBg,
          borderColor = colors.brandBlue.copy(alpha = 0.35f),
          enabled = colors.isGlass,
        )
        .padding(12.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        Icons.Outlined.Psychology,
        contentDescription = null,
        tint = colors.brandBlue,
        modifier = Modifier.size(18.dp).alpha(0.55f + pulse * 0.45f),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text = if (isSpanish) "Razonando…" else "Thinking…",
        color = colors.brandBlue,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.weight(1f),
      )
      Icon(
        if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
        contentDescription = null,
        tint = colors.mutedPlaceholder,
        modifier = Modifier.size(16.dp),
      )
    }

    if (expanded) {
      Spacer(Modifier.height(6.dp))
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(max = 200.dp)
            .background(Color(0x22000000), RoundedCornerShape(8.dp))
            .padding(8.dp)
            .verticalScroll(rememberScrollState())
      ) {
        Text(
          text =
            trace.ifBlank {
              if (isSpanish) "Leyendo el contexto del proyecto y planificando los pasos…"
              else "Reading project context and planning the steps…"
            },
          color = colors.textPrimary.copy(alpha = 0.85f),
          fontSize = 11.sp,
          lineHeight = 16.sp,
          fontFamily = FontFamily.Monospace,
        )
      }
    }
  }
}

@Composable
fun ThinkingDots(modifier: Modifier = Modifier) {
  Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
    repeat(3) { index ->
      val alpha by
        rememberInfiniteTransition(label = "dot-$index").animateFloat(
          initialValue = 0.25f,
          targetValue = 1f,
          animationSpec =
            infiniteRepeatable(tween(600, delayMillis = index * 160), RepeatMode.Reverse),
          label = "dot-alpha-$index",
        )
      Box(
        Modifier.size(5.dp)
          .background(LocalGemiColors.current.brandBlue.copy(alpha = alpha), RoundedCornerShape(999.dp))
      )
    }
  }
}
