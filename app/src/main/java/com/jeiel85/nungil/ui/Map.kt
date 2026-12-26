package com.jeiel85.nungil.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.nungil.core.Lane
import kotlin.math.cos
import kotlin.math.sin

/** The light the pages and the map lie in: the morning's. */
val PAGE get() = HOURS[0]
private const val ACROSS = 4

/**
 * The map: the lanes along one long track that winds down the page, four to a row, to and fro. A lane that was passed has its snowflakes under it; the sled stands at [now], where the player is;
 * the lanes after [reached] are still under snow. A lane is touched to open its card, and gone to from there. [chosen] is a card that is open, for a picture.
 */
@Composable
fun Trails(stops: List<Stop>, reached: Int, now: Int, chosen: Int = 0, go: (Int) -> Unit, back: () -> Unit) {
    var card by remember { mutableIntStateOf(chosen) }
    val rows = (stops.size + ACROSS - 1) / ACROSS; val list = rememberLazyListState(((now - 1) / ACROSS - 2).coerceAtLeast(0))
    val done = stops.count { it.passed }; val flakes = stops.sumOf { it.flakes }
    Box(Modifier.fillMaxSize().background(PAGE.snow)) {
        Column(Modifier.fillMaxSize().then(if (card != 0) Modifier.clearAndSetSemantics { } else Modifier).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back, Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "돌아가기", tint = PAGE.ink) }
                Text("눈길 지도", Modifier.weight(1f).padding(start = 4.dp).semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PAGE.ink)
                Row(Modifier.clearAndSetSemantics { contentDescription = "${done}곳 지남, 눈송이 ${flakes}개" }, verticalAlignment = Alignment.CenterVertically) {
                    Text("${done}곳", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PAGE.ink); Canvas(Modifier.padding(start = 12.dp, end = 4.dp).size(17.dp)) { flake(center, size.minDimension / 2, BLUE) }
                    Text("$flakes", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PAGE.ink)
                }
            }
            LazyColumn(Modifier.widthIn(max = 520.dp).fillMaxWidth().weight(1f), list, contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()) {
                items(rows) { r -> Bend(r, rows, stops.drop(r * ACROSS).take(ACROSS), reached, now) { card = it } }
            }
        }
        if (card != 0) Card(stops[card - 1], { card = 0 }) { go(card) }
    }
}
private val BLUE = Color(0xFF3F7CC9)

/** One row of the map, with its piece of the track: rows run right and left by turns, and the track bends down at their ends. */
@Composable
private fun Bend(row: Int, rows: Int, stops: List<Stop>, reached: Int, now: Int, open: (Int) -> Unit) {
    val right = row % 2 == 0
    Box(Modifier.fillMaxWidth().height(104.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val y = 42.dp.toPx(); val d = 4.5.dp.toPx(); val a = size.width / (ACROSS * 2); val b = size.width - a; val under = lerp(PAGE.snow, PAGE.ink, .1f); val line = lerp(PAGE.snow, PAGE.ink, .24f)
            // Two runners' tracks in a trodden band; into the row from the bend above, and out of it into the bend below.
            fun way(off: Float) = Path().apply {
                val from = if (right) a else b; val to = if (right) b else a; val s = if (right) 1f else -1f; val bow = a * .82f
                if (row > 0) { moveTo(from - s * (bow + off), -size.height + y + (size.height) / 2); cubicTo(from - s * (bow + off), y * .3f, from - s * (bow * .7f + off), y + off, from, y + off) } else moveTo(from, y + off)
                lineTo(to, y + off)
                if (row < rows - 1) cubicTo(to + s * (bow * .7f - off), y + off, to + s * (bow - off), y + size.height * .22f, to + s * (bow - off), y + size.height / 2)
            }
            drawPath(way(0f), under, style = Stroke(22.dp.toPx(), cap = StrokeCap.Butt)); for (o in listOf(-d, d)) drawPath(way(o), line, style = Stroke(1.8.dp.toPx()))
        }
        Row(Modifier.fillMaxSize()) { for (k in 0 until ACROSS) { val s = stops.getOrNull(if (right) k else ACROSS - 1 - k); Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) { if (s != null) Mark(s, s.lane <= reached, s.lane == now, open) } } }
    }
}

