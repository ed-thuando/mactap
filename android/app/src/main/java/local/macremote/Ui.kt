package local.macremote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

val Burgundy = Color(0xFF93263D)
val Cream = Color(0xFFF4EFE9)
val Soft = Color(0xFFF2EDE7)
val Ink = Color(0xFF1F1A1A)
val Muted = Color(0xFF6B6460)
val Pine = Color(0xFF2E5E3A)
val Flake = Color(0xFFE9C3C7)

@Composable
fun CircleBtn(icon: ImageVector, size: Dp, bg: Color, tint: Color, desc: String, onClick: () -> Unit) =
    Box(Modifier.size(size).clip(CircleShape).background(bg).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(size * 0.42f))
    }

@Composable
fun StatusDot(ok: Boolean) = Box(Modifier.size(8.dp).clip(CircleShape).background(if (ok) Pine else Color(0xFFC0392B)))

@Composable
private fun WhiteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(18.dp), content = content)

@Composable
fun MacTapScreen(r: Remote, bubbleOn: Boolean, onBubble: () -> Unit) {
    var settings by remember { mutableStateOf(!r.configured) }
    var drag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(r.host, r.token) { while (true) { r.call(); delay(3000) } }

    Column(Modifier.fillMaxSize().background(Cream).systemBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().clickable { settings = true }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AcUnit, null, tint = Burgundy, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("MacTap", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text("${r.host.substringBefore('.').substringBefore(':').ifBlank { "Chưa ghép đôi" }} · Giáng Sinh", fontSize = 12.sp, color = Muted)
            }
            Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                StatusDot(r.connected); Spacer(Modifier.width(6.dp))
                Text(if (r.connected) "Đã kết nối" else "Mất kết nối", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Ink)
            }
        }

        WhiteCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Soft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Park, null, tint = Pine, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Bubble điều khiển nổi", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("Hiện nút tròn khi dùng app khác", fontSize = 13.sp, color = Muted)
                }
                Switch(bubbleOn, { onBubble() }, colors = SwitchDefaults.colors(
                    checkedTrackColor = Burgundy, checkedThumbColor = Color.White, uncheckedTrackColor = Soft))
            }
        }
        r.error?.let { Text(it, color = Burgundy, fontSize = 12.sp) }

        SnowField(Modifier.weight(1f).fillMaxWidth())

        WhiteCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Đang phát", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                Text("Âm thanh hệ thống Mac", fontSize = 13.sp, color = Muted)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircleBtn(Icons.Rounded.SkipPrevious, 56.dp, Soft, Ink, "Bài trước") { r.call("/prev") }
                    CircleBtn(if (r.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 80.dp, Burgundy, Color.White, "Phát/Dừng") { r.playPause() }
                    CircleBtn(Icons.Rounded.SkipNext, 56.dp, Soft, Ink, "Bài sau") { r.call("/next") }
                }
            }
        }

        WhiteCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Âm lượng", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Ink, modifier = Modifier.weight(1f))
                // tap the number to toggle mute
                Text(if (r.muted) "Tắt tiếng" else r.volume?.let { "$it%" } ?: "—", fontSize = 28.sp,
                    fontWeight = FontWeight.Bold, color = Burgundy, modifier = Modifier.clickable { r.call("/mute") })
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Soft).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                CircleBtn(Icons.AutoMirrored.Rounded.VolumeDown, 44.dp, Color.White, Ink, "Giảm") { r.call("/volume/down") }
                Slider(value = drag ?: (r.volume ?: 0).toFloat(), onValueChange = { drag = it },
                    onValueChangeFinished = { drag?.let { r.call("/volume/set?v=${it.toInt()}") }; drag = null },
                    valueRange = 0f..100f, modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(thumbColor = Burgundy, activeTrackColor = Burgundy, inactiveTrackColor = Color(0xFFE5DED7)))
                CircleBtn(Icons.AutoMirrored.Rounded.VolumeUp, 44.dp, Color.White, Ink, "Tăng") { r.call("/volume/up") }
            }
        }
    }
    if (settings) SettingsDialog(r) { settings = false }
}

