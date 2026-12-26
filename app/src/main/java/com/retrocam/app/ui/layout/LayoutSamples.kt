package com.retrocam.app.ui.layout

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.retrocam.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Photos for the small pictures in the list of layouts. They are decoded once and stay as long as the app does. */
private object LayoutSamples {

    /** Kodachromes of the 1940s from the Library of Congress; nobody holds rights to them. */
    private val files = listOf(
        R.drawable.sample_1,
        R.drawable.sample_2,
        R.drawable.sample_3,
        R.drawable.sample_4,
        R.drawable.sample_5,
        R.drawable.sample_6,
        R.drawable.sample_7,
        R.drawable.sample_8,
        R.drawable.sample_9,
    )

    var decoded: List<ImageBitmap> = emptyList()
        private set

    fun load(context: Context): List<ImageBitmap> {
        if (decoded.isEmpty()) {
            // Their pixels are pixels, however dense the screen is.
            val options = BitmapFactory.Options().apply { inScaled = false }
            decoded = files.mapNotNull { BitmapFactory.decodeResource(context.resources, it, options)?.asImageBitmap() }
        }
        return decoded
    }
}

/** Empty for the first moment after the start of the app. */
@Composable
fun rememberLayoutSamples(): List<ImageBitmap> {
    val context = LocalContext.current
    var samples by remember { mutableStateOf(LayoutSamples.decoded) }
    LaunchedEffect(context) { if (samples.isEmpty()) samples = withContext(Dispatchers.IO) { LayoutSamples.load(context) } }
    return samples
}
