package com.retrocam.app.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Keeps the lessons of the user on the phone, each with its small picture. They stay out of the backup of the
 * phone, so these pictures never leave it.
 */
class OwnThingStore(context: Context) {

    @Serializable
    private data class Lesson(
        val id: String,
        val word: String,
        val instead: List<String>,
        val direction: String,
        /** The model the direction belongs to; another one needs to look at the picture again. */
        val model: String,
    )

    private val folder = File(context.applicationContext.noBackupFilesDir, "lessons")
    private val list = File(folder, "lessons.json")

    fun load(): OwnThings = OwnThings(read().map { OwnThing(it.id, it.word, it.instead, OwnThings.unpack(Base64.decode(it.direction, Base64.NO_WRAP))) })

    fun pictureOf(id: String): Bitmap? = BitmapFactory.decodeFile(File(folder, "$id.jpg").path)

    /** Remembers that [picture] shows a [word], and not what the app had said [instead]. */
    fun add(word: String, instead: List<String>, picture: Bitmap, direction: FloatArray, vocabulary: Vocabulary): OwnThings {
        val lesson = Lesson(UUID.randomUUID().toString(), word, instead, packed(direction), vocabulary.model.sha256)
        folder.mkdirs()
        val scale = (EXAMPLE_EDGE.toFloat() / maxOf(picture.width, picture.height)).coerceAtMost(1f)
        val small = Bitmap.createScaledBitmap(picture, (picture.width * scale).roundToInt().coerceAtLeast(1), (picture.height * scale).roundToInt().coerceAtLeast(1), true)
        File(folder, "${lesson.id}.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val all = read() + lesson
        // The oldest examples make room, so the list stays quick to compare.
        all.dropLast(MOST_LESSONS).forEach { File(folder, "${it.id}.jpg").delete() }
        write(all.takeLast(MOST_LESSONS))
        return load()
    }

    /** Takes back everything the user has taught under this name. */
    fun remove(word: String): OwnThings {
        val (gone, kept) = read().partition { it.word == word }
        gone.forEach { File(folder, "${it.id}.jpg").delete() }
        write(kept)
        return load()
    }

    /** Whether all lessons can be compared with what the model of this [vocabulary] sees. */
    fun fits(vocabulary: Vocabulary): Boolean = read().all { it.model == vocabulary.model.sha256 }

    /** After an update with a new model the old directions mean nothing, so the pictures are looked at once more. */
    fun refresh(recognizer: PictureRecognizer): OwnThings {
        val model = recognizer.vocabulary.model.sha256
        val lessons = read()
        if (lessons.any { it.model != model }) {
            write(
                lessons.mapNotNull { lesson ->
                    if (lesson.model == model) lesson else pictureOf(lesson.id)?.let { lesson.copy(direction = packed(recognizer.look(Pixels.of(it)).direction), model = model) }
                },
            )
        }
        return load()
    }

    private fun packed(direction: FloatArray): String = Base64.encodeToString(OwnThings.pack(direction), Base64.NO_WRAP)

    private fun read(): List<Lesson> = runCatching { if (list.exists()) Json.decodeFromString(ListSerializer(Lesson.serializer()), list.readText()) else emptyList() }
        .onFailure { Log.w("OwnThingStore", "The lessons cannot be read", it) }
        .getOrDefault(emptyList())

    private fun write(lessons: List<Lesson>) {
        folder.mkdirs()
        // Written beside it first, so an interruption never leaves half a list.
        val fresh = File(folder, "lessons.new")
        fresh.writeText(Json.encodeToString(ListSerializer(Lesson.serializer()), lessons))
        if (!fresh.renameTo(list)) Log.w("OwnThingStore", "The lessons cannot be kept")
    }

    private companion object {
        const val EXAMPLE_EDGE = 360
        const val MOST_LESSONS = 200
    }
}
