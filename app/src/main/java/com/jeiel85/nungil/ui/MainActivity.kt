package com.jeiel85.nungil.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.nungil.core.Sledding
import com.jeiel85.nungil.core.Lane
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

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val sp = getSharedPreferences("play", Context.MODE_PRIVATE)
        setContent {
            var number by remember { mutableIntStateOf(sp.getInt("lane", 1)) }
            var album by rememberSaveable { mutableStateOf(false) }
            var on by remember { mutableStateOf(sp.getBoolean("sound", true)) }
            val sledding = remember(number) { Sledding(Lane(number), sp.getString("log", "").orEmpty()) }
            val hour = if (album) HOURS[0] else sledding.lane.hour
            sound.on = on
            LaunchedEffect(hour) { (if (hour.ground.luminance() < .4f) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) } }
            MaterialTheme(lightColorScheme(primary = hour.ink, surface = hour.ground, onSurface = hour.ink)) {
                Box(Modifier.fillMaxSize().background(hour.ground)) {
                    if (album) Album(if (sledding.done) number else number - 1, hour) { album = false }
                    else key(number) {
                        Play(sledding, sound, on, { on = !on; sp.edit { putBoolean("sound", on) } }, { sp.edit { putString("log", it) } }, { album = true }) {
                            sp.edit { putInt("lane", number + 1); putString("log", "") }; number++
                        }
                    }
                }
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private val WORDS = listOf("길은 하나씩 비키면 열려요.", "막힌 것 같아도 물러서면 보여요.", "천천히 밀어도 썰매는 기다려요.", "눈 위에 난 자국도 곱네요.", "오늘의 길도 잘 열었어요.")

private class Fly(var at: Offset, val speed: Offset, var life: Float, val size: Float, val beat: Float)

@Composable
private fun Play(sledding: Sledding, sound: Sound, soundOn: Boolean, setSound: () -> Unit, save: (String) -> Unit, album: () -> Unit, next: () -> Unit) {
    val lane = sledding.lane; val hour = lane.hour
    val haptic = LocalHapticFeedback.current; val scope = rememberCoroutineScope()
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
    val flies = remember { ArrayList<Fly>() }

    /** Slides [piece] to [to] when it can go there. */
    fun move(piece: Int, to: Int): Boolean {
        val from = sledding.at(piece)
        if (!sledding.slide(piece, to)) return false
        version++; save(sledding.log); sound.tok(.12f + .04f * abs(to - from)); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        return true
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h; val bar = 60 * px; val gap = 12 * px
        val area = if (wide) Rect(gap, bar, w * .58f, h - bar) else Rect(gap, bar, w - gap, h - bar - 4 * px)
        val field = remember(w, h) { Field(lane, area, 84 * px) }
        val c = field.cell

        LaunchedEffect(w, h) {
            held = -1
            var last = 0L
            while (true) withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.04f); last = t
                var gliding = false
                for (i in shown.indices) if (i != held) { val to = sledding.at(i).toFloat(); if (abs(shown[i] - to) > .004f) { shown[i] += (to - shown[i]) * minOf(1f, dt * 16f); gliding = true } else shown[i] = to }
                // Once the sled has come to the edge it glides out of the field, and the lane is done.
                if (sledding.done && !gliding && gone < 1f) { if (gone == 0f) sound.bowl(); gone = (gone + dt / .7f).coerceAtMost(1f); if (gone >= 1f && !finished) { finished = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress) } }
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
            Tool(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", hour.ink, setSound)
            Tool(Icons.Outlined.GridView, "지나온 눈길 보기", hour.ink, album)
        }
        if (!finished) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (lane.number < 3) "통나무를 밀어 길을 열어요. 썰매가 오른쪽 끝에 닿으면 나가요" else "",
                Modifier.weight(1f).padding(start = 4.dp), color = hour.ink, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            // While a piece is in the hand the buttons wait: the field does not change under it.
            Tool(Icons.AutoMirrored.Outlined.Undo, "하나 되돌리기", hour.ink) { if (held < 0 && sledding.undo()) { version++; save(sledding.log); sound.tok(.18f) } }
            Tool(Icons.Outlined.Lightbulb, "하나 밀어 주기", hour.ink) {
                if (held >= 0 || thinking || sledding.done) return@Tool
                // The shortest way out is looked for away from the screen's own work; the slide is made only if nothing has moved meanwhile.
                thinking = true; val lying = sledding.lying()
                scope.launch {
                    val slide = try { withContext(Dispatchers.Default) { sledding.hint(lying) } } finally { thinking = false }
                    if (slide != null && held < 0 && lying.contentEquals(sledding.lying())) move(slide.first, slide.second)
                }
            }
        }
        AnimatedVisibility(finished, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).padding(top = if (wide) 60.dp else 0.dp).fillMaxWidth(if (wide) .42f else 1f), enter = slideInVertically { it / 2 } + fadeIn()) {
            Column(Modifier.verticalScroll(rememberScrollState()).background(hour.ground.copy(alpha = .9f)).padding(24.dp)) {
                Text("${sledding.count}번 밀어\n썰매가 나갔어요", color = hour.ink, fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text(if (sledding.count <= lane.par) "가장 짧은 길이었어요. " + WORDS[lane.number % WORDS.size] else "가장 짧게는 ${lane.par}번이에요. " + WORDS[lane.number % WORDS.size], Modifier.padding(top = 8.dp, bottom = 20.dp), color = hour.ink, fontSize = 16.sp)
                Button(next, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(hour.ink, hour.ground)) { Text("다음 눈길로", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, name: String, ink: Color, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = ink) }

@Composable
private fun Album(done: Int, hour: Hour, back: () -> Unit) {
    BackHandler(onBack = back)
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = WindowInsets.safeDrawing.add(WindowInsets(16.dp, 0.dp, 16.dp, 24.dp)).asPaddingValues(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 8.dp)) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = hour.ink) }
                Text(if (done == 0) "아직 지나온 눈길이\n없어요" else "지나온 눈길\n${done}곳", fontSize = 28.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            }
        }
        items(done) { k ->
            val i = done - k
            // Drawn once and off the main thread, so that scrolling only moves pictures.
            val card by produceState<Pair<Lane, ImageBitmap>?>(null, i) { value = withContext(Dispatchers.Default) { Lane(i).let { it to portrait(it) } } }
            val light = card?.first?.hour ?: hour
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(if (card == null) hour.ink.copy(alpha = .08f) else lerpGround(light))) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "${i}번째 눈길" }) {
                    card?.let { drawImage(it.second, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
                }
                Text("${i}번째 · ${light.name}", Modifier.padding(start = 14.dp, bottom = 12.dp), color = if (card == null) hour.ink else light.ink, fontSize = 14.sp)
            }
        }
    }
}

/** A card is a little apart from the page it lies on, also when both have the same light. */
private fun lerpGround(hour: Hour) = androidx.compose.ui.graphics.lerp(hour.ground, hour.ink, .07f)
