package com.retrocam.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.retrocam.app.assistant.AdviceTopic
import com.retrocam.app.assistant.AssistantState
import com.retrocam.app.assistant.SceneReading
import com.retrocam.app.assistant.StyleFit
import com.retrocam.app.assistant.StyleSuggestion
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.StyleGoal
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroError
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextFaint
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlinx.coroutines.launch

/** The assistant: the judged picture on top, then the best look, the others, and advice for the scene. */
@Composable
fun AssistantLayout(
    state: AssistantState,
    onChooseGoal: (StyleGoal?) -> Unit,
    onPickPhoto: () -> Unit,
    onUse: (ComboSpec) -> Unit,
    onEdit: (ComboSpec) -> Unit,
    onTryRemaining: () -> Unit,
    onJudge: (Boolean) -> Unit,
    onClearTally: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The best look shows until the user opens another one; more finished looks must not take that away.
    var pickedId by remember(state.picture, state.goal) { mutableStateOf<String?>(null) }
    val shown = state.suggestions.firstOrNull { it.combo.id == pickedId } ?: state.suggestions.firstOrNull()
    val shownId = shown?.combo?.id
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val touch = LocalTouch.current
    val ready = state.suggestions.isNotEmpty()
    val wasReady = remember { booleanArrayOf(ready) }
    LaunchedEffect(ready) {
        if (ready && !wasReady[0]) touch.feel(Feel.DONE)
        wasReady[0] = ready
    }

    Column(modifier = modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHeader(
            title = "Asisten AI",
            subtitle = "Bekerja di HP ini, tanpa internet",
            onBack = onBack,
            actions = { IconAction(icon = AppIcon.GALLERY, label = "Pilih foto dari HP", onClick = onPickPhoto) },
        )
        LazyColumn(
            state = list,
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            flingBehavior = rememberHeavyFling(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            if (state.picture != null) {
                item(key = "picture") { JudgedPicture(state, state.pictures[shownId]) }
            }
            if (state.error != null) {
                item(key = "error") {
                    Text(text = state.error, style = MaterialTheme.typography.bodyMedium, color = RetroError, modifier = Modifier.padding(18.dp))
                }
            }
            if (state.picture == null) {
                item(key = "start") { StartBlock(state, onPickPhoto) }
            }
            if (state.scene != null) {
                item(key = "reading") { ReadingBlock(state, state.scene, onJudge, onClearTally) }
            }
            item(key = "goals") { GoalChoice(state.goal, state.mainGoal, state.goalNote, onChooseGoal) }
            if (shown != null) {
                item(key = "shown") {
                    SuggestionBlock(
                        suggestion = shown,
                        canEdit = state.fromPhone,
                        onUse = { onUse(shown.combo) },
                        onEdit = { onEdit(shown.combo) },
                    )
                }
            }
            if (state.advice.isNotEmpty()) {
                item(key = "advice") {
                    Block(title = "Saran memotret di kondisi ini") {
                        for (advice in state.advice) IconLine(advice.topic.icon(), advice.text)
                    }
                }
            }
            item(key = "how") { HowItWorks(startOpen = state.picture == null) }
            if (state.suggestions.isNotEmpty()) {
                item(key = "others") { OthersHeader(state, onTryRemaining) }
                items(state.suggestions, key = { it.combo.id }) { suggestion ->
                    SuggestionRow(
                        suggestion = suggestion,
                        picture = state.pictures[suggestion.combo.id],
                        selected = suggestion.combo.id == shownId,
                        onClick = {
                            pickedId = suggestion.combo.id
                            scope.launch { list.animateScrollToItem(0) }
                        },
                    )
                }
            }
        }
    }
}

/** The picture in the chosen look; the original shows while a finger rests on it. */
@Composable
private fun JudgedPicture(state: AssistantState, styled: ImageBitmap?) {
    var comparing by remember { mutableStateOf(false) }
    val picture = (if (comparing) state.picture else styled ?: state.picture) ?: return
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PICTURE_HEIGHT)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = picture,
                contentDescription = if (comparing || styled == null) "Foto yang dinilai" else "Foto dengan gaya yang disarankan",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                comparing = true
                                tryAwaitRelease()
                                comparing = false
                            },
                        )
                    },
            )
            // Once there is a suggestion, the picture stays free and the progress moves to the list.
            state.step?.takeIf { state.suggestions.isEmpty() }?.let {
                ViewfinderStatus(icon = AppIcon.ASSISTANT, text = it.text, progress = it.progress)
            }
            if (comparing && styled != null) {
                ViewfinderChip(text = "Asli", active = false, modifier = Modifier.align(Alignment.TopCenter).padding(12.dp))
            }
        }
        Hairline()
    }
}

