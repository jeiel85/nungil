package com.jeiel85.nungil.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.nungil.R
import com.jeiel85.nungil.shop.Ads
import kotlin.math.sin

private val WOOD = Color(0xFF85583A)
private val POST = Color(0xFF6B4429)
private val PAINT = Color(0xFFC23B33)
private val DEEP = Color(0xFF1F3C74)

/**
 * The title: a hill of snow at dusk, the game's name in letters with snow on them, and a signpost whose boards are the menu, pointing one way and the other. The red board is the way on: to lane [lane],
 * or, if that is 0 and nothing was played yet, to the first one. [start] goes there, [map] to the map of lanes, [show] opens a page ("how", "settings", "credits"). The band of ads, if there are ads, lies at the foot.
 * Snow falls over it all; [frozen] draws it standing still, for a picture.
 */
@Composable
fun Title(lane: Int, ads: Ads, frozen: Boolean = false, start: () -> Unit, map: () -> Unit, show: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        // (Upright, the cabin is at the top and the snowman at the foot. On its side there is room for a strip of it only: the hill with the sled and the logs.)
        Image(ImageBitmap.imageResource(R.drawable.title), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = if (wide) BiasAlignment(0f, -.86f) else BiasAlignment(.55f, 0f))
        Snowfall(frozen)
        // The band of ads has the foot of the screen to itself: the name and the signpost are laid out in what is left over it.
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val high = if (wide) minOf(maxHeight * .42f, 130.dp) else minOf(maxHeight * .17f, maxWidth * .34f, 150.dp)
                // Five boards, as high as there is room for; never lower than a finger needs, if that can be had.
                val board = ((if (wide) maxHeight - 16.dp else maxHeight * .62f) / 6.1f).coerceIn(40.dp, 58.dp)
                if (wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Name(high) }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Signpost(lane, board, start, map, show) }
                } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.weight(1f)); Name(high); Spacer(Modifier.weight(.12f)); Signpost(lane, board, start, map, show); Spacer(Modifier.weight(.38f))
                }
            }
            ads.Banner(Modifier)
        }
    }
}

/** The game's name in thick blue letters with a white edge, and snow lying on the upper part of them. */
@Composable
internal fun Name(high: Dp) {
    val measurer = rememberTextMeasurer(); val size = with(LocalDensity.current) { (high * .84f).toSp() }
    val words = remember(size) { measurer.measure("눈길", TextStyle(fontSize = size, fontWeight = FontWeight.Black)) }
    Canvas(Modifier.size(with(LocalDensity.current) { words.size.width.toDp() + 24.dp }, high * 1.16f).clearAndSetSemantics { contentDescription = "눈길"; heading() }) {
        val at = Offset((this.size.width - words.size.width) / 2, (this.size.height - words.size.height) / 2); val e = high.toPx()
        drawText(words, DEEP.copy(alpha = .35f), at + Offset(0f, e * .06f), drawStyle = Stroke(e * .13f, join = StrokeJoin.Round))
        drawText(words, Color.White, at, drawStyle = Stroke(e * .13f, join = StrokeJoin.Round))
        drawText(words, Brush.verticalGradient(listOf(Color(0xFF4B86DE), DEEP), at.y, at.y + words.size.height), at, drawStyle = Fill)
        // (The style has to be said each time: measured words keep the last one they were drawn with.) The snow: the same letters in white, seen only above a line that hangs in drips.
        val line = at.y + words.size.height * .36f; val step = this.size.width / 9
        val over = Path().apply { moveTo(0f, 0f); lineTo(this@Canvas.size.width, 0f); lineTo(this@Canvas.size.width, line); for (n in 8 downTo 0) { val low = line + e * (if (n % 2 == 0) .1f else .03f) + e * .03f * (n % 3); quadraticTo(step * (n + .5f), low + e * .08f, step * n, line) }; close() }
        clipPath(over) { drawText(words, Color(0xFFF4F9FF), at, drawStyle = Fill) }
    }
}

