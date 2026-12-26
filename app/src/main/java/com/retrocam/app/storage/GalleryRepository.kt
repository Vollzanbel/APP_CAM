package com.retrocam.app.storage

import android.content.ContentUris
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.util.Log
import android.util.Size
import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.camera.shotInfo
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.video.VideoOrder

/** What only a video has. */
class ClipInfo(
    val lengthMs: Long,
    /** How it was recorded or edited; null when the file does not say. */
    val order: VideoOrder? = null,
    /** The id of its theme. */
    val theme: String? = null,
)

/** A photo or a video. */
data class GalleryItem(
    val mediaId: Long,
    val uri: Uri,
    val displayName: String,
    val dateAddedSeconds: Long,
    val metadata: RecipeExifMetadata?,
    val recipeLabel: String,
    /** How the phone took it; empty for photos from before version 0.11. */
    val shot: ShotInfo = ShotInfo(),
    /** Null for photos. */
    val clip: ClipInfo? = null,
)

data class GalleryPageResult(
    val items: List<GalleryItem>,
    val nextOffset: Int,
    val hasMore: Boolean,
    val totalCount: Int,
    /** How many of them are videos. */
    val videoCount: Int = 0,
    /** Set when the photo library could not be read, so the UI never reports it as an empty gallery. */
    val error: String? = null,
)

/**
 * Loads what RetroCam has made in incremental pages, photos and videos together and the last one finished first, reads the look
 * that is written in every file, and handles missing/externally deleted files gracefully.
 */
class GalleryRepository(context: Context) {

    private val resolver = context.applicationContext.contentResolver
    private val videos = VideoStore(context)

    fun loadPage(
        offset: Int,
        pageSize: Int = GalleryPagination.DEFAULT_PAGE_SIZE,
        catalog: RecipeCatalog,
    ): GalleryPageResult {
        val projection = arrayOf(FileColumns._ID, FileColumns.DISPLAY_NAME, FileColumns.DATE_ADDED, FileColumns.MEDIA_TYPE, MediaStore.Video.Media.DURATION)

        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val album = "${FileColumns.MEDIA_TYPE} = ? AND ${FileColumns.RELATIVE_PATH} LIKE ?"
            selection = "(($album) OR ($album)) AND ${FileColumns.IS_PENDING} = 0"
            selectionArgs = arrayOf(
                "${FileColumns.MEDIA_TYPE_IMAGE}", "${Environment.DIRECTORY_PICTURES}/${PhotoSaver.PHOTO_ALBUM}/%",
                "${FileColumns.MEDIA_TYPE_VIDEO}", "${Environment.DIRECTORY_MOVIES}/${VideoStore.ALBUM}/%",
            )
        } else {
            selection = "${FileColumns.DISPLAY_NAME} LIKE ? AND ${FileColumns.MEDIA_TYPE} IN (${FileColumns.MEDIA_TYPE_IMAGE}, ${FileColumns.MEDIA_TYPE_VIDEO})"
            selectionArgs = arrayOf("RetroCam_%")
        }

