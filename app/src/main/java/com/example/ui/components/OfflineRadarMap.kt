package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.WorkshopItem
import com.example.security.CryptoManager
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.VerifiedEmerald
import kotlin.math.hypot

/**
 * Interactive offline-first vector radar map rendering user GPS location,
 * Uzbekistan remote highway corridors, radar distance rings, nearest workshop
 * route vector, and tappable workshop pins — works 100% without internet.
 */
@Composable
fun OfflineRadarMap(
    userLat: Double,
    userLng: Double,
    workshops: List<WorkshopItem>,
    selectedWorkshopId: String?,
    nearestWorkshopId: String?,
    isOnline: Boolean,
    onPinClick: (WorkshopItem) -> Unit,
    onRequestGps: () -> Unit,
    modifier: Modifier = Modifier
) {
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var lastPinOffsets by remember { mutableStateOf<Map<String, Offset>>(emptyMap()) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1B2A42), DeepSlate)
                )
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(workshops, zoomScale, userLat, userLng) {
                    detectTapGestures { tap ->
                        val hit = lastPinOffsets.entries.minByOrNull { (_, pos) ->
                            hypot(pos.x - tap.x, pos.y - tap.y)
                        }
                        if (hit != null && hypot(hit.value.x - tap.x, hit.value.y - tap.y) <= 58f) {
                            workshops.firstOrNull { it.id == hit.key }?.let(onPinClick)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.5f, h * 0.52f)

            // 1. Topographic subtle coordinate grid
            val gridStep = 44f * zoomScale.coerceIn(0.75f, 1.4f)
            val gridColor = Color(0xFF334155).copy(alpha = 0.35f)
            var gx = center.x % gridStep
            while (gx < w) {
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                gx += gridStep
            }
            var gy = center.y % gridStep
            while (gy < h) {
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                gy += gridStep
            }

            // 2. Stylized remote highway arteries (M-39, A-373, A-380)
            val highwayPath = Path().apply {
                moveTo(w * 0.04f, h * 0.78f)
                cubicTo(w * 0.30f, h * 0.65f, w * 0.48f, h * 0.48f, w * 0.96f, h * 0.24f)
            }
            drawPath(
                path = highwayPath,
                color = Color(0xFF475569).copy(alpha = 0.6f),
                style = Stroke(width = 7f, cap = StrokeCap.Round)
            )
            drawPath(
                path = highwayPath,
                color = Color(0xFFF59E0B).copy(alpha = 0.35f),
                style = Stroke(
                    width = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f))
                )
            )

            val secondaryRoad = Path().apply {
                moveTo(w * 0.14f, h * 0.20f)
                cubicTo(w * 0.42f, h * 0.38f, w * 0.62f, h * 0.58f, w * 0.88f, h * 0.86f)
            }
            drawPath(
                path = secondaryRoad,
                color = Color(0xFF334155).copy(alpha = 0.65f),
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )

            // 3. Concentric radar range rings around user location
            val maxR = minOf(w, h) * 0.43f
            listOf(0.32f, 0.64f, 0.96f).forEach { factor ->
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = 0.22f),
                    radius = maxR * factor,
                    center = center,
                    style = Stroke(
                        width = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                )
            }

            // 4. Compute projected screen coordinates for workshops relative to user GPS
            val maxDegSpan = (4.5 / zoomScale).coerceIn(0.6, 8.0)
            val computed = mutableMapOf<String, Offset>()
            workshops.forEachIndexed { idx, ws ->
                val dxNorm = ((ws.longitude - userLng) / maxDegSpan).toFloat().coerceIn(-0.85f, 0.85f)
                val dyNorm = (-(ws.latitude - userLat) / (maxDegSpan * 0.72)).toFloat().coerceIn(-0.78f, 0.78f)
                // Avoid exact overlap with center
                val rawX = center.x + dxNorm * (w * 0.44f)
                val rawY = center.y + dyNorm * (h * 0.42f)
                val pinPos = if (hypot(rawX - center.x, rawY - center.y) < 34f) {
                    val angle = (idx * 65.0) * Math.PI / 180.0
                    Offset(
                        (center.x + kotlin.math.cos(angle) * 52f).toFloat(),
                        (center.y + kotlin.math.sin(angle) * 52f).toFloat()
                    )
                } else {
                    Offset(rawX.coerceIn(36f, w - 36f), rawY.coerceIn(48f, h - 42f))
                }
                computed[ws.id] = pinPos
            }
            lastPinOffsets = computed

            // 5. Route line from user GPS to nearest (or selected) workshop
            val targetId = selectedWorkshopId ?: nearestWorkshopId
            val targetPos = targetId?.let { computed[it] }
            if (targetPos != null) {
                drawLine(
                    color = SignalOrange,
                    start = center,
                    end = targetPos,
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                )
            }

            // 6. Draw workshop markers
            workshops.forEach { ws ->
                val pos = computed[ws.id] ?: return@forEach
                val isSelected = ws.id == selectedWorkshopId
                val isNearest = ws.id == nearestWorkshopId
                val pinColor = when {
                    isSelected -> SignalOrange
                    isNearest -> VerifiedEmerald
                    ws.available24h -> Color(0xFFF59E0B)
                    else -> Color(0xFF94A3B8)
                }

                if (isSelected || isNearest) {
                    drawCircle(
                        color = pinColor.copy(alpha = 0.28f),
                        radius = if (isSelected) 28f else 22f,
                        center = pos
                    )
                }
                drawCircle(
                    color = Color.White,
                    radius = if (isSelected) 15f else 12f,
                    center = pos
                )
                drawCircle(
                    color = pinColor,
                    radius = if (isSelected) 11.5f else 9f,
                    center = pos
                )
            }

            // 7. Draw User Live GPS Pulse Beacon
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = 0.25f),
                radius = 24f,
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = 11f,
                center = center
            )
            drawCircle(
                color = Color(0xFF0284C7),
                radius = 7.5f,
                center = center
            )
        }

        // Top-left Offline Vector Map Badge + Coordinates
        Surface(
            color = DeepSlate.copy(alpha = 0.85f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                    text = if (isOnline) "XARITA · ONLAYN SINXRON" else "OFLAYN XARITA · KESH FAOL",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOnline) VerifiedEmerald else Color(0xFFFBBF24)
                )
                Text(
                    text = "%.4f°N, %.4f°E".format(userLat, userLng),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        // Bottom-left Legend
        Surface(
            color = DeepSlate.copy(alpha = 0.82f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(Color(0xFF0284C7), "Siz")
                LegendDot(VerifiedEmerald, "Eng yaqin")
                LegendDot(SignalOrange, "Tanlangan")
            }
        }

        // Right-side Map Controls (GPS + Zoom)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = { zoomScale = (zoomScale + 0.35f).coerceAtMost(2.8f) },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = DeepSlate.copy(alpha = 0.9f),
                    contentColor = Color.White
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Xaritani yaqinlashtirish")
            }
            FilledTonalIconButton(
                onClick = { zoomScale = (zoomScale - 0.35f).coerceAtLeast(0.55f) },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = DeepSlate.copy(alpha = 0.9f),
                    contentColor = Color.White
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Xaritani uzoqlashtirish")
            }
            FilledTonalIconButton(
                onClick = onRequestGps,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = SignalOrange,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_gps_button")
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = "GPS joylashuvni aniqlash")
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
    }
}

/**
 * Standards-compliant ISO/IEC 18004 QR Code rendered in Compose Canvas
 * with a 4-module white quiet zone so any phone camera scans it reliably.
 */
@Composable
fun QrCodeCanvas(
    payload: String,
    modifier: Modifier = Modifier
) {
    val matrix = remember(payload) { com.example.util.QrCodeEncoder.encode(payload) }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            val quietZone = 4
            val totalModules = matrix.size + quietZone * 2
            val side = minOf(size.width, size.height)
            val cell = side / totalModules
            val offsetX = (size.width - side) / 2f
            val offsetY = (size.height - side) / 2f

            drawRect(color = Color.White, topLeft = Offset.Zero, size = size)

            for (r in 0 until matrix.size) {
                for (c in 0 until matrix.size) {
                    if (matrix.modules[r][c]) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(
                                offsetX + (c + quietZone) * cell,
                                offsetY + (r + quietZone) * cell
                            ),
                            // Slight overlap avoids hairline anti-aliasing seams between adjacent dark modules
                            size = Size(cell + 0.4f, cell + 0.4f)
                        )
                    }
                }
            }
        }
    }
}
