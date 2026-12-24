package com.jeiel85.nungil.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.jeiel85.nungil.core.Lane
import com.jeiel85.nungil.core.Piece
import kotlin.math.floor

/** The time of day a lane lies in. */
class Hour(val name: String, ground: Long, snow: Long, ink: Long) { val ground = Color(ground); val snow = Color(snow); val ink = Color(ink) }
val HOURS = listOf(Hour("아침 눈길", 0xFFE3EEF6, 0xFFF8FBFD, 0xFF2C4257), Hour("한낮 눈길", 0xFFDCEBEA, 0xFFF6FBFA, 0xFF27443F), Hour("노을 눈길", 0xFFF4E3DA, 0xFFFDF6F1, 0xFF5A3428), Hour("달밤 눈길", 0xFF182338, 0xFF2B3A57, 0xFFE6ECF7))
val Lane.hour get() = HOURS[(number - 1) % HOURS.size]
private val BARK = listOf(0xFF9A6B43, 0xFF8A5E3B, 0xFFA7764B).map { Color(it) }

/** Where the cells of a lane's field lie in [area]; the same for the screen and the touches. */
class Field(val lane: Lane, area: Rect, most: Float) {
    /** A split screen can leave no room at all; the cells are then small, never of no size. */
    val cell = minOf(area.width / (Lane.SIDE + .7f), area.height / (Lane.SIDE + .5f), most).coerceAtLeast(4f)
    val left = area.center.x - Lane.SIDE * cell / 2 - cell * .15f
    val top = area.center.y - Lane.SIDE * cell / 2
    val board = Rect(left, top, left + Lane.SIDE * cell, top + Lane.SIDE * cell)
    /** The cell under [p], as its place in the field counted row by row; null beside the field. */
    fun cellAt(p: Offset): Int? {
        val x = floor((p.x - left) / cell).toInt(); val y = floor((p.y - top) / cell).toInt()
        return if (x in 0 until Lane.SIDE && y in 0 until Lane.SIDE) y * Lane.SIDE + x else null
    }
    /** Where [piece] lies on the screen when it begins [at] cells along its line; [at] need not be whole while the piece slides. */
    fun rect(piece: Piece, at: Float) = if (piece.across) Rect(Offset(left + at * cell, top + piece.line * cell), Size(piece.long * cell, cell)) else Rect(Offset(left + piece.line * cell, top + at * cell), Size(cell, piece.long * cell))
}

/** The snowy field with its way out at the right of the sled's row. */
fun DrawScope.field(field: Field, hour: Hour) {
    val c = field.cell; val rim = c * .16f; val b = field.board; val way = field.lane.pieces[0].line
    val bank = lerp(hour.snow, hour.ink, .22f)
    drawRoundRect(lerp(bank, Color.Black, .12f), b.topLeft - Offset(rim, rim - c * .08f), Size(b.width + rim * 2, b.height + rim * 2), CornerRadius(c * .3f))
    drawRoundRect(bank, b.topLeft - Offset(rim, rim), Size(b.width + rim * 2, b.height + rim * 2), CornerRadius(c * .3f))
    drawRoundRect(hour.snow, b.topLeft, b.size, CornerRadius(c * .16f))
    // The way out: the bank is open there, and two tracks lead on.
    val y = b.top + way * c
    drawRect(hour.snow, Offset(b.right - 1f, y + c * .06f), Size(rim + c * .9f, c * .88f))
    for (k in listOf(.28f, .72f)) drawLine(hour.ink.copy(alpha = .14f), Offset(b.right - c * .2f, y + c * k), Offset(b.right + rim + c * .85f, y + c * k), c * .05f, StrokeCap.Round)
    // Faint dimples where the cells meet, so that a slide can be counted in cells.
    for (gy in 1 until Lane.SIDE) for (gx in 1 until Lane.SIDE) drawCircle(hour.ink.copy(alpha = .08f), c * .035f, Offset(b.left + gx * c, b.top + gy * c))
}

