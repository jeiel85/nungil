package com.jeiel85.nungil.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.jeiel85.nungil.core.Lane
import com.jeiel85.nungil.core.Sledding
import com.jeiel85.nungil.core.Trail
import com.jeiel85.nungil.shop.Ads
import com.jeiel85.nungil.shop.Shop

/** The screens of the game: the studio's mark, the title with its menu, the map of lanes, and a lane. */
enum class Screen { Logo, Title, Map, Play }

/** A little shake in the hand: a tick (a piece came to rest), a good one (the sled is out). */
enum class Shake { Tick, Good }
private fun View.shake(s: Shake) = performHapticFeedback(when (s) {
    Shake.Tick -> HapticFeedbackConstants.CLOCK_TICK
    Shake.Good -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
})

/** What the player set: sound, the shakes in the hand, and whether it is shown how far the piece in the hand can go. `keep` writes a setting down under its name. */
class Taste(sound: Boolean, feel: Boolean, guide: Boolean, private val keep: (String, Boolean) -> Unit) {
    var sound by mutableStateOf(sound); private set
    var feel by mutableStateOf(feel); private set
    var guide by mutableStateOf(guide); private set
    fun sound(on: Boolean) { sound = on; keep("sound", on) }
    fun feel(on: Boolean) { feel = on; keep("feel", on) }
    fun guide(on: Boolean) { guide = on; keep("guide", on) }
}

/** Where the player is: the lane, the slides made in it ([Sledding.log]), and whether help was used in it. */
data class Place(val lane: Int = 1, val log: String = "", val helped: Boolean = false)

/** A lane as the map shows it: passed or not, and its snowflakes. Plain values, so that the map is drawn again when they change (the trail itself is not something Compose watches). */
data class Stop(val lane: Int, val passed: Boolean, val flakes: Int, val best: Int)
fun Trail.stops() = List(((reached - 1) / Lane.LAYOUTS.size + 1) * Lane.LAYOUTS.size) { k -> val n = k + 1; Stop(n, passed(n), if (passed(n)) flakes(n, Lane(n).par) else 0, best(n)) }

/**
 * The whole game: which screen is up, and what goes from one to the next. Opened, it shows the studio's mark, then the title; from there the player goes on with the lane they were in, or to the furthest one;
 * the map takes them to any lane they have come to. [save] writes down where the player is, and the trail.
 * [first] and [page] are the screen, and the page of the title ("how", "settings", "credits"), to begin on; [chosen] is a lane whose card is open on the map, [sheet] what is up over a lane, for a picture.
 * [bars] is told whether the marks of the system's bars must be dark. [tell], if given, is told which screen is up ("screen title -", "screen title settings", "screen map -", "screen play 12").
 */
@Composable
fun App(trail: Trail, saved: Place, sound: Sounds, taste: Taste, shop: Shop, ads: Ads, save: (Place) -> Unit, buy: () -> Unit, version: String, awake: Boolean = true, first: Screen = Screen.Logo, page: String = "",
        chosen: Int = 0, sheet: String = "", frozen: Boolean = false, bars: (Boolean) -> Unit = {}, tell: ((String) -> Unit)? = null) {
    var screen by rememberSaveable { mutableStateOf(first) }
    var open by rememberSaveable { mutableStateOf(page) }
    var at by remember { mutableStateOf(saved) }
    // Counted up when a lane is begun anew (it is then a new one for the screen), and when the trail has changed.
    var round by remember { mutableIntStateOf(0) }
    var beat by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    val feel = remember(view) { { s: Shake -> if (taste.feel) view.shake(s) } }
    fun keep(now: Place) { at = now; save(now) }
    fun go(lane: Int) { keep(Place(lane)); round++; screen = Screen.Play }

    val hour = Lane(at.lane).hour
    val light = when (screen) { Screen.Logo -> false; Screen.Title -> open != ""; Screen.Map -> true; Screen.Play -> hour.ground.luminance() >= .4f }
    LaunchedEffect(light) { bars(light) }
    if (tell != null) LaunchedEffect(screen, open, at.lane, round) { tell("screen ${screen.name.lowercase()} ${when { screen == Screen.Title && open != "" -> open; screen == Screen.Play -> "${at.lane}"; else -> "-" }}") }

    // (A lane that was left with the sled out is behind the player: the way goes on from the furthest one.)
    val going = remember(at.lane, at.log == "", screen) { at.log != "" && !Sledding(Lane(at.lane), at.log).let { it.done || it.count == 0 } }
    val reached = beat.let { trail.reached }

    AnimatedContent(screen, Modifier.fillMaxSize(), transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(220)) }, label = "screen") { s ->
        when (s) {
            Screen.Logo -> Logo({ screen = Screen.Title }, frozen)
            Screen.Title -> Box(Modifier.fillMaxSize()) {
                // (Under an open page the title is not there for a screen reader: only the page is read and touched.)
                Box(if (open != "") Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) {
                    Title(if (going) at.lane else if (reached > 1) reached else 0, ads, frozen, start = { if (going) screen = Screen.Play else go(trail.reached) }, map = { screen = Screen.Map }, show = { open = it })
                }
                // (The page that is going away is still drawn while it slides out.)
                var last by remember { mutableStateOf(open) }
                if (open != "") last = open
                BackHandler(open != "") { open = "" }
                AnimatedVisibility(open != "", enter = slideInVertically(tween(280)) { it / 3 } + fadeIn(tween(200)), exit = slideOutVertically(tween(220)) { it / 3 } + fadeOut(tween(160))) {
                    when (last) {
                        "how" -> How { open = "" }
                        "settings" -> Settings(taste, shop, beat.let { trail.stops() }, version, buy, wipe = { trail.wipe(); keep(Place()); beat++ }) { open = "" }
                        else -> Credits(version) { open = "" }
                    }
                }
            }
            Screen.Map -> { BackHandler { screen = Screen.Title }; Trails(remember(beat) { trail.stops() }, reached, if (going) at.lane else reached, chosen, go = { if (going && it == at.lane) screen = Screen.Play else go(it) }) { screen = Screen.Title } }
            Screen.Play -> key(at.lane, round) {
                val sledding = remember { Sledding(Lane(at.lane), at.log) }
                Box(Modifier.fillMaxSize().background(sledding.lane.hour.ground)) {
                    Play(
                        sledding, sound, taste, at.helped, save = { log, helped -> keep(at.copy(log = log, helped = helped)) },
                        out = { count, helped -> trail.note(sledding.lane.number, count, helped).also { beat++; save(at) } }, ads = ads, feel = feel,
                        again = { go(sledding.lane.number) }, next = { go(sledding.lane.number + 1) }, map = { screen = Screen.Map }, leave = { screen = Screen.Title }, awake = awake, open = sheet, frozen = frozen,
                    )
                }
            }
        }
    }
}
