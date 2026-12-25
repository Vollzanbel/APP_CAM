package com.retrocam.app.assistant

import android.content.Context
import kotlinx.serialization.json.Json

/** Keeps the tally on the phone. */
class AccuracyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("retrocam_accuracy", Context.MODE_PRIVATE)

    fun load(): AccuracyTally = prefs.getString(KEY, null)
        ?.let { raw -> runCatching { Json.decodeFromString(AccuracyTally.serializer(), raw) }.getOrNull() }
        ?: AccuracyTally()

    fun save(tally: AccuracyTally) {
        prefs.edit().putString(KEY, Json.encodeToString(AccuracyTally.serializer(), tally)).apply()
    }

    private companion object {
        const val KEY = "tally"
    }
}
