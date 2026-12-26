package com.jeiel85.nungil.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.nungil.core.Sledding
import com.jeiel85.nungil.core.Lane
import com.jeiel85.nungil.core.Trail
import com.jeiel85.nungil.shop.Ads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

private class Fly(var at: Offset, val speed: Offset, var life: Float, val size: Float, val beat: Float)

/**
 * A lane being played. [save] writes the slides down as they are made, with whether help was used in it ([helped] at the start); [out] is told when the sled is out, and says whether an earlier best was beaten.
 * [next], [map] and [leave] go on to the next lane, to the map of lanes, and to the title; [again] begins this lane anew. While the game is not in front ([awake]) nothing moves.
 * [open] ("pause", "rules") and [frozen] are for drawing it as a picture: a sheet that is up, and everything where it comes to rest.
 */
@Composable
fun Play(sledding: Sledding, sound: Sounds, taste: Taste, helped: Boolean, save: (String, Boolean) -> Unit, out: (Int, Boolean) -> Boolean, ads: Ads, feel: (Shake) -> Unit,
         again: () -> Unit, next: () -> Unit, map: () -> Unit, leave: () -> Unit, awake: Boolean = true, open: String = "", frozen: Boolean = false, record: Boolean = false) {
    val lane = sledding.lane; val hour = lane.hour
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var finished by remember { mutableStateOf(sledding.done) }
    // Where every piece is shown: it glides to where it lies, and follows the finger while it is held.
    val shown = remember { FloatArray(lane.pieces.size) { sledding.at(it).toFloat() } }
    var held by remember { mutableIntStateOf(-1) }
    // How far out of the field the sled has gone once it is free, from 0 to 1.
    var gone by remember { mutableFloatStateOf(if (sledding.done) 1f else 0f) }
    // The help is worked out beside the game; while it is, another press waits.
    var thinking by remember { mutableStateOf(false) }
    var aided by remember { mutableStateOf(helped) }
    // Whether this way out beat an earlier one; and the sheet that is up.
    var beaten by remember { mutableStateOf(record) }
    var sheet by rememberSaveable { mutableStateOf(open) }
    val flies = remember { ArrayList<Fly>() }

    /** Slides [piece] to [to] when it can go there. */
    fun move(piece: Int, to: Int): Boolean {
        val from = sledding.at(piece)
        if (!sledding.slide(piece, to)) return false
        version++; save(sledding.log, aided); sound.tok(.12f + .04f * abs(to - from)); feel(Shake.Tick)
        return true
    }

    // Back stops the lane for a moment; from one that is done it goes to the title.
    BackHandler { when { sheet != "" -> sheet = ""; finished -> ads.between(leave); else -> sheet = "pause" } }
    val still = frozen || !awake || sheet != ""
    LaunchedEffect(still) { if (still) held = -1 }

    // (Under a sheet the lane is not there for a screen reader: only the sheet is read and touched.)
    BoxWithConstraints((if (sheet != "") Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()).safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h; val bar = 60 * px; val gap = 12 * px
        val area = if (wide) Rect(gap, bar, w * .58f, h - bar) else Rect(gap, bar, w - gap, h - bar - 4 * px)
        val field = remember(w, h) { Field(lane, area, 84 * px) }
        val c = field.cell

        LaunchedEffect(w, h, still) {
            if (still) return@LaunchedEffect
            held = -1
            var last = 0L
            while (true) withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.04f); last = t
                var gliding = false
                for (i in shown.indices) if (i != held) { val to = sledding.at(i).toFloat(); if (abs(shown[i] - to) > .004f) { shown[i] += (to - shown[i]) * minOf(1f, dt * 16f); gliding = true } else shown[i] = to }
                // Once the sled has come to the edge it glides out of the field, and the lane is done.
                if (sledding.done && !gliding && gone < 1f) { if (gone == 0f) sound.bowl(); gone = (gone + dt / .7f).coerceAtMost(1f); if (gone >= 1f && !finished) { beaten = out(sledding.count, aided); finished = true; ads.finished(); feel(Shake.Good) } }
                // The field is drawn anew only while something on it moves.
                if (gliding || held >= 0 || (sledding.done && !finished) || finished || flies.isNotEmpty()) time += dt
                flies.removeAll { f -> f.at += f.speed * dt; f.life -= dt * .14f; f.life <= 0 }
                if (finished && flies.size < 26 && Random.nextFloat() < dt * 5) flies += Fly(Offset(Random.nextFloat() * w, h * (.1f + Random.nextFloat() * .7f)), Offset((Random.nextFloat() - .5f) * 24 * px, (10 + Random.nextFloat() * 22) * px), 1f, (1.8f + Random.nextFloat() * 2.2f) * px, Random.nextFloat() * 6f)
            }
        }

        val saying = if (version >= 0 && finished) "${lane.number}번째 눈길에서 ${sledding.count}번 밀어 썰매가 나갔어요" else "${lane.number}번째 눈길, 가로세로 ${Lane.SIDE}칸"
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = saying }.pointerInput(w, h) {
            awaitEachGesture {
                val down = awaitFirstDown(); if (sledding.done) return@awaitEachGesture
                down.consume(); held = -1
                // The piece under the finger: the one whose cells hold the cell that was touched.
                val cell = field.cellAt(down.position)
                val piece = if (cell == null) -1 else lane.pieces.indices.firstOrNull { i -> val p = lane.pieces[i]; val a = sledding.at(i); (0 until p.long).any { (if (p.across) p.line * Lane.SIDE + a + it else (a + it) * Lane.SIDE + p.line) == cell } } ?: -1
                val reach = if (piece >= 0) sledding.reach(piece) else 0..0; val base = if (piece >= 0) sledding.at(piece).toFloat() else 0f
                var taken = false
                if (piece >= 0) held = piece
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    // A touch that the system takes away comes as a lift already used up: the piece goes back.
                    if (!change.pressed && change.isConsumed) taken = true
                    change.consume()
                    if (piece >= 0 && !taken && held == piece) { val d = change.position - down.position; shown[piece] = (base + (if (lane.pieces[piece].across) d.x else d.y) / c).coerceIn(reach.first.toFloat(), reach.last.toFloat()) }
                    if (!change.pressed) break
                }
                // Let go, the piece comes to rest on the nearest cell of where it was pushed to.
                if (piece >= 0 && held == piece) { held = -1; if (!taken) move(piece, shown[piece].roundToInt()) }
                version++
            }
        }) {
            time; version
            field(field, hour)
            for (i in lane.pieces.indices.reversed()) {
                val p = lane.pieces[i]
                if (i > 0) log(field.rect(p, shown[i]), p.across, i, hour)
                else if (gone < 1f) sled(field.rect(p, shown[i] + gone * gone * 3.2f), 1f - gone * gone)
            }
            // How far the piece in the hand can go, if that is wanted: a faint band along its line.
            if (held >= 0 && taste.guide) { val p = lane.pieces[held]; val to = sledding.reach(held); val a = field.rect(p, to.first.toFloat()); val b = field.rect(p, to.last.toFloat()); drawRoundRect(hour.ink.copy(alpha = .1f), Offset(a.left, a.top), Size(b.right - a.left, b.bottom - a.top), CornerRadius(c * .28f)) }
            if (held >= 0) drawRoundRect(hour.ink.copy(alpha = .12f), field.rect(lane.pieces[held], shown[held]).deflate(c * .05f).topLeft, field.rect(lane.pieces[held], shown[held]).deflate(c * .05f).size, CornerRadius(c * .28f))
            for (f in flies) { val a = (f.life * 3).coerceAtMost(1f); drawCircle(Color.White.copy(alpha = .85f * a), f.size * (.8f + .2f * sin(time * 3f + f.beat)), f.at + Offset(sin(time * 1.3f + f.beat) * 6 * px, 0f)) }
        }
        // The pieces as a screen reader meets them: what each is, where it lies, and which way it can be pushed.
        if (version >= 0 && !sledding.done) for (i in lane.pieces.indices) {
            val p = lane.pieces[i]; val a = sledding.at(i); val reach = sledding.reach(i); val r = field.rect(p, a.toFloat())
            val words = (if (i == 0) "썰매" else "통나무 $i") + ", ${(if (p.across) p.line else a) + 1}행 ${(if (p.across) a else p.line) + 1}열부터 ${if (p.across) "가로" else "세로"} ${p.long}칸"
            val pushes = buildList {
                if (a > reach.first) add(androidx.compose.ui.semantics.CustomAccessibilityAction(if (p.across) "왼쪽으로 한 칸 밀기" else "위로 한 칸 밀기") { move(i, a - 1) })
                if (a < reach.last) add(androidx.compose.ui.semantics.CustomAccessibilityAction(if (p.across) "오른쪽으로 한 칸 밀기" else "아래로 한 칸 밀기") { move(i, a + 1) })
            }
            Box(Modifier.align(androidx.compose.ui.AbsoluteAlignment.TopLeft).absoluteOffset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }.size((r.width / px).dp, (r.height / px).dp).semantics {
                contentDescription = words
                customActions = pushes
            })
        }
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text("${lane.number}번째 눈길", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = hour.ink, maxLines = 1, softWrap = false)
                Text(if (version >= 0) "${sledding.count}번 밀기 · ${hour.name.substringBefore(' ')}" else "", Modifier.weight(1f).padding(start = 10.dp), color = hour.ink, fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (!finished) Tool(Icons.Outlined.Pause, "잠깐 멈춤", hour.ink) { sheet = "pause" }
        }
        if (!finished) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (lane.number < 3) "통나무를 밀어 길을 열어요. 썰매가 오른쪽 끝에 닿으면 나가요" else "",
                Modifier.weight(1f).padding(start = 4.dp), color = hour.ink, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            // While a piece is in the hand the buttons wait: the field does not change under it.
            Tool(Icons.AutoMirrored.Outlined.Undo, "하나 되돌리기", hour.ink) { if (held < 0 && sledding.undo()) { version++; save(sledding.log, aided); sound.tok(.18f) } }
            Tool(Icons.Outlined.Lightbulb, "하나 밀어 주기", hour.ink) {
                if (held >= 0 || thinking || sledding.done) return@Tool
                // The shortest way out is looked for away from the screen's own work; the slide is made only if nothing has moved meanwhile.
                thinking = true; val lying = sledding.lying()
                scope.launch {
                    val slide = try { withContext(Dispatchers.Default) { sledding.hint(lying) } } finally { thinking = false }
                    if (slide != null && held < 0 && lying.contentEquals(sledding.lying())) { aided = true; move(slide.first, slide.second) }
                }
            }
        }
        AnimatedVisibility(finished, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).padding(top = if (wide) 60.dp else 0.dp).fillMaxWidth(if (wide) .42f else 1f), enter = slideInVertically { it / 2 } + fadeIn()) {
            Column(Modifier.clip(if (wide) RoundedCornerShape(28.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(hour.snow).verticalScroll(rememberScrollState()).padding(24.dp)) {
                Flakes(Trail.flakes(sledding.count, lane.par, aided), hour.ink, 34.dp)
                Text("${sledding.count}번 밀어\n썰매가 나갔어요", Modifier.padding(top = 10.dp), color = hour.ink, fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text((if (sledding.count <= lane.par) "가장 짧은 길이었어요." else "가장 짧게는 ${lane.par}번이에요.") + when { aided -> " 전구를 쓴 길은 기록에 남지 않아요."; beaten -> " 전보다 적게 밀었어요."; else -> "" },
                    Modifier.padding(top = 8.dp, bottom = 20.dp), color = hour.ink, fontSize = 16.sp, lineHeight = 23.sp)
                Button({ ads.between(next) }, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(hour.ink, hour.ground)) { Text("다음 눈길로", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                Row(Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    for ((name, go) in listOf("다시 하기" to { again() }, "눈길 지도" to { ads.between(map) }, "처음 화면으로" to { ads.between(leave) }))
                        TextButton(go, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 6.dp)) { Text(name, color = hour.ink, fontSize = 15.sp, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
    if (sheet != "") Sheet(hour, { sheet = "" }) {
        if (sheet == "pause") {
            Text("잠깐 멈춤", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            Button({ sheet = "" }, Modifier.padding(top = 14.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(hour.ink, hour.ground)) { Text("계속하기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            Choice("처음부터 다시", hour.ink) { again() }; Tracks(hour.ink)
            Choice("놀이 방법", hour.ink) { sheet = "rules" }; Tracks(hour.ink)
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(taste.sound, role = Role.Switch) { taste.sound(it) }, verticalAlignment = Alignment.CenterVertically) {
                Text("소리", Modifier.weight(1f), fontSize = 17.sp, color = hour.ink); Switch(taste.sound, null, colors = SwitchDefaults.colors(checkedTrackColor = hour.ink, checkedThumbColor = hour.ground))
            }
            Tracks(hour.ink); Choice("눈길 지도", hour.ink, map); Tracks(hour.ink); Choice("처음 화면으로", hour.ink, leave)
        } else {
            Text("놀이 방법", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            Text(RULES, Modifier.padding(top = 10.dp), fontSize = 16.sp, lineHeight = 25.sp, color = hour.ink)
            Choice("닫기", hour.ink) { sheet = "" }
        }
    }
}

private const val RULES = "통나무와 썰매를 잡고 끌면 놓인 방향으로만 미끄러져요. 길을 비켜 썰매를 오른쪽 끝까지 밀면 나가요.\n\n" +
    "같은 것을 이어서 밀면 한 번으로 세요. 제자리로 돌려놓으면 세지 않아요.\n\n전구를 누르면 가장 짧은 길의 다음 한 번을 대신 밀어 줘요. 전구를 쓴 길은 기록에 남지 않아요."

/** A sheet that comes up from the foot of the screen, of the lane's own snow; a touch over it closes it. */
@Composable
internal fun Sheet(hour: Hour, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0x80101826)).pointerInput(close) { detectTapGestures { close() } }, contentAlignment = Alignment.BottomCenter,
) {
    Column(
        Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(hour.ground).pointerInput(Unit) { detectTapGestures { } }
            .semantics { paneTitle = "창" }.verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)).padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp),
        content = content,
    )
}
@Composable
internal fun Choice(text: String, ink: Color, onClick: () -> Unit) = Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.CenterStart) { Text(text, fontSize = 17.sp, color = ink) }
/** What parts two lines of a list here: the two tracks of a sled. */
@Composable
internal fun Tracks(ink: Color) = Canvas(Modifier.fillMaxWidth().height(5.dp)) { for (y in listOf(size.height * .2f, size.height * .8f)) drawLine(ink.copy(alpha = .16f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx()) }

@Composable
private fun Tool(icon: ImageVector, name: String, ink: Color, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = ink) }
