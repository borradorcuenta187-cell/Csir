package com.example.data

import kotlin.random.Random

data class CupTeam2027(
    val id: String,
    val name: String,
    val shortName: String,
    val countryOrTier: String
)

data class CupTie2027(
    val id: String,
    val roundName: String,
    val home: CupTeam2027,
    val away: CupTeam2027,
    val neutralVenue: Boolean = true,
    val bothCrowdsActive: Boolean = true,
    val homeGoals: Int? = null,
    val awayGoals: Int? = null,
    val winner: CupTeam2027? = null
) {
    val played: Boolean get() = winner != null
}

data class CupBracketState2027(
    val title: String,
    val roundName: String,
    val ties: List<CupTie2027>,
    val champion: CupTeam2027? = null
) {
    fun playRound(focusedClubId: String, seed: Int = ties.size * 31 + roundName.length): CupBracketState2027 {
        if (champion != null) return this
        val rng = Random(seed)
        val playedTies = ties.map { tie ->
            if (tie.played) {
                tie
            } else {
                val hBoost = if (tie.home.id == focusedClubId) 1 else 0
                val aBoost = if (tie.away.id == focusedClubId) 1 else 0
                val hg = (rng.nextInt(0, 4) + hBoost).coerceAtMost(5)
                val ag = (rng.nextInt(0, 3) + aBoost).coerceAtMost(4)
                val win = when {
                    hg > ag -> tie.home
                    ag > hg -> tie.away
                    tie.home.id == focusedClubId -> tie.home
                    tie.away.id == focusedClubId -> tie.away
                    rng.nextBoolean() -> tie.home
                    else -> tie.away
                }
                tie.copy(homeGoals = hg, awayGoals = ag, winner = win)
            }
        }
        return copy(ties = playedTies)
    }

    fun advanceRound(): CupBracketState2027 {
        val winners = ties.mapNotNull { it.winner }
        if (winners.size < ties.size || winners.isEmpty()) return this
        if (winners.size == 1) return copy(champion = winners.first())
        val nextName = when {
            roundName == "Fase 2 / Octavos" -> "Cuartos"
            winners.size == 16 -> "Octavos"
            winners.size == 8 -> "Cuartos"
            winners.size == 4 -> "Semifinales"
            winners.size == 2 -> "Final"
            else -> "Ronda de ${winners.size}"
        }
        val nextTies = winners.chunked(2).mapIndexed { idx, pair ->
            val a = pair[0]
            val b = pair.getOrElse(1) { a }
            CupTie2027("${title}_${nextName}_$idx", nextName, a, b, true, true)
        }
        return CupBracketState2027(title = title, roundName = nextName, ties = nextTies)
    }
}

object Copa2027Engine {
    private fun club(id: String, fallbackName: String, fallbackShort: String, tag: String): CupTeam2027 {
        val found = Liga2027Data.clubs.firstOrNull { it.id == id }
        return if (found != null) {
            CupTeam2027(found.id, found.name, found.shortName, tag)
        } else {
            CupTeam2027(id, fallbackName, fallbackShort, tag)
        }
    }

    fun createLibertadores2027(): CupBracketState2027 {
        val pairs = listOf(
            club("independiente-rivadavia", "Independiente Rivadavia", "CSIR", "ARG") to CupTeam2027("the-strongest", "The Strongest", "STR", "BOL"),


Ctrl + C ls -1 app/src/main/java/com/example/data/*2027* app/src/main/java/com/example/engine3d/*2027* app/src/main/java/com/example/ui/*2027* app/src/main/java/com/example/ui/BanderazoOverlay.kt && git status -s


Ctrl + Cls -1 app/src/main/java/com/example/data/*2027* app/src/main/java/com/example/engine3d/*2027* app/src/main/java/com/example/ui/*2027* app/src/main/java/com/example/ui/BanderazoOverlay.kt && git status -s

