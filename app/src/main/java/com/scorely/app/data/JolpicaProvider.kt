package com.scorely.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate

/** Free Formula 1 data from the Jolpica (Ergast-compatible) API. No key needed. */
object JolpicaProvider {
    private const val BASE = "https://api.jolpi.ca/ergast/f1"

    private suspend fun get(path: String): JSONObject = withContext(Dispatchers.IO) {
        val c = URL("$BASE/$path").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Scorely/0.2")
        try {
            if (c.responseCode !in 200..299) throw IOException("F1 data error ${c.responseCode}")
            JSONObject(c.inputStream.bufferedReader().readText()).getJSONObject("MRData")
        } finally {
            c.disconnect()
        }
    }

    suspend fun load(): RacingData = coroutineScope {
        val schedule = async { get("current.json?limit=100") }
        val drivers = async { get("current/driverstandings.json") }
        val teams = async { get("current/constructorstandings.json") }
        val last = async { runCatching { get("current/last/results.json") }.getOrNull() }

        val raceTable = schedule.await().getJSONObject("RaceTable")
        val season = raceTable.optString("season").toIntOrNull() ?: LocalDate.now().year
        val races = raceTable.optJSONArray("Races")
        val calendar = (0 until (races?.length() ?: 0)).map { race(races!!.getJSONObject(it)) }

        val driverList = drivers.await().optJSONObject("StandingsTable")
            ?.optJSONArray("StandingsLists")?.optJSONObject(0)?.optJSONArray("DriverStandings")
        val driverStandings = (0 until (driverList?.length() ?: 0)).map { i ->
            val o = driverList!!.getJSONObject(i)
            val d = o.getJSONObject("Driver")
            DriverStanding(
                o.optInt("position"),
                "${d.optString("givenName")} ${d.optString("familyName")}",
                d.optString("code").ifBlank { d.optString("familyName").take(3).uppercase() },
                o.optJSONArray("Constructors")?.optJSONObject(0)?.optString("name").orEmpty(),
                o.optString("points").toFloatOrNull() ?: 0f,
                o.optInt("wins"),
            )
        }

        val teamList = teams.await().optJSONObject("StandingsTable")
            ?.optJSONArray("StandingsLists")?.optJSONObject(0)?.optJSONArray("ConstructorStandings")
        val teamStandings = (0 until (teamList?.length() ?: 0)).map { i ->
            val o = teamList!!.getJSONObject(i)
            TeamStanding(
                o.optInt("position"),
                o.getJSONObject("Constructor").optString("name"),
                o.optString("points").toFloatOrNull() ?: 0f,
                o.optInt("wins"),
            )
        }

        val lastRace = last.await()?.optJSONObject("RaceTable")?.optJSONArray("Races")?.optJSONObject(0)
        val lastResult = lastRace?.let { r ->
            val res = r.optJSONArray("Results")
            RaceResult(
                race(r),
                (0 until (res?.length() ?: 0)).map { i ->
                    val o = res!!.getJSONObject(i)
                    val d = o.getJSONObject("Driver")
                    val pos = o.optInt("position")
                    ResultRow(
                        pos,
                        "${d.optString("givenName")} ${d.optString("familyName")}",
                        d.optString("code").ifBlank { d.optString("familyName").take(3).uppercase() },
                        o.optJSONObject("Constructor")?.optString("name").orEmpty(),
                        o.optInt("grid"),
                        o.optJSONObject("Time")?.optString("time")?.ifBlank { null } ?: o.optString("status"),
                        o.optString("points").toFloatOrNull() ?: 0f,
                        o.optString("status"),
                    )
                },
            )
        }
        RacingData(season, calendar, driverStandings, teamStandings, lastResult)
    }

    private fun ts(o: JSONObject?): Long? {
        o ?: return null
        val d = o.optString("date")
        if (d.isBlank()) return null
        val t = o.optString("time").ifBlank { "12:00:00Z" }
        return runCatching { Instant.parse("${d}T$t").toEpochMilli() }.getOrNull()
    }

    private fun race(o: JSONObject): RaceWeekend {
        val circuit = o.getJSONObject("Circuit")
        val loc = circuit.getJSONObject("Location")
        val sessions = mutableListOf<RaceSession>()
        listOf(
            "FirstPractice" to "Practice 1",
            "SecondPractice" to "Practice 2",
            "ThirdPractice" to "Practice 3",
            "SprintQualifying" to "Sprint Qualifying",
            "SprintShootout" to "Sprint Shootout",
            "Sprint" to "Sprint",
            "Qualifying" to "Qualifying",
        ).forEach { (key, label) ->
            ts(o.optJSONObject(key))?.let { sessions += RaceSession(label, it) }
        }
        val raceMs = ts(o) ?: 0L
        sessions += RaceSession("Race", raceMs)
        return RaceWeekend(
            o.optInt("round"),
            o.optString("raceName"),
            circuit.optString("circuitName"),
            loc.optString("locality"),
            loc.optString("country"),
            sessions.sortedBy { it.startMillis },
            raceMs,
        )
    }
}
