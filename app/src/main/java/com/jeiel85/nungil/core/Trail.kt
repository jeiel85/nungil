package com.jeiel85.nungil.core

/**
 * The lanes that were passed, and the fewest slides each was passed in: 0 for one that was passed with help, or before this was kept. [log] is an earlier [Trail.log];
 * [lane] is the lane the player was at (all before it were passed, whatever the log says).
 */
class Trail(log: String = "", lane: Int = 1) {
    private val best = ArrayList<Int>()

    init {
        val old = log.removePrefix("1;").split(",").filter { it.isNotEmpty() }.map { it.toIntOrNull() }
        if (log.startsWith("1;") && old.size <= MOST && old.all { it != null && it in 0..9999 }) old.mapTo(best) { it!! }
        while (best.size < minOf(lane - 1, MOST)) best += 0
    }

    /** The furthest lane that can be played: the one after the last that was passed. */
    val reached get() = best.size + 1
    fun passed(lane: Int) = lane in 1..best.size
    /** The fewest slides a lane was passed in without help, or 0. */
    fun best(lane: Int) = best.getOrElse(lane - 1) { 0 }

    /** Writes down that [lane] was passed in [count] slides. With help it counts as passed, and no more. Says whether an earlier best was beaten. */
    fun note(lane: Int, count: Int, helped: Boolean): Boolean {
        if (lane !in 1..reached || lane > MOST) return false
        if (lane == reached) best += 0
        val was = best[lane - 1]
        if (helped || count <= 0 || (was != 0 && count >= was)) return false
        best[lane - 1] = count
        return was != 0
    }

    /** Snowflakes for a lane whose shortest way takes [par] slides: three for the shortest way, two for a little more, one for any way out without help, none otherwise. */
    fun flakes(lane: Int, par: Int): Int = flakes(best(lane), par, false)

    /** Forgets everything: the first lane is the only one open. */
    fun wipe() = best.clear()

    val log get() = "1;" + best.joinToString(",")

    companion object {
        /** More lanes than anyone passes; it keeps a broken save from filling the memory. */
        const val MOST = 9999
        fun flakes(count: Int, par: Int, helped: Boolean) = when { helped || count <= 0 -> 0; count <= par -> 3; count <= par + maxOf(2, par / 4) -> 2; else -> 1 }
    }
}
