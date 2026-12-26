package com.jeiel85.nungil.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jeiel85.nungil.shop.Offer
import com.jeiel85.nungil.shop.Shop
import com.jeiel85.nungil.shop.Why

private const val POLICY = "https://jeiel85.github.io/nungil/privacy.html"
private val FAINT = Color(0xFF55697C)
private val RED = Color(0xFFB8352D)

/** A page over the title: open snow, a large name at the head of it, and lines parted by the tracks of a sled. */
@Composable
private fun Page(name: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Column(
    // (A touch on the page goes no further: the title's menu is under it.)
    Modifier.fillMaxSize().background(PAGE.ground).pointerInput(Unit) { detectTapGestures { } }.safeDrawingPadding().semantics { paneTitle = name }.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
        IconButton(close, Modifier.offset(x = (-12).dp).padding(top = 4.dp).size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "돌아가기", tint = PAGE.ink) }
        Text(name, Modifier.padding(top = 4.dp, bottom = 16.dp).semantics { heading() }, fontSize = 30.sp, fontWeight = FontWeight.Black, color = PAGE.ink)
        content()
    }
}

// ---------------------------------------------------------------- how to play

/** How to play: a picture of the field for each thing, on the left and on the right by turns, as the track winds. */
@Composable
fun How(close: () -> Unit) = Page("놀이 방법", close) {
    Turn(false, "썰매를 내보내요", "빨간 썰매가 오른쪽 끝에 닿으면 나가요. 앞을 막은 통나무를 비켜 주세요.") { c ->
        sled(Rect(c * .1f, c * 1.5f, c * 2.1f, c * 2.5f)); log(Rect(c * 2.2f, c * .1f, c * 3.2f, c * 2.1f), false, 1, PAGE); arrow(Offset(c * 3.35f, c * 2f), Offset(c * 3.9f, c * 2f), c)
    }
    Turn(true, "놓인 방향으로만", "가로로 누운 것은 좌우로, 세로로 선 것은 위아래로만 미끄러져요. 잡고 끌면 막힌 데까지 따라와요.") { c ->
        log(Rect(c * .9f, c * .25f, c * 2.9f, c * 1.25f), true, 2, PAGE); arrow(Offset(c * .75f, c * .75f), Offset(c * .2f, c * .75f), c); arrow(Offset(c * 3.05f, c * .75f), Offset(c * 3.6f, c * .75f), c)
        log(Rect(c * 1.5f, c * 1.6f, c * 2.5f, c * 3.4f), false, 3, PAGE); arrow(Offset(c * 2.9f, c * 2.7f), Offset(c * 2.9f, c * 3.4f), c); arrow(Offset(c * 2.9f, c * 2.3f), Offset(c * 2.9f, c * 1.7f), c)
    }
    Turn(false, "민 횟수", "같은 것을 이어서 밀면 한 번으로 세고, 제자리로 돌려놓으면 세지 않아요. 아래 화살표로 하나씩 되돌릴 수 있어요.") { c ->
        log(Rect(c * .1f, c * 1.5f, c * 2.1f, c * 2.5f), true, 1, PAGE, .35f); log(Rect(c * 1.8f, c * 1.5f, c * 3.8f, c * 2.5f), true, 1, PAGE)
    }
    Turn(true, "눈송이", "가장 짧은 길로 나가면 셋, 조금 더 밀면 둘, 그보다 많으면 하나예요. 눈길 지도에서 지난 눈길을 골라 다시 갈 수 있어요.") { c -> for (k in 0..2) flake(Offset(c * (.75f + k * 1.25f), c * (if (k == 1) 1.7f else 2.2f)), c * .55f, Color(0xFF3F7CC9)) }
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PAGE.snow).padding(16.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Lightbulb, null, Modifier.size(30.dp), tint = PAGE.ink)
        Text("전구를 누르면 가장 짧은 길의 다음 한 번을 대신 밀어 줘요. 전구를 쓴 길은 지나간 것으로만 치고 기록에는 남지 않아요.", Modifier.padding(start = 14.dp), fontSize = 15.sp, lineHeight = 22.sp, color = PAGE.ink)
    }
}
@Composable
private fun Turn(right: Boolean, name: String, text: String, on: DrawScope.(Float) -> Unit) = Row(Modifier.padding(bottom = 18.dp).fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
    val picture: @Composable () -> Unit = { Canvas(Modifier.size(124.dp).clip(RoundedCornerShape(20.dp)).background(PAGE.snow)) { val c = size.width / 4; for (y in 1..3) for (x in 1..3) drawCircle(PAGE.ink.copy(alpha = .12f), c * .04f, Offset(c * x, c * y)); on(c) } }
    if (!right) picture()
    Column(Modifier.weight(1f).padding(start = if (right) 0.dp else 16.dp, end = if (right) 16.dp else 0.dp)) { Text(name, fontSize = 18.sp, fontWeight = FontWeight.Black, color = PAGE.ink); Text(text, Modifier.padding(top = 5.dp), fontSize = 15.sp, lineHeight = 22.sp, color = PAGE.ink) }
    if (right) picture()
}
private fun DrawScope.arrow(from: Offset, to: Offset, c: Float) {
    val red = RED; val d = (to - from) / (to - from).getDistance(); val side = Offset(-d.y, d.x)
    drawLine(red, from, to, c * .09f, StrokeCap.Round); for (s in listOf(-1f, 1f)) drawLine(red, to, to - d * (c * .22f) + side * (s * c * .18f), c * .09f, StrokeCap.Round)
}

