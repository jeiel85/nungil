package com.jeiel85.nungil.core

/**
 * Snow lane [number]: a field of six by six cells on which logs lie in the way of a sled. Logs and sled slide only along their length;
 * the sled lies across and is out when it reaches the right edge. Every lane was laid out beforehand and has a way out: [par] is the fewest slides it takes.
 * After the last lane they come again, turned upside down.
 */
class Lane(val number: Int) {
    /** The sled first, then the logs. */
    val pieces: List<Piece>
    /** Where each piece lies at the start: how far along its line it begins. */
    val start: IntArray
    val par: Int

    init {
        val turn = (number - 1) / LAYOUTS.size; val text = LAYOUTS[(number - 1) % LAYOUTS.size]
        par = text.substringBefore('|').toInt()
        val rows = text.substringAfter('|').chunked(SIDE).let { if (turn % 2 == 1) it.reversed() else it }
        // A piece is every cell with its letter: the sled is S, and comes first.
        val cells = HashMap<Char, ArrayList<Int>>()
        for ((y, row) in rows.withIndex()) for ((x, c) in row.withIndex()) if (c != '.') cells.getOrPut(c) { ArrayList() } += y * SIDE + x
        val order = cells.keys.sortedBy { if (it == 'S') ' ' else it }
        pieces = order.map { c -> val of = cells.getValue(c); val across = of.size == 1 || of[1] == of[0] + 1; Piece(across, if (across) of[0] / SIDE else of[0] % SIDE, of.size) }
        start = IntArray(order.size) { i -> val first = cells.getValue(order[i])[0]; if (pieces[i].across) first % SIDE else first / SIDE }
    }

    companion object {
        const val SIDE = 6
        /** The lanes, each as the fewest slides out and the field row by row: S the sled, a letter for each log, a dot for open snow. */
        val LAYOUTS = listOf(
            "3|..fff..cci...SSi..aa..ggddeh.bjjeh.b", "3|.ffhhhccciia.SS..aee..bb...dd.....gg", "3|gg..cc.fff....SS.a.eeeba.hh.bi.dddbi", "3|ccd...ffdee.SSd..g...aag.b.....b....",
            "4|..hhdd.iffb.ciSSb.ci.gaa...g...ee...", "4|hhb.....b.e.SSb.e.ff.cc....aa..dd.gg", "4|..cc..dddfb..SSfbe.....eaa.......ggg", "5|.f.ccd.fhhhdSSeb....eb..ggeaa..jjii.",
            "5|cgge..c.he..SShe..bf..aabfdii.b.d.jj", "5|c..affc..ah...SSh....ddd..ggbb..ee..", "6|.ddgg....ec..SSeci.h...i.h..ba.ff.ba", "6|..gd..h.gdaah.SS.ih..ffi....eb..cceb",
            "6|ijh...ijh...SSd...aadbkfgggbkf.ccee.", "7|.jjggg.ccchi.SSehi.ffe.d..aa.d..bbb.", "7|..aaa.....ffSS.igbd..igbd..ihheeecc.", "7|.iiiag...fag.SSf.edcch.ed..hbbd.....",
            "8|..eiiigge..f.SScbf...cb..ddhb..aah..", "8|hhh..j..g..jSSg...ccadbbffad.ekkii.e", "8|.eeg..h..gaahiSSb..iccbf..ddjf....jf", "9|.d.ee..daa..SS.gbjhh.gbj..cibj..ciff",
            "9|h.ddgghbbbccSSk..i.fkaai.f...e.fjj.e", "9|ieeaddibbah.c.SSh.c.....c...f.gg..f.", "10|llddd..bb..fSSac.fk.acjjk..iie.gghhe", "10|e....aeggg.aSS..bd.chhbd.c.fii...f..",
            "10|....dg.aa.dgSShjd.b.hjccbeellkffii.k", "11|kaaa..kdd..iSS..gifflcgijhlcbbjhleee", "11|ddde..hc.effhc.SSihggg.i....ba....ba", "11|eeccf..dddfb.hSSfb.h.i.....igg...aa.",
            "12|..cbbb..caa.SS.gi....giekhhffekddjjj", "12|f..cccf.eibbSSeida..ejda.hhj.g.....g", "12|aa.jff..cjiiSSceh...cehgbkk..gb..ddd", "12|le.aaaleg.m.SSgkm.jifkccjif..bdd.hhb",
            "13|dkkcc.d..e.hdSSe.hi.aaafi.b.gfjjb.g.", "13|kc....kc.fff.SShi.aa.higdeejjgd.bbb.", "13|...ggg..iid.SSbhd.c.bheac.bfeajjjf.a", "14|.ajj.mda..fmd.SSfmkcghh.kcgbee.iibll",
            "14|ff....ii...gjaSSbgjaecbgd.ecb.d.echh", "14|kg.ll.kgiideSScjdehhcjdea.bbb.a.ffmm", "15|jjckk.hhc.ii.fSSagef..agefdddgbbb...", "15|eehhh.kkffjdSS.bjdcccb.di.ggg.i.llaa",
            "15|kieeahki.jahSSfja.g.f.llg.ccdd..bbb.", "16|idff..ideeggSSb...l.bmkclhhmkcjj..aa", "16|bg.mmlbghh.lbSSfa.iddfa.i.ekcji.ekcj", "16|.aaafeggddfe..SSfh...llhcckjjhiik.bb",
            "17|.iiceedllc.bdSSckbd.ffkg..jhhgaajmm.", "17|..dd...jjjfg..SSfghhbefgc.beiic.aakk", "17|.dikk..dibjjSSebf.aaebflg.cc.lghhh.l", "18|kaa.llkgghh.SSj.efiij.ef.ccc.d..bb.d",
            "18|.jjjhgc.bbhgcSSlheffil.e..iddd.kkaa.", "18|gga....caiid.cSShdllf.hk..fbbk.eejjj", "19|i.dd.li.mgglSSmjc.aa.jce.bhhce.bkkff", "19|.jgggkdjeeekd.SSbinnm.bia.mhffallhcc",
            "19|mm.eedcc.fkdiSSfkbi.lhhbjjl..baaagg.", "20|hddbkfh.gbkfSSg..ieeeccimm..aa..jjll", "20|..ffmmjjggelSS.kelhhhkeib.aa.ibddcci", "20|kebba.ke.ha.SSlh.cddlijcg..ij.gfff..",
            "21|hgeellhgidddSSi..kcaa.mkc.jjmbfff..b", "21|kkkhh.abb.j.aSS.jfaiiccflm.eeglmdddg", "21|..bbhhjjjfflg.SSclg.eeciaadmci..dmkk", "22|kklc..j.lceej.SSi..bb.idffaaadhh.ggd")
    }
}
