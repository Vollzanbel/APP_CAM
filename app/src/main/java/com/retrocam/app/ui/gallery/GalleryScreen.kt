package com.retrocam.app.ui.gallery

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.LookPart
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.storage.ClipInfo
import com.retrocam.app.storage.GalleryAccess
import com.retrocam.app.storage.GalleryAccessPolicy
import com.retrocam.app.storage.GalleryEntry
import com.retrocam.app.storage.GalleryItem
import com.retrocam.app.storage.GalleryRepository
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.storage.uri
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.IconAction
import com.retrocam.app.ui.LoadingLine
import com.retrocam.app.ui.ScreenHeader
import com.retrocam.app.ui.film.ClipPage
import com.retrocam.app.ui.film.FilmSession
import com.retrocam.app.ui.kit.bodyPaint
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroError
import com.retrocam.app.video.VideoWords
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** All photos and videos, the search among them, and the viewer that shows one of them. */
@Composable
fun GalleryScreen(
    session: GallerySession,
    library: GalleryLibrary,
    filming: FilmSession,
    owner: LifecycleOwner,
    /** Takes the look of a photo or a video; for a video [ClipInfo] tells how it was filmed. */
    onReuse: (RecipeExifMetadata, ClipInfo?) -> Unit,
    onEditPhoto: (uri: Uri, galleryTimeMillis: Long?) -> Unit,
    onEditVideo: (uri: Uri, galleryTimeMillis: Long?) -> Unit,
    /** Opens the layouts with this photo, or with photos that are chosen there. */
    onArrange: (Uri?) -> Unit,
    /** Lets the assistant judge this photo. */
    onAsk: (Uri) -> Unit,
    onBack: () -> Unit,
) {
    remember(library) { session.library = library }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val search = session.search
    var access by remember { mutableStateOf(readGalleryAccess(context)) }
    var permissionRefused by remember { mutableStateOf(false) }
    var isInFront by remember { mutableStateOf(false) }

    // Photos can come and go in other apps, and so can the permission to see them.
    DisposableEffect(owner) {
        val watcher = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isInFront = true
                    access = readGalleryAccess(context)
                    session.refresh()
                }
                Lifecycle.Event.ON_STOP -> isInFront = false
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(watcher)
        onDispose { owner.lifecycle.removeObserver(watcher) }
    }
    LaunchedEffect(filming) { snapshotFlow { filming.saved }.drop(1).collect { session.refresh() } }
    LaunchedEffect(filming.message) {
        filming.message?.let {
            session.notice = it
            filming.message = null
        }
    }
    // Nothing is learnt about the photos while another screen or another app needs the phone.
    val searching = search.isOpen && isInFront && session.entries.isNotEmpty()
    LaunchedEffect(searching, library) { if (searching) search.run(library) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = readGalleryAccess(context)
        permissionRefused = access == GalleryAccess.OWN_FILES_ONLY
        session.refresh()
    }

    // The system picker needs no storage permission and shows every photo and video of the phone.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val isVideo = runCatching { context.contentResolver.getType(uri) }.getOrNull()?.startsWith("video/") == true
        if (isVideo) onEditVideo(uri, null) else onEditPhoto(uri, null)
    }

    fun requestAccess() {
        if (permissionRefused) {
            // Android stops showing the dialog after repeated refusals; settings is the only way left.
            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
        } else {
            permissionLauncher.launch(GalleryAccessPolicy.requiredPermissions(Build.VERSION.SDK_INT).toTypedArray())
        }
    }

    var askDelete by remember { mutableStateOf<GalleryEntry?>(null) }
    var waitingForConsent by remember { mutableStateOf<Pair<GalleryEntry, Boolean>?>(null) }
    var afterConsent by remember { mutableStateOf<GalleryEntry?>(null) }
    val deleteConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val (entry, alreadyDeleted) = waitingForConsent ?: return@rememberLauncherForActivityResult
        waitingForConsent = null
        if (result.resultCode == Activity.RESULT_OK) {
            if (alreadyDeleted) session.deleted(entry) else afterConsent = entry
        }
    }

    fun delete(entry: GalleryEntry) {
        scope.launch {
            when (val outcome = session.delete(entry)) {
                GalleryRepository.Deletion.Done -> Unit
                is GalleryRepository.Deletion.NeedsConsent -> {
                    waitingForConsent = entry to outcome.deletesByItself
                    deleteConsent.launch(IntentSenderRequest.Builder(outcome.request).build())
                }
                GalleryRepository.Deletion.Failed -> Toast.makeText(context, "${entry.kind} gagal dihapus.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Android 10 only grants the permission; the file still has to be deleted afterwards.
    LaunchedEffect(afterConsent) {
        afterConsent?.let { entry ->
            afterConsent = null
            delete(entry)
        }
    }

    BackHandler(enabled = session.canGoBack) { session.goBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .bodyPaint()
            .systemBarsPadding()
            .displayCutoutPadding(),
    ) {
        val photos = session.shown
        val open = photos.indexOfFirst { it.mediaId == session.opened }
        // What lies under a photo is not there for a screen reader either.
        Column(modifier = Modifier.fillMaxSize().then(if (open >= 0) Modifier.clearAndSetSemantics { } else Modifier)) {
            val tile = @Composable { entry: GalleryEntry -> EntryTile(entry, session, library.catalog, onClick = { scope.launch { if (session.isThere(entry)) session.show(entry) } }) }
            if (search.isOpen) {
                SearchSheet(search, session, tile)
            } else {
                ScreenHeader(
                    title = "Galeri",
                    subtitle = listOfNotNull(
                        photos.count { !it.isVideo }.takeIf { it > 0 }?.let { "$it foto" },
                        photos.count { it.isVideo }.takeIf { it > 0 }?.let { "$it video" },
                    ).joinToString(", ").ifEmpty { null },
                    onBack = onBack,
                    actions = { if (photos.isNotEmpty()) IconAction(icon = AppIcon.SEARCH, label = "Cari foto dan video", onClick = search::open) },
                )
                PhonePhotoKeys(
                    onEdit = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    onArrange = { onArrange(null) },
                )
                filming.developing?.let { WorkLine(VideoWords.developing(it.part, it.waiting), it.part) }
                if (access != GalleryAccess.FULL) {
                    NoticeCard(
                        text = "Izinkan akses foto dan video untuk melihat hasil dari pemasangan lama.",
                        actionLabel = if (permissionRefused) "Buka setelan" else "Izinkan",
                        onAction = { requestAccess() },
                    )
                }
                session.notice?.let { GalleryMessage(text = it, isError = false) }
                session.error?.let { GalleryMessage(text = "Galeri gagal dibaca: $it", isError = true) }

                when {
                    photos.isNotEmpty() -> ContactSheet(session.place) { items(photos, key = { it.mediaId }) { tile(it) } }
                    !session.isRead -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingLine(Modifier.width(140.dp)) }
                    session.error == null -> GalleryEmpty(onTakePhoto = onBack)
                }
            }
        }

        fun actionsFor(entry: GalleryEntry): List<ViewerAction> {
            val what = entry.kind.lowercase()
            return listOfNotNull(
                ViewerAction(AppIcon.EDIT, "Edit", "Edit $what") { (if (entry.isVideo) onEditVideo else onEditPhoto)(entry.uri, entry.addedSeconds * 1000L) },
                ViewerAction(AppIcon.TEMPLATE, "Susun", "Susun foto ini") { onArrange(entry.uri) }.takeIf { !entry.isVideo },
                ViewerAction(AppIcon.ASSISTANT, "Tanya AI", "Tanya AI tentang foto ini") { onAsk(entry.uri) }.takeIf { !entry.isVideo },
                ViewerAction(AppIcon.ALIKE, "Mirip", "Cari yang mirip $what ini") { session.findAlike(entry) },
                ViewerAction(AppIcon.SHARE, "Bagikan", "Bagikan $what") { scope.launch { if (session.isThere(entry)) share(context, entry, session.itemOf(entry)) } },
                ViewerAction(AppIcon.TRASH, "Hapus", "Hapus $what") { askDelete = entry },
            )
        }

        if (open >= 0) {
            PhotoViewer(
                count = photos.size,
                startIndex = open,
                // While a photo is being removed the viewer may still ask for the old last page once.
                keyOf = { photos.getOrNull(it)?.mediaId ?: "gone-$it" },
                captionOf = { index -> photos.getOrNull(index)?.let { captionOf(it, session.itemOf(it), library) } ?: PhotoCaption(camera = "") },
                actionsOf = { index -> photos.getOrNull(index)?.let(::actionsFor).orEmpty() },
                loadPhoto = { index, detailed -> photos.getOrNull(index)?.let { session.loadPicture(it, if (detailed) DETAIL_EDGE_PX else VIEWER_EDGE_PX) } },
                onPageShown = { index ->
                    photos.getOrNull(index)?.let(session::show)
                    // The notes of the neighbours are there before somebody turns to them.
                    scope.launch { for (near in listOf(index, index + 1, index - 1)) photos.getOrNull(near)?.let { session.read(it) } }
                },
                onReuse = { index -> photos.getOrNull(index)?.let(session::itemOf)?.let { item -> item.metadata?.let { onReuse(it, item.clip) } } },
                onClose = session::close,
                isVideo = { index -> photos.getOrNull(index)?.isVideo == true },
                video = { index, active ->
                    photos.getOrNull(index)?.let { entry ->
                        ClipPage(
                            source = entry.uri,
                            length = entry.lengthMs * 1_000L,
                            active = active,
                            description = "Video, ${session.itemOf(entry)?.recipeLabel.orEmpty()}",
                            owner = owner,
                            loadPoster = { session.loadPicture(entry, VIEWER_EDGE_PX) },
                        )
                    }
                },
            )
        }

        askDelete?.let { entry ->
            DeleteDialog(
                isVideo = entry.isVideo,
                onConfirm = {
                    askDelete = null
                    delete(entry)
                },
                onDismiss = { askDelete = null },
            )
        }
    }
}

/** The search in place of the contact sheet: the index of everything, or what was found. */
@Composable
private fun SearchSheet(search: GallerySearch, session: GallerySession, tile: @Composable (GalleryEntry) -> Unit) {
    val focus = LocalFocusManager.current
    // Whoever looks through the photos has finished writing.
    LaunchedEffect(search) { snapshotFlow { search.place.isScrollInProgress || search.indexPlace.isScrollInProgress }.filter { it }.collect { focus.clearFocus() } }
    Column(Modifier.fillMaxSize().imePadding()) {
        val like = search.like
        if (like == null) {
            SearchHead(
                query = search.query,
                completions = search.completions,
                unknown = search.unknown,
                learning = search.learning,
                isBlind = search.isBlind,
                onQuery = search::ask,
                onBack = session::goBack,
            )
        } else {
            val picture by produceState(session.smallPicture(like), like) { value = session.loadSmallPicture(like) }
            AlikeHead(picture, search.learning, search.isBlind, onBack = session::goBack)
        }

        val index = search.index
        val found = search.found
        when {
            found.all.isNotEmpty() -> ContactSheet(search.place) { answer(found, tile) }
            search.isLooking -> NothingThere("Foto ini sedang dikenali.")
            like != null -> NothingThere(if (search.isBlind) "Foto yang mirip hanya bisa dicari kalau isi foto bisa dikenali." else "Belum ada yang mirip.")
            index == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingLine(Modifier.width(140.dp)) }
            search.unknown.isNotEmpty() -> Unit
            !search.isAsked -> IndexPages(
                index = index,
                state = search.indexPlace,
                onLine = {
                    focus.clearFocus()
                    search.ask(it.query)
                },
            )
            else -> NothingThere(if (search.learning != null) "Belum ada yang cocok. Isi foto masih dibaca." else "Tidak ada yang cocok.")
        }
    }
}

@Composable
private fun GalleryMessage(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) RetroError else RetroAccent,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun EntryTile(entry: GalleryEntry, session: GallerySession, catalog: RecipeCatalog, onClick: () -> Unit) {
    var picture by remember(entry) { mutableStateOf(session.smallPicture(entry)) }
    var failed by remember(entry) { mutableStateOf(false) }
    LaunchedEffect(entry) {
        if (picture == null) picture = session.loadSmallPicture(entry)
        // Reading it also tells whether the file is still there.
        if (session.read(entry) != null) failed = picture == null
    }
    val item = session.itemOf(entry)
    GalleryTile(
        photo = picture,
        failed = failed,
        label = item?.recipeLabel ?: entry.kind,
        edge = FilmEdge(
            number = session.numberOf(entry).toString(),
            film = catalog.films.firstOrNull { it.id == item?.metadata?.filmId }?.displayName.orEmpty(),
        ),
        circled = entry.mediaId == session.lookedAt,
        onClick = onClick,
        length = if (entry.isVideo) VideoWords.clock(entry.lengthMs * 1_000_000L) else null,
    )
}

/** What is known of a photo; [item] is null as long as its file has not been read. */
private fun captionOf(entry: GalleryEntry, item: GalleryItem?, library: GalleryLibrary): PhotoCaption {
    val date = SimpleDateFormat("d MMMM yyyy, HH.mm", Locale("id")).format(Date(entry.addedSeconds * 1000L))
    if (item == null) return PhotoCaption(camera = "", date = date)
    val exposure = item.shot.describe()
    val format = item.clip?.order?.let(VideoWords::kind).orEmpty()
    val metadata = item.metadata ?: return PhotoCaption(camera = "Tidak tercatat", exposure = exposure, format = format, date = date)
    val camera = library.catalog.cameras.firstOrNull { it.id == metadata.cameraId }
    val lens = library.catalog.lenses.firstOrNull { it.id == metadata.lensId }
    val film = library.catalog.films.firstOrNull { it.id == metadata.filmId }
    return PhotoCaption(
        camera = camera?.let(CameraNames::short) ?: metadata.cameraId,
        lens = lens?.displayName ?: metadata.lensId,
        film = film?.displayName ?: metadata.filmId,
        strength = metadata.strength?.let(LookStrength::decode)?.describe(),
        colours = metadata.grade?.let { "Racikan sendiri" },
        exposure = exposure,
        layers = metadata.exposures?.let { "$it foto di satu film" }.orEmpty(),
        theme = library.themes.firstOrNull { it.id == item.clip?.theme }?.displayName.orEmpty(),
        format = format,
        date = date,
        reusable = camera != null && lens != null && film != null,
    )
}

private fun readGalleryAccess(context: Context): GalleryAccess =
    GalleryAccessPolicy.resolve(Build.VERSION.SDK_INT) { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

private fun share(context: Context, entry: GalleryEntry, item: GalleryItem?) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = if (entry.isVideo) "video/mp4" else "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, entry.uri)
        if (item?.metadata != null) putExtra(Intent.EXTRA_TEXT, item.recipeLabel)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(shareIntent, "Bagikan ${entry.kind.lowercase()} RetroCam")) }
}

/** Like "60%, film 80%"; parts at their normal strength are left out. */
private fun LookStrength.describe(): String =
    LookPart.entries.filter { it == LookPart.ALL || percent(it) != 100 }.joinToString(", ") {
        if (it == LookPart.ALL) "${percent(it)}%" else "${it.label.lowercase()} ${percent(it)}%"
    }

private const val VIEWER_EDGE_PX = 1600

/** Large enough that a 12 MP photo is decoded at full size. */
private const val DETAIL_EDGE_PX = 4000