/** What the assistant recognised and concluded, so a wrong reading is easy to spot and to correct. */
@Composable
private fun ReadingBlock(state: AssistantState, scene: SceneReading, onJudge: (Boolean) -> Unit, onClearTally: () -> Unit) {
    Block(title = "Yang terbaca") {
        scene.things.forEachIndexed { index, thing -> ThingBar(word = thing.word, percent = thing.percent, first = index == 0) }
        IconLine(AppIcon.TEMPLATE, "Jenis foto: ${scene.content}")
        IconLine(AppIcon.EXPOSURE, "Kondisi: " + scene.findings.joinToString(" · "))
        val goal = state.mainGoal
        if (goal != null) {
            IconLine(
                AppIcon.ASSISTANT,
                if (state.goal == null) {
                    "Tebakan AI: ${goal.label}. Kurang tepat? Pilih yang benar di bawah ini."
                } else {
                    "Pilihan Anda: ${goal.label}. Ketuk Otomatis untuk kembali ke tebakan AI."
                },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Apakah bacaan ini benar?",
                style = MaterialTheme.typography.labelLarge,
                color = RetroTextPrimary,
                modifier = Modifier.weight(1f),
            )
            WordTab(text = "Benar", selected = state.judgedRight == true, onClick = { onJudge(true) })
            WordTab(text = "Salah", selected = state.judgedRight == false, onClick = { onJudge(false) })
        }
        val tally = state.tally
        if (tally.total > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Menurut penilaian Anda, ${tally.rightCount} dari ${tally.total} foto benar (${tally.percent}%)." +
                        (tally.weakest?.let { " Paling sering salah: $it." } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = RetroTextSecondary,
                    modifier = Modifier.weight(1f),
                )
                TextKey(text = "Ulang dari 0", onClick = onClearTally, tone = KeyTone.QUIET)
            }
        }
    }
}

/** Says how many looks were tried, and offers the others when this phone needs long for them. */
@Composable
private fun OthersHeader(state: AssistantState, onTryRemaining: () -> Unit) {
    val title = if (state.step == null && state.waiting == null) "Semua paket, dari yang paling cocok" else "Sudah dicoba ${state.pictures.size} dari ${state.lookCount} paket"
    Column {
        BlockTitle(title)
        val step = state.step
        val waiting = state.waiting
        if (step != null || waiting != null) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step != null) {
                    Text(text = step.text + (step.remaining?.let { ", $it lagi" } ?: ""), style = MaterialTheme.typography.bodySmall, color = RetroTextSecondary)
                    LoadingLine(modifier = Modifier.fillMaxWidth(), progress = step.progress)
                }
                if (waiting != null) {
                    Text(
                        text = "Saran di atas berasal dari paket yang paling menjanjikan. Mencoba ${waiting.count} paket lainnya " +
                            "butuh ${waiting.duration} di HP ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RetroTextSecondary,
                    )
                    TextKey(text = "Coba ${waiting.count} paket lainnya", onClick = onTryRemaining, modifier = Modifier.fillMaxWidth())
                }
            }
            Hairline()
        }
    }
}

@Composable
private fun StartBlock(state: AssistantState, onPickPhoto: () -> Unit) {
    Block(title = "Bingung pilih gaya?") {
        Text(
            text = "Asisten mengenali isi foto Anda, mencoba paket yang cocok, lalu memberi saran beserta alasannya.",
            style = MaterialTheme.typography.bodyMedium,
            color = RetroTextSecondary,
        )
        val step = state.step
        if (step != null) {
            Text(text = step.text, style = MaterialTheme.typography.bodySmall, color = RetroTextPrimary)
            LoadingLine(modifier = Modifier.fillMaxWidth())
        } else {
            TextKey(text = "Pilih foto dari HP", onClick = onPickPhoto, tone = KeyTone.MAIN, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun GoalChoice(goal: StyleGoal?, guess: StyleGoal?, note: String?, onChooseGoal: (StyleGoal?) -> Unit) {
    Column {
        BlockTitle("Mau memotret apa?")
        LazyRow(contentPadding = PaddingValues(horizontal = 9.dp)) {
            item(key = "auto") {
                WordTab(text = if (goal == null && guess != null) "Otomatis: ${guess.label}" else "Otomatis", selected = goal == null, onClick = { onChooseGoal(null) })
            }
            items(StyleGoal.entries, key = { it.name }) { entry ->
                WordTab(text = entry.label, selected = entry == goal, onClick = { onChooseGoal(if (entry == goal) null else entry) })
            }
        }
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 10.dp),
            )
        }
        Hairline()
    }
}

@Composable
private fun SuggestionBlock(suggestion: StyleSuggestion, canEdit: Boolean, onUse: () -> Unit, onEdit: () -> Unit) {
    Column {
        Column(
            modifier = Modifier.fillMaxWidth().background(RetroSurface).padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                EngravedLabel(suggestion.fit.label, color = suggestion.fit.color())
                Text(text = suggestion.combo.displayName, style = MaterialTheme.typography.headlineSmall, color = RetroTextPrimary)
                Text(text = suggestion.combo.suitedFor, style = MaterialTheme.typography.bodyMedium, color = RetroTextSecondary)
            }
            if (suggestion.reasons.isNotEmpty()) {
                IconLine(AppIcon.COMBO, "Alasan: " + suggestion.reasons.joinToString(", ") + ".")
            }
            suggestion.caution?.let { IconLine(AppIcon.EXPOSURE, "Perhatikan: $it.") }
            IconLine(AppIcon.STAR, suggestion.combo.tip)
            TextKey(text = "Pakai gaya ini di kamera", onClick = onUse, tone = KeyTone.MAIN, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            if (canEdit) TextKey(text = "Edit foto ini dengan gaya ini", onClick = onEdit, modifier = Modifier.fillMaxWidth())
            Text(
                text = "AI bisa keliru. Pakai sebagai saran, lalu nilai dengan mata Anda.",
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextFaint,
            )
        }
        Hairline()
    }
}

@Composable
private fun SuggestionRow(suggestion: StyleSuggestion, picture: ImageBitmap?, selected: Boolean, onClick: () -> Unit) {
    val remark = suggestion.reasons.firstOrNull()?.replaceFirstChar(Char::uppercase) ?: suggestion.caution?.replaceFirstChar(Char::uppercase)
    IndexRow(
        title = suggestion.combo.displayName,
        subtitle = suggestion.fit.label,
        description = remark?.plus(".") ?: suggestion.combo.suitedFor,
        selected = selected,
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = "Lihat ${suggestion.combo.displayName}" },
        art = {
            if (picture != null) {
                Image(
                    bitmap = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.padding(vertical = 8.dp).size(68.dp).clip(Corners.picture),
                )
            }
        },
    )
}

