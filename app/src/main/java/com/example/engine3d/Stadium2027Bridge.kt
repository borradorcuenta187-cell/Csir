package com.example.engine3d

import com.example.data.Club2027
import com.example.data.Liga2027Data

data class ActiveMatchScene2027(
    val competitionLabel: String,
    val stadiumName: String,
    val homeClub: Club2027,
    val awayClub: Club2027?,
    val neutralVenue: Boolean,
    val bothCrowdsActive: Boolean = true
) {
    val homePrimaryRgba: FloatArray get() = argbLongToRgba(homeClub.primaryHex)
    val homeSecondaryRgba: FloatArray get() = argbLongToRgba(homeClub.secondaryHex)
    val awayPrimaryRgba: FloatArray
        get() = argbLongToRgba(awayClub?.primaryHex ?: homeClub.secondaryHex)
    val awaySecondaryRgba: FloatArray
        get() = argbLongToRgba(awayClub?.secondaryHex ?: homeClub.primaryHex)

    companion object {
        fun argbLongToRgba(hex: Long): FloatArray {
            val a = ((hex shr 24) and 255L).toFloat() / 255f
            val r = ((hex shr 16) and 255L).toFloat() / 255f
            val g = ((hex shr 8) and 255L).toFloat() / 255f
            val b = (hex and 255L).toFloat() / 255f
            return floatArrayOf(r, g, b, if (a <= 0f) 1f else a)
        }
    }
}

object Stadium2027Bridge {
    @Volatile
    var currentScene: ActiveMatchScene2027 = defaultScene()
        private set

    private fun defaultScene(): ActiveMatchScene2027 {
        val csir = Liga2027Data.clubs.firstOrNull { it.id == "independiente-rivadavia" }
            ?: Liga2027Data.clubs.first()
        return ActiveMatchScene2027(
            competitionLabel = "Liga Profesional 2027",
            stadiumName = csir.stadiumName,
            homeClub = csir,
            awayClub = null,
            neutralVenue = false,
            bothCrowdsActive = true
        )
    }

    fun selectClubStadium(club: Club2027) {
        currentScene = ActiveMatchScene2027(
            competitionLabel = "Liga Profesional 2027",
            stadiumName = club.stadiumName,
            homeClub = club,
            awayClub = null,
            neutralVenue = false,
            bothCrowdsActive = true
        )
    }

    fun selectMatchScene(
        competitionLabel: String,
        home: Club2027,
        away: Club2027,
        neutralVenue: Boolean = true,
        customStadiumName: String? = null
    ) {
        currentScene = ActiveMatchScene2027(
            competitionLabel = competitionLabel,
            stadiumName = customStadiumName ?: home.stadiumName,
            homeClub = home,
            awayClub = away,
            neutralVenue = neutralVenue,
            bothCrowdsActive = true
        )
    }
}
