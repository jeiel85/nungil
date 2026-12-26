package com.jeiel85.nungil

import com.jeiel85.nungil.core.Breaks
import com.jeiel85.nungil.core.Lane
import com.jeiel85.nungil.core.Sledding
import com.jeiel85.nungil.core.Solver
import com.jeiel85.nungil.core.Trail
import org.junit.Assert.*
import org.junit.Test

class CoreTest {
    private val side = Lane.SIDE
    private val lanes = (1..Lane.LAYOUTS.size * 2).map { Lane(it) }
    /** The cells of piece [i] when the pieces lie at [at], worked out here without the game's help. */
    private fun cells(lane: Lane, at: IntArray, i: Int) = lane.pieces[i].let { p -> (0 until p.long).map { if (p.across) p.line * side + at[i] + it else (at[i] + it) * side + p.line } }
    private fun Sledding.lyingAt() = IntArray(lane.pieces.size) { at(it) }
    /** Where piece [i] can come to lie: every start from which no cell on the way is another piece's. */
    private fun free(lane: Lane, at: IntArray, i: Int): Set<Int> {
        val others = lane.pieces.indices.filter { it != i }.flatMap { cells(lane, at, it) }.toSet(); val p = lane.pieces[i]; val out = HashSet<Int>()
        for (dir in listOf(-1, 1)) { var o = at[i]; while (true) { val probe = at.copyOf(); probe[i] = o; if (o < 0 || o + p.long > side || cells(lane, probe, i).any { it in others }) break; out += o; o += dir } }
        return out
    }

    @Test fun `every lane is laid out soundly and takes as many slides as it says`() {
        assertEquals(60, Lane.LAYOUTS.size); assertEquals(Lane.LAYOUTS.size, Lane.LAYOUTS.toSet().size)
        for (lane in lanes) {
            val sled = lane.pieces[0]
            assertTrue(sled.across && sled.long == 2); assertEquals(lane.pieces.size, lane.start.size)
            val all = lane.pieces.indices.flatMap { cells(lane, lane.start, it) }
            assertTrue(all.all { it in 0 until side * side }); assertEquals("lane ${lane.number}: pieces lie on each other", all.size, all.toSet().size)
            for ((i, p) in lane.pieces.withIndex()) { assertTrue(p.long in 2..3 && p.line in 0 until side && lane.start[i] in 0..side - p.long); if (i > 0 && p.across) assertNotEquals("a log lies across in the sled's row", sled.line, p.line) }
            assertTrue(lane.pieces.size in 6..18)
            val way = Solver(lane.pieces).solve(lane.start)!!
            assertEquals("lane ${lane.number}", lane.par, way.size); assertTrue(lane.par in 3..22)
        }
        // The lanes get longer, and after the last they come again upside down.
        assertTrue(lanes.take(60).zipWithNext().all { (a, b) -> a.par <= b.par }); assertEquals(3, lanes[0].par); assertEquals(22, lanes[59].par)
        for (n in 0 until 60) { val a = lanes[n]; val b = lanes[n + 60]
            assertEquals(a.par, b.par); assertEquals(a.pieces.size, b.pieces.size); assertEquals(side - 1 - a.pieces[0].line, b.pieces[0].line)
            assertEquals(a.pieces.indices.flatMap { cells(a, a.start, it) }.map { (side - 1 - it / side) * side + it % side }.toSet(), b.pieces.indices.flatMap { cells(b, b.start, it) }.toSet())
        }
        assertEquals(Lane(1).start.toList(), Lane(121).start.toList())
    }

    @Test fun `a piece slides only along its length and only over open snow`() {
        val random = kotlin.random.Random(4); var slid = 0; var refused = 0
        for (lane in lanes.filterIndexed { i, _ -> i % 7 == 0 }) {
            val s = Sledding(lane)
            repeat(60) {
                val at = s.lyingAt(); val i = random.nextInt(lane.pieces.size); val can = free(lane, at, i)
                assertEquals("lane ${lane.number} piece $i", can, s.reach(i).toSet())
                val to = random.nextInt(-1, side + 1)
                if (to in can && to != at[i] && !s.done) { assertTrue(s.slide(i, to)); assertEquals(to, s.at(i)); slid++ }
                else { assertFalse(s.slide(i, to)); assertArrayEquals(at, s.lyingAt()); refused++ }
                val now = lane.pieces.indices.flatMap { cells(lane, s.lyingAt(), it) }; assertEquals(now.size, now.toSet().size)
            }
            assertFalse(s.slide(-1, 0)); assertFalse(s.slide(lane.pieces.size, 0))
        }
        assertTrue("$slid slides taken and $refused refused", slid > 60 && refused > 100)
    }

