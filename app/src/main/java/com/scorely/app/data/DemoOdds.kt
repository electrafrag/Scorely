package com.scorely.app.data

import kotlin.math.abs
import kotlin.random.Random

/** Simulated bookmaker prices for demo matches. Clearly marked as demo in the UI. */
object DemoOdds {
    private fun price(p: Double, margin: Double): Double =
        (Math.round(maxOf(1.01, 1.0 / (p * margin)) * 100) / 100.0)

    fun attach(m: Match): Match {
        val r = Random(m.id * 31L + 7)
        val football = m.sport == Sport.FOOTBALL
        val strength = 0.3 + r.nextDouble() * 0.4
        val draw = if (football) 0.2 + r.nextDouble() * 0.1 else 0.0
        val home = (1 - draw) * strength
        val away = (1 - draw) * (1 - strength)
        val margin = 1.07

        var line: String? = null
        var overUnder: Double? = null
        if (m.sport == Sport.BASKETBALL) {
            val spread = (abs(strength - 0.5) * 24).toInt() + 0.5
            line = "${if (strength > 0.5) m.home.name else m.away.name} -$spread"
            overUnder = 195.5 + r.nextInt(30)
        }
        return m.copy(
            odds = Odds(
                provider = "DemoBook",
                home = price(home, margin),
                draw = if (football) price(draw, margin) else null,
                away = price(away, margin),
                line = line,
                overUnder = overUnder,
                demo = true,
            ),
        )
    }

    /** Three fictional bookmakers with slightly different prices, so the comparison table can be previewed. */
    fun books(m: Match): List<BookOdds> {
        val o = m.odds ?: return emptyList()
        val r = Random(m.id * 17L + 3)
        fun jitter(v: Double?): Double? = v?.let { Math.round(maxOf(1.01, it * (1 + (r.nextDouble() - 0.5) * 0.08)) * 100) / 100.0 }
        return listOf("DemoBook", "SampleBet", "MockOdds").map { BookOdds(it, jitter(o.home), jitter(o.draw), jitter(o.away)) }
    }
}
