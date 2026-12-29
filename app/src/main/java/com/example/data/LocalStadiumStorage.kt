package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

class LocalStadiumStorage(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadStadium(): StadiumSave {
        val raw = prefs.getString(KEY_STADIUM, null) ?: return StadiumSave(id = "local")
        return try {
            val o = JSONObject(raw)
            StadiumSave(
                id = "local",
                userId = o.optString("userId", ""),
                stadiumName = o.optString("stadiumName", "Estadio Bautista Gargantini"),
                clubName = o.optString("clubName", "CSIR 1913"),
                budget = o.optLong("budget", 120_000L).coerceIn(0L, 1_000_000_000L),
                ticketPrice = o.optLong("ticketPrice", 22L).coerceIn(5L, 200L),
                fanHappiness = o.optLong("fanHappiness", 74L).coerceIn(0L, 100L),
                leagueTier = o.optLong("leagueTier", 1L).coerceIn(1L, 5L),
                standsLevel = o.optLong("standsLevel", 1L).coerceIn(1L, 5L),
                pitchLevel = o.optLong("pitchLevel", 1L).coerceIn(1L, 4L),
                lightsLevel = o.optLong("lightsLevel", 1L).coerceIn(1L, 4L),
                trainingLevel = o.optLong("trainingLevel", 1L).coerceIn(1L, 4L),
                commercialLevel = o.optLong("commercialLevel", 1L).coerceIn(1L, 4L),
                sponsorTier = o.optLong("sponsorTier", 0L).coerceIn(0L, 3L),
                matchesPlayed = o.optLong("matchesPlayed", 0L).coerceAtLeast(0L),
                matchesWon = o.optLong("matchesWon", 0L).coerceAtLeast(0L),
                goalsFor = o.optLong("goalsFor", 0L).coerceAtLeast(0L),
                goalsAgainst = o.optLong("goalsAgainst", 0L).coerceAtLeast(0L),
                lightingMode = LightingMode.fromRaw(o.optString("lightingMode", LightingMode.DAY.name)).name,
                updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
            )
        } catch (_: Exception) {
            StadiumSave(id = "local")
        }
    }

    fun saveStadium(save: StadiumSave) {
        val o = JSONObject().apply {
            put("userId", save.userId)
            put("stadiumName", save.stadiumName)
            put("clubName", save.clubName)
            put("budget", save.budget)
            put("ticketPrice", save.ticketPrice)
            put("fanHappiness", save.fanHappiness)
            put("leagueTier", save.leagueTier)
            put("standsLevel", save.standsLevel)
            put("pitchLevel", save.pitchLevel)
            put("lightsLevel", save.lightsLevel)
            put("trainingLevel", save.trainingLevel)
            put("commercialLevel", save.commercialLevel)
            put("sponsorTier", save.sponsorTier)
            put("matchesPlayed", save.matchesPlayed)
            put("matchesWon", save.matchesWon)
            put("goalsFor", save.goalsFor)
            put("goalsAgainst", save.goalsAgainst)
            put("lightingMode", LightingMode.fromRaw(save.lightingMode).name)
            put("updatedAtMs", System.currentTimeMillis())
        }
        prefs.edit().putString(KEY_STADIUM, o.toString()).apply()
    }

    fun loadMatches(): List<MatchRecord> {
        val raw = prefs.getString(KEY_MATCHES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<MatchRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    MatchRecord(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        userId = o.optString("userId", ""),
                        opponentName = o.optString("opponentName", "Rival FC"),
                        homeScore = o.optLong("homeScore", 0L),
                        awayScore = o.optLong("awayScore", 0L),
                        attendance = o.optLong("attendance", 0L),
                        revenue = o.optLong("revenue", 0L),
                        expenses = o.optLong("expenses", 0L),
                        netProfit = o.optLong("netProfit", 0L),
                        possession = o.optLong("possession", 50L),
                        shots = o.optLong("shots", 0L),
                        lightingMode = LightingMode.fromRaw(o.optString("lightingMode", LightingMode.DAY.name)).name,
                        createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis())))
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMatches(matches: List<MatchRecord>) {
        val arr = JSONArray()
        matches.take(25).forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id.ifBlank { UUID.randomUUID().toString() })
                    put("userId", m.userId)
                    put("opponentName", m.opponentName)
                    put("homeScore", m.homeScore)
                    put("awayScore", m.awayScore)
                    put("attendance", m.attendance)
                    put("revenue", m.revenue)
                    put("expenses", m.expenses)
                    put("netProfit", m.netProfit)
                    put("possession", m.possession)
                    put("shots", m.shots)
                    put("lightingMode", LightingMode.fromRaw(m.lightingMode).name)
                    put("createdAtMs", m.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_MATCHES, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "estadio_csir_local_save"
        private const val KEY_STADIUM = "stadium_save_json"
        private const val KEY_MATCHES = "match_history_json"
    }
}
