package com.retrocam.app.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.util.LruCache
import com.retrocam.app.effects.CubeLut
import java.io.File

/** The colour tables (.cube files) the user brought into the app. They are kept inside the app, in a shorter form. */
class LutStore(context: Context) {

    data class Entry(val id: String, val name: String)

    private val app = context.applicationContext
    private val folder = File(app.filesDir, "luts")
    private val cache = object : LruCache<String, CubeLut>(3) {}

    fun entries(): List<Entry> = folder.listFiles { file -> file.extension == EXTENSION }.orEmpty()
        .map { Entry(it.nameWithoutExtension, load(it.nameWithoutExtension)?.title ?: it.nameWithoutExtension) }
        .sortedBy { it.name.lowercase() }

    /** Called from drawing threads; null when the table was deleted or cannot be read. */
    fun load(id: String): CubeLut? = cache.get(id) ?: runCatching {
        File(folder, "$id.$EXTENSION").inputStream().use(CubeLut::read)
    }.onFailure { Log.w("LutStore", "Reading the colour table $id failed", it) }.getOrNull()?.also { cache.put(id, it) }

    /** Reads the file behind [uri]. The message of a failure can be shown to the user. */
    fun import(uri: Uri): Result<Entry> = runCatching {
        val name = displayName(uri).substringBeforeLast('.').ifBlank { "LUT" }
        val table = app.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Berkas ini tidak bisa dibuka" }
            input.bufferedReader().useLines { lines -> CubeLut.parse(lines.take(MOST_LINES), name) }
        }
        folder.mkdirs()
        val base = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "lut" }.take(40)
        val id = generateSequence(1) { it + 1 }.map { if (it == 1) base else "${base}_$it" }.first { !File(folder, "$it.$EXTENSION").exists() }
        // Written beside its place first, so a full storage never leaves half a table behind.
        val part = File(folder, "$id.part")
        part.outputStream().use(table::write)
        check(part.renameTo(File(folder, "$id.$EXTENSION"))) { "Tabel warna ini gagal disimpan" }
        Entry(id, table.title)
    }

    fun delete(id: String) {
        cache.remove(id)
        File(folder, "$id.$EXTENSION").delete()
    }

    private fun displayName(uri: Uri): String = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { row -> if (row.moveToFirst()) row.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment.orEmpty()

    private companion object {
        const val EXTENSION = "rcl"

        /** A table with 65 steps has about 275,000 lines. */
        const val MOST_LINES = 400_000
    }
}
