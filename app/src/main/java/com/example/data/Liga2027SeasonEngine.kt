package com.example.data

import kotlin.math.roundToInt
import kotlin.random.Random

data class FixtureMatch2027(
    val matchday: Int,
    val tournamentPhase: String,
    val home: Club2027,
    val away: Club2027,
    val crowd: MatchCrowdSetup,
    val homeGoals: Int? = null,
    val awayGoals: Int? = null
) {
    val played: Boolean get() = homeGoals != null && awayGoals != null
}

data class AnnualRow2027(
    val club: Club2027,
    val played: Int = 0,
    val won: Int = 0,
    val drawn: Int = 0,
    val lost: Int = 0,
    val goalsFor: Int = 0,
    val goalsAgainst: Int = 0,
    val points: Int = 0
) {
    val goalDiff: Int get() = goalsFor - goalsAgainst
}

data class AverageRow2027(
    val club: Club2027,
    val totalPoints: Int,
    val seasonsCount: Int
) {
    val average: Double
        get() = if (seasonsCount <= 0) 0.0 else totalPoints.toDouble() / seasonsCount.toDouble()

    val formattedAverage: String
        get() {
            val scaled = (average * 1000.0).roundToInt()
            val whole = scaled / 1000
            val frac = (scaled % 1000).toString().padStart(3, '0')
            return "$whole.$frac"
        }
}

class Liga2027SeasonState(
    val matches: List<FixtureMatch2027>,
    val currentMatchday: Int = 1
) {
    fun matchesForDay(day: Int): List<FixtureMatch2027> =
        matches.filter { it.matchday == day }

    fun playMatchday(day: Int, focusedClubId: String, seed: Int = day * 97): Liga2027SeasonState {
        val rng = Random(seed)
        val updated = matches.map { match ->
            if (match.matchday != day || match.played) {
                match
            } else {
                val homeBoost = if (match.home.id == focusedClubId) 1 else 0
                val awayBoost = if (match.away.id == focusedClubId) 1 else 0
                val hg = (rng.nextInt(0, 4) + homeBoost).coerceAtMost(5)
                val ag = (rng.nextInt(0, 3) + awayBoost).coerceAtMost(4)
                match.copy(homeGoals = hg, awayGoals = ag)
            }
        }
        val nextDay = (day + 1).coerceAtMost(Liga2027Data.LIGA_MATCHDAYS)
        return Liga2027SeasonState(updated, nextDay)
    }

    fun annualTable(): List<AnnualRow2027> {
        val map = Liga2027Data.clubs.associate { it.id to AnnualRow2027(it) }.toMutableMap()
        matches.filter { it.played }.forEach { m ->
            val hg = m.homeGoals ?: return@forEach
            val ag = m.awayGoals ?: return@forEach
            val h = map.getValue(m.home.id)
            val a = map.getValue(m.away.id)
            val (hPts, aPts) = when {
                hg > ag -> 3 to 0
                hg < ag -> 0 to 3
                else -> 1 to 1
            }
            map[m.home.id] = h.copy(
                played = h.played + 1,
                won = h.won + if (hg > ag) 1 else 0,
                drawn = h.drawn + if (hg == ag) 1 else 0,
                lost = h.lost + if (hg < ag) 1 else 0,
                goalsFor = h.goalsFor + hg,
                goalsAgainst = h.goalsAgainst + ag,
                points = h.points + hPts
            )
            map[m.away.id] = a.copy(
                played = a.played + 1,
                won = a.won + if (ag > hg) 1 else 0,
                drawn = a.drawn + if (hg == ag) 1 else 0,
                lost = a.lost + if (ag < hg) 1 else 0,
                goalsFor = a.goalsFor + ag,
                goalsAgainst = a.goalsAgainst + hg,
                points = a.points + aPts
            )
        }
        return map.values.sortedWith(
            compareByDescending<AnnualRow2027> { it.points }
                .thenByDescending { it.goalDiff }
                .thenByDescending { it.goalsFor }
                .thenBy { it.club.name }
        )
    }

    fun averagesTable(): List<AverageRow2027> {
        val annualByClub = annualTable().associateBy { it.club.id }
        return Liga2027Data.clubs.map { club ->
            val (basePts, baseSeasons) = Liga2027SeasonEngine.historicalBase(club.id)
            val current = annualByClub[club.id]
            val extraSeason = if ((current?.played ?: 0) > 0) 1 else 0
            val totalSeasons = (baseSeasons + extraSeason).coerceAtLeast(1)
            val totalPts = basePts + (current?.points ?: 0)
            AverageRow2027(club = club, totalPoints = totalPts, seasonsCount = totalSeasons)
        }.sortedWith(
            compareByDescending<AverageRow2027> { it.average }
                .thenByDescending { it.totalPoints }
                .thenBy { it.club.name }
        )
    }
}

object Liga2027SeasonEngine {
    private val newlyPromoted2027 = setOf("godoy-cruz", "deportivo-madryn")

    fun historicalBase(clubId: String): Pair<Int, Int> {
        if (clubId in newlyPromoted2027) return 0 to 0
        val hash = clubId.fold(0) { acc, ch -> acc + ch.code }
        return (78 + (hash % 48)) to 2
    }

    fun createInitialSeason(): Liga2027SeasonState {
        val teams = Liga2027Data.clubs
        val n = teams.size
        val rotation = teams.toMutableList()
        val allMatches = mutableListOf<FixtureMatch2027>()

        for (round in 0 until (n - 1)) {
            val matchday = round + 1
            val phase = if (matchday <= Liga2027Data.APERTURA_END_MATCHDAY) "Apertura" else "Clausura"
            for (i in 0 until (n / 2)) {
                val t1 = rotation[i]
                val t2 = rotation[n - 1 - i]
                val (home, away) = if ((round + i) % 2 == 0) t1 to t2 else t2 to t1
                allMatches.add(
                    FixtureMatch2027(
                        matchday = matchday,
                        tournamentPhase = phase,
                        home = home,
                        away = away,
                        crowd = Liga2027Data.buildAwayMatchCrowd(home, away)
                    )
                )
            }
            val last = rotation.removeAt(rotation.lastIndex)
            rotation.add(1, last)
        }

        allMatches.filter { it.matchday == 1 }.forEach { first ->
            allMatches.add(
                FixtureMatch2027(
                    matchday = Liga2027Data.LIGA_MATCHDAYS,
                    tournamentPhase = "Clausura",
                    home = first.away,
                    away = first.home,
                    crowd = Liga2027Data.buildAwayMatchCrowd(first.away, first.home)
                )
            )
        }
        return Liga2027SeasonState(matches = allMatches, currentMatchday = 1)
    }
}