    @Test fun `help leads out of every lane in the fewest slides, and a sled that is out stays out`() = lanes.take(60).forEach { lane ->
        val s = Sledding(lane); var left = s.left(); assertEquals(lane.par, left)
        while (!s.done) { val (i, to) = s.hint()!!; assertTrue(s.slide(i, to)); val now = s.left(); assertEquals(left - 1, now); left = now; assertTrue(s.count <= lane.par) }
        assertEquals("lane ${lane.number}", lane.par, s.count); assertEquals(side - 2, s.at(0))
        assertNull(s.hint()); assertEquals(0, s.left()); assertFalse(s.undo())
        for (i in lane.pieces.indices) for (to in 0 until side) assertFalse(s.slide(i, to))
    }

    @Test fun `slides of one piece that follow each other are one slide, and a piece slid back is none`() {
        var whole = 0
        for (lane in lanes.take(60)) {
            val s = Sledding(lane)
            val i = lane.pieces.indices.firstOrNull { s.reach(it).count() >= 3 } ?: continue; val r = s.reach(i); val home = s.at(i)
            val a = r.first { it != home }; val b = r.first { it != home && it != a }
            assertTrue(s.slide(i, a)); assertEquals(1, s.count); assertEquals("$i:$home:$a", s.log)
            assertTrue(s.slide(i, b)); assertEquals(1, s.count); assertEquals("$i:$home:$b", s.log)
            assertTrue(s.slide(i, home)); assertEquals(0, s.count); assertEquals("", s.log); assertArrayEquals(lane.start, s.lyingAt())
            // Another piece in between makes them two slides again.
            assertTrue(s.slide(i, a)); val j = lane.pieces.indices.firstOrNull { it != i && s.reach(it).count() >= 2 } ?: continue; val away = s.reach(j).first { it != s.at(j) }; val was = s.at(j)
            assertTrue(s.slide(j, away)); assertEquals(2, s.count); assertEquals("$i:$home:$a,$j:$was:$away", s.log)
            if (b in s.reach(i) && !s.done) { assertTrue(s.slide(i, b)); assertEquals(3, s.count); assertEquals("$i:$home:$a,$j:$was:$away,$i:$a:$b", s.log); whole++ }
        }
        assertTrue("only $whole lanes had room for it", whole >= 5)
    }

    @Test fun `taking back undoes one slide at a time`() {
        val lane = lanes[33]; val s = Sledding(lane); val seen = ArrayList<Pair<List<Int>, String>>()
        assertFalse(s.undo())
        repeat(lane.par - 1) { seen += s.lyingAt().toList() to s.log; s.hint()!!.let { (i, to) -> s.slide(i, to) } }
        for (was in seen.reversed()) { assertTrue(s.undo()); assertEquals(was, s.lyingAt().toList() to s.log) }
        assertFalse(s.undo()); assertEquals(0, s.count)
    }

    @Test fun `a lane comes back from its log, and a log that could not have been played is not used`() {
        val lane = lanes[41]; val s = Sledding(lane)
        repeat(9) { s.hint()!!.let { (i, to) -> s.slide(i, to) } }
        val back = Sledding(lane, s.log)
        assertEquals(s.log, back.log); assertArrayEquals(s.lyingAt(), back.lyingAt()); assertEquals(9, back.count)
        val first = s.log.substringBefore(','); val (i, from, to) = first.split(":").map { it.toInt() }
        val wall = (0 until side).first { it !in Sledding(lane).reach(i) }
        for (bad in listOf("x", "0", "$i:$from", "$i:${from + 1}:$to", "$i:$from:$wall", "$i:$from:$from", "99:0:1", "-1:0:1", "$i:$from:$to:1", "${s.log},x")) { val x = Sledding(lane, bad); assertEquals("log $bad", "", x.log); assertArrayEquals(lane.start, x.lyingAt()) }
        val whole = Sledding(lane); while (!whole.done) whole.hint()!!.let { (p, t) -> whole.slide(p, t) }
        assertTrue(Sledding(lane, whole.log).done)
    }

