package com.retrocam.app.ui.pro

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.retrocam.app.effects.LutEntry
import com.retrocam.app.recipe.GradePreset
import com.retrocam.app.recipe.GradePresets
import com.retrocam.app.storage.LutStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keeps the shelf of the desk: the grades of the app, those of the user, and the colour tables brought into the app. */
@Composable
fun rememberGradeShelf(savedOwn: List<GradePreset>, onSaveOwn: (List<GradePreset>) -> Unit, store: LutStore): GradeShelf {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val presets = remember {
        runCatching { context.assets.open(GradePresets.PATH).bufferedReader().use { GradePresets.parse(it.readText()) } }
            .onFailure { Log.e("GradeShelf", "Reading the grades of the app failed", it) }
            .getOrDefault(emptyList())
    }
    var own by remember { mutableStateOf(savedOwn) }
    var tables by remember { mutableStateOf(emptyList<LutEntry>()) }
    var asking by remember { mutableStateOf<GradeBench?>(null) }
    LaunchedEffect(store) { tables = withContext(Dispatchers.IO) { store.entries() } }

    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        val bench = asking
        asking = null
        if (file != null) scope.launch {
            withContext(Dispatchers.IO) { store.import(file) }.fold(
                onSuccess = { table ->
                    tables = withContext(Dispatchers.IO) { store.entries() }
                    bench?.run { change("table", base.copy(lut = table.id, lutAmount = 1f)) }
                    say("Tabel ${table.name} siap dipakai")
                },
                onFailure = { say(it.localizedMessage ?: "Berkas ini bukan tabel warna .cube") },
            )
        }
    }

    fun keep(next: List<GradePreset>) {
        own = next
        onSaveOwn(next)
    }
    return GradeShelf(
        presets = presets,
        own = own,
        tables = tables,
        onSave = { name, grade ->
            keep(GradePresets.with(own, name, grade))
            say("Racikan warna tersimpan")
        },
        onDelete = { preset -> keep(own - preset) },
        onImport = { bench ->
            asking = bench
            // Phones know no file type for .cube, so every file can be picked and is checked afterwards.
            runCatching { picker.launch(arrayOf("*/*")) }.onFailure { say("Di HP ini tidak ada aplikasi untuk memilih berkas") }
        },
        onDeleteTable = { table ->
            tables = tables - table
            scope.launch(Dispatchers.IO) { store.delete(table.id) }
        },
    )
}