/** Explains the assistant honestly: what it does, what it does not do, and that it can be wrong. */
@Composable
private fun HowItWorks(startOpen: Boolean) {
    var open by rememberSaveable(startOpen) { mutableStateOf(startOpen) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pushKey(label = if (open) "Tutup penjelasan" else "Buka penjelasan", depth = 0.012f) { open = !open }
                .heightIn(min = 54.dp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Cara kerja asisten",
                style = MaterialTheme.typography.titleSmall,
                color = RetroTextPrimary,
                modifier = Modifier.weight(1f),
            )
            val turn by animateFloatAsState(if (open) 270f else 90f, spring(dampingRatio = 0.8f, stiffness = 320f), label = "arrow")
            LineIcon(
                icon = AppIcon.CHEVRON,
                tint = RetroTextSecondary,
                modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = turn },
            )
        }
        if (open) {
            Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                IconLine(AppIcon.SEARCH, "Mengenali benda di foto dengan model gambar ML Kit dari Google, misalnya kucing, motor, kopi, atau sepatu, lalu menentukan jenis fotonya.")
                IconLine(AppIcon.EXPOSURE, "Mengukur terang, warna, dan mencari wajah.")
                IconLine(AppIcon.COMBO, "Mencoba 3 paket yang paling menjanjikan, lalu paket lainnya. Setiap hasil dinilai apakah bayangan masih terbaca, cahaya tidak memutih, dan warnanya wajar.")
                IconLine(AppIcon.STAR, "Mengurutkan paket menurut isi foto, hasil itu, dan tujuan yang Anda pilih.")
                IconLine(AppIcon.LOCK, "Semua dihitung di HP. Aplikasi ini tidak punya izin internet, jadi foto tidak bisa dikirim ke mana pun.")
                Text(
                    text = "AI bisa keliru. Benda kecil, wajah dari samping, dan foto gelap sering salah terbaca, dan selera tiap orang berbeda. " +
                        "Bila tebakannya kurang pas, pilih sendiri tujuannya di atas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RetroTextSecondary,
                )
            }
        }
        Hairline()
    }
}

/** A titled part of the page, closed by a line. */
@Composable
private fun Block(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        BlockTitle(title)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
            content = content,
        )
        Hairline()
    }
}

/** Small icon with a sentence beside it. */
@Composable
fun IconLine(icon: AppIcon, text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LineIcon(icon = icon, tint = RetroAccent, modifier = Modifier.padding(top = 1.dp).size(17.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = RetroTextPrimary)
    }
}

private fun StyleFit.color() = if (this == StyleFit.TRY) RetroTextSecondary else RetroAccent

private fun AdviceTopic.icon(): AppIcon = when (this) {
    AdviceTopic.FOCUS -> AppIcon.LENS
    AdviceTopic.FLASH -> AppIcon.FLASH_ON
    AdviceTopic.STEADY, AdviceTopic.TIMER -> AppIcon.TIMER
    AdviceTopic.BRIGHTNESS -> AppIcon.EXPOSURE
    AdviceTopic.PRO -> AppIcon.PRO
    AdviceTopic.GRID -> AppIcon.GRID
    AdviceTopic.ZOOM -> AppIcon.SEARCH
    AdviceTopic.TEMPLATE -> AppIcon.TEMPLATE
}

private val PICTURE_HEIGHT = 320.dp