    @Test fun `help works from wherever the pieces lie, also after a wrong turn`() {
        val random = kotlin.random.Random(9)
        for (lane in lanes.filterIndexed { i, _ -> i % 9 == 4 }) {
            val s = Sledding(lane)
            // Wander first, then follow the help: it still leads out, never by more slides than it said were left.
            repeat(12) { val i = random.nextInt(lane.pieces.size); val r = s.reach(i).filter { it != s.at(i) }; if (r.isNotEmpty() && !s.done) s.slide(i, r.random(random)) }
            val copy = s.lying(); assertArrayEquals(copy, s.lyingAt()); copy[0] = -5; assertNotEquals(-5, s.at(0))
            var guard = 0
            while (!s.done) { val left = s.left(); assertTrue(left > 0); val (i, to) = s.hint(s.lying())!!; assertTrue(s.slide(i, to)); assertEquals(left - 1, s.left()); assertTrue(guard++ < 60) }
        }
    }

    @Test fun `the trail keeps the fewest slides of each lane, and help passes a lane without a record`() {
        val t = Trail(); assertEquals(1, t.reached); assertFalse(t.passed(1))
        assertFalse("a lane further on is not open", t.note(2, 5, false)); assertEquals(1, t.reached)
        assertFalse("a first way out beats nothing", t.note(1, 5, false)); assertEquals(2, t.reached); assertEquals(5, t.best(1))
        assertFalse("more slides are no record", t.note(1, 6, false)); assertEquals(5, t.best(1)); assertTrue(t.note(1, 3, false)); assertEquals(3, t.best(1))
        assertFalse(t.note(2, 3, true)); assertTrue(t.passed(2)); assertEquals("with help there is no record", 0, t.best(2)); assertEquals("1;3,0", t.log)
        assertFalse("nor does help take one away", t.note(1, 1, true)); assertEquals(3, t.best(1))
        val back = Trail(t.log); assertEquals(3, back.reached); assertEquals(3, back.best(1)); t.wipe(); assertEquals(1, t.reached); assertEquals("1;", t.log)
    }

    @Test fun `lanes before the one the player was at are passed, and a broken trail is not used`() {
        val t = Trail("", 7); assertEquals(7, t.reached); assertTrue(t.passed(6)); assertEquals(0, t.best(6))
        assertEquals("the longer of the two counts", 4, Trail("1;3,4,5", 2).reached); assertEquals(5, Trail("1;3,4,5", 2).best(3))
        for (bad in listOf("1;3,x", "2;3,4", "1;-1", "3,4")) assertEquals(bad, 1, Trail(bad).reached)
    }

    @Test fun `three snowflakes for the shortest way, fewer for longer ones, none with help`() {
        assertEquals(listOf(3, 2, 2, 1), listOf(8, 9, 10, 11).map { Trail.flakes(it, 8, false) }); assertEquals(0, Trail.flakes(8, 8, true)); assertEquals(0, Trail.flakes(0, 8, false))
        assertEquals(listOf(3, 2, 1), listOf(20, 25, 26).map { Trail.flakes(it, 20, false) })
        val t = Trail(); t.note(1, 3, false); assertEquals(3, t.flakes(1, 3)); assertEquals(0, t.flakes(2, 3))
    }

    @Test fun `a full-screen ad comes only after some lanes, and not again for a while`() {
        val b = Breaks(first = 3, apart = 180); repeat(2) { b.finished() }; assertFalse(b.due(100)); b.finished(); assertTrue(b.due(100)); b.shown(100)
        b.finished(); assertFalse(b.due(279)); assertTrue(b.due(280)); assertFalse(Breaks(1, 0).due(999))
    }
}
