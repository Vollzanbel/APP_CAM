package com.retrocam.app.ui.film

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.effects.CubeLut
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.StampTime
import com.retrocam.app.effects.screenPicture
import com.retrocam.app.effects.source
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.SavedLook
import com.retrocam.app.storage.PhotoImportMath
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.storage.VideoStore
import com.retrocam.app.ui.COMPARE_AFTER_MS
import com.retrocam.app.ui.CameraOpening
import com.retrocam.app.ui.ComboShelf
import com.retrocam.app.ui.Dial
import com.retrocam.app.ui.EditLayout
import com.retrocam.app.ui.EffectDial
import com.retrocam.app.ui.FinderCornersMask
import com.retrocam.app.ui.LookState
import com.retrocam.app.ui.PickerDrawer
import com.retrocam.app.ui.PickerTab
import com.retrocam.app.ui.PreviewSurface
import com.retrocam.app.ui.ViewfinderChip
import com.retrocam.app.ui.ViewfinderMessage
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.bodyPaint
import com.retrocam.app.ui.pro.DeskPanel
import com.retrocam.app.ui.pro.DeskState
import com.retrocam.app.ui.pro.DeskTab
import com.retrocam.app.ui.pro.GradeShelf
import com.retrocam.app.ui.pro.ProFinder
import com.retrocam.app.ui.pro.bandAt
import com.retrocam.app.ui.recipe
import com.retrocam.app.video.ClipPart
import com.retrocam.app.video.Darkroom
import com.retrocam.app.video.LabJob
import com.retrocam.app.video.LabOrder
import com.retrocam.app.video.VideoFacts
import com.retrocam.app.video.VideoNotes
import com.retrocam.app.video.VideoReader
import com.retrocam.app.video.VideoRecorder
import com.retrocam.app.video.VideoSetup
import com.retrocam.app.video.VideoTheme
import com.retrocam.app.video.VideoWords
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What is known about a video before it is worked on. */
private class OpenedVideo(
    val facts: VideoFacts,
    /** When it was recorded. */
    val stamp: StampTime?,
    /** RetroCam has given it a look before. */
    val hasLook: Boolean,
)

/**
 * Gives a finished video a new look, another shape, another pace, and the part that is worth keeping. It plays with
 * everything that was chosen; the new file is made afterwards by the [Darkroom], and the original is only read.
 */