        // Photos taken while a video is recorded or developed are older than the video, which is only finished
        // after them. Before Android 10 only the beginning is noted.
        val finished = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) FileColumns.DATE_MODIFIED else FileColumns.DATE_ADDED
        val sortOrder = "$finished DESC, ${FileColumns._ID} DESC"

        return try {
            resolver.query(
                MediaStore.Files.getContentUri("external"),
                projection,
                selection,
                selectionArgs,
                sortOrder,
            )?.use { cursor ->
                val totalCount = cursor.count
                val typeCol = cursor.getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
                var videoCount = 0
                while (cursor.moveToNext()) if (cursor.getInt(typeCol) == FileColumns.MEDIA_TYPE_VIDEO) videoCount++
                val slice = GalleryPagination.computePageBounds(
                    totalCount = totalCount,
                    offset = offset,
                    pageSize = pageSize,
                )
                if (slice.count == 0 || !cursor.moveToPosition(slice.startIndex)) {
                    return GalleryPageResult(
                        items = emptyList(),
                        nextOffset = totalCount,
                        hasMore = false,
                        totalCount = totalCount,
                        videoCount = videoCount,
                    )
                }

                val idCol = cursor.getColumnIndexOrThrow(FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(FileColumns.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(FileColumns.DATE_ADDED)
                val lengthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)

                val loaded = ArrayList<GalleryItem>(slice.count)
                var readCount = 0
                while (readCount < slice.count) {
                    val mediaId = cursor.getLong(idCol)
                    val isVideo = cursor.getInt(typeCol) == FileColumns.MEDIA_TYPE_VIDEO
                    val displayName = cursor.getString(nameCol) ?: "RetroCam_$mediaId.${if (isVideo) "mp4" else "jpg"}"
                    val dateAdded = cursor.getLong(dateCol)
                    val uri = ContentUris.withAppendedId(
                        if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        mediaId,
                    )

                    if (exists(uri)) {
                        val filmed = if (isVideo) videos.notes(uri) else null
                        val (metadata, shot) = if (isVideo) filmed?.look to ShotInfo() else readNotes(uri)
                        val label = RecipeExifMetadata.formatDisplayLabel(metadata, catalog)
                        loaded.add(
                            GalleryItem(
                                mediaId = mediaId,
                                uri = uri,
                                displayName = displayName,
                                dateAddedSeconds = dateAdded,
                                metadata = metadata,
                                recipeLabel = label,
                                shot = shot,
                                clip = if (isVideo) ClipInfo(cursor.getLong(lengthCol), filmed?.order, filmed?.theme) else null,
                            ),
                        )
                    }

                    readCount++
                    if (readCount < slice.count && !cursor.moveToNext()) {
                        break
                    }
                }

                GalleryPageResult(
                    items = loaded,
                    nextOffset = slice.startIndex + readCount,
                    hasMore = slice.hasMore,
                    totalCount = totalCount,
                    videoCount = videoCount,
                )
            } ?: GalleryPageResult(
                items = emptyList(),
                nextOffset = offset,
                hasMore = false,
                totalCount = 0,
                error = "Penyimpanan foto tidak merespons",
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed querying the gallery page at offset=$offset", t)
            GalleryPageResult(
                items = emptyList(),
                nextOffset = offset,
                hasMore = false,
                totalCount = 0,
                error = t.localizedMessage ?: t.javaClass.simpleName,
            )
        }
    }

    fun exists(uri: Uri): Boolean {
        return try {
            resolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (_: Throwable) {
            false
        }
    }

    /** Outcome of deleting one photo or video. */
    sealed interface Deletion {
        data object Done : Deletion

        /** The file belongs to an earlier installation, so Android asks the user itself. */
        data class NeedsConsent(val request: IntentSender, val deletesByItself: Boolean) : Deletion
        data object Failed : Deletion
    }

    fun delete(uri: Uri): Deletion = try {
        // No row left also means the file is gone.
        if (resolver.delete(uri, null, null) > 0 || !exists(uri)) Deletion.Done else Deletion.Failed
    } catch (t: SecurityException) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Deletion.NeedsConsent(
                request = MediaStore.createDeleteRequest(resolver, listOf(uri)).intentSender,
                deletesByItself = true,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && t is RecoverableSecurityException -> Deletion.NeedsConsent(
                request = t.userAction.actionIntent.intentSender,
                deletesByItself = false,
            )
            else -> Deletion.Failed
        }
    } catch (t: Throwable) {
        Log.w(TAG, "Failed deleting $uri", t)
        Deletion.Failed
    }

    /** What is written in a photo: the recipe of its look, and how it was taken. */
    private fun readNotes(uri: Uri): Pair<RecipeExifMetadata?, ShotInfo> = try {
        resolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            RecipeExifMetadata.decode(exif.getAttribute(ExifInterface.TAG_USER_COMMENT)) to exif.shotInfo()
        }
    } catch (t: Throwable) {
        Log.w(TAG, "Unable to read the notes of $uri", t)
        null
    } ?: (null to ShotInfo())

    fun loadThumbnail(uri: Uri, targetSizePx: Int = 360): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val osThumb = runCatching {
                resolver.loadThumbnail(uri, Size(targetSizePx, targetSizePx), null)
            }.getOrNull()
            if (osThumb != null) return osThumb
        }
        return loadPreviewBitmap(uri, targetSizePx)
    }

    /** The photo, or the first picture of the video. */
    fun loadPreviewBitmap(uri: Uri, maxEdgePx: Int = 1600): Bitmap? = if (uri.isVideo) videos.firstPicture(uri, maxEdgePx) else decodeSampledBitmap(uri, maxEdgePx)

    /** Such as content://media/external/video/media/12. */
    private val Uri.isVideo: Boolean get() = "video" in pathSegments

    private fun decodeSampledBitmap(uri: Uri, maxEdgePx: Int): Bitmap? {
        return try {
            SampledDecoder.decode(
                maxEdgePx = maxEdgePx,
                readSize = {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    resolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, bounds)
                        SampledDecoder.PictureSize(bounds.outWidth, bounds.outHeight)
                    }
                },
                decodeAt = { sampleSize ->
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    resolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, options)
                    }
                },
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed decoding bitmap for $uri", t)
            null
        }
    }

    companion object {
        private const val TAG = "GalleryRepository"
    }
}
