package com.retrocam.app.assistant

import android.content.Context
import kotlinx.serialization.json.Json

/** Keeps the tally on the phone. Each recognition has its own; what the one before had reached stays for comparison. */
class AccuracyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("retrocam_accuracy", Context.MODE_PRIVATE)

    fun load(): AccuracyTally = read(KEY) ?: AccuracyTally()

    fun loadFormer(): AccuracyTally? = read(FORMER_KEY)?.takeIf { it.total > 0 }

    private fun read(key: String): AccuracyTally? = prefs.getString(key, null)
        ?.let { raw -> runCatching { Json.decodeFromString(AccuracyTally.serializer(), raw) }.getOrNull() }

    fun save(tally: AccuracyTally) {
        prefs.edit().putString(KEY, Json.encodeToString(AccuracyTally.serializer(), tally)).apply()
    }

    private companion object {
        const val KEY = "tally_words"
        const val FORMER_KEY = "tally"
    }
}