/** A lane on the map: its number on a disc of the light it lies in, its snowflakes under it, or the sled where the player is. */
@Composable
private fun Mark(s: Stop, on: Boolean, here: Boolean, open: (Int) -> Unit) {
    val hour = HOURS[(s.lane - 1) % HOURS.size]
    val says = "${s.lane}번째 눈길" + when { here -> ", 지금 여기"; s.passed && s.flakes > 0 -> ", 눈송이 ${s.flakes}개"; s.passed -> ", 지나감"; !on -> ", 아직 못 가요"; else -> "" }
    Column(Modifier.padding(top = 14.dp).clip(RoundedCornerShape(18.dp)).then(if (on) Modifier.clickable(role = Role.Button) { open(s.lane) } else Modifier.semantics { disabled() }).semantics(mergeDescendants = true) { contentDescription = says }.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2 - 2.dp.toPx()
                drawCircle(Color(0x22101A33), r, center + Offset(0f, 2.dp.toPx())); drawCircle(if (on) hour.ground else lerp(PAGE.snow, PAGE.ink, .06f), r); drawCircle(if (here) Color(0xFFC23B33) else if (on) hour.ink.copy(alpha = .55f) else PAGE.ink.copy(alpha = .16f), r, style = Stroke((if (here) 3.5f else 1.5f).dp.toPx()))
            }
            Text("${s.lane}", Modifier.clearAndSetSemantics { }, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (on) hour.ink else PAGE.ink.copy(alpha = .4f), maxLines = 1, softWrap = false)
        }
        if (here) Canvas(Modifier.size(38.dp, 20.dp)) { sled(Rect(0f, 0f, size.width, size.height)) } else if (s.passed) Flakes(s.flakes, PAGE.ink, 16.dp)
    }
}

/** The card of a lane: how it lies, how short its way out is, the player's best, and the way to it. */
@Composable
private fun Card(s: Stop, close: () -> Unit, go: () -> Unit) {
    val lane = remember(s.lane) { Lane(s.lane) }; val hour = lane.hour; val picture = remember(s.lane) { portrait(lane) }
    androidx.activity.compose.BackHandler(onBack = close)
    Sheet(hour, close) {
        Text("${s.lane}번째 · ${hour.name}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = hour.ink)
        Row(Modifier.padding(top = 14.dp).height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Image(picture, null, Modifier.size(132.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Fit)
            Column(Modifier.padding(start = 18.dp)) {
                if (s.passed) Flakes(s.flakes, hour.ink, 26.dp)
                Text("가장 짧은 길 ${lane.par}번", Modifier.padding(top = 8.dp), fontSize = 16.sp, color = hour.ink)
                Text(if (s.best > 0) "내 기록 ${s.best}번" else if (s.passed) "지나갔지만 기록은 없어요" else "아직 안 가 봤어요", Modifier.padding(top = 4.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = hour.ink)
            }
        }
        Button(go, Modifier.padding(top = 18.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(hour.ink, hour.ground)) { Text(if (s.passed) "다시 가기" else "가기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        Choice("닫기", hour.ink, close)
    }
}

/** Three snowflakes in a row, [count] of them whole and the rest faint. */
@Composable
fun Flakes(count: Int, ink: Color, side: Dp) = Row(Modifier.clearAndSetSemantics { contentDescription = "눈송이 ${count}개" }, horizontalArrangement = Arrangement.spacedBy(side * .16f)) {
    for (k in 1..3) Canvas(Modifier.size(side)) { flake(center, size.minDimension / 2, if (k <= count) lerp(BLUE, ink, .15f) else ink.copy(alpha = .2f)) }
}
/** A snowflake: six arms, each with two little branches. */
fun DrawScope.flake(at: Offset, r: Float, color: Color) {
    for (k in 0 until 6) {
        val a = Math.PI.toFloat() / 3 * k - Math.PI.toFloat() / 2; fun p(d: Float, turn: Float = 0f, from: Offset = at) = from + Offset(cos(a + turn) * d * r, sin(a + turn) * d * r)
        drawLine(color, at, p(.94f), r * .17f, StrokeCap.Round)
        for (t in listOf(-.95f, .95f)) drawLine(color, p(.5f), p(.36f, t, p(.5f)), r * .14f, StrokeCap.Round)
    }
}
