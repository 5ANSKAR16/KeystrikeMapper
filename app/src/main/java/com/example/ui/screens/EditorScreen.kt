package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanToolAlt
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AspectPreset
import com.example.data.model.ControlNode
import com.example.data.model.ControlType
import com.example.data.model.InputBinding
import com.example.data.model.NodeShape
import com.example.ui.components.SectionHeader
import com.example.ui.components.toColor
import com.example.ui.theme.HudCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalAmber
import com.example.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
  state: MainUiState,
  onSelectNode: (String?) -> Unit,
  onAddNode: (ControlType) -> Unit,
  onMoveNode: (String, Float, Float) -> Unit,
  onCommitNode: (String) -> Unit,
  onUpdateNode: (ControlNode) -> Unit,
  onBindNode: (InputBinding) -> Unit,
  onStartCapture: () -> Unit,
  onCancelCapture: () -> Unit,
  onDuplicateNode: (ControlNode) -> Unit,
  onDeleteNode: (String) -> Unit,
  onAspectPreset: (AspectPreset) -> Unit,
  onPickBackgroundUri: (String?) -> Unit,
  onResetProfile: () -> Unit,
  onSaveLayout: () -> Unit
) {
  val profile = state.activeProfile
  var draggingNodeId by remember { mutableStateOf<String?>(null) }
  val dragPositions = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
  val currentNodes by rememberUpdatedState(profile?.nodes ?: emptyList())
  val currentOnMove by rememberUpdatedState(onMoveNode)
  val currentOnCommit by rememberUpdatedState(onCommitNode)
  val currentOnSelect by rememberUpdatedState(onSelectNode)

  // Zero-permission Android Photo Picker to import user's own Free Fire HUD screenshot
  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      onPickBackgroundUri(uri.toString())
    }
  }

  if (profile == null) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text("Loading layout...", style = MaterialTheme.typography.bodyMedium)
    }
    return
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState(), enabled = draggingNodeId == null)
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // Editor Header Bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = profile.name,
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${profile.nodes.size} controls · Drag to position · Tap to edit",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      IconButton(
        onClick = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        modifier = Modifier.testTag("editor_pick_screenshot_btn")
      ) {
        Icon(
          Icons.Default.Image,
          contentDescription = "Import Free Fire HUD screenshot",
          tint = MaterialTheme.colorScheme.secondary
        )
      }
      IconButton(
        onClick = onResetProfile,
        modifier = Modifier.testTag("editor_reset_btn")
      ) {
        Icon(
          Icons.Default.RestartAlt,
          contentDescription = "Reset layout to defaults",
          tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Button(
        onClick = onSaveLayout,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.testTag("editor_save_btn"),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary
        )
      ) {
        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text("Save", style = MaterialTheme.typography.labelLarge)
      }
    }

    // Aspect Ratio & Screenshot Controls
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      AspectPreset.entries.forEach { preset ->
        FilterChip(
          selected = profile.aspectPreset == preset,
          onClick = { onAspectPreset(preset) },
          label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
          leadingIcon = if (profile.aspectPreset == preset) {
            { Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp)) }
          } else null,
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.secondary
          )
        )
      }
      if (profile.backgroundUri != null) {
        FilterChip(
          selected = true,
          onClick = { onPickBackgroundUri(null) },
          label = { Text("Clear Photo", style = MaterialTheme.typography.labelSmall) }
        )
      }
    }

    // Interactive Drag-and-Drop Free Fire HUD Canvas
    val canvasRatio = profile.aspectPreset.ratio ?: (19.5f / 9f)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .border(
          width = 1.5.dp,
          color = if (state.isCapturingBinding) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
          shape = RoundedCornerShape(14.dp)
        )
        .background(ObsidianBg)
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(canvasRatio)
          .clickable(onClick = { onSelectNode(null) })
      ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val density = LocalDensity.current

        // Backdrop artwork or user-selected Free Fire HUD screenshot
        if (profile.backgroundUri != null) {
          AsyncImage(
            model = profile.backgroundUri,
            contentDescription = "User Free Fire HUD screenshot preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
          Box(modifier = Modifier.fillMaxSize().background(Color(0x550B0E14)))
        } else {
          Image(
            painter = painterResource(id = R.drawable.img_editor_arena_1798019852929),
            contentDescription = "Tactical battle royale viewport preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
          Box(modifier = Modifier.fillMaxSize().background(Color(0x400B0E14)))
        }

        // Grid, Mouse-Look Region & Custom Swipe Vector Paths
        val draggingNode = profile.nodes.firstOrNull { it.id == draggingNodeId }
        val draggingCoords = draggingNode?.let { dragPositions[it.id] ?: (it.xFraction to it.yFraction) }
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height

          // Subtle HUD alignment grid
          val gridColor = Color.White.copy(alpha = 0.08f)
          for (i in 1..3) {
            drawLine(gridColor, Offset(w * i / 4f, 0f), Offset(w * i / 4f, h), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1f)
          }

          // Center crosshair reticle
          drawCircle(
            color = HudCyan.copy(alpha = 0.35f),
            radius = 12f,
            center = Offset(w / 2f, h / 2f),
            style = Stroke(width = 1.5f)
          )

          // Mouse-Look Region rectangle
          val mc = profile.mouseConfig
          if (mc.enabled) {
            val l = mc.regionLeft * w
            val t = mc.regionTop * h
            val r = mc.regionRight * w
            val b = mc.regionBottom * h
            drawRect(
              color = HudCyan.copy(alpha = 0.07f),
              topLeft = Offset(l, t),
              size = Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f))
            )
            drawRect(
              color = HudCyan.copy(alpha = 0.65f),
              topLeft = Offset(l, t),
              size = Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f)),
              style = Stroke(
                width = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
              )
            )
          }

          // Custom swipe vectors
          profile.nodes.filter {
            it.type == ControlType.CUSTOM_ACTION
          }.forEach { node ->
            val sx = node.xFraction * w
            val sy = node.yFraction * h
            val ex = node.targetXFraction * w
            val ey = node.targetYFraction * h
            drawLine(
              color = TacticalAmber.copy(alpha = 0.8f),
              start = Offset(sx, sy),
              end = Offset(ex, ey),
              strokeWidth = 3f,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )
            drawCircle(TacticalAmber, radius = 6f, center = Offset(ex, ey))
          }

          // Live snapping guides while dragging a control
          if (draggingCoords != null) {
            val dx = draggingCoords.first * w
            val dy = draggingCoords.second * h
            drawLine(
              color = TacticalAmber.copy(alpha = 0.75f),
              start = Offset(dx, 0f),
              end = Offset(dx, h),
              strokeWidth = 1.5f
            )
            drawLine(
              color = TacticalAmber.copy(alpha = 0.75f),
              start = Offset(0f, dy),
              end = Offset(w, dy),
              strokeWidth = 1.5f
            )
          }
        }

        // Corner coordinate label for mouse-look zone
        if (profile.mouseConfig.enabled) {
          Text(
            text = "LOOK ZONE",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = HudCyan.copy(alpha = 0.85f),
            modifier = Modifier
              .offset {
                IntOffset(
                  (profile.mouseConfig.regionLeft * widthPx).roundToInt() + 6,
                  (profile.mouseConfig.regionTop * heightPx).roundToInt() + 4
                )
              }
          )
        }

        // Draggable Virtual Control Nodes
        profile.nodes.forEach { node ->
          key(node.id) {
            val isSelected = node.id == state.selectedNodeId
            val effectiveCoords = dragPositions[node.id] ?: (node.xFraction to node.yFraction)
            val visualSizeDp = (node.sizeDp * 0.72f).dp.coerceIn(32.dp, 68.dp)
            val visualSizePx = with(density) { visualSizeDp.toPx() }
            val posX = (effectiveCoords.first * widthPx - visualSizePx / 2f).roundToInt()
            val posY = (effectiveCoords.second * heightPx - visualSizePx / 2f).roundToInt()
            val accent = node.accent.toColor()
            val nodeShape: Shape = when (node.shape) {
              NodeShape.CIRCLE, NodeShape.RING -> CircleShape
              NodeShape.HEX -> CutCornerShape(26)
              NodeShape.PILL -> RoundedCornerShape(10.dp)
            }
            val modeTag = when (node.type) {
              ControlType.HOLD -> "HOLD"
              ControlType.SINGLE_TAP -> "TAP"
              ControlType.LEFT_CLICK, ControlType.RIGHT_CLICK ->
                if (node.mouseActionMode == com.example.data.model.MouseActionMode.HOLD ||
                  node.mouseActionMode == com.example.data.model.MouseActionMode.FIRE
                ) "HOLD" else "TAP"
              else -> null
            }

            Box(
              modifier = Modifier
                .offset { IntOffset(posX, posY) }
                .size(visualSizeDp)
                .alpha(node.opacity.coerceIn(0.45f, 1.0f))
                .clip(nodeShape)
                .background(
                  if (isSelected) accent.copy(alpha = 0.34f)
                  else if (node.shape == NodeShape.RING) Color(0x550B0E14)
                  else Color(0xBA0B0E14)
                )
                .border(
                  width = if (isSelected) 2.5.dp else 1.4.dp,
                  color = if (isSelected) Color.White else accent,
                  shape = nodeShape
                )
                .pointerInput(node.id, widthPx, heightPx) {
                  detectDragGestures(
                    onDragStart = {
                      val latest = currentNodes.firstOrNull { it.id == node.id } ?: node
                      dragPositions[node.id] = latest.xFraction to latest.yFraction
                      draggingNodeId = node.id
                      currentOnSelect(node.id)
                    },
                    onDragEnd = {
                      val finalPos = dragPositions.remove(node.id)
                      if (finalPos != null) {
                        currentOnMove(node.id, finalPos.first, finalPos.second)
                      }
                      draggingNodeId = null
                      currentOnCommit(node.id)
                    },
                    onDragCancel = {
                      val finalPos = dragPositions.remove(node.id)
                      if (finalPos != null) {
                        currentOnMove(node.id, finalPos.first, finalPos.second)
                      }
                      draggingNodeId = null
                      currentOnCommit(node.id)
                    },
                    onDrag = { change, dragAmount ->
                      change.consume()
                      val current = dragPositions[node.id]
                        ?: currentNodes.firstOrNull { it.id == node.id }?.let { it.xFraction to it.yFraction }
                        ?: (node.xFraction to node.yFraction)
                      val nextX = (current.first + dragAmount.x / widthPx).coerceIn(0.03f, 0.97f)
                      val nextY = (current.second + dragAmount.y / heightPx).coerceIn(0.03f, 0.97f)
                      dragPositions[node.id] = nextX to nextY
                      currentOnMove(node.id, nextX, nextY)
                    }
                  )
                }
                .clickable { currentOnSelect(node.id) }
                .testTag("editor_node_${node.id}"),
              contentAlignment = Alignment.Center
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = node.primaryBinding.label,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (node.type == ControlType.JOYSTICK) 9.sp else 8.sp
                  ),
                  color = if (isSelected) Color.White else accent,
                  textAlign = TextAlign.Center,
                  maxLines = 1
                )
                Text(
                  text = node.label.take(4),
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp),
                  color = Color.White.copy(alpha = 0.85f),
                  maxLines = 1
                )
                if (modeTag != null && node.sizeDp >= 44f) {
                  Text(
                    text = modeTag,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 5.5.sp,
                      fontWeight = FontWeight.Bold
                    ),
                    color = if (modeTag == "HOLD") TacticalAmber else HudCyan,
                    maxLines = 1
                  )
                }
              }
            }
          }
        }

        // Live Coordinate HUD badge during drag
        if (draggingNode != null && draggingCoords != null) {
          Surface(
            modifier = Modifier
              .align(Alignment.TopCenter)
              .padding(top = 6.dp),
            shape = RoundedCornerShape(6.dp),
            color = Color(0xE60B0E14),
            border = BorderStroke(1.dp, TacticalAmber)
          ) {
            Text(
              text = "${draggingNode.label}  X:${(draggingCoords.first * 100).toInt()}%  Y:${(draggingCoords.second * 100).toInt()}%",
              style = MaterialTheme.typography.labelSmall,
              color = TacticalAmber,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }
        }
      }
    }

    // Add Control Tool Palette (all 9 required mapping tools)
    SectionHeader(
      title = "Add Control Element",
      subtitle = "Tap any tool to place on the Free Fire layout"
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      val toolList = listOf(
        ControlType.SINGLE_TAP to Icons.Default.TouchApp,
        ControlType.HOLD to Icons.Default.PanToolAlt,
        ControlType.JOYSTICK to Icons.Default.Gamepad,
        ControlType.MOUSE_LOOK to Icons.Default.OpenWith,
        ControlType.LEFT_CLICK to Icons.Default.Mouse,
        ControlType.RIGHT_CLICK to Icons.Default.FilterCenterFocus,
        ControlType.SCROLL_WHEEL to Icons.Default.AutoFixHigh,
        ControlType.MULTI_KEY to Icons.Default.Keyboard,
        ControlType.CUSTOM_ACTION to Icons.Default.Swipe
      )
      toolList.forEach { (type, icon) ->
        Surface(
          onClick = { onAddNode(type) },
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.testTag("add_tool_${type.name.lowercase()}")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = if (type == ControlType.MOUSE_LOOK || type == ControlType.RIGHT_CLICK || type == ControlType.JOYSTICK) {
                MaterialTheme.colorScheme.secondary
              } else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = type.shortLabel,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground
            )
          }
        }
      }
    }

    // Inspector Panel for selected node, or prompt tip when unselected
    val selected = state.selectedNode
    if (selected != null) {
      NodeInspectorPanel(
        node = selected,
        isCapturing = state.isCapturingBinding,
        onStartCapture = onStartCapture,
        onCancelCapture = onCancelCapture,
        onUpdate = onUpdateNode,
        onBind = onBindNode,
        onDuplicate = { onDuplicateNode(selected) },
        onDelete = { onDeleteNode(selected.id) },
        onClose = { onSelectNode(null) }
      )
    } else {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            Icons.Default.AddCircleOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp)
          )
          Spacer(Modifier.width(10.dp))
          Text(
            text = "Tap any control point above to reassign its keyboard key or mouse button, resize it, adjust opacity, switch LMB/RMB action mode, duplicate, or delete.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    Spacer(Modifier.height(14.dp))
  }
}
