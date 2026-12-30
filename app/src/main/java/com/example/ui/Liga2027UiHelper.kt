package com.example.ui

import android.content.Context
import com.example.data.Club2027
import com.example.data.Liga2027Data

object Liga2027UiHelper {
    fun resolveCrestResId(context: Context, club: Club2027): Int {
        val exact = context.resources.getIdentifier(club.drawableName, "drawable", context.packageName)
        if (exact != 0) return exact
        return context.resources.getIdentifier("csir_crest", "drawable", context.packageName)
    }

    fun defaultClub(): Club2027 =
        Liga2027Data.clubs.firstOrNull { it.id == "independiente-rivadavia" }
            ?: Liga2027Data.clubs.first()
}
