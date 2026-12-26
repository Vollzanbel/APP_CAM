package com.retrocam.app.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.FrameTransform.Dimensions
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.effects.CubeLut
import com.retrocam.app.effects.PhotoSession
import com.retrocam.app.effects.StampTime
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.SavedLook
import com.retrocam.app.storage.BitmapScaler
import com.retrocam.app.storage.PhotoImporter
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.bodyPaint
import com.retrocam.app.ui.pro.DeskPads
import com.retrocam.app.ui.pro.DeskPanel
import com.retrocam.app.ui.pro.DeskState
import com.retrocam.app.ui.pro.DeskTab
import com.retrocam.app.ui.pro.GradeShelf
import com.retrocam.app.ui.pro.Histogram
import com.retrocam.app.ui.pro.bandAt
import com.retrocam.app.ui.pro.tones
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Gives a photo from the phone the look of a camera, lens, and film, and colours worked on by hand. The result
 * is a new file; the original is only read. Choices made here do not change the camera screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun EditScreen(
    photo: Uri,
    /** When the gallery entry was made, for photos whose file does not say when they were taken. */
    galleryTimeMillis: Long?,
    catalog: RecipeCatalog,
    start: SavedLook,
    favorites: FavoriteIds,
    onToggleFavorite: (FavoriteCategory, String) -> Unit,
    combos: ComboShelf,
    shelf: GradeShelf,
    colourTables: (String) -> CubeLut?,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val touch = LocalTouch.current
    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val importer = remember(context) { PhotoImporter(context) }
    val processor = remember(context) { CaptureProcessor(context, colourTables) }
    val saver = remember(context) { PhotoSaver(context) }
    // The opened photo on the graphics chip may only be used by one call at a time.
    val renderDispatcher = remember { Dispatchers.Default.limitedParallelism(1) }

    val looks = rememberSaveable(saver = LookState.saver(catalog, combos)) { LookState(catalog, start, combos) }
    val desk = rememberSaveable(saver = DeskState.saver) { DeskState(DeskTab.LOOK) }
    var dateStamp by rememberSaveable { mutableStateOf(false) }
    var pickerTab by rememberSaveable { mutableStateOf<PickerTab?>(PickerTab.COMBO) }
    var showEffect by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    val cutter = rememberSaveable(saver = FramingBench.saver) { FramingBench() }
    var cutting by rememberSaveable { mutableStateOf(false) }
    // The look follows a new cut when its page is closed.
    var cut by remember { mutableStateOf(cutter.framing) }

    val look = looks.choice(favorites, onToggleFavorite)
    val recipe = remember(looks.ids, looks.strength, looks.bench.grade, dateStamp) { look.recipe().copy(dateStampEnabled = dateStamp) }
    val plainRecipe = remember(looks.ids, looks.strength, dateStamp) { look.recipe(graded = false).copy(dateStampEnabled = dateStamp) }
    val wanted by rememberUpdatedState(looks.ids to if (desk.comparing) plainRecipe else recipe)

    // A small copy of the photo as it is, and the size of the whole one.
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var pixels by remember { mutableStateOf<Dimensions?>(null) }
    var opened by remember { mutableStateOf<PhotoSession?>(null) }
    var stamp by remember { mutableStateOf<StampTime?>(null) }
    var notes by remember { mutableStateOf(PhotoImporter.Notes()) }
    var picture by remember { mutableStateOf(EditPicture(working = OPENING)) }
    var tones by remember { mutableStateOf<Histogram?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(photo) {
        withContext(Dispatchers.IO) {
            notes = importer.notes(photo)
            stamp = notes.stamp ?: galleryTimeMillis?.let(StampTime::of)
            pixels = importer.size(photo, PhotoImporter.FULL_PIXELS)
            source = importer.load(photo, PhotoImporter.PREVIEW_PIXELS)
        }
        if (source == null) picture = EditPicture(error = "Foto ini tidak bisa dibuka. Pilih foto lain.")
    }
    LaunchedEffect(source, cut) {
        val whole = source ?: return@LaunchedEffect
        val kept = withContext(Dispatchers.Default) { BitmapScaler.framed(whole, cut) }
        picture = EditPicture(original = kept.asImageBitmap(), working = APPLYING)
        withContext(renderDispatcher) {
            runCatching { processor.open(kept, marks = photo.hashCode()) }.onFailure { picture = picture.copy(working = null, error = FAILED) }.getOrNull()?.use { session ->
                opened = session
                try {
                    var shown: LookIds? = null
                    // What changed while one picture was made is worked out once, for the newest wish.
                    snapshotFlow { wanted }.collect { (ids, next) ->
                        // Values follow the finger. New equipment is announced, so the change can be seen.
                        val fresh = ids != shown
                        shown = ids
                        val started = SystemClock.elapsedRealtime()
                        if (fresh) picture = picture.copy(working = APPLYING)
                        val result = runCatching { session.render(next, taken = stamp, draft = true) }
                        // The photo may have been cut meanwhile; then this picture belongs to the old frame.
                        currentCoroutineContext().ensureActive()
                        if (fresh) delay((LEAST_NOTE_MS - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0L))
                        picture = result.fold(
                            onSuccess = { picture.copy(edited = it.asImageBitmap(), working = null, error = null) },
                            onFailure = { picture.copy(working = null, error = FAILED) },
                        )
                    }
                } finally {
                    opened = null
                }
            }
        }
    }
    LaunchedEffect(picture.edited, desk.tab) {
        val edited = picture.edited?.takeIf { desk.tab == DeskTab.CURVES } ?: return@LaunchedEffect
        tones = withContext(Dispatchers.Default) { edited.asAndroidBitmap().tones() }
    }
    LaunchedEffect(hint) {
        hint?.let { text ->
            delay((1500L + 45L * text.length).coerceIn(2500L, 6000L))
            hint = null
        }
    }
    LaunchedEffect(desk.tab) {
        // The strength ring belongs to the page with the equipment.
        if (desk.tab != DeskTab.LOOK) showEffect = false
        if (desk.tab == DeskTab.MIXER) hint = "Ketuk foto untuk memilih warna"
    }

    /** Chooses the family of colours that lies under the finger, seen without the colour work. */
    fun pickColour(u: Float, v: Float) {
        scope.launch {
            val band = withContext(renderDispatcher) {
                opened?.let { session -> runCatching { session.render(plainRecipe, draft = true) }.getOrNull() }?.let { plain -> plain.bandAt(u, v).also { plain.recycle() } }
            }
            touch.feel(if (band == null) Feel.STOP else Feel.LAND)
            if (band != null) desk.band = band else hint = "Bagian ini hampir tanpa warna"
        }
    }

    fun closeCut() {
        cut = cutter.framing
        cutting = false
    }

    /** Saves a new photo: with the look, or [plain], which is only cut and keeps the colours it has. */
    fun save(plain: Boolean = false) {
        if (saving || !plain && opened == null) return
        saving = true
        val framing = cutter.framing
        picture = picture.copy(working = "Menyimpan foto baru")
        scope.launch {
            val saved = withContext(renderDispatcher) {
                runCatching {
                    val full = importer.load(photo, PhotoImporter.FULL_PIXELS) ?: error("Foto asli tidak bisa dibaca")
                    val kept = BitmapScaler.framed(full, framing)
                    if (kept !== full) full.recycle()
                    val finished = if (plain) kept else processor.open(kept, marks = photo.hashCode()).use { session ->
                        // Its copy on the graphics chip is enough from here on.
                        kept.recycle()
                        session.render(recipe, taken = stamp)
                    }
                    val metadata = if (plain) notes.metadata else RecipeExifMetadata.fromSpecs(look.camera, look.lens, look.film, look.strength, look.grade)
                    try {
                        saver.saveJpeg(finished, metadata = metadata, shot = notes.shot).getOrThrow()
                    } finally {
                        finished.recycle()
                    }
                }
            }
            saving = false
            picture = picture.copy(working = null)
            saved.fold(
                onSuccess = {
                    Toast.makeText(context, "${if (plain) "Potongan" else "Foto baru"} tersimpan. Foto asli tetap ada.", Toast.LENGTH_LONG).show()
                    onSaved()
                },
                onFailure = { t ->
                    Toast.makeText(context, "Gagal menyimpan: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                },
            )
        }
    }

    BackHandler(enabled = saving || cutting || pickerTab != null || showEffect) {
        when {
            saving -> Unit
            cutting -> closeCut()
            pickerTab != null -> pickerTab = null
            else -> showEffect = false
        }
    }

    val listHeight = if (configuration.screenHeightDp < SMALL_SCREEN_DP) 236.dp else 312.dp
    Box(modifier = Modifier.fillMaxSize().bodyPaint().systemBarsPadding().displayCutoutPadding()) {
        EditLayout(
            title = "Edit foto",
            subtitle = "Foto asli tidak diubah",
            landscape = landscape,
            dateStampEnabled = dateStamp,
            onToggleDateStamp = { dateStamp = !dateStamp },
            onBack = { if (!saving) onBack() },
            drawerHeight = if (pickerTab == null) 0.dp else listHeight + 66.dp,
            onFrame = { if (!saving && source != null) cutting = true },
            framed = !cut.isWhole,
            picture = { place, explained ->
                ComparePicture(
                    picture = picture,
                    note = if (notes.hasLook) "Foto ini sudah punya gaya RetroCam. Gaya baru ditambahkan di atasnya. Untuk memotong saja, pakai tombol potong di atas." else null,
                    modifier = place,
                    explained = explained,
                    hint = hint,
                    onTouch = { u, v -> if (desk.tab == DeskTab.MIXER) pickColour(u, v) },
                ) {
                    if (picture.edited != null && picture.error == null) {
                        if (showEffect) EffectDial(strength = look.strength, onStrength = look.onStrength) else DeskPads(desk, looks.bench, Modifier.fillMaxSize(), tones)
                        if (desk.comparing) ViewfinderChip("Tanpa racikan warna", active = false, modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
                    }
                }
            },
            controls = {
                DeskPanel(
                    desk = desk,
                    bench = looks.bench,
                    shelf = shelf,
                    look = look,
                    onOpen = { choice ->
                        val list = choice.list
                        if (list != null) pickerTab = list else if (choice == Dial.EFFECT) showEffect = !showEffect
                    },
                    onHint = { hint = it },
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
        AnimatedVisibility(visible = cutting, enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
            val whole = remember(source) { source?.asImageBitmap() }
            if (whole != null) FramingPage(cutter, whole, pixels, landscape, onDone = ::closeCut, onSavePlain = { save(plain = true) }, saving = saving)
        }
    }
}

/** How long the note about a new look stays at least. */
private const val LEAST_NOTE_MS = 350L
private const val OPENING = "Membuka foto"
private const val APPLYING = "Menerapkan gaya"
private const val FAILED = "Gaya ini gagal diterapkan. Coba pilihan lain."
private const val SMALL_SCREEN_DP = 720