@Composable
fun EditVideoScreen(
    video: Uri,
    /** When the gallery entry was made, for videos that do not say when they were recorded. */
    galleryTimeMillis: Long?,
    owner: LifecycleOwner,
    catalog: RecipeCatalog,
    start: SavedLook,
    themes: List<VideoTheme>,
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

    val looks = rememberSaveable(saver = LookState.saver(catalog, combos)) { LookState(catalog, start, combos) }
    val desk = rememberSaveable(saver = DeskState.saver) { DeskState(DeskTab.LOOK) }
    var dateStamp by rememberSaveable { mutableStateOf(false) }
    var setup by rememberSaveable(stateSaver = SetupSaver) { mutableStateOf<VideoSetup?>(null) }
    var part by rememberSaveable(stateSaver = PartSaver) { mutableStateOf<ClipPart?>(null) }
    var pickerTab by rememberSaveable { mutableStateOf<PickerTab?>(null) }
    var showThemes by rememberSaveable { mutableStateOf(true) }
    var showEffect by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }

    var opened by remember { mutableStateOf<OpenedVideo?>(null) }
    var failed by remember { mutableStateOf(false) }
    // The first picture is on the screen.
    var shown by remember { mutableStateOf(false) }
    var comparing by remember { mutableStateOf(false) }
    val frames = remember { mutableStateListOf<ImageBitmap?>().apply { repeat(STRIP_FRAMES) { add(null) } } }

    val engine = remember(context) { EffectEngine(context, colourTables).apply { mostOnScreen = MOST_ON_SCREEN } }
    DisposableEffect(engine) {
        engine.onCameraShown = { shown = true }
        onDispose { engine.release() }
    }
    val player = remember(video) { ClipPlayer(context, video, owner) { failed = true } }
    DisposableEffect(player) { onDispose { player.release() } }
    FollowClip(player)
    // The graphics chip belongs to what the user is looking at.
    DisposableEffect(Unit) {
        val darkroom = Darkroom.of(context)
        darkroom.hold(true)
        onDispose { darkroom.hold(false) }
    }

    LaunchedEffect(video) {
        val source = withContext(Dispatchers.IO) { runCatching { open(context, video, galleryTimeMillis) }.getOrNull() }
        if (source == null || source.facts.lengthUs <= 0L) {
            failed = true
            return@LaunchedEffect
        }
        if (setup == null) setup = VideoSetup(source.facts.order)
        if (part == null) part = ClipPart(0L, source.facts.lengthUs)
        opened = source
        hint = when {
            source.facts.isBright -> "Video HDR ini akan disimpan sebagai video biasa"
            source.hasLook -> "Video ini sudah punya gaya RetroCam. Gaya baru ditambahkan di atasnya."
            else -> "Tahan gambar untuk melihat aslinya"
        }
        launch { clipFrames(context, video, source.facts.lengthUs, STRIP_FRAMES) { index, frame -> frames[index] = frame.asImageBitmap() } }
        val facts = source.facts
        val surface = engine.source(facts.size.width, facts.size.height, facts.rotation)
        if (surface == null) {
            failed = true
            return@LaunchedEffect
        }
        try {
            player.show(surface)
            awaitCancellation()
        } finally {
            player.show(null)
            engine.closeSource(surface)
        }
    }

    val look = looks.choice(favorites, onToggleFavorite)
    val recipe = remember(looks.ids, looks.strength, looks.bench.grade, dateStamp) { look.recipe().copy(dateStampEnabled = dateStamp) }
    val plainRecipe = remember(looks.ids, looks.strength, dateStamp) { look.recipe(graded = false).copy(dateStampEnabled = dateStamp) }
    LaunchedEffect(engine, recipe, plainRecipe, comparing, desk.comparing, opened) {
        engine.stamped = opened?.stamp
        engine.setRecipe(if (comparing) FinalRecipe.NEUTRAL else if (desk.comparing) plainRecipe else recipe)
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
        if (desk.tab == DeskTab.MIXER) hint = "Ketuk gambar untuk memilih warna"
    }

    val facts = opened?.facts
    val film = if (facts == null) null else setup?.let { now ->
        val order = facts.abilities.allowed(now.order)
        FilmValues(
            setup = now,
            order = order,
            abilities = facts.abilities,
            themes = themes,
            theme = themes.firstOrNull { it.isChosen(look.ids, look.grade, now, facts.abilities) },
            heldUpright = facts.isUpright,
            usual = facts.order,
            isSilent = !facts.hasSound,
            onSetup = { setup = it },
            onTheme = { next ->
                if (next == null) {
                    look.onOwn()
                    setup = now.copy(order = facts.order.copy(size = order.size, quality = order.quality, codec = order.codec), angle = null)
                } else {
                    look.onTake(next.look, next.grade)
                    setup = now.copy(order = next.order(now.order, facts.abilities), angle = next.angle)
                }
            },
        )
    }
    val order = film?.order
    val speaks = facts?.hasSound == true && order?.hasSound == true
    LaunchedEffect(player, part, order?.speed, speaks, setup?.sound?.gain) {
        part?.let { player.part = it }
        player.speed = order?.speed ?: 1f
        // Louder than the recording is something only the new file can be.
        player.volume = if (speaks) 10f.pow((setup?.sound?.gain ?: 0).coerceAtMost(0) / 20f) else 0f
    }

    /** Chooses the family of colours that lies under the finger, seen without the colour work. */
    fun pickColour(u: Float, v: Float) {
        scope.launch {
            val band = engine.screenPicture(plainRecipe, PICK_SHORT_SIDE)?.let { plain -> withContext(Dispatchers.Default) { plain.bandAt(u, v).also { plain.recycle() } } }
            touch.feel(if (band == null) Feel.STOP else Feel.LAND)
            if (band != null) desk.band = band else hint = "Bagian ini hampir tanpa warna"
        }
    }

    fun save() {
        val values = film ?: return
        val used = part ?: return
        val source = opened ?: return
        val wanted = values.order.copy(sound = values.order.sound && source.facts.hasSound)
        val length = (used.length / wanted.speed).toLong()
        if (VideoStore.room() - VideoRecorder.LEAST_ROOM < VideoWords.megabytes(length, wanted, values.heldUpright) * 1_000_000L) {
            hint = "Ruang di HP tidak cukup untuk video baru ini"
            return
        }
        player.pause()
        // The work may still be waiting when the app is opened the next time.
        runCatching { context.contentResolver.takePersistableUriPermission(video, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val notes = VideoNotes(look = RecipeExifMetadata.fromSpecs(look.camera, look.lens, look.film, look.strength, look.grade), order = wanted, theme = values.theme?.id)
        val work = LabOrder(
            order = wanted,
            heldUpright = values.heldUpright,
            fromUs = used.from,
            untilUs = used.until,
            sound = values.setup.sound,
            dateStamp = dateStamp,
            day = source.stamp?.day,
            minute = source.stamp?.minute,
            notes = notes,
        )
        Darkroom.of(context).develop(LabJob(video.toString(), work, isRecording = false))
        touch.feel(Feel.DONE)
        onSaved()
    }

    fun openList(dial: Dial) {
        val list = dial.list
        when {
            list != null -> pickerTab = list
            dial == Dial.THEME -> showThemes = true
            dial == Dial.EFFECT -> showEffect = !showEffect
            dial == Dial.SIZE && order != null -> hint = "${order.size.about}. ${VideoWords.weight(order, facts?.isUpright == true)}"
        }
    }

    BackHandler(enabled = pickerTab != null || showThemes || showEffect) {
        if (pickerTab != null) pickerTab = null else if (showThemes) showThemes = false else showEffect = false
    }

    val touchPicture by rememberUpdatedState { u: Float, v: Float ->
        if (desk.tab == DeskTab.MIXER && shown) pickColour(u, v) else player.toggle()
    }
    val listHeight = if (configuration.screenHeightDp < SMALL_SCREEN_DP) 236.dp else 312.dp
    Box(modifier = Modifier.fillMaxSize().bodyPaint().systemBarsPadding().displayCutoutPadding()) {
        EditLayout(
            title = "Edit video",
            subtitle = "Video asli tidak diubah",
            landscape = landscape,
            dateStampEnabled = dateStamp,
            onToggleDateStamp = { dateStamp = !dateStamp },
            onBack = onBack,
            picture = { place, _ ->
                Column(place, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                        val size = order?.picture(facts?.isUpright == true)
                        if (size != null) Box(Modifier.aspectRatio(size.width / size.height.toFloat(), matchHeightConstraintsFirst = true)) {
                            PreviewSurface(engine, Modifier.fillMaxSize())
                            Box(
                                Modifier.fillMaxSize().pointerInput(Unit) {
                                    var compared = false
                                    detectTapGestures(
                                        onPress = {
                                            compared = false
                                            val showing = scope.launch {
                                                delay(COMPARE_AFTER_MS)
                                                compared = true
                                                comparing = true
                                            }
                                            tryAwaitRelease()
                                            showing.cancel()
                                            comparing = false
                                        },
                                        onTap = { if (!compared) touchPicture(it.x / this.size.width, it.y / this.size.height) },
                                    )
                                },
                            )
                            if (shown && !comparing) {
                                if (showEffect) {
                                    EffectDial(strength = look.strength, onStrength = look.onStrength)
                                } else {
                                    ProFinder(engine, desk, looks.bench, plate = false, pads = true, meter = null, modifier = Modifier.fillMaxSize())
                                }
                            }
                            if (!shown && !failed) CameraOpening("Membuka video", Modifier.fillMaxSize())
                            FinderCornersMask(Modifier.fillMaxSize())
                        }
                        val message = Modifier.align(Alignment.TopCenter).padding(12.dp)
                        when {
                            failed -> ViewfinderMessage(text = "Video ini tidak bisa dibuka. Pilih video lain.", isError = true, modifier = Modifier.padding(24.dp))
                            comparing -> ViewfinderChip(text = "Asli", active = false, modifier = message)
                            else -> hint?.let { ViewfinderMessage(text = it, isError = false, modifier = message) }
                        }
                    }
                    TrimRow(playing = player.isPlaying, enabled = !failed, onToggle = player::toggle) { strip ->
                        val used = part ?: ClipPart(0L, 1L)
                        TrimStrip(
                            frames = frames,
                            length = facts?.lengthUs ?: 1L,
                            part = used,
                            place = player.place,
                            result = order?.let { VideoWords.result(used, it, facts?.isUpright == true) }.orEmpty(),
                            onPart = { part = it },
                            onPlace = player::wind,
                            onHeld = { if (it) player.pause() },
                            modifier = strip,
                        )
                    }
                }
            },
            controls = {
                DeskPanel(
                    desk = desk,
                    bench = looks.bench,
                    shelf = shelf,
                    look = look,
                    onOpen = { openList(it) },
                    onHint = { hint = it },
                    film = film,
                )
                TextKey(
                    text = "Simpan sebagai video baru",
                    onClick = { save() },
                    tone = KeyTone.MAIN,
                    enabled = film != null && !failed,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                )
            },
        )
        film?.let { values ->
            ThemeDrawer(
                visible = showThemes,
                themes = themes,
                chosen = values.theme,
                catalog = catalog,
                onChoose = { values.onTheme(it) },
                onDismiss = { showThemes = false },
                side = landscape,
                listHeight = listHeight,
            )
        }
        PickerDrawer(tab = pickerTab, onTabChange = { pickerTab = it }, look = look, onDismiss = { pickerTab = null }, side = landscape, listHeight = listHeight)
    }
}

