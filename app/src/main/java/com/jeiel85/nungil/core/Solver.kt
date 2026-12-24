package com.jeiel85.nungil.core

/** A log or the sled on the field: it lies [across] or down, is [long] cells long, and slides only along its length; [line] is its row when it lies across, its column when it lies down. */
class Piece(val across: Boolean, val line: Int, val long: Int)

/** Finds ways out for the sled: the first of [pieces], which lies across and is out when it touches the right edge. Where a piece lies is how far along its line it starts. */
class Solver(private val pieces: List<Piece>) {
    private val side = Lane.SIDE

    /** Which cells are taken when the pieces lie at [at]. */
    private fun taken(at: IntArray): BooleanArray {
        val grid = BooleanArray(side * side)
        for ((i, p) in pieces.withIndex()) for (k in 0 until p.long) grid[if (p.across) p.line * side + at[i] + k else (at[i] + k) * side + p.line] = true
        return grid
    }

    /** How far piece [i] can slide either way over the cells that [grid] leaves open, as the places its start can come to: it is looked at outward from both its ends. */
    private fun span(at: IntArray, grid: BooleanArray, i: Int): IntRange {
        val p = pieces[i]
        fun free(o: Int) = o in 0 until side && !grid[if (p.across) p.line * side + o else o * side + p.line]
        var lo = at[i]; while (free(lo - 1)) lo--
        var hi = at[i]; while (free(hi + p.long)) hi++
        return lo..hi
    }

    /** How far piece [i] can slide either way, as the places its start can come to. */
    fun reach(at: IntArray, i: Int): IntRange = span(at, taken(at), i)

    fun out(at: IntArray) = at[0] + pieces[0].long == side
    private fun key(at: IntArray): Long { var k = 0L; for (a in at) k = k shl 3 or a.toLong(); return k }
    private fun open(key: Long): IntArray { val at = IntArray(pieces.size); var k = key; for (i in pieces.indices.reversed()) { at[i] = (k and 7).toInt(); k = k shr 3 }; return at }

    /** Every way the pieces can come to lie from [start], each with the way it was first reached from (the start from itself), in the order they were reached. */
    private fun reached(start: IntArray, most: Int, stop: (IntArray) -> Boolean = { false }): LinkedHashMap<Long, Long>? {
        val from = LinkedHashMap<Long, Long>(); val first = key(start); from[first] = first
        val queue = ArrayDeque(listOf(first))
        while (queue.isNotEmpty()) {
            val k = queue.removeFirst(); val at = open(k)
            if (stop(at)) return from
            val grid = taken(at)
            for (i in pieces.indices) { val was = at[i]
                for (to in span(at, grid, i)) if (to != was) { at[i] = to; val next = key(at); if (next !in from) { from[next] = k; queue += next; if (from.size > most) return null } }
                at[i] = was
            }
        }
        return from
    }

    /** The fewest slides that bring the sled out from [start], each as the piece and where it comes to lie; null when there is no way out, empty when it is out already. */
    fun solve(start: IntArray, most: Int = 200_000): List<Pair<Int, Int>>? {
        var end = -1L
        val from = reached(start, most) { if (out(it)) { end = key(it); true } else false } ?: return null
        if (end < 0) return null
        val way = ArrayList<Pair<Int, Int>>(); var k = end
        while (from.getValue(k) != k) { val was = open(from.getValue(k)); val now = open(k); val i = pieces.indices.first { was[it] != now[it] }; way += i to now[i]; k = from.getValue(k) }
        return way.reversed()
    }

    /**
     * For the making of lanes: of all the ways the pieces can come to lie from [start], those that are exactly [slides] slides from the nearest way out
     * (found by going back from every way out at once); null when there are more than [most] ways to lie, empty when none is that far.
     */
    fun far(start: IntArray, slides: Int, most: Int): List<IntArray>? {
        val all = reached(start, most)?.keys ?: return null
        val away = HashMap<Long, Int>(); val queue = ArrayDeque<Long>()
        for (k in all) if (out(open(k))) { away[k] = 0; queue += k }
        while (queue.isNotEmpty()) {
            val k = queue.removeFirst(); val at = open(k); val d = away.getValue(k); val grid = taken(at)
            for (i in pieces.indices) { val was = at[i]
                for (to in span(at, grid, i)) if (to != was) { at[i] = to; val next = key(at); if (next !in away) { away[next] = d + 1; queue += next } }
                at[i] = was
            }
        }
        return away.filterValues { it == slides }.keys.sorted().map { open(it) }
    }
}
