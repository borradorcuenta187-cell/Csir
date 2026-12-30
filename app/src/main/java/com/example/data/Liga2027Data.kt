package com.example.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class Competition2027 {
    PRIMERA_NACIONAL,
    LIGA_PROFESIONAL_2027,
    COPA_LIBERTADORES_2027,
    COPA_ARGENTINA_2027
}

data class Club2027(
    val id: String,
    val drawableName: String,
    val name: String,
    val shortName: String,
    val stadiumName: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val gridRow: Int,
    val gridCol: Int,
    val libertadores2027Stage: String? = null
)

data class MatchCrowdSetup(
    val homeClub: Club2027,
    val awayClub: Club2027,
    val homeStandActive: Boolean = true,
    val neutralAwayStandActive: Boolean = true
)

data class BanderazoFrame(
    val active: Boolean,
    val matchInProgress: Boolean,
    val blueSmokeDensity: Float,
    val fireworksFromBothEnds: Boolean,
    val crowdJumpY: Float,
    val crowdSwayX: Float
)

object Liga2027Data {
    const val BANDERAZO_FIREWORKS_MS: Long = 14_000L
    const val LIGA_MATCHDAYS: Int = 30
    const val APERTURA_END_MATCHDAY: Int = 15
    const val CLAUSURA_START_MATCHDAY: Int = 16
    const val PLAYOFF_TEAMS: Int = 16
    const val RELEGATED_TEAMS: Int = 2

