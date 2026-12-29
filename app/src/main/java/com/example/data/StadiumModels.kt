package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToInt

enum class LightingMode(val labelEs: String) {
    DAY("Día"),
    SUNSET("Atardecer"),
    NIGHT("Nocturno");

    companion object {
        fun fromRaw(raw: String?): LightingMode =
            entries.firstOrNull { it.name == raw } ?: DAY
    }
}

enum class UpgradeCategory(
    val titleEs: String,
    val shortEs: String,
    val maxLevel: Int
) {
    STANDS("Gradas y Tribunas", "Gradas", 5),
    PITCH("Césped y Campo", "Césped", 4),
    LIGHTS("Torres de Luz", "Luz", 4),
    TRAINING("Entrenamiento", "Predio", 4),
    COMMERCIAL("Comercial y Park", "Comercial", 4)
}

enum class CameraPreset(val labelEs: String) {
    HERO("Aérea"),
    FROM_STANDS("Desde Tribuna"),
    EAST_CREST("Escudo"),
    NORTH_STAND("Tribuna"),
    PITCH("Césped"),
    TRAINING("Predio")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface CloudSyncStatus {
    data object LocalOnly : CloudSyncStatus
    data object Synced : CloudSyncStatus
    data object Saving : CloudSyncStatus
    data object Pending : CloudSyncStatus
    data class Error(val message: String) : CloudSyncStatus
}

@Keep
@IgnoreExtraProperties
data class StadiumSave(
    @DocumentId val id: String = "",
    val userId: String = "",
    val stadiumName: String = "Estadio Bautista Gargantini",
    val clubName: String = "CSIR 1913",
    val budget: Long = 120_000L,
    val ticketPrice: Long = 22L,
    val fanHappiness: Long = 74L,
    val leagueTier: Long = 1L,
    val standsLevel: Long = 1L,
    val pitchLevel: Long = 1L,
    val lightsLevel: Long = 1L,
    val trainingLevel: Long = 1L,
    val commercialLevel: Long = 1L,
    val sponsorTier: Long = 0L,
    val matchesPlayed: Long = 0L,
    val matchesWon: Long = 0L,
    val goalsFor: Long = 0L,
    val goalsAgainst: Long = 0L,
    val lightingMode: String = LightingMode.DAY.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val lightingEnum: LightingMode
        get() = LightingMode.fromRaw(lightingMode)

    fun levelFor(category: UpgradeCategory): Int = when (category) {
        UpgradeCategory.STANDS -> standsLevel.toInt().coerceIn(1, category.maxLevel)
        UpgradeCategory.PITCH -> pitchLevel.toInt().coerceIn(1, category.maxLevel)
        UpgradeCategory.LIGHTS -> lightsLevel.toInt().coerceIn(1, category.maxLevel)
        UpgradeCategory.TRAINING -> trainingLevel.toInt().coerceIn(1, category.maxLevel)
        UpgradeCategory.COMMERCIAL -> commercialLevel.toInt().coerceIn(1, category.maxLevel)
    }

    fun withLevel(category: UpgradeCategory, newLevel: Int): StadiumSave = when (category) {
        UpgradeCategory.STANDS -> copy(standsLevel = newLevel.toLong())
        UpgradeCategory.PITCH -> copy(pitchLevel = newLevel.toLong())
        UpgradeCategory.LIGHTS -> copy(lightsLevel = newLevel.toLong())
        UpgradeCategory.TRAINING -> copy(trainingLevel = newLevel.toLong())
        UpgradeCategory.COMMERCIAL -> copy(commercialLevel = newLevel.toLong())
    }

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "stadiumName" to stadiumName.take(50).ifBlank { "Estadio Bautista Gargantini" },
        "clubName" to clubName.take(40).ifBlank { "CSIR 1913" },
        "budget" to budget.coerceIn(0L, 1_000_000_000L),
        "ticketPrice" to ticketPrice.coerceIn(5L, 200L),
        "fanHappiness" to fanHappiness.coerceIn(0L, 100L),
        "leagueTier" to leagueTier.coerceIn(1L, 5L),
        "standsLevel" to standsLevel.coerceIn(1L, 5L),
        "pitchLevel" to pitchLevel.coerceIn(1L, 4L),
        "lightsLevel" to lightsLevel.coerceIn(1L, 4L),
        "trainingLevel" to trainingLevel.coerceIn(1L, 4L),
        "commercialLevel" to commercialLevel.coerceIn(1L, 4L),
        "sponsorTier" to sponsorTier.coerceIn(0L, 3L),
        "matchesPlayed" to matchesPlayed.coerceIn(0L, 100_000L),
        "matchesWon" to matchesWon.coerceIn(0L, 100_000L),
        "goalsFor" to goalsFor.coerceIn(0L, 500_000L),
        "goalsAgainst" to goalsAgainst.coerceIn(0L, 500_000L),
        "lightingMode" to LightingMode.fromRaw(lightingMode).name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "stadiumName" to stadiumName.take(50).ifBlank { "Estadio Bautista Gargantini" },
        "clubName" to clubName.take(40).ifBlank { "CSIR 1913" },
        "budget" to budget.coerceIn(0L, 1_000_000_000L),
        "ticketPrice" to ticketPrice.coerceIn(5L, 200L),
        "fanHappiness" to fanHappiness.coerceIn(0L, 100L),
        "leagueTier" to leagueTier.coerceIn(1L, 5L),
        "standsLevel" to standsLevel.coerceIn(1L, 5L),
        "pitchLevel" to pitchLevel.coerceIn(1L, 4L),
        "lightsLevel" to lightsLevel.coerceIn(1L, 4L),
        "trainingLevel" to trainingLevel.coerceIn(1L, 4L),
        "commercialLevel" to commercialLevel.coerceIn(1L, 4L),
        "sponsorTier" to sponsorTier.coerceIn(0L, 3L),
        "matchesPlayed" to matchesPlayed.coerceIn(0L, 100_000L),
        "matchesWon" to matchesWon.coerceIn(0L, 100_000L),
        "goalsFor" to goalsFor.coerceIn(0L, 500_000L),
        "goalsAgainst" to goalsAgainst.coerceIn(0L, 500_000L),
        "lightingMode" to LightingMode.fromRaw(lightingMode).name,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val opponentName: String = "",
    val homeScore: Long = 0L,
    val awayScore: Long = 0L,
    val attendance: Long = 0L,
    val revenue: Long = 0L,
    val expenses: Long = 0L,
    val netProfit: Long = 0L,
    val possession: Long = 50L,
    val shots: Long = 0L,
    val lightingMode: String = LightingMode.DAY.name,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "opponentName" to opponentName.take(50).ifBlank { "Rival FC" },
        "homeScore" to homeScore.coerceIn(0L, 30L),
        "awayScore" to awayScore.coerceIn(0L, 30L),
        "attendance" to attendance.coerceIn(0L, 100_000L),
        "revenue" to revenue.coerceIn(0L, 50_000_000L),
        "expenses" to expenses.coerceIn(0L, 50_000_000L),
        "netProfit" to netProfit.coerceIn(-50_000_000L, 50_000_000L),
        "possession" to possession.coerceIn(0L, 100L),
        "shots" to shots.coerceIn(0L, 100L),
        "lightingMode" to LightingMode.fromRaw(lightingMode).name,
        "createdAt" to FieldValue.serverTimestamp()
    )
}

