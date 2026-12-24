package com.jeiel85.nungil.core

/** One lane being played: the slides made so far. [log] is an earlier [Sledding.log]. */
class Sledding(val lane: Lane, log: String = "") {
    private val solver = Solver(lane.pieces)
    private val at = lane.start.copyOf()
    /** Each slide as the piece, where it lay and where it came to lie. Slides of one piece that follow each other count as one. */
    private val moves = ArrayList<Triple<Int, Int, Int>>()

    init {
        // A log is used only when every slide in it could have been made, and none of them is two slides of one piece that should have been one.
        val old = log.split(",").filter { it.isNotEmpty() }
        val sound = old.all { text ->
            val n = text.split(":").map { it.toIntOrNull() }
            n.size == 3 && n.all { it != null } && n[0] in lane.pieces.indices && at[n[0]!!] == n[1] && moves.lastOrNull()?.first != n[0] && slide(n[0]!!, n[2]!!)
        }
        if (!sound) reset()
    }

    /** Where [piece] lies: how far along its line it begins. */
    fun at(piece: Int) = at[piece]
    /** How far [piece] can slide either way, as the places its start can come to. */
    fun reach(piece: Int) = solver.reach(at, piece)
    val log get() = moves.joinToString(",") { "${it.first}:${it.second}:${it.third}" }
    /** How many slides have been made. */
    val count get() = moves.size
    /** The sled has reached the edge: it is out. */
    val done get() = solver.out(at)

    /** Slides [piece] so that it begins at [to]. False when it cannot get there, lies there already, or the sled is out. */
    fun slide(piece: Int, to: Int): Boolean {
        if (done || piece !in lane.pieces.indices || to == at[piece] || to !in reach(piece)) return false
        val last = moves.lastOrNull()
        // The same piece slid again is still the one slide; slid back to where it came from it is none.
        if (last != null && last.first == piece) { moves.removeAt(moves.lastIndex); if (to != last.second) moves += Triple(piece, last.second, to) }
        else moves += Triple(piece, at[piece], to)
        at[piece] = to
        return true
    }

    /** Takes the last slide back; false when there is none, or the sled is out. */
    fun undo(): Boolean {
        if (moves.isEmpty() || done) return false
        val last = moves.removeAt(moves.lastIndex); at[last.first] = last.second
        return true
    }

    fun reset() { lane.start.copyInto(at); moves.clear() }

    /** Where every piece lies now, for a helper that works apart from the game. */
    fun lying() = at.copyOf()
    /** The next slide of a shortest way out from where the pieces lie as [lying], as the piece and where it comes to lie; null when the sled is out. */
    fun hint(lying: IntArray = at): Pair<Int, Int>? = solver.solve(lying)?.firstOrNull()
    /** The fewest slides it takes from here. */
    fun left() = solver.solve(at)?.size ?: 0
}
