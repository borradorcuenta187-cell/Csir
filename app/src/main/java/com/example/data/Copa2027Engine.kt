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
            club("boca-juniors", "Boca Juniors", "CABJ", "ARG") to CupTeam2027("bolivar", "Bolívar", "BOL", "BOL"),
            club("river-plate", "River Plate", "CARP", "ARG") to CupTeam2027("colo-colo", "Colo-Colo", "CC", "CHI"),
            club("belgrano", "Belgrano", "BEL", "ARG") to CupTeam2027("palmeiras", "Palmeiras", "PAL", "BRA"),
            club("rosario-central", "Rosario Central", "CARC", "ARG") to CupTeam2027("flamengo", "Flamengo", "FLA", "BRA"),
            club("argentinos-juniors", "Argentinos Juniors", "AAAJ", "ARG") to CupTeam2027("penarol", "Peñarol", "PEN", "URU"),
            club("platense", "Platense", "CAP", "ARG") to CupTeam2027("olimpia", "Olimpia", "OLI", "PAR"),
            CupTeam2027("santos", "Santos", "SAN", "BRA") to CupTeam2027("atletico-nacional", "Atlético Nacional", "ATN", "COL")
        )
        return CupBracketState2027(
            title = "Copa Libertadores 2027",
            roundName = "Fase 2 / Octavos",
            ties = pairs.mapIndexed { idx, (h, a) -> CupTie2027("lib_$idx", "Fase 2 / Octavos", h, a, true, true) }
        )
    }

    fun createCopaArgentina2027(): CupBracketState2027 {
        val rawPairs = listOf(
            club("san-lorenzo", "San Lorenzo", "CASLA", "LPF") to CupTeam2027("kimberley", "Kimberley", "KIM", "FED"),
            club("instituto", "Instituto", "IACC", "LPF") to CupTeam2027("moron", "Deportivo Morón", "MOR", "PN"),
            club("velez-sarsfield", "Vélez Sarsfield", "CAVS", "LPF") to CupTeam2027("san-martin-f", "San Martín (F)", "SMF", "FED"),
            club("rosario-central", "Rosario Central", "CARC", "LPF") to CupTeam2027("douglas-haig", "Douglas Haig", "DH", "FED"),
            club("lanus", "Lanús", "CAL", "LPF") to CupTeam2027("olimpo", "Olimpo", "OLI", "FED"),
            club("defensa-y-justicia", "Defensa y Justicia", "DYJ", "LPF") to CupTeam2027("colon", "Colón (SF)", "COL", "PN"),
            club("deportivo-riestra", "Deportivo Riestra", "RIE", "LPF") to CupTeam2027("gimnasia-j", "Gimnasia (J)", "GYJ", "PN"),
            club("platense", "Platense", "CAP", "LPF") to CupTeam2027("berazategui", "Berazategui", "BER", "PC"),
            club("racing-club", "Racing Club", "RC", "LPF") to CupTeam2027("cipolletti", "Cipolletti", "CIP", "FED"),
            club("gimnasia-mendoza", "Gimnasia (M)", "GYE", "LPF") to CupTeam2027("midland", "Ferrocarril Midland", "MID", "PN"),
            club("sarmiento-junin", "Sarmiento (J)", "CAS", "LPF") to CupTeam2027("maipu", "Deportivo Maipú", "MAI", "PN"),
            club("gimnasia-lp", "Gimnasia (LP)", "GELP", "LPF") to CupTeam2027("excursionistas", "Excursionistas", "EXC", "PB"),
            club("belgrano", "Belgrano", "BEL", "LPF") to CupTeam2027("sacachispas", "Sacachispas", "SAC", "PC"),
            club("union", "Unión (SF)", "CAU", "LPF") to CupTeam2027("temperley", "Temperley", "TEM", "PN"),
            club("central-cordoba-sde", "Central Córdoba (SdE)", "CC", "LPF") to CupTeam2027("camioneros", "Dep. Camioneros", "CAM", "PB"),
            club("river-plate", "River Plate", "CARP", "LPF") to CupTeam2027("sol-america-f", "Sol de América (F)", "SOL", "FED"),
            club("boca-juniors", "Boca Juniors", "CABJ", "LPF") to CupTeam2027("atenas-rc", "Atenas (RC)", "ATE", "FED"),
            club("atletico-tucuman", "Atlético Tucumán", "CAT", "LPF") to CupTeam2027("ciudad-bolivar", "Ciudad de Bolívar", "BOL", "PN"),
            club("godoy-cruz", "Godoy Cruz", "GCAT", "LPF") to CupTeam2027("colegiales", "Colegiales", "COL", "PN"),
            club("talleres-cordoba", "Talleres (C)", "TAL", "LPF") to CupTeam2027("lujan", "Luján", "LUJ", "PC"),
            club("estudiantes-lp", "Estudiantes (LP)", "EDLP", "LPF") to CupTeam2027("arsenal", "Arsenal", "ARS", "PB"),
            CupTeam2027("aldosivi", "Aldosivi", "ALD", "PN") to CupTeam2027("almirante-brown", "Almirante Brown", "ALM", "PN"),
            club("independiente-rivadavia", "Independiente Rivadavia", "CSIR", "LPF") to CupTeam2027("tristan-suarez", "Tristán Suárez", "TSU", "PN"),
            club("independiente", "Independiente", "CAI", "LPF") to CupTeam2027("def-vr", "Def. de Belgrano (VR)", "DVR", "FED"),
            club("argentinos-juniors", "Argentinos Juniors", "AAAJ", "LPF") to CupTeam2027("sportivo-italiano", "Sportivo Italiano", "ITA", "PB"),
            club("barracas-central", "Barracas Central", "BAR", "LPF") to CupTeam2027("atlanta", "Atlanta", "ATL", "PN"),
            club("deportivo-madryn", "Deportivo Madryn", "CDM", "LPF") to CupTeam2027("gimnasia-tyr", "Gimnasia y Tiro (S)", "GYT", "PN"),
            club("banfield", "Banfield", "CAB", "LPF") to CupTeam2027("talleres-rde", "Talleres (RdE)", "TRE", "PB"),
            club("newells-old-boys", "Newell's Old Boys", "NOB", "LPF") to CupTeam2027("canuelas", "Cañuelas", "CAN", "PC"),
            club("tigre", "Tigre", "TIG", "LPF") to CupTeam2027("alvarado", "Alvarado", "ALV", "FED"),
            CupTeam2027("estudiantes-rc", "Estudiantes (RC)", "ERC", "PN") to CupTeam2027("ferro", "Ferro Carril Oeste", "FCO", "PN"),
            club("huracan", "Huracán", "CAH", "LPF") to CupTeam2027("gimnasia-ch", "Gimnasia (Ch)", "GCH", "FED")
        )
        return CupBracketState2027(
            title = "Copa Argentina 2027",
            roundName = "32avos",
            ties = rawPairs.mapIndexed { idx, (h, a) -> CupTie2027("ca_$idx", "32avos", h, a, true, true) }
        )
    }
}