    val clubs: List<Club2027> = listOf(
        Club2027("argentinos-juniors", "escudo_argentinos_juniors", "Argentinos Juniors", "AAAJ", "Diego Armando Maradona", 0xFFD32F2F, 0xFFFFFFFF, 0, 0, "GRUPOS"),
        Club2027("atletico-tucuman", "escudo_atletico_tucuman", "Atlético Tucumán", "CAT", "Monumental José Fierro", 0xFF4FC3F7, 0xFFFFFFFF, 0, 1),
        Club2027("banfield", "escudo_banfield", "Banfield", "CAB", "Florencio Sola", 0xFF2E7D32, 0xFFFFFFFF, 0, 2),
        Club2027("barracas-central", "escudo_barracas_central", "Barracas Central", "BAR", "Claudio «Chiqui» Tapia", 0xFFC62828, 0xFFFFFFFF, 0, 3),
        Club2027("belgrano", "escudo_belgrano", "Belgrano", "BEL", "Julio César Villagra", 0xFF29B6F6, 0xFFFFFFFF, 0, 4, "GRUPOS"),
        Club2027("boca-juniors", "escudo_boca_juniors", "Boca Juniors", "CABJ", "Alberto J. Armando", 0xFF0D47A1, 0xFFFFD600, 0, 5, "GRUPOS"),
        Club2027("central-cordoba-sde", "escudo_central_cordoba_sde", "Central Córdoba (SdE)", "CC", "Único Madre de Ciudades", 0xFF111111, 0xFFFFFFFF, 1, 0),
        Club2027("defensa-y-justicia", "escudo_defensa_y_justicia", "Defensa y Justicia", "DYJ", "Norberto «Tito» Tomaghello", 0xFF2E7D32, 0xFFFFEB3B, 1, 1),
        Club2027("deportivo-madryn", "escudo_deportivo_madryn", "Deportivo Madryn", "CDM", "Abel Sastre", 0xFFFFD600, 0xFF111111, 1, 2),
        Club2027("deportivo-riestra", "escudo_deportivo_riestra", "Deportivo Riestra", "RIE", "Guillermo Laza", 0xFF111111, 0xFFFFFFFF, 1, 3),
        Club2027("estudiantes-lp", "escudo_estudiantes_lp", "Estudiantes (LP)", "EDLP", "Jorge Luis Hirschi", 0xFFD32F2F, 0xFFFFFFFF, 1, 4),
        Club2027("gimnasia-lp", "escudo_gimnasia_lp", "Gimnasia y Esgrima (LP)", "GELP", "Juan Carmelo Zerillo", 0xFF0D47A1, 0xFFFFFFFF, 1, 5),
        Club2027("gimnasia-mendoza", "escudo_gimnasia_mendoza", "Gimnasia y Esgrima (M)", "GYE", "Víctor Antonio Legrotaglie", 0xFF111111, 0xFFFFFFFF, 2, 0),
        Club2027("godoy-cruz", "escudo_godoy_cruz", "Godoy Cruz", "GCAT", "Feliciano Gambarte", 0xFF1565C0, 0xFFFFFFFF, 2, 1),
        Club2027("huracan", "escudo_huracan", "Huracán", "CAH", "Tomás Adolfo Ducó", 0xFFFFFFFF, 0xFFD32F2F, 2, 2),
        Club2027("independiente", "escudo_independiente", "Independiente", "CAI", "Libertadores de América - Ricardo Enrique Bochini", 0xFFC62828, 0xFFFFFFFF, 2, 3),
        Club2027("instituto", "escudo_instituto", "Instituto", "IACC", "Juan Domingo Perón", 0xFFD32F2F, 0xFFFFFFFF, 2, 4),
        Club2027("lanus", "escudo_lanus", "Lanús", "CAL", "Ciudad de Lanús - Néstor Díaz Pérez", 0xFF6A1B2A, 0xFFFFFFFF, 2, 5),
        Club2027("newells-old-boys", "escudo_newells_old_boys", "Newell's Old Boys", "NOB", "Marcelo Bielsa", 0xFFC62828, 0xFF111111, 3, 0),
        Club2027("platense", "escudo_platense", "Platense", "CAP", "Ciudad de Vicente López", 0xFF4E342E, 0xFFFFFFFF, 3, 1, "GRUPOS"),
        Club2027("racing-club", "escudo_racing_club", "Racing Club", "RC", "Presidente Perón", 0xFF4FC3F7, 0xFFFFFFFF, 3, 2),
        Club2027("river-plate", "escudo_river_plate", "River Plate", "CARP", "Mâs Monumental", 0xFFFFFFFF, 0xFFD32F2F, 3, 3, "GRUPOS"),
        Club2027("rosario-central", "escudo_rosario_central", "Rosario Central", "CARC", "Gigante de Arroyito", 0xFF0D47A1, 0xFFFFD600, 3, 4, "GRUPOS"),
        Club2027("san-lorenzo", "escudo_san_lorenzo", "San Lorenzo", "CASLA", "Pedro Bidegain", 0xFF1565C0, 0xFFC62828, 3, 5),
        Club2027("sarmiento-junin", "escudo_sarmiento_junin", "Sarmiento (J)", "CAS", "Eva Perón", 0xFF2E7D32, 0xFFFFFFFF, 4, 0),
        Club2027("independiente-rivadavia", "escudo_independiente_rivadavia", "Independiente Rivadavia", "CSIR", "Bautista Gargantini", 0xFF0D47A1, 0xFFFFFFFF, 4, 1, "FASE_2"),
        Club2027("talleres-cordoba", "escudo_talleres_cordoba", "Talleres (C)", "CAT", "Mario Alberto Kempes", 0xFF0D47A1, 0xFFFFFFFF, 4, 2),
        Club2027("tigre", "escudo_tigre", "Tigre", "TIG", "José Dellagiovanna", 0xFF1565C0, 0xFFD32F2F, 4, 3),
        Club2027("union", "escudo_union", "Unión", "CAU", "15 de Abril", 0xFFD32F2F, 0xFFFFFFFF, 4, 4),
        Club2027("velez-sarsfield", "escudo_velez_sarsfield", "Vélez Sarsfield", "CAVS", "José Amalfitani", 0xFFFFFFFF, 0xFF0D47A1, 4, 5)
    )

    val libertadoresArgentineClubs: List<Club2027>
        get() = clubs.filter { it.libertadores2027Stage != null }

    fun canPromoteToPrimera(finishedFirst: Boolean, wonReducido: Boolean): Boolean =
        finishedFirst || wonReducido

    fun buildAwayMatchCrowd(home: Club2027, away: Club2027): MatchCrowdSetup =
        MatchCrowdSetup(
            homeClub = home,
            awayClub = away,
            homeStandActive = true,
            neutralAwayStandActive = true
        )

    fun sampleBanderazo(elapsedMs: Long, supporterIndex: Int): BanderazoFrame {
        val safeElapsed = elapsedMs.coerceAtLeast(0L)
        val fireworksActive = safeElapsed <= BANDERAZO_FIREWORKS_MS
        val jump = -abs(sin(safeElapsed * 0.011 + supporterIndex * 0.25)) * 10.0
        val sway = sin(safeElapsed * 0.0055 + (PI * 0.0)) * 8.0
        return BanderazoFrame(
            active = true,
            matchInProgress = false,
            blueSmokeDensity = 1.0f,
            fireworksFromBothEnds = fireworksActive,
            crowdJumpY = jump.toFloat(),
            crowdSwayX = sway.toFloat()
        )
    }
}
