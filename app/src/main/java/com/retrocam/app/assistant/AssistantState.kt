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

/** A part of the picture the user pointed at; [answer] is null while the recognition looks at it. */
data class SpotQuestion(val part: PicturePart, val answer: PictureReading? = null)

/** A name the user has taught, with the pictures it was taught with. */
data class OwnName(val word: String, val examples: List<ImageBitmap>)

/** Looks that are tried once the user asks for them: the rest of the list on a slow phone, or a few more after it. */
data class WaitingLooks(val count: Int, val duration: String)

/** Everything the assistant screen shows. */
data class AssistantState(
    val picture: ImageBitmap? = null,
    /** The picture is a photo from the phone, so it can also be edited. */
    val fromPhone: Boolean = false,
    /** Purpose chosen by the user; null lets the assistant guess. */
    val goal: StyleGoal? = null,
    val scene: SceneReading? = null,
    val question: SpotQuestion? = null,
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
    /** The tally of the recognition the app had before; null when it was never judged. */
    val formerTally: AccuracyTally? = null,
    val ownNames: List<OwnName> = emptyList(),
    /** Thanks for a lesson, or says why it could not be kept. */
    val lessonNote: String? = null,
) {
    /** The reading the user is looking at: of the part they pointed at, or of the whole picture. */
    val shownReading: PictureReading? get() = question?.answer ?: scene?.reading

    /** What the assistant takes the picture for. */
    val mainGoal: StyleGoal? get() = scene?.let { StyleAssistant.mainGoal(it, goal) }
}