/** A log lying in [rect], with snow on it; [seed] varies its bark. */
fun DrawScope.log(rect: Rect, across: Boolean, seed: Int, hour: Hour, alpha: Float = 1f) {
    val s = minOf(rect.width, rect.height); if (s <= 0f) return
    val body = rect.deflate(s * .09f); val round = CornerRadius(s * .3f); val bark = BARK[seed.mod(BARK.size)]
    drawRoundRect(lerp(bark, Color.Black, .35f).copy(alpha = alpha), body.topLeft + Offset(0f, s * .07f), body.size, round)
    drawRoundRect(bark.copy(alpha = alpha), body.topLeft, body.size, round)
    val grain = lerp(bark, Color.Black, .18f).copy(alpha = alpha); val face = lerp(bark, Color.White, .45f).copy(alpha = alpha)
    if (across) {
        for (k in listOf(.42f, .64f)) drawLine(grain, Offset(body.left + s * .3f, body.top + body.height * k), Offset(body.right - s * .3f, body.top + body.height * k), s * .035f, StrokeCap.Round)
        // The cut face at the right end, with a ring.
        drawOval(face, Offset(body.right - s * .3f, body.top + s * .08f), Size(s * .22f, body.height - s * .16f)); drawOval(grain, Offset(body.right - s * .24f, body.top + s * .2f), Size(s * .1f, body.height - s * .4f), style = Stroke(s * .025f))
        drawRoundRect(lerp(hour.snow, Color.White, .5f).copy(alpha = alpha), body.topLeft + Offset(s * .12f, -s * .02f), Size(body.width - s * .5f, s * .2f), CornerRadius(s * .1f))
    } else {
        for (k in listOf(.4f, .62f)) drawLine(grain, Offset(body.left + body.width * k, body.top + s * .3f), Offset(body.left + body.width * k, body.bottom - s * .3f), s * .035f, StrokeCap.Round)
        drawOval(face, Offset(body.left + s * .08f, body.bottom - s * .3f), Size(body.width - s * .16f, s * .22f)); drawOval(grain, Offset(body.left + s * .2f, body.bottom - s * .24f), Size(body.width - s * .4f, s * .1f), style = Stroke(s * .025f))
        drawRoundRect(lerp(hour.snow, Color.White, .5f).copy(alpha = alpha), body.topLeft + Offset(s * .1f, -s * .02f), Size(body.width - s * .2f, s * .24f), CornerRadius(s * .1f))
    }
}

/** The sled in [rect], its nose to the right, a parcel on its back. */
fun DrawScope.sled(rect: Rect, alpha: Float = 1f) {
    val s = rect.height; if (s <= 0f || alpha <= 0f) return
    val body = Rect(rect.left + s * .12f, rect.top + s * .2f, rect.right - s * .16f, rect.bottom - s * .2f)
    val wood = Color(0xFF6E4527).copy(alpha = alpha); val red = Color(0xFFE2574C)
    // The runners, a little longer than the seat and turned up at the nose.
    for (y in listOf(rect.top + s * .17f, rect.bottom - s * .17f)) { drawLine(wood, Offset(rect.left + s * .08f, y), Offset(rect.right - s * .12f, y), s * .07f, StrokeCap.Round); drawCircle(wood, s * .05f, Offset(rect.right - s * .08f, y)) }
    drawRoundRect(lerp(red, Color.Black, .3f).copy(alpha = alpha), body.topLeft + Offset(0f, s * .06f), body.size, CornerRadius(s * .16f))
    drawRoundRect(red.copy(alpha = alpha), body.topLeft, body.size, CornerRadius(s * .16f))
    for (k in listOf(.33f, .66f)) drawLine(lerp(red, Color.White, .3f).copy(alpha = alpha), Offset(body.left + s * .12f, body.top + body.height * k), Offset(body.right - s * .12f, body.top + body.height * k), s * .03f, StrokeCap.Round)
    // The parcel.
    val p = Rect(Offset(body.left + s * .14f, body.center.y - s * .17f), Size(s * .34f, s * .34f))
    drawRoundRect(Color(0xFF5BA66C).copy(alpha = alpha), p.topLeft, p.size, CornerRadius(s * .05f))
    drawLine(Color(0xFFF2C14E).copy(alpha = alpha), Offset(p.center.x, p.top), Offset(p.center.x, p.bottom), s * .05f); drawLine(Color(0xFFF2C14E).copy(alpha = alpha), Offset(p.left, p.center.y), Offset(p.right, p.center.y), s * .05f)
}

/** A lane as it lay at the start, as a picture for the album. */
fun portrait(lane: Lane, side: Int = 420) = ImageBitmap(side, side).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(side.toFloat(), side.toFloat())) {
        val field = Field(lane, Rect(0f, 0f, side.toFloat(), side.toFloat()).deflate(side * .02f), side.toFloat())
        field(field, lane.hour)
        for (i in lane.pieces.indices.reversed()) { val r = field.rect(lane.pieces[i], lane.start[i].toFloat()); if (i == 0) sled(r) else log(r, lane.pieces[i].across, i, lane.hour) }
    }
}