/** The signpost: a post with snow on it, and on it the boards of the menu, the red one first. */
@Composable
private fun Signpost(lane: Int, board: Dp, start: () -> Unit, map: () -> Unit, show: (String) -> Unit) = Column(
    Modifier.width(272.dp).drawBehind {
        val w = 15.dp.toPx(); val x = size.width / 2 - w / 2
        drawRoundRect(lerp(POST, Color.Black, .25f), Offset(x + w * .16f, 0f), Size(w, size.height), CornerRadius(w * .3f)); drawRoundRect(POST, Offset(x, 0f), Size(w, size.height), CornerRadius(w * .3f))
        drawOval(Color.White, Offset(x - w * 1.5f, size.height - w * .55f), Size(w * 4f, w * 1.1f)); drawRoundRect(Color.White, Offset(x - w * .2f, -w * .3f), Size(w * 1.4f, w * .7f), CornerRadius(w * .35f))
    }.padding(top = 12.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(board * .13f), horizontalAlignment = Alignment.CenterHorizontally,
) {
    Board(if (lane == 0) "게임 시작" else "이어 가기", if (lane == 0) null else "${lane}번째", board * 1.12f, 268.dp, true, true, 1, start)
    Board("눈길 지도", null, board, 226.dp, false, false, 2, map)
    Board("놀이 방법", null, board, 226.dp, true, false, 3) { show("how") }
    Board("설정", null, board, 226.dp, false, false, 4) { show("settings") }
    Board("만든 이들", null, board, 226.dp, true, false, 5) { show("credits") }
}

/** One board of the signpost, pointing right or left, with snow on its upper edge; the one that leads on is painted red. It goes down a little under the finger. */
@Composable
private fun Board(text: String, note: String?, high: Dp, long: Dp, right: Boolean, red: Boolean, seed: Int, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }; val pressed by touch.collectIsPressedAsState()
    Row(
        Modifier.offset(x = if (red) 0.dp else if (right) 14.dp else (-14).dp).width(long).heightIn(min = high).graphicsLayer { translationY = if (pressed) 2.dp.toPx() else 0f; rotationZ = if (red) 0f else if (right) -.8f else .8f }
            .clickable(touch, null, role = Role.Button, onClick = onClick).semantics { contentDescription = if (note != null) "$text. $note" else text }.drawBehind { sign(right, if (red) PAINT else WOOD, seed) }
            .padding(start = if (right) 16.dp else 28.dp, end = if (right) 28.dp else 16.dp, top = 5.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Text(text, Modifier.clearAndSetSemantics { }, fontSize = if (red) 22.sp else 18.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1, softWrap = false)
        if (note != null) Text(note, Modifier.padding(start = 9.dp).clearAndSetSemantics { }, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFE3C9), maxLines = 1, softWrap = false)
    }
}

private fun DrawScope.sign(right: Boolean, wood: Color, seed: Int) {
    val h = size.height; val w = size.width; val tip = h * .42f; fun x(v: Float) = if (right) v else w - v
    val top = h * .08f; val low = h * .95f
    fun shape(dy: Float) = Path().apply { moveTo(x(h * .1f), top + dy); lineTo(x(w - tip), top + dy); lineTo(x(w), (top + low) / 2 + dy); lineTo(x(w - tip), low + dy); lineTo(x(h * .1f), low + dy); lineTo(x(0f), low - h * .1f + dy); lineTo(x(0f), top + h * .1f + dy); close() }
    drawPath(shape(h * .06f), Color(0x55101A33)); drawPath(shape(0f), wood)
    val grain = lerp(wood, Color.Black, .16f)
    for (k in 0..2) { val y = top + (low - top) * (.3f + .24f * k); drawLine(grain, Offset(x(h * .25f + (seed * 13 + k * 29) % 17), y), Offset(x(w - tip * 1.3f - (seed * 7 + k * 31) % 41), y), h * .025f, StrokeCap.Round) }
    for (y in listOf(top + h * .17f, low - h * .15f)) drawCircle(lerp(wood, Color.Black, .45f), h * .035f, Offset(w / 2, y))
    // The snow on it: a row of soft heaps along the upper edge.
    val n = 9; val step = (w - tip - h * .1f) / n
    for (k in 0..n) drawCircle(Color.White, h * (.1f + .035f * ((seed + k * 5) % 3)), Offset(x(h * .1f + step * k), top + h * .01f))
    drawLine(Color.White, Offset(x(h * .1f), top), Offset(x(w - tip), top), h * .13f, StrokeCap.Round)
}

/** Snow falling over the title, slowly. (Its places are worked out from the time alone, so there is nothing to keep.) */
@Composable
private fun Snowfall(frozen: Boolean) {
    var time by remember { mutableFloatStateOf(3f) }
    if (!frozen) LaunchedEffect(Unit) { val from = withFrameNanos { it }; while (true) withFrameNanos { time = 3f + (it - from) / 1e9f } }
    Canvas(Modifier.fillMaxSize()) {
        for (k in 0 until 34) {
            val far = .4f + .6f * ((k * 37) % 11) / 10f; val fall = (time * (.018f + .03f * far) + (k * 0.618f)) % 1.06f
            drawCircle(Color.White.copy(alpha = .35f + .5f * far), (1.1f + 1.9f * far) * density, Offset(size.width * ((k * .377f) % 1f) + sin(time * .7f + k) * 9 * density * far, size.height * (fall - .03f)))
        }
    }
}
