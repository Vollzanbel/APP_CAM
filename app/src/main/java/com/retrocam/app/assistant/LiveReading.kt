package com.retrocam.app.assistant

/** What the AI mode shows over the moving camera picture. */
data class LiveReading(val things: List<FoundThing>, val subjects: List<FoundSubject>)

/**
 * Evens out the names over several camera pictures, so a word does not flicker when the recognition
 * wavers for a moment.
 */
class SteadyLabels {

    private var kept: Map<String, Float> = emptyMap()

    fun add(labels: List<PhotoLabel>): List<PhotoLabel> {
        val fresh = labels.associate { it.text to it.confidence }
        kept = (kept.keys + fresh.keys)
            .associateWith { name -> if (kept.isEmpty()) fresh.getValue(name) else (kept[name] ?: 0f) * (1f - NEW_SHARE) + (fresh[name] ?: 0f) * NEW_SHARE }
            .filterValues { it >= FORGOTTEN }
        return kept.map { (name, confidence) -> PhotoLabel(name, confidence) }
    }

    private companion object {
        const val NEW_SHARE = 0.6f
        const val FORGOTTEN = 0.15f
    }
}
