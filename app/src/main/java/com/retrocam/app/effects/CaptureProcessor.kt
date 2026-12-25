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
    ) = PhotoSession(assets, colourTables, source, rotationDegrees, mirrorHorizontal, viewportWidth, viewportHeight)

    /** One photo, one look. */
    fun process(
        sourceBitmap: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontal: Boolean,
        viewportWidth: Int,
        viewportHeight: Int,
        recipe: FinalRecipe,
        /** Date for the date stamp as yymmdd; null stamps today. */
        dateYmd: Int? = null,
    ): Bitmap = open(sourceBitmap, rotationDegrees, mirrorHorizontal, viewportWidth, viewportHeight).use { it.render(recipe, dateYmd = dateYmd) }
}