@Composable
private fun SettingsDialog(r: Remote, onDone: () -> Unit) {
    var host by remember { mutableStateOf(r.host) }
    var token by remember { mutableStateOf(r.token) }
    AlertDialog(onDismissRequest = onDone, containerColor = Color.White,
        title = { Text("Kết nối Mac") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Nhanh nhất: chạy server/pair.sh trên Mac.", fontSize = 13.sp, color = Muted)
                OutlinedTextField(host, { host = it }, label = { Text("Địa chỉ (my-mac:8799)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                OutlinedTextField(token, { token = it }, label = { Text("Token") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation())
            }
        },
        confirmButton = { TextButton({ r.save(host, token); onDone() }) { Text("Lưu", color = Burgundy) } },
        dismissButton = { TextButton(onDone) { Text("Đóng", color = Muted) } })
}

/** Decorative snow: dots, six-spoke flakes and a soft hill, fixed seed so it doesn't jump. */
@Composable
private fun SnowField(modifier: Modifier) = Canvas(modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFFF9F6F2))) {
    val rnd = Random(7)
    val hill = Path().apply {
        moveTo(0f, size.height * 0.8f)
        cubicTo(size.width * 0.3f, size.height * 0.62f, size.width * 0.6f, size.height * 0.95f, size.width, size.height * 0.72f)
        lineTo(size.width, size.height); lineTo(0f, size.height); close()
    }
    drawPath(hill, Cream)
    repeat(18) {
        drawCircle(Color.White, radius = 1.5f + rnd.nextFloat() * 3.dp.toPx(),
            center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height * 0.8f))
    }
    repeat(7) {
        val c = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height * 0.75f)
        val len = 7.dp.toPx()
        for (k in 0 until 3) {
            val a = k * PI / 3
            val d = Offset((cos(a) * len).toFloat(), (sin(a) * len).toFloat())
            drawLine(Flake, c - d, c + d, strokeWidth = 1.5.dp.toPx())
        }
    }
}

/** Overlay bubble: tap to open the mini panel, drag to move, long-press to turn the bubble off. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BubbleOverlay(r: Remote, left: Boolean, onDragStart: () -> Unit, onDrag: (Float, Float) -> Unit, onDragEnd: () -> Unit, onQuit: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(open) { while (open) { r.call(); delay(3000) } }

    Column(Modifier.padding(10.dp), horizontalAlignment = if (left) Alignment.Start else Alignment.End) {
        if (open) {
            Column(Modifier.width(220.dp).shadow(10.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                .background(Color.White).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(r.connected); Spacer(Modifier.width(6.dp))
                    Text("MacBook", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Ink, modifier = Modifier.weight(1f))
                    CircleBtn(Icons.Rounded.Close, 26.dp, Soft, Muted, "Thu gọn") { open = false }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircleBtn(Icons.Rounded.SkipPrevious, 44.dp, Soft, Ink, "Bài trước") { r.call("/prev") }
                    CircleBtn(if (r.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 48.dp, Burgundy, Color.White, "Phát/Dừng") { r.playPause() }
                    CircleBtn(Icons.Rounded.SkipNext, 44.dp, Soft, Ink, "Bài sau") { r.call("/next") }
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Soft).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircleBtn(Icons.AutoMirrored.Rounded.VolumeDown, 34.dp, Color.White, Ink, "Giảm") { r.call("/volume/down") }
                    VolumeBar(r, Modifier.weight(1f))
                    CircleBtn(Icons.AutoMirrored.Rounded.VolumeUp, 34.dp, Color.White, Ink, "Tăng") { r.call("/volume/up") }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Box(Modifier.size(56.dp).shadow(8.dp, CircleShape).clip(CircleShape).background(Burgundy)
            .pointerInput(Unit) {
                detectDragGestures(onDragStart = { open = false; onDragStart() }, onDragEnd = onDragEnd, onDragCancel = onDragEnd) { change, d ->
                    change.consume(); onDrag(d.x, d.y)
                }
            }
            .combinedClickable(onClick = { open = !open }, onLongClick = onQuit),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.AcUnit, "MacTap", tint = Color.White, modifier = Modifier.size(26.dp))
        }
    }
}

/** Drop target shown at the bottom centre while the bubble is dragged; dropping on it hides the bubble. */
@Composable
fun DismissTarget(hot: Boolean) =
    Box(Modifier.padding(12.dp).size(if (hot) 72.dp else 60.dp).shadow(8.dp, CircleShape).clip(CircleShape)
        .background(if (hot) Burgundy else Color(0xCC1F1A1A)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Close, "Ẩn bubble", tint = Color.White, modifier = Modifier.size(28.dp))
    }

/** Drag sideways to set the volume; the red bar follows the finger and thickens while dragging. */
@Composable
private fun VolumeBar(r: Remote, modifier: Modifier) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: (r.volume ?: 0).toFloat()
    val barHeight by animateDpAsState(if (drag != null) 6.dp else 3.dp, label = "bar")
    Column(modifier.height(34.dp).padding(horizontal = 10.dp).pointerInput(Unit) {
        fun pct(x: Float) = (x / size.width * 100f).coerceIn(0f, 100f)
        detectHorizontalDragGestures(
            onDragStart = { drag = pct(it.x) },
            onDragEnd = { drag?.let { v -> r.call("/volume/set?v=${v.toInt()}") }; drag = null },
            onDragCancel = { drag = null }
        ) { change, _ -> change.consume(); drag = pct(change.position.x) }
    }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (r.muted && drag == null) "Tắt tiếng" else "${shown.toInt()}%",
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (drag != null) Burgundy else Ink)
        Spacer(Modifier.height(3.dp))
        Box(Modifier.fillMaxWidth().height(barHeight).clip(RoundedCornerShape(50)).background(Color(0xFFE5DED7))) {
            Box(Modifier.fillMaxWidth(shown / 100f).fillMaxHeight().background(Burgundy))
        }
    }
}
