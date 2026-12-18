package com.scorely.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/** Simulated race calendar, results and standings (clearly labelled as demo in the UI). */
object DemoRacing {
    private class T(val name: String, val drivers: List<String>)

    private val f1 = listOf(
        T("McLaren", listOf("Lando Norris", "Oscar Piastri")),
        T("Ferrari", listOf("Charles Leclerc", "Lewis Hamilton")),
        T("Red Bull", listOf("Max Verstappen", "Yuki Tsunoda")),
        T("Mercedes", listOf("George Russell", "Kimi Antonelli")),
        T("Aston Martin", listOf("Fernando Alonso", "Lance Stroll")),
        T("Alpine", listOf("Pierre Gasly", "Franco Colapinto")),
        T("Williams", listOf("Alexander Albon", "Carlos Sainz")),
        T("Racing Bulls", listOf("Liam Lawson", "Isack Hadjar")),
        T("Haas", listOf("Esteban Ocon", "Oliver Bearman")),
        T("Sauber", listOf("Nico Hulkenberg", "Gabriel Bortoleto")),
    )
    private val motogp = listOf(
        T("Ducati Lenovo", listOf("Marc Marquez", "Francesco Bagnaia")),
        T("Aprilia Racing", listOf("Jorge Martin", "Marco Bezzecchi")),
        T("Red Bull KTM", listOf("Pedro Acosta", "Brad Binder")),
        T("Monster Yamaha", listOf("Fabio Quartararo", "Alex Rins")),
        T("Honda HRC", listOf("Joan Mir", "Luca Marini")),
        T("VR46 Ducati", listOf("Fabio Di Giannantonio", "Franco Morbidelli")),
        T("Gresini Ducati", listOf("Alex Marquez", "Fermin Aldeguer")),
    )

    private class Track(val name: String, val circuit: String, val city: String, val country: String)

    private val f1Tracks = listOf(
        Track("Bahrain Grand Prix", "Bahrain International Circuit", "Sakhir", "Bahrain"),
        Track("Saudi Arabian Grand Prix", "Jeddah Corniche Circuit", "Jeddah", "Saudi Arabia"),
        Track("Miami Grand Prix", "Miami International Autodrome", "Miami", "USA"),
        Track("Monaco Grand Prix", "Circuit de Monaco", "Monte Carlo", "Monaco"),
        Track("Spanish Grand Prix", "Circuit de Barcelona-Catalunya", "Barcelona", "Spain"),
        Track("British Grand Prix", "Silverstone Circuit", "Silverstone", "UK"),
        Track("Italian Grand Prix", "Autodromo Nazionale Monza", "Monza", "Italy"),
    )
    private val motoTracks = listOf(
        Track("Qatar Grand Prix", "Lusail International Circuit", "Lusail", "Qatar"),
        Track("Spanish Grand Prix", "Circuito de Jerez", "Jerez", "Spain"),
        Track("French Grand Prix", "Le Mans", "Le Mans", "France"),
        Track("Italian Grand Prix", "Mugello Circuit", "Scarperia", "Italy"),
        Track("Dutch TT", "TT Circuit Assen", "Assen", "Netherlands"),
        Track("British Grand Prix", "Silverstone Circuit", "Silverstone", "UK"),
        Track("Aragon Grand Prix", "MotorLand Aragon", "Alcaniz", "Spain"),
    )

    private val f1Points = listOf(25, 18, 15, 12, 10, 8, 6, 4, 2, 1)
    private val motoPoints = listOf(25, 20, 16, 13, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1)

    private fun code(name: String) = name.substringAfterLast(' ').take(3).uppercase()

    fun load(sport: Sport): RacingData {
        val moto = sport == Sport.MOTOGP
        val teams = if (moto) motogp else f1
        val tracks = if (moto) motoTracks else f1Tracks
        val zone = ZoneId.systemDefault()
        val seed = if (moto) 77 else 33
        val r = Random(seed)

        val today = LocalDate.now(zone)
        var nextSunday = today.plusDays(1)
        while (nextSunday.dayOfWeek != DayOfWeek.SUNDAY) nextSunday = nextSunday.plusDays(1)

        fun ms(date: LocalDate, h: Int, m: Int) = date.atTime(LocalTime.of(h, m)).atZone(zone).toInstant().toEpochMilli()

        fun weekend(i: Int, round: Int, sunday: LocalDate): RaceWeekend {
            val t = tracks[i % tracks.size]
            val fri = sunday.minusDays(2)
            val sat = sunday.minusDays(1)
            val sessions = if (moto) listOf(
                RaceSession("Practice 1", ms(fri, 10, 45)),
                RaceSession("Practice 2", ms(fri, 15, 0)),
                RaceSession("Qualifying", ms(sat, 10, 50)),
                RaceSession("Sprint", ms(sat, 15, 0)),
                RaceSession("Race", ms(sunday, 14, 0)),
            ) else listOf(
                RaceSession("Practice 1", ms(fri, 12, 30)),
                RaceSession("Practice 2", ms(fri, 16, 0)),
                RaceSession("Practice 3", ms(sat, 11, 30)),
                RaceSession("Qualifying", ms(sat, 15, 0)),
                RaceSession("Race", ms(sunday, 15, 0)),
            )
            return RaceWeekend(round, t.name, t.circuit, t.city, t.country, sessions, sessions.last().startMillis)
        }

        val calendar = (0..5).map { weekend(it + 1, 9 + it, nextSunday.plusDays(14L * it)) }
        val lastWeekend = weekend(0, 8, nextSunday.minusDays(14))

        val entries = teams.flatMap { t -> t.drivers.map { it to t.name } }
        val strength = entries.associate { it.first to r.nextFloat() }
        val ranked = entries.sortedByDescending { strength[it.first] }

        val pointsTable = if (moto) motoPoints else f1Points
        val drivers = ranked.mapIndexed { i, (name, team) ->
            DriverStanding(i + 1, name, code(name), team, (260f * (1f - i / ranked.size.toFloat()) * (0.6f + strength.getValue(name) * 0.4f)).toInt().toFloat(), maxOf(0, 7 - i * 2))
        }.sortedByDescending { it.points }.mapIndexed { i, d -> d.copy(pos = i + 1) }
        val teamStandings = drivers.groupBy { it.team }
            .map { (team, ds) -> Triple(team, ds.sumOf { it.points.toDouble() }.toFloat(), ds.sumOf { it.wins }) }
            .sortedByDescending { it.second }
            .mapIndexed { i, t -> TeamStanding(i + 1, t.first, t.second, t.third) }

        val rr = Random(seed + 1)
        val finishing = entries.shuffled(rr).sortedByDescending { strength.getValue(it.first) + rr.nextFloat() * 0.4f }
        var gap = 0.0
        val rows = finishing.mapIndexed { i, (name, team) ->
            gap += 2.0 + rr.nextDouble() * 6
            ResultRow(
                i + 1, name, code(name), team, (1..entries.size).random(rr),
                if (i == 0) (if (moto) "40:12.345" else "1:31:44.208") else "+%.3f".format(gap),
                pointsTable.getOrElse(i) { 0 }.toFloat(), "Finished",
            )
        }
        return RacingData(today.year, calendar, drivers, teamStandings, RaceResult(lastWeekend, rows))
    }
}