// ---------------------------------------------------------------- settings

/**
 * The settings: whether it is shown how far a piece can go, sound and the shakes in the hand, the lanes that were passed, which can be forgotten (`wipe`), and taking the ads away for good (`buy` opens Play's sheet).
 * What is shown about the ads is what the shop knows: a price to buy at only when Play named one.
 */
@Composable
fun Settings(taste: Taste, shop: Shop, stops: List<Stop>, version: String, buy: () -> Unit, wipe: () -> Unit, close: () -> Unit) = Page("설정", close) {
    var asking by remember { mutableStateOf(false) }; val done = stops.count { it.passed }; val flakes = stops.sumOf { it.flakes }
    Toggle("갈 수 있는 데까지 보여 주기", "통나무를 잡으면 미끄러질 수 있는 자리가 옅게 보여요", taste.guide) { taste.guide(it) }; Tracks(PAGE.ink)
    Toggle("소리", null, taste.sound) { taste.sound(it) }; Tracks(PAGE.ink); Toggle("진동", null, taste.feel) { taste.feel(it) }; Tracks(PAGE.ink)

    Column(Modifier.padding(top = 14.dp)) {
        Text("지나온 눈길", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = PAGE.ink)
        Text(if (done > 0) "${done}곳 · 눈송이 ${flakes}개" else "아직 없어요", Modifier.padding(top = 3.dp), fontSize = 15.sp, color = FAINT)
        TextButton({ asking = true }, Modifier.heightIn(min = 48.dp), enabled = done > 0, contentPadding = PaddingValues(0.dp)) { Text("기록 지우기", fontSize = 15.sp, color = if (done > 0) RED else FAINT.copy(alpha = .5f)) }
    }
    Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(PAGE.snow).padding(18.dp)) {
        val offer = shop.offer
        Text("광고 영구 제거", fontSize = 18.sp, fontWeight = FontWeight.Black, color = PAGE.ink)
        Text("한 번 사면 이 게임의 광고가 모두 사라져요.", Modifier.padding(top = 3.dp), fontSize = 15.sp, lineHeight = 21.sp, color = FAINT)
        when (offer) {
            Offer.Owned -> Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = Color(0xFF2F7D5B)); Text("광고를 지웠어요", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PAGE.ink) }
            is Offer.Open -> Button(buy, Modifier.padding(top = 12.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(RED, Color.White)) { Text("${offer.price}에 사기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            else -> Text(
                when (offer) {
                    Offer.Waiting -> "결제가 끝나기를 기다리고 있어요."
                    is Offer.Closed -> when (offer.why) { Why.NoPlay -> "이 기기에서는 Play 결제를 쓸 수 없어요."; Why.NotOnSale -> "아직 판매를 시작하지 않았어요."; Why.NoAnswer -> "Play 스토어에 닿지 못했어요." }
                    else -> "Play 스토어에 물어보는 중이에요."
                },
                Modifier.padding(top = 12.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PAGE.ink,
            )
        }
        // (Asked again, Play also finds a purchase that was made on another device.)
        if (offer != Offer.Owned) TextButton({ shop.ask() }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) { Text("구매 복원", fontSize = 15.sp, color = PAGE.ink) }
    }
    Policy()
    Text("버전 $version", Modifier.padding(top = 4.dp), fontSize = 13.sp, color = FAINT)

    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("기록을 지울까요?") }, text = { Text("눈길 지도와 눈송이가 모두 지워지고 첫 번째 눈길부터 다시 시작해요.") },
        confirmButton = { TextButton({ asking = false; wipe() }) { Text("지우기", color = RED) } }, dismissButton = { TextButton({ asking = false }) { Text("닫기", color = PAGE.ink) } }, containerColor = PAGE.snow,
    )
}
/** The way to the privacy policy, which is a page on the web. Where nothing can open it, its address is written out to be read. */
@Composable
private fun Policy() {
    val context = LocalContext.current; var bare by remember { mutableStateOf(false) }
    TextButton({ try { context.startActivity(Intent(Intent.ACTION_VIEW, POLICY.toUri())) } catch (_: ActivityNotFoundException) { bare = true } }, Modifier.padding(top = 12.dp).heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) { Text("개인정보처리방침", fontSize = 15.sp, color = PAGE.ink) }
    if (bare) Text(POLICY, fontSize = 14.sp, color = PAGE.ink)
}
@Composable
private fun Toggle(name: String, note: String?, on: Boolean, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(on, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f).padding(vertical = 10.dp)) { Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = PAGE.ink); if (note != null) Text(note, Modifier.padding(top = 2.dp, end = 10.dp), fontSize = 13.sp, lineHeight = 18.sp, color = FAINT) }
    Switch(on, null)
}