data class UpgradeDetail(
    val category: UpgradeCategory,
    val level: Int,
    val title: String,
    val description: String,
    val cost: Long,
    val impactLabel: String
)

data class SponsorOffer(
    val tier: Int,
    val name: String,
    val perMatchBonus: Long,
    val requiredPrestige: Int,
    val colorHex: Long
)

data class OpponentClub(
    val name: String,
    val shortCode: String,
    val rating: Int,
    val primaryColor: Int,
    val secondaryColor: Int,
    val striped: Boolean = true,
    val shortsColor: Int = 0xFFF8FAFC.toInt()
)

object StadiumEconomy {

    val sponsors: List<SponsorOffer> = listOf(
        SponsorOffer(0, "Sin patrocinador", 0L, 0, 0xFF6E82A3),
        SponsorOffer(1, "Bodegas de Cuyo", 18_000L, 15, 0xFF38BDF8),
        SponsorOffer(2, "Andes Energía", 42_000L, 42, 0xFF1CB864),
        SponsorOffer(3, "Banco Libertadores", 90_000L, 72, 0xFFF5B700)
    )

    val opponents: List<OpponentClub> = listOf(
        OpponentClub(
            name = "Godoy Cruz Antonio Tomba",
            shortCode = "GCAT",
            rating = 68,
            primaryColor = 0xFF0077CC.toInt(),
            secondaryColor = 0xFFFFFFFF.toInt(),
            striped = true,
            shortsColor = 0xFFFFFFFF.toInt()
        ),
        OpponentClub(
            name = "Gimnasia y Esgrima de Mendoza",
            shortCode = "GYE",
            rating = 64,
            primaryColor = 0xFF14181F.toInt(),
            secondaryColor = 0xFFFFFFFF.toInt(),
            striped = true,
            shortsColor = 0xFF14181F.toInt()
        ),
        OpponentClub(
            name = "Deportivo Maipú",
            shortCode = "CDM",
            rating = 61,
            primaryColor = 0xFFD92B2B.toInt(),
            secondaryColor = 0xFFFFFFFF.toInt(),
            striped = true,
            shortsColor = 0xFFFFFFFF.toInt()
        ),
        OpponentClub(
            name = "Huracán Las Heras",
            shortCode = "HLH",
            rating = 58,
            primaryColor = 0xFFFFFFFF.toInt(),
            secondaryColor = 0xFFDC2626.toInt(),
            striped = false,
            shortsColor = 0xFFDC2626.toInt()
        )
    )

