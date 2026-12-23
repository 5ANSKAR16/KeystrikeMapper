package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.NodeAccent
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.HudCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TacticalAmber

fun NodeAccent.toColor(): Color = when (this) {
  NodeAccent.AMBER -> TacticalAmber
  NodeAccent.CYAN -> HudCyan
  NodeAccent.EMERALD -> SignalEmerald
  NodeAccent.CRIMSON -> AlertCrimson
}

@Composable
fun TacticalCard(
  modifier: Modifier = Modifier,
  borderColor: Color = MaterialTheme.colorScheme.outline,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit
) {
  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier,
      shape = RoundedCornerShape(14.dp),
      color = containerColor,
      border = BorderStroke(1.dp, borderColor),
      tonalElevation = 1.dp
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        content = content
      )
    }
  } else {
    Surface(
      modifier = modifier,
      shape = RoundedCornerShape(14.dp),
      color = containerColor,
      border = BorderStroke(1.dp, borderColor),
      tonalElevation = 1.dp
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        content = content
      )
    }
  }
}

@Composable
fun StatusPill(
  label: String,
  active: Boolean,
  activeColor: Color = MaterialTheme.colorScheme.tertiary,
  inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier
) {
  val color = if (active) activeColor else inactiveColor
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(color.copy(alpha = if (active) 0.14f else 0.08f))
      .border(1.dp, color.copy(alpha = if (active) 0.55f else 0.25f), RoundedCornerShape(8.dp))
      .padding(horizontal = 9.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = color,
        modifier = Modifier.size(13.dp)
      )
      Spacer(Modifier.width(5.dp))
    } else {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(color)
      )
      Spacer(Modifier.width(6.dp))
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
fun KeycapBadge(
  text: String,
  accent: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(6.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
      .padding(horizontal = 8.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium.copy(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold
      ),
      color = accent,
      maxLines = 1
    )
  }
}

@Composable
fun SectionHeader(
  title: String,
  subtitle: String? = null,
  trailing: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onBackground
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
    if (trailing != null) {
      Spacer(Modifier.width(8.dp))
      trailing()
    }
  }
}