// ---------------------------------------------------------------- credits

/** Who made the game, and what it is made with. */
@Composable
fun Credits(version: String, close: () -> Unit) = Page("만든 이들", close) {
    Canvas(Modifier.fillMaxWidth().height(58.dp)) {
        val h = size.height; for (y in listOf(h * .37f, h * .83f)) drawLine(PAGE.ink.copy(alpha = .18f), Offset(0f, y), Offset(size.width - h * 1.7f, y), h * .035f, StrokeCap.Round); sled(Rect(Offset(size.width - h * 2.1f, h * .1f), Size(h * 2f, h)))
    }
    Text("눈길", Modifier.padding(top = 14.dp), fontSize = 24.sp, fontWeight = FontWeight.Black, color = PAGE.ink); Text("버전 $version", Modifier.padding(bottom = 12.dp), fontSize = 13.sp, color = FAINT)
    for ((what, who) in listOf(
        "기획 · 개발" to "EL Studio", "그림" to "이미지 생성 AI로 그렸어요", "소리" to "게임 안에서 만들어 내는 소리예요",
        "Jetpack Compose · AndroidX · Kotlin" to "Apache License 2.0", "광고" to "Google Mobile Ads SDK", "결제" to "Google Play Billing Library",
    )) { Tracks(PAGE.ink); Column(Modifier.fillMaxWidth().padding(vertical = 11.dp).semantics(mergeDescendants = true) {}) { Text(what, fontSize = 13.sp, color = FAINT); Text(who, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = PAGE.ink) } }
    Text("© 2026 EL Studio", Modifier.padding(top = 18.dp), fontSize = 13.sp, color = FAINT)
}