    fun capacity(save: StadiumSave): Int = when (save.standsLevel.toInt()) {
        1 -> 14_500
        2 -> 22_000
        3 -> 31_000
        4 -> 42_000
        else -> 54_000
    }

    fun squadRating(save: StadiumSave): Int {
        val base = 62
        val trainingBonus = (save.trainingLevel.toInt() - 1) * 7
        val pitchBonus = (save.pitchLevel.toInt() - 1) * 3
        val winBonus = (save.matchesWon.toInt().coerceAtMost(20)) / 3
        return (base + trainingBonus + pitchBonus + winBonus).coerceIn(58, 97)
    }

    fun prestige(save: StadiumSave): Int {
        val totalLevels = save.pitchLevel + save.lightsLevel +
            save.trainingLevel + save.commercialLevel - 4L
        val maxLevels = 12f
        val facilityScore = (totalLevels.toFloat() / maxLevels) * 70f
        val happinessScore = (save.fanHappiness.toFloat() / 100f) * 18f
        val winsScore = (save.matchesWon.toFloat().coerceAtMost(12f) / 12f) * 12f
        return (facilityScore + happinessScore + winsScore).roundToInt().coerceIn(5, 100)
    }

    fun leagueName(tier: Long): String = when (tier.toInt()) {
        1 -> "Primera Nacional"
        2 -> "Liga Profesional"
        3 -> "Copa Sudamericana"
        4 -> "Copa Libertadores"
        else -> "Mundial de Clubes"
    }

    fun maintenanceCost(save: StadiumSave): Long {
        return 8_000L +
            save.standsLevel * 4_500L +
            save.pitchLevel * 2_800L +
            save.lightsLevel * 2_200L +
            save.trainingLevel * 3_500L +
            save.commercialLevel * 2_000L
    }

    fun optimalTicketPrice(save: StadiumSave): Int {
        return (18 + prestige(save) * 0.48f).roundToInt().coerceIn(15, 72)
    }

    fun estimatedAttendanceRate(save: StadiumSave): Float {
        val optimal = optimalTicketPrice(save).toFloat()
        val price = save.ticketPrice.toFloat()
        val ratio = price / optimal
        val demandFactor = when {
            ratio <= 0.75f -> 1.0f
            ratio <= 1.05f -> 0.96f - (ratio - 0.75f) * 0.25f
            ratio <= 1.45f -> 0.88f - (ratio - 1.05f) * 0.95f
            else -> (0.50f - (ratio - 1.45f) * 0.65f).coerceAtLeast(0.18f)
        }
        val happinessBoost = 0.65f + (save.fanHappiness / 100f) * 0.35f
        val lightsBonus = if (save.lightingEnum == LightingMode.NIGHT) {
            0.04f * (save.lightsLevel.toInt() - 1).coerceAtLeast(0)
        } else 0f
        return (demandFactor * happinessBoost + lightsBonus).coerceIn(0.18f, 1.0f)
    }

    fun estimatedAttendance(save: StadiumSave): Int =
        (capacity(save) * estimatedAttendanceRate(save)).roundToInt()

    fun concessionPerFan(save: StadiumSave): Double =
        2.4 + (save.commercialLevel.toInt() - 1) * 1.9

    fun sponsorBonus(save: StadiumSave): Long =
        sponsors.firstOrNull { it.tier == save.sponsorTier.toInt() }?.perMatchBonus ?: 0L

    fun tvBonus(save: StadiumSave): Long {
        val nightMult = if (save.lightingEnum == LightingMode.NIGHT) 1.35 else 1.0
        val base = 12_000L + save.lightsLevel * 8_500L + save.leagueTier * 7_500L
        return (base * nightMult).toLong()
    }

    fun estimatedMatchRevenue(save: StadiumSave): Long {
        val fans = estimatedAttendance(save)
        val tickets = fans * save.ticketPrice
        val concessions = (fans * concessionPerFan(save)).toLong()
        return tickets + concessions + sponsorBonus(save) + tvBonus(save)
    }