private fun open(context: Context, video: Uri, galleryTimeMillis: Long?): OpenedVideo {
    val facts = VideoReader(context, video).use { it.facts }
    val recorded = MediaMetadataRetriever().let { reader ->
        try {
            reader.setDataSource(context, video)
            PhotoImportMath.parseVideoTime(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE))
        } catch (_: RuntimeException) {
            null
        } finally {
            runCatching { reader.release() }
        }
    }
    return OpenedVideo(facts, stamp = (recorded ?: galleryTimeMillis)?.let(StampTime::of), hasLook = VideoStore(context).notes(video)?.look != null)
}

private val SetupSaver = Saver<VideoSetup?, String>(save = { it?.encode().orEmpty() }, restore = { VideoSetup.decode(it.ifEmpty { null }) })
private val PartSaver = Saver<ClipPart?, LongArray>(save = { it?.let { part -> longArrayOf(part.from, part.until) } ?: LongArray(0) }, restore = { if (it.size == 2) ClipPart(it[0], it[1]) else null })

/** Screens show no more, and a slow motion of a phone can bring hundreds. */
private const val MOST_ON_SCREEN = 60
private const val STRIP_FRAMES = 9
private const val PICK_SHORT_SIDE = 360
private const val SMALL_SCREEN_DP = 720
