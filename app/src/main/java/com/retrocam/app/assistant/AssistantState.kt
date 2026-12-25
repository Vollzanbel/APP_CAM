package com.retrocam.app.assistant

import androidx.compose.ui.graphics.ImageBitmap
import com.retrocam.app.recipe.StyleGoal

/** What the assistant is doing right now. */
data class AssistantStep(val text: String, val progress: Float)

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
)
