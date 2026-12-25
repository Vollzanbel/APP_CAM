package com.retrocam.app.assistant

import androidx.compose.ui.graphics.ImageBitmap
import com.retrocam.app.recipe.StyleGoal

/** What the assistant is doing right now. */
data class AssistantStep(
    val text: String,
    val progress: Float,
    /** Time left in words, measured on this phone. */
    val remaining: String? = null,
)

/** Looks that were left out for now because this phone needs long for them. */
data class WaitingLooks(val count: Int, val duration: String)

/** Everything the assistant screen shows. */
data class AssistantState(
    val picture: ImageBitmap? = null,
    /** The picture is a photo from the phone, so it can also be edited. */
    val fromPhone: Boolean = false,
    /** Purpose chosen by the user; null lets the assistant guess. */
    val goal: StyleGoal? = null,
    val scene: SceneReading? = null,
    val step: AssistantStep? = null,
    val suggestions: List<StyleSuggestion> = emptyList(),
    val advice: List<ShootingAdvice> = emptyList(),
    /** The scene in every look, by combo id. */
    val pictures: Map<String, ImageBitmap> = emptyMap(),
    val error: String? = null,
    /** Number of all looks; the suggestions hold those that were tried so far. */
    val lookCount: Int = 0,
    val waiting: WaitingLooks? = null,
    /** Says what choosing a purpose changed, also when the best look stayed the same. */
    val goalNote: String? = null,
    /** What the user said about this reading; null when they have not judged it. */
    val judgedRight: Boolean? = null,
    val tally: AccuracyTally = AccuracyTally(),
) {
    /** What the assistant takes the picture for. */
    val mainGoal: StyleGoal? get() = scene?.let { StyleAssistant.mainGoal(it, goal) }
}
