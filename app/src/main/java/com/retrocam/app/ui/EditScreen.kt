package com.retrocam.app.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.available
import com.retrocam.app.recipe.comboOf
import com.retrocam.app.recipe.look
import com.retrocam.app.storage.PhotoImportMath
import com.retrocam.app.storage.PhotoImporter
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.bodyPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Gives a photo from the phone the look of a camera, lens, and film. The result is a new file; the
 * original is only read. Choices made here do not change the camera screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun EditScreen(
    photo: Uri,
    /** When the gallery entry was made, for photos whose file does not say when they were taken. */
    galleryTimeMillis: Long?,
    catalog: RecipeCatalog,
    start: LookIds,
    startStrength: LookStrength,
    favorites: FavoriteIds,
    onToggleFavorite: (FavoriteCategory, String) -> Unit,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val importer = remember(context) { PhotoImporter(context) }
    val processor = remember(context) { CaptureProcessor(context) }
    val saver = remember(context) { PhotoSaver(context) }
    // One at a time: quick choices must not pile up several GPU jobs.
    val renderDispatcher = remember { Dispatchers.Default.limitedParallelism(1) }

    var ids by rememberSaveable(stateSaver = LookIdsSaver) { mutableStateOf(catalog.available(start)) }
    var ownIds by rememberSaveable(stateSaver = LookIdsSaver) { mutableStateOf(catalog.available(start)) }
    var strength by rememberSaveable(stateSaver = LookStrengthSaver) { mutableStateOf(startStrength) }
    var dateStamp by rememberSaveable { mutableStateOf(false) }
    var pickerTab by rememberSaveable { mutableStateOf<PickerTab?>(PickerTab.COMBO) }
    var dial by rememberSaveable { mutableStateOf(Dial.COMBO) }
    var showEffect by remember { mutableStateOf(false) }

    fun choose(next: LookIds) {
        ids = next
        if (catalog.comboOf(next) == null) ownIds = next
    }

    val look = LookChoice(
        catalog = catalog,
        camera = catalog.cameras.firstOrNull { it.id == ids.camera },
        lens = catalog.lenses.firstOrNull { it.id == ids.lens },
        film = catalog.films.firstOrNull { it.id == ids.film },
        strength = strength,
        favorites = favorites,
        onCamera = { choose(ids.copy(camera = it.id)) },
        onLens = { choose(ids.copy(lens = it.id)) },
        onFilm = { choose(ids.copy(film = it.id)) },
        onCombo = { choose(it.look) },
        onOwn = { choose(ownIds) },
        onStrength = { strength = it },
        onFavorite = onToggleFavorite,
    )
    val recipe = remember(ids, strength, dateStamp, catalog) { look.recipe().copy(dateStampEnabled = dateStamp) }

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var takenOn by remember { mutableStateOf<Int?>(null) }
    var hasLook by remember { mutableStateOf(false) }
    var picture by remember { mutableStateOf(EditPicture(working = OPENING)) }
    var saving by remember { mutableStateOf(false) }

    // The whole photo is kept, so its own size is also the output shape.
    fun render(bitmap: Bitmap): Bitmap = processor.process(
        sourceBitmap = bitmap,
        rotationDegrees = 0,
        mirrorHorizontal = false,
        viewportWidth = bitmap.width,
        viewportHeight = bitmap.height,
        recipe = recipe,
        dateYmd = takenOn,
    )

    LaunchedEffect(photo) {
        val loaded = withContext(Dispatchers.IO) {
            takenOn = importer.takenOn(photo) ?: galleryTimeMillis?.let(PhotoImportMath::dateYmd)
            hasLook = importer.hasRetroCamLook(photo)
            importer.load(photo, PhotoImporter.PREVIEW_PIXELS)
        }
        source = loaded
        picture = if (loaded == null) {
            EditPicture(error = "Foto ini tidak bisa dibuka. Pilih foto lain.")
        } else {
            EditPicture(original = loaded.asImageBitmap(), working = APPLYING)
        }
    }

    LaunchedEffect(source, recipe) {
        val bitmap = source ?: return@LaunchedEffect
        // Several quick choices are worked out once, for the last one.
        delay(RENDER_DELAY_MS)
        picture = picture.copy(working = APPLYING)
        val result = withContext(renderDispatcher) { runCatching { render(bitmap) } }
        picture = result.fold(
            onSuccess = { picture.copy(edited = it.asImageBitmap(), working = null, error = null) },
            onFailure = { picture.copy(working = null, error = "Gaya ini gagal diterapkan. Coba pilihan lain.") },
        )
    }

    fun save() {
        if (saving || source == null) return
        saving = true
        picture = picture.copy(working = "Menyimpan foto baru")
        scope.launch {
            val saved = withContext(renderDispatcher) {
                runCatching {
                    val full = importer.load(photo, PhotoImporter.FULL_PIXELS) ?: error("Foto asli tidak bisa dibaca")
                    val edited = try {
                        render(full)
                    } finally {
                        full.recycle()
                    }
                    try {
                        val metadata = RecipeExifMetadata.fromSpecs(look.camera, look.lens, look.film, look.strength)
                        saver.saveJpeg(edited, metadata = metadata).getOrThrow()
                    } finally {
                        edited.recycle()
                    }
                }
            }
            saving = false
            picture = picture.copy(working = null)
            saved.fold(
                onSuccess = {
                    Toast.makeText(context, "Foto baru tersimpan. Foto asli tetap ada.", Toast.LENGTH_LONG).show()
                    onSaved()
                },
                onFailure = { t ->
                    Toast.makeText(context, "Gagal menyimpan: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                },
            )
        }
    }

    BackHandler(enabled = saving || pickerTab != null || showEffect) {
        if (!saving) {
            if (pickerTab != null) pickerTab = null else showEffect = false
        }
    }

    val open = { choice: Dial ->
        val list = choice.list
        if (list != null) pickerTab = list else if (choice == Dial.EFFECT) showEffect = !showEffect
    }
    val listHeight = if (configuration.screenHeightDp < SMALL_SCREEN_DP) 236.dp else 312.dp
    Box(modifier = Modifier.fillMaxSize().bodyPaint().systemBarsPadding().displayCutoutPadding()) {
        EditLayout(
            landscape = landscape,
            picture = picture,
            note = if (hasLook) "Foto ini sudah punya gaya RetroCam. Gaya baru ditambahkan di atasnya." else null,
            dateStampEnabled = dateStamp,
            onToggleDateStamp = { dateStamp = !dateStamp },
            onBack = { if (!saving) onBack() },
            drawerHeight = if (pickerTab == null) 0.dp else listHeight + 66.dp,
            onPicture = { if (showEffect && picture.error == null) EffectDial(strength = strength, onStrength = { strength = it }) },
            controls = {
                ControlPanel(
                    upper = equipmentReadouts(look),
                    lower = listOf(comboReadout(look), effectReadout(strength)),
                    dial = dial,
                    onDial = { dial = it },
                    onOpen = open,
                    ring = { DialRing(dial = dial, look = look, camera = null, onOpen = open) },
                )
                TextKey(
                    text = if (saving) "Menyimpan..." else "Simpan sebagai foto baru",
                    onClick = { save() },
                    tone = KeyTone.MAIN,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                )
            },
        )
        PickerDrawer(tab = pickerTab, onTabChange = { pickerTab = it }, look = look, onDismiss = { pickerTab = null }, side = landscape, listHeight = listHeight)
    }
}

private const val RENDER_DELAY_MS = 220L
private const val OPENING = "Membuka foto"
private const val APPLYING = "Menerapkan gaya"
private const val SMALL_SCREEN_DP = 720
