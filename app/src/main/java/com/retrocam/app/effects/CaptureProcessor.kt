package com.retrocam.app.effects

import android.content.Context
import android.graphics.Bitmap
import com.retrocam.app.recipe.FinalRecipe

/** Gives finished photos their look in full resolution, with the same shader as the live picture of [EffectEngine]. */
class CaptureProcessor(context: Context, private val colourTables: (String) -> CubeLut? = { null }) {

    private val assets = context.applicationContext.assets

    /** Keeps [source] on the graphics chip for several looks. By default the photo keeps its position and shape. */
    fun open(
        source: Bitmap,
        rotationDegrees: Int = 0,
        mirrorHorizontal: Boolean = false,
        viewportWidth: Int = source.width,
        viewportHeight: Int = source.height,
        /** Decides where dust lies on this photo; the same number always leaves the same marks. */
        marks: Int = 0,
        /** What the same film has seen before this photo, and how all of it comes together. */
        earlier: List<EarlierPhoto> = emptyList(),
        mix: ExposureMix = ExposureMix.EVEN,
    ) = PhotoSession(assets, colourTables, source, rotationDegrees, mirrorHorizontal, viewportWidth, viewportHeight, marks, earlier, mix)

    /** One photo, one look. */
    fun process(
        sourceBitmap: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontal: Boolean,
        viewportWidth: Int,
        viewportHeight: Int,
        recipe: FinalRecipe,
        /** What the date stamp shows; null stands for this moment. */
        taken: StampTime? = null,
        marks: Int = System.nanoTime().toInt(),
        earlier: List<EarlierPhoto> = emptyList(),
        mix: ExposureMix = ExposureMix.EVEN,
    ): Bitmap = open(sourceBitmap, rotationDegrees, mirrorHorizontal, viewportWidth, viewportHeight, marks, earlier, mix).use { it.render(recipe, taken = taken) }
}