    fun upgradeCost(category: UpgradeCategory, currentLevel: Int): Long {
        if (currentLevel >= category.maxLevel) return 0L
        val table = when (category) {
            UpgradeCategory.STANDS -> listOf(85_000L, 185_000L, 360_000L, 640_000L)
            UpgradeCategory.PITCH -> listOf(45_000L, 110_000L, 240_000L)
            UpgradeCategory.LIGHTS -> listOf(55_000L, 130_000L, 260_000L)
            UpgradeCategory.TRAINING -> listOf(70_000L, 165_000L, 320_000L)
            UpgradeCategory.COMMERCIAL -> listOf(60_000L, 145_000L, 290_000L)
        }
        return table.getOrElse(currentLevel - 1) { 500_000L }
    }

    fun upgradeDetail(save: StadiumSave, category: UpgradeCategory): UpgradeDetail {
        val level = save.levelFor(category)
        val cost = upgradeCost(category, level)
        val (title, desc, impact) = when (category) {
            UpgradeCategory.STANDS -> when (level) {
                1 -> Triple("Ampliar Cabecera Oeste", "Levanta tribuna de hormigón azul detrás del arco oeste.", "+7.500 lugares")
                2 -> Triple("Bandeja Superior CSIR", "Agrega segundo anillo sobre la tribuna norte 1913.", "+9.000 lugares")
                3 -> Triple("Techo Platea Completa", "Cubre platea sur con cubierta metálica y palcos VIP.", "+11.000 lugares")
                4 -> Triple("Catedral 360°", "Cierra las esquinas y techado perimetral completo.", "+12.000 lugares")
                else -> Triple("Capacidad Máxima", "El Gargantini luce como un coloso continental.", "54.000 lugares")
            }
            UpgradeCategory.PITCH -> when (level) {
                1 -> Triple("Corte Rayado Pro", "Césped esmeralda drenado con franjas de estadio.", "+3 Valoración")
                2 -> Triple("Híbrido Europeo", "Cartelería LED y césped de alta precisión.", "+3 Val. / -Fatiga")
                3 -> Triple("Alfombra Mundial", "Drenaje subterráneo, redes tensadas y brillo pro.", "+3 Val. / +Moral")
                else -> Triple("Césped Elite", "Superficie impecable digna de final continental.", "Nivel Máximo")
            }
            UpgradeCategory.LIGHTS -> when (level) {
                1 -> Triple("Reforzado Halógeno", "Duplica paneles LED en las 4 torres blancas.", "+$8.5k TV/partido")
                2 -> Triple("Torres HD Nocturnas", "Iluminación de transmisión 4K y haces de luz.", "+$8.5k TV / +Público")
                3 -> Triple("Estadio Luminaria", "Aros cenitales y espectáculo nocturno total.", "+$8.5k TV / +Moral")
                else -> Triple("Luz Continental", "Máxima luminosidad para noches mágicas.", "Nivel Máximo")
            }
            UpgradeCategory.TRAINING -> when (level) {
                1 -> Triple("Cancha Auxiliar y Gimnasio", "Construye el edificio del club junto al predio.", "+7 Valoración")
                2 -> Triple("Academia Juvenil", "Suma canchas reducidas para futuras estrellas.", "+7 Valoración")
                3 -> Triple("Centro de Alto Rendimiento", "Domo táctico cubierto de élite mundial.", "+7 Valoración")
                else -> Triple("Predio de Élite", "Cantera y preparación física de nivel mundial.", "Nivel Máximo")
            }
            UpgradeCategory.COMMERCIAL -> when (level) {
                1 -> Triple("Estacionamiento y Tienda", "Plaza de acceso, autos y fan shop oficial.", "+$1.9/hincha")
                2 -> Triple("Pantalla Gigante LED", "Marcador panorámico en cabecera este.", "+$1.9/hincha")
                3 -> Triple("Museo CSIR 1913", "Pabellón histórico y corredor gastronómico.", "+$1.9/hincha")
                else -> Triple("Polo Comercial", "Ingresos máximos por día de partido.", "Nivel Máximo")
            }
        }
        return UpgradeDetail(category, level, title, desc, cost, impact)
    }

    fun formatMoney(amount: Long): String {
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            abs >= 1_000_000L -> String.format("%s$%.2fM", sign, abs / 1_000_000.0)
            abs >= 1_000L -> String.format("%s$%,d", sign, abs).replace(',', '.')
            else -> "$sign$$abs"
        }
    }

    fun formatNumber(value: Int): String = String.format("%,d", value).replace(',', '.')

    fun pickOpponent(save: StadiumSave): OpponentClub {
        return opponents[save.matchesPlayed.toInt() % opponents.size]
    }
}
