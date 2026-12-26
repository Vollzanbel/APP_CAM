package com.retrocam.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.LookPart
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.storage.ClipInfo
import com.retrocam.app.storage.GalleryAccess
import com.retrocam.app.storage.GalleryAccessPolicy
import com.retrocam.app.storage.GalleryItem
import com.retrocam.app.storage.GalleryPagination
import com.retrocam.app.storage.GalleryRepository
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.ui.film.ClipPage
import com.retrocam.app.ui.film.FilmSession
import com.retrocam.app.ui.kit.bodyPaint
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroError
import com.retrocam.app.video.VideoTheme
import com.retrocam.app.video.VideoWords
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GalleryScreen(
    catalog: RecipeCatalog,
    themes: List<VideoTheme>,
    filming: FilmSession,
    owner: LifecycleOwner,
    /** Takes the look of a photo or a video; for a video [ClipInfo] tells how it was filmed. */
    onReuse: (RecipeExifMetadata, ClipInfo?) -> Unit,
    onEditPhoto: (uri: Uri, galleryTimeMillis: Long?) -> Unit,
    onEditVideo: (uri: Uri, galleryTimeMillis: Long?) -> Unit,
    /** Opens the layouts with this photo, or with photos that are chosen there. */
    onArrange: (Uri?) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { GalleryRepository(context) }
    val thumbnailCache = remember { LruCache<Long, Bitmap>(90) }

    var photos by remember { mutableStateOf<List<GalleryItem>>(emptyList()) }
    var nextOffset by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(false) }
    var totalCount by remember { mutableIntStateOf(0) }
    var videoCount by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var noticeMessage by remember { mutableStateOf<String?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var access by remember { mutableStateOf(readGalleryAccess(context)) }
    var permissionRefused by remember { mutableStateOf(false) }
    var selectedPhoto by remember { mutableStateOf<GalleryItem?>(null) }
    // Circled on the contact sheet, so the place is found again after closing a photo.
    var lookedAt by remember { mutableStateOf<Long?>(null) }

    val gridState = rememberLazyGridState()

    fun reloadGallery() {
        if (isLoading) return
        isLoading = true
        noticeMessage = null
        scope.launch {
            thumbnailCache.evictAll()
            val page = withContext(Dispatchers.IO) {
                repository.loadPage(
                    offset = 0,
                    pageSize = GalleryPagination.DEFAULT_PAGE_SIZE,
                    catalog = catalog,
                )
            }
            photos = page.items
            nextOffset = page.nextOffset
            hasMore = page.hasMore
            totalCount = page.totalCount
            videoCount = page.videoCount
            loadError = page.error
            isLoading = false
        }
    }

    /** Puts videos that were finished meanwhile in front of the others, without moving what the user is looking at. */
    suspend fun addNew() {
        snapshotFlow { isLoading }.first { !it }
        isLoading = true
        val page = withContext(Dispatchers.IO) { repository.loadPage(offset = 0, pageSize = NEW_ITEMS, catalog = catalog) }
        val known = photos.map { it.mediaId }.toHashSet()
        val added = page.items.filterNot { it.mediaId in known }
        photos = added + photos
        nextOffset += added.size
        totalCount = page.totalCount
        videoCount = page.videoCount
        isLoading = false
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = readGalleryAccess(context)
        permissionRefused = access == GalleryAccess.OWN_FILES_ONLY
        reloadGallery()
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        access = readGalleryAccess(context)
        reloadGallery()
    }

    // The system picker needs no storage permission and shows every photo and video of the phone.
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val isVideo = runCatching { context.contentResolver.getType(uri) }.getOrNull()?.startsWith("video/") == true
        if (isVideo) onEditVideo(uri, null) else onEditPhoto(uri, null)
    }

    fun requestAccess() {
        if (permissionRefused) {
            // Android stops showing the dialog after repeated refusals; settings is the only way left.
            runCatching {
                settingsLauncher.launch(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            }
        } else {
            permissionLauncher.launch(GalleryAccessPolicy.requiredPermissions(Build.VERSION.SDK_INT).toTypedArray())
        }
    }

    fun loadNextPage() {
        if (isLoading || !hasMore) return
        isLoading = true
        scope.launch {
            val page = withContext(Dispatchers.IO) {
                repository.loadPage(
                    offset = nextOffset,
                    pageSize = GalleryPagination.DEFAULT_PAGE_SIZE,
                    catalog = catalog,
                )
            }
            val existingIds = photos.map { it.mediaId }.toHashSet()
            val appended = page.items.filterNot { it.mediaId in existingIds }
            photos = photos + appended
            nextOffset = page.nextOffset
            hasMore = page.hasMore
            totalCount = page.totalCount
            videoCount = page.videoCount
            isLoading = false
        }
    }

    fun pruneMissing(missing: GalleryItem) {
        thumbnailCache.remove(missing.mediaId)
        photos = GalleryPagination.removeMissingById(photos, missing.mediaId) { it.mediaId }
        if (selectedPhoto?.mediaId == missing.mediaId) {
            selectedPhoto = null
        }
        noticeMessage = "${missing.kind} sudah dihapus dari penyimpanan perangkat."
    }

    /** Takes a deleted photo or video out of the list; the viewer moves on to its neighbour. */
    fun removeDeleted(item: GalleryItem) {
        val index = photos.indexOfFirst { it.mediaId == item.mediaId }
        if (index < 0) return
        thumbnailCache.remove(item.mediaId)
        val remaining = photos.filterNot { it.mediaId == item.mediaId }
        if (selectedPhoto?.mediaId == item.mediaId) {
            selectedPhoto = remaining.getOrNull(index.coerceAtMost(remaining.lastIndex))
        }
        photos = remaining
        totalCount = (totalCount - 1).coerceAtLeast(0)
        if (item.clip != null) videoCount = (videoCount - 1).coerceAtLeast(0)
        nextOffset = (nextOffset - 1).coerceAtLeast(0)
        noticeMessage = "${item.kind} dihapus."
    }

    var askDelete by remember { mutableStateOf<GalleryItem?>(null) }
    var waitingForConsent by remember { mutableStateOf<Pair<GalleryItem, Boolean>?>(null) }
    var afterConsent by remember { mutableStateOf<GalleryItem?>(null) }
    val deleteConsent = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val (item, alreadyDeleted) = waitingForConsent ?: return@rememberLauncherForActivityResult
        waitingForConsent = null
        if (result.resultCode == Activity.RESULT_OK) {
            if (alreadyDeleted) removeDeleted(item) else afterConsent = item
        }
    }

    fun delete(item: GalleryItem) {
        scope.launch {
            when (val outcome = withContext(Dispatchers.IO) { repository.delete(item.uri) }) {
                GalleryRepository.Deletion.Done -> removeDeleted(item)
                is GalleryRepository.Deletion.NeedsConsent -> {
                    waitingForConsent = item to outcome.deletesByItself
                    deleteConsent.launch(IntentSenderRequest.Builder(outcome.request).build())
                }
                GalleryRepository.Deletion.Failed ->
                    Toast.makeText(context, "${item.kind} gagal dihapus.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Android 10 only grants the permission; the file still has to be deleted afterwards.
    LaunchedEffect(afterConsent) {
        afterConsent?.let { item ->
            afterConsent = null
            delete(item)
        }
    }

    LaunchedEffect(Unit) {
        reloadGallery()
        snapshotFlow { filming.saved }.drop(1).collect { addNew() }
    }
    LaunchedEffect(filming.message) {
        filming.message?.let {
            noticeMessage = it
            filming.message = null
        }
    }

    val shouldTriggerPrefetch by remember {
        derivedStateOf {
            GalleryPagination.shouldLoadMore(
                lastVisibleIndex = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index,
                loadedCount = photos.size,
                hasMore = hasMore,
                isLoading = isLoading,
            )
        }
    }

    LaunchedEffect(shouldTriggerPrefetch) {
        if (shouldTriggerPrefetch) {
            loadNextPage()
        }
    }

    BackHandler(enabled = selectedPhoto != null) {
        selectedPhoto = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .bodyPaint()
            .systemBarsPadding()
            .displayCutoutPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Galeri",
                subtitle = listOfNotNull(
                    (totalCount - videoCount).takeIf { it > 0 }?.let { "$it foto" },
                    videoCount.takeIf { it > 0 }?.let { "$it video" },
                ).joinToString(", ").ifEmpty { null },
                onBack = onBack,
                actions = {
                    IconAction(
                        icon = AppIcon.REFRESH,
                        label = "Segarkan galeri",
                        enabled = !isLoading,
                        onClick = {
                            access = readGalleryAccess(context)
                            reloadGallery()
                        },
                    )
                },
            )

            PhonePhotoKeys(
                onEdit = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                onArrange = { onArrange(null) },
            )

            filming.developing?.let { DevelopingLine(VideoWords.developing(it.part, it.waiting), it.part) }
            if (access != GalleryAccess.FULL) {
                NoticeCard(
                    text = "Izinkan akses foto dan video untuk melihat hasil dari pemasangan lama.",
                    actionLabel = if (permissionRefused) "Buka setelan" else "Izinkan",
                    onAction = { requestAccess() },
                )
            }
            noticeMessage?.let { GalleryMessage(text = it, isError = false) }
            loadError?.let { GalleryMessage(text = "Galeri gagal dibaca: $it", isError = true) }

            when {
                isLoading && photos.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingLine(Modifier.width(140.dp))
                }

                photos.isEmpty() && loadError == null -> GalleryEmpty(onTakePhoto = onBack)

                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 116.dp),
                    state = gridState,
                    flingBehavior = rememberHeavyFling(),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 18.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(items = photos, key = { _, item -> item.mediaId }) { index, item ->
                        GalleryPhotoTile(
                            item = item,
                            edge = FilmEdge(
                                number = (totalCount - index).coerceAtLeast(1).toString(),
                                film = catalog.films.firstOrNull { it.id == item.metadata?.filmId }?.displayName.orEmpty(),
                            ),
                            circled = item.mediaId == lookedAt,
                            repository = repository,
                            thumbnailCache = thumbnailCache,
                            onMissing = { pruneMissing(item) },
                            onClick = {
                                scope.launch {
                                    val stillExists = withContext(Dispatchers.IO) {
                                        repository.exists(item.uri)
                                    }
                                    if (stillExists) {
                                        noticeMessage = null
                                        selectedPhoto = item
                                    } else {
                                        pruneMissing(item)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        val startIndex = photos.indexOfFirst { it.mediaId == selectedPhoto?.mediaId }
        if (startIndex >= 0) {
            PhotoViewer(
                count = photos.size,
                startIndex = startIndex,
                // While a photo is being removed the viewer may still ask for the old last page once.
                keyOf = { photos.getOrNull(it)?.mediaId ?: "gone-$it" },
                captionOf = { index ->
                    photos.getOrNull(index)?.let { photoCaption(it, catalog, themes) } ?: PhotoCaption(camera = "")
                },
                loadPhoto = { index, detailed ->
                    val item = photos.getOrNull(index)
                    val bitmap = item?.let {
                        withContext(Dispatchers.IO) {
                            repository.loadPreviewBitmap(it.uri, if (detailed) DETAIL_EDGE_PX else VIEWER_EDGE_PX)
                        }
                    }
                    if (item != null && bitmap == null) {
                        val stillExists = withContext(Dispatchers.IO) { repository.exists(item.uri) }
                        if (!stillExists) pruneMissing(item)
                    }
                    bitmap?.asImageBitmap()
                },
                onPageShown = { index ->
                    photos.getOrNull(index)?.let {
                        selectedPhoto = it
                        lookedAt = it.mediaId
                    }
                    if (index >= photos.size - VIEWER_PREFETCH) loadNextPage()
                },
                onShare = { index ->
                    photos.getOrNull(index)?.let { item ->
                        scope.launch {
                            val stillExists = withContext(Dispatchers.IO) { repository.exists(item.uri) }
                            if (stillExists) share(context, item) else pruneMissing(item)
                        }
                    }
                },
                onReuse = { index -> photos.getOrNull(index)?.let { item -> item.metadata?.let { onReuse(it, item.clip) } } },
                onEdit = { index ->
                    photos.getOrNull(index)?.let { (if (it.clip != null) onEditVideo else onEditPhoto)(it.uri, it.dateAddedSeconds * 1000L) }
                },
                onArrange = { index -> photos.getOrNull(index)?.let { onArrange(it.uri) } },
                onDelete = { index -> askDelete = photos.getOrNull(index) },
                onClose = { selectedPhoto = null },
                isVideo = { index -> photos.getOrNull(index)?.clip != null },
                video = { index, active ->
                    photos.getOrNull(index)?.let { item ->
                        ClipPage(
                            source = item.uri,
                            length = (item.clip?.lengthMs ?: 0L) * 1_000L,
                            active = active,
                            description = "Video, ${item.recipeLabel}",
                            owner = owner,
                            loadPoster = { withContext(Dispatchers.IO) { repository.loadPreviewBitmap(item.uri, VIEWER_EDGE_PX) }?.asImageBitmap() },
                        )
                    }
                },
            )
        }

        askDelete?.let { item ->
            DeleteDialog(
                isVideo = item.clip != null,
                onConfirm = {
                    askDelete = null
                    delete(item)
                },
                onDismiss = { askDelete = null },
            )
        }
    }
}

@Composable
private fun GalleryMessage(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) RetroError else RetroAccent,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
    )
}

@Composable
private fun GalleryPhotoTile(
    item: GalleryItem,
    edge: FilmEdge,
    circled: Boolean,
    repository: GalleryRepository,
    thumbnailCache: LruCache<Long, Bitmap>,
    onMissing: () -> Unit,
    onClick: () -> Unit,
) {
    var thumbnail by remember(item.mediaId) { mutableStateOf(thumbnailCache.get(item.mediaId)) }
    var failedLoad by remember(item.mediaId) { mutableStateOf(false) }

    LaunchedEffect(item.mediaId) {
        if (thumbnail != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            if (repository.exists(item.uri)) repository.loadThumbnail(item.uri) else null
        }
        if (loaded != null) {
            thumbnailCache.put(item.mediaId, loaded)
            thumbnail = loaded
        } else {
            val stillExists = withContext(Dispatchers.IO) { repository.exists(item.uri) }
            if (stillExists) failedLoad = true else onMissing()
        }
    }

    GalleryTile(
        photo = remember(thumbnail) { thumbnail?.asImageBitmap() },
        failed = failedLoad,
        label = item.recipeLabel,
        edge = edge,
        circled = circled,
        onClick = onClick,
        length = item.clip?.let { VideoWords.clock(it.lengthMs * 1_000_000L) },
    )
}

private val GalleryItem.kind: String get() = if (clip != null) "Video" else "Foto"

private fun photoCaption(item: GalleryItem, catalog: RecipeCatalog, themes: List<VideoTheme>): PhotoCaption {
    val date = SimpleDateFormat("d MMMM yyyy, HH.mm", Locale("id"))
        .format(Date(item.dateAddedSeconds * 1000L))
    val exposure = item.shot.describe()
    val format = item.clip?.order?.let(VideoWords::kind).orEmpty()
    val metadata = item.metadata ?: return PhotoCaption(camera = item.recipeLabel, exposure = exposure, format = format, date = date)
    val camera = catalog.cameras.firstOrNull { it.id == metadata.cameraId }
    val lens = catalog.lenses.firstOrNull { it.id == metadata.lensId }
    val film = catalog.films.firstOrNull { it.id == metadata.filmId }
    return PhotoCaption(
        camera = camera?.let(CameraNames::short) ?: metadata.cameraId,
        lens = lens?.displayName ?: metadata.lensId,
        film = film?.displayName ?: metadata.filmId,
        strength = metadata.strength?.let(LookStrength::decode)?.describe(),
        colours = metadata.grade?.let { "Racikan sendiri" },
        exposure = exposure,
        layers = metadata.exposures?.let { "$it foto di satu film" }.orEmpty(),
        theme = themes.firstOrNull { it.id == item.clip?.theme }?.displayName.orEmpty(),
        format = format,
        date = date,
        reusable = camera != null && lens != null && film != null,
    )
}

private fun readGalleryAccess(context: Context): GalleryAccess =
    GalleryAccessPolicy.resolve(Build.VERSION.SDK_INT) { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

private fun share(context: Context, item: GalleryItem) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = if (item.clip != null) "video/mp4" else "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, item.uri)
        putExtra(Intent.EXTRA_TEXT, item.recipeLabel)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(shareIntent, "Bagikan ${item.kind.lowercase()} RetroCam"))
    }
}

/** Like "60%, film 80%"; parts at their normal strength are left out. */
private fun LookStrength.describe(): String =
    LookPart.entries.filter { it == LookPart.ALL || percent(it) != 100 }.joinToString(", ") {
        if (it == LookPart.ALL) "${percent(it)}%" else "${it.label.lowercase()} ${percent(it)}%"
    }

private const val VIEWER_EDGE_PX = 1600
/** Large enough that a 12 MP photo is decoded at full size. */
private const val DETAIL_EDGE_PX = 4000
private const val VIEWER_PREFETCH = 3

/** More videos are never finished while the gallery is open. */
private const val NEW_ITEMS = 12
