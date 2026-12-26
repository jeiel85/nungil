package com.jeiel85.nungil.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.jeiel85.nungil.core.Breaks
import com.jeiel85.nungil.core.Trail
import com.jeiel85.nungil.shop.NoAds
import com.jeiel85.nungil.shop.PlayAds
import com.jeiel85.nungil.shop.PlayShop

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var shop: PlayShop
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    private var asked = false
    private var resumed = false
    private var focused = false
    /** Whether the game is in front: resumed, and its window the one that is touched (not under the notification shade, a system dialog or an ad). */
    private var awake by mutableStateOf(false)
    /** In a build that can be debugged, which screen is up and what the shop and the ads do is also written to the log (tag "nungil"), for tools/play.py. */
    private val tell: ((String) -> Unit)? by lazy { if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) { words: String -> Log.d("nungil", words); Unit } else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        shop = PlayShop(this, kept, tell)
        bars(false)
        val place = Place(kept.getInt("lane", 1).coerceAtLeast(1), kept.getString("log", "").orEmpty(), kept.getBoolean("helped", false))
        // (What was played before the trail was kept: every lane before the one the player was at was passed. Once there is a trail, it knows: an earlier lane may be played again.)
        val trail = Trail(kept.getString("trail", "").orEmpty(), if (kept.contains("trail")) 1 else place.lane)
        // (A debug build can be opened in the lane that was written down, for tools/play.py: --ez play true; without ads, so that none comes between its touches: --ez ads false;
        // or with a full-screen ad due after the very first lane, to see one: --ez eager true.)
        val play = tell != null && intent.getBooleanExtra("play", false)
        val ads = if (tell != null && !intent.getBooleanExtra("ads", true)) NoAds else PlayAds(this, { shop.free }, if (tell != null && intent.getBooleanExtra("eager", false)) Breaks(1, 0) else Breaks(), tell)
        val taste = Taste(kept.getBoolean("sound", true), kept.getBoolean("feel", true), kept.getBoolean("guide", true)) { name, on -> kept.edit { putBoolean(name, on) } }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            sound.on = taste.sound
            MaterialTheme(lightColorScheme(primary = PAGE.ink, onPrimary = PAGE.ground, surface = PAGE.ground, onSurface = PAGE.ink)) {
                App(
                    trail, place, sound, taste, shop, ads, save = { at -> kept.edit { putInt("lane", at.lane); putString("log", at.log); putBoolean("helped", at.helped); putString("trail", trail.log) } }, buy = { shop.buy(this) },
                    version = version, awake = awake, first = if (play) Screen.Play else Screen.Logo, bars = ::bars, tell = tell,
                )
            }
        }
    }
    /** The marks of the system's bars: dark over snow in daylight, light over the night, the dusk of the title and the studio's mark. */
    private fun bars(dark: Boolean) = (if (dark) SystemBarStyle.light(0, 0) else SystemBarStyle.dark(0)).let { enableEdgeToEdge(it, it) }
    // (Coming back, Play is asked again what is owned: a purchase may have been made, or given back, meanwhile.)
    override fun onResume() { super.onResume(); resumed = true; awake = focused; if (asked) shop.ask(); asked = true }
    override fun onPause() { resumed = false; awake = false; super.onPause() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); focused = hasFocus; awake = resumed && focused }
    override fun onDestroy() { shop.close(); sound.release(); super.onDestroy() }
}
