package com.jeiel85.nungil.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.nungil.R
import com.jeiel85.nungil.core.Lane
import com.jeiel85.nungil.core.Sledding
import com.jeiel85.nungil.core.Trail
import com.jeiel85.nungil.shop.Ads
import com.jeiel85.nungil.shop.NoAds
import com.jeiel85.nungil.shop.Offer
import com.jeiel85.nungil.shop.Shop
import com.jeiel85.nungil.shop.Why

/**
 * The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and nothing moves by itself in any of them.
 * A shop that says what it is told to, and where the ad would be a grey band (or no ads at all): neither can be had where the pictures are drawn.
 */
@Composable
private fun Shell(first: Screen = Screen.Title, page: String = "", at: Place = Place(), trail: String = "", offer: Offer = Offer.Closed(Why.NotOnSale), band: Boolean = false, chosen: Int = 0, sheet: String = "") {
    val sound = remember { object : Sounds { override fun tok(volume: Float) {}; override fun bowl() {} } }
    val shop = remember { object : Shop { override val offer = offer; override fun buy(activity: android.app.Activity) {}; override fun ask() {} } }
    val ads = remember { if (!band) NoAds else object : Ads {
        override val on = true
        @Composable override fun Banner(modifier: Modifier) = Box(modifier.fillMaxWidth().height(60.dp).background(Color(0x99000000)), contentAlignment = Alignment.Center) { Text("광고 자리", color = Color.White, fontSize = 13.sp) }
        override fun finished() {}; override fun between(then: () -> Unit) = then()
    } }
    MaterialTheme(lightColorScheme(primary = PAGE.ink, onPrimary = PAGE.ground, surface = PAGE.ground, onSurface = PAGE.ink)) {
        App(remember { Trail(trail, at.lane) }, at, sound, remember { Taste(true, true, true) { _, _ -> } }, shop, ads, {}, {}, "0.2.1", first = first, page = page, chosen = chosen, sheet = sheet, frozen = true)
    }
}
/** A lane with so many slides of its shortest way made (all of them, if there are fewer). */
private fun played(lane: Int, slides: Int): Place { val s = Sledding(Lane(lane)); repeat(slides) { s.hint()?.let { (i, to) -> s.slide(i, to) } }; return Place(lane, s.log) }
private const val PASSED = "1;3,3,4,4,6,4,0,5,5,5,6,8,7"

@Preview(widthDp = 411, heightDp = 914) @Composable fun Menu() = Shell()
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuGoing() = Shell(at = Place(14), trail = PASSED, band = true)
@Preview(widthDp = 914, heightDp = 411) @Composable fun MenuWide() = Shell(at = Place(14), band = true)
@Preview(widthDp = 320, heightDp = 480) @Composable fun MenuSmall() = Shell(at = Place(14), band = true)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.5f) @Composable fun MenuLarge() = Shell(at = Place(14))
@Preview(widthDp = 411, heightDp = 914) @Composable fun Paths() = Shell(Screen.Map, at = Place(14), trail = PASSED)
@Preview(widthDp = 411, heightDp = 914) @Composable fun PathCard() = Shell(Screen.Map, at = Place(14), trail = PASSED, chosen = 5)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Playing() = Shell(Screen.Play, at = played(14, 3), trail = PASSED)
@Preview(widthDp = 411, heightDp = 914) @Composable fun PlayingMorning() = Shell(Screen.Play, at = Place(1))
@Preview(widthDp = 411, heightDp = 914) @Composable fun PlayingNight() = Shell(Screen.Play, at = played(16, 4))
@Preview(widthDp = 914, heightDp = 411) @Composable fun PlayingWide() = Shell(Screen.Play, at = played(15, 2))
@Preview(widthDp = 411, heightDp = 914) @Composable fun Paused() = Shell(Screen.Play, at = played(15, 3), sheet = "pause")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Done() = Shell(Screen.Play, at = played(15, 99))
@Preview(widthDp = 411, heightDp = 1000) @Composable fun HowTo() = Shell(page = "how")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Setting() = Shell(page = "settings", at = Place(14), trail = PASSED)
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingSale() = Shell(page = "settings", offer = Offer.Open("₩2,500"))
@Preview(widthDp = 411, heightDp = 914) @Composable fun Credit() = Shell(page = "credits")

// ---------------------------------------------------------------- the pictures of the store page (tools/store.sh)

private const val PHONE = "spec:width=1080px,height=1920px,dpi=420"
private const val COVER = "spec:width=1024px,height=500px,dpi=160"
/** The wide picture at the head of the store page: the title's hill, and the name on the snow. */
@Preview(device = COVER) @Composable fun StoreCover() = Box(Modifier.fillMaxSize()) {
    Image(ImageBitmap.imageResource(R.drawable.title), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -.86f)); Box(Modifier.align(BiasAlignment(-.1f, .8f))) { Name(190.dp) }
}
@Preview(device = PHONE) @Composable fun Store1() = Shell()
@Preview(device = PHONE) @Composable fun Store2() = PlayingMorning()
@Preview(device = PHONE) @Composable fun Store3() = Shell(Screen.Play, at = played(15, 3))
@Preview(device = PHONE) @Composable fun Store4() = PlayingNight()
@Preview(device = PHONE) @Composable fun Store5() = Paths()
@Preview(device = PHONE) @Composable fun Store6() = Done()
