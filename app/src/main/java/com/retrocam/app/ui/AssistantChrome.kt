package com.retrocam.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import com.retrocam.app.assistant.OwnName
import com.retrocam.app.assistant.SceneReading
import com.retrocam.app.assistant.Spot
import com.retrocam.app.assistant.StyleAssistant
import com.retrocam.app.assistant.StyleFit
import com.retrocam.app.assistant.StyleSuggestion
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.ShootingSetup
import com.retrocam.app.recipe.StyleGoal
import com.retrocam.app.ui.kit.AskDialog
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.NameDialog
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
    /** The second value tells whether flash, zoom, and light are set as well. */
    onUse: (ComboSpec, Boolean) -> Unit,
    onEdit: (ComboSpec) -> Unit,
    onTryRemaining: () -> Unit,
    onJudge: (Boolean) -> Unit,
    onClearTally: () -> Unit,
    onAsk: (Spot?) -> Unit,
    onTeach: (String) -> Unit,
    onForget: (String) -> Unit,
    /** Words that fit what the user has typed so far. */
    suggest: (String) -> List<String>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var teaching by rememberSaveable(state.picture) { mutableStateOf(false) }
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
                item(key = "picture") { JudgedPicture(state, state.pictures[shownId], onAsk) }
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
                item(key = "reading") { ReadingBlock(state, state.scene, onJudge, onClearTally, onAsk, onTeach = { teaching = true }) }
            }
            item(key = "goals") { GoalChoice(state.goal, state.mainGoal, state.goalNote, onChooseGoal) }
            if (shown != null) {
                item(key = "shown") {
                    SuggestionBlock(
                        suggestion = shown,
                        canEdit = state.fromPhone,
                        onUse = { withSetup -> onUse(shown.combo, withSetup) },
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
            if (state.ownNames.isNotEmpty()) {
                item(key = "own") { OwnNames(state.ownNames, onForget) }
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

    if (teaching && state.scene != null) {
        NameDialog(
            title = "Ini apa?",
            text = "Tulis nama yang benar, boleh juga nama Anda sendiri seperti \"Motor kesayangan\". Foto yang mirip akan dikenali dengan nama ini.",
            start = "",
            onDone = {
                teaching = false
                onTeach(it)
            },
            onDismiss = { teaching = false },
            longest = 40,
            confirm = "Ajari",
            suggest = suggest,
        )
    }
}

/**
 * The picture in the chosen look. A finger that rests on it shows the original, a short touch asks what lies
 * there.
 */
@Composable
private fun JudgedPicture(state: AssistantState, styled: ImageBitmap?, onAsk: (Spot?) -> Unit) {
    var comparing by remember { mutableStateOf(false) }
    val picture = (if (comparing) state.picture else styled ?: state.picture) ?: return
    val currentAsk by rememberUpdatedState(onAsk)
    val currentPart by rememberUpdatedState(state.question?.part)
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PICTURE_HEIGHT)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.aspectRatio(picture.width.toFloat() / picture.height, matchHeightConstraintsFirst = true)) {
                Image(
                    bitmap = picture,
                    contentDescription = if (comparing || styled == null) "Foto yang dinilai" else "Foto dengan gaya yang disarankan",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    tryAwaitRelease()
                                    comparing = false
                                },
                                onLongPress = { comparing = true },
                                onTap = {
                                    val spot = Spot(it.x / size.width, it.y / size.height)
                                    currentAsk(spot.takeIf { currentPart?.contains(spot.u, spot.v) != true })
                                },
                            )
                        },
                )
                val question = state.question
                val main = state.scene?.reading?.main
                // The main thing is only marked until the first look is there, which then deserves a clear view.
                if (question != null) SeenFrame(question.part, question.answer?.main?.thing, color = RetroAccent, modifier = Modifier.fillMaxSize())
                else if (main != null && state.suggestions.isEmpty()) SeenFrame(main.part, main.thing, color = Color.White, modifier = Modifier.fillMaxSize())
            }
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
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadingBlock(
    state: AssistantState,
    scene: SceneReading,
    onJudge: (Boolean) -> Unit,
    onClearTally: () -> Unit,
    onAsk: (Spot?) -> Unit,
    onTeach: () -> Unit,
) {
    val question = state.question
    val reading = state.shownReading
    Block(title = if (question == null) "Yang terbaca" else "Bagian yang Anda sentuh") {
        if (question != null && question.answer == null) {
            Text(text = "Melihat bagian itu lebih dekat", style = MaterialTheme.typography.bodySmall, color = RetroTextPrimary)
            LoadingLine(modifier = Modifier.fillMaxWidth())
        } else if (reading != null) {
            reading.things.ifEmpty { listOf(reading.headline) }.forEachIndexed { index, thing -> ThingBar(thing, first = index == 0) }
            if (reading.maybe.isNotEmpty()) {
                Text(text = "Mungkin juga ${reading.maybe.inOneLine()}", style = MaterialTheme.typography.bodySmall, color = RetroTextSecondary)
            }
            if (reading.areas.isNotEmpty()) AreaScale(reading.areas, modifier = Modifier.padding(top = 4.dp, bottom = 2.dp))
        }
        if (reading != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (question == null) "Sentuh bagian foto untuk bertanya. Tahan untuk melihat aslinya." else "Sentuh lagi bagian itu untuk kembali.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RetroTextFaint,
                    modifier = Modifier.weight(1f),
                )
                if (question != null) TextKey(text = "Seluruh foto", onClick = { onAsk(null) }, tone = KeyTone.QUIET)
            }
        }
        IconLine(AppIcon.TEMPLATE, "Isi foto: ${scene.content}")
        scene.reading?.manner?.takeIf { it.isNotEmpty() }?.let { IconLine(AppIcon.LENS, "Cara memotret: ${it.inOneLine()}") }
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
        if (reading != null) {
            TextKey(
                text = if (state.judgedRight == false) "Ajari nama yang benar" else "Beri nama sendiri",
                onClick = onTeach,
                tone = if (state.judgedRight == false) KeyTone.MAIN else KeyTone.PLAIN,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        state.lessonNote?.let { note ->
            // The new name makes the list above longer, which would push the answer off the screen.
            val place = remember { BringIntoViewRequester() }
            LaunchedEffect(note) { place.bringIntoView() }
            Text(text = note, style = MaterialTheme.typography.bodySmall, color = RetroTextPrimary, modifier = Modifier.bringIntoViewRequester(place))
        }
        val tally = state.tally
        if (tally.total > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Menurut penilaian Anda, ${tally.rightCount} dari ${tally.total} foto benar (${tally.percent}%)." +
                        (tally.weakest?.let { " Paling sering salah: $it." } ?: "") +
                        (state.formerTally?.let { " Pengenalan versi lama: ${it.percent}% dari ${it.total} foto." } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = RetroTextSecondary,
                    modifier = Modifier.weight(1f),
                )
                TextKey(text = "Ulang dari 0", onClick = onClearTally, tone = KeyTone.QUIET)
            }
        }
    }
}

/** What the user has taught, with the small pictures it was taught with. */
@Composable
private fun OwnNames(names: List<OwnName>, onForget: (String) -> Unit) {
    var forgetting by rememberSaveable { mutableStateOf<String?>(null) }
    Column {
        BlockTitle("Nama dari Anda")
        for (name in names) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (example in name.examples) {
                    Image(bitmap = example, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(46.dp).clip(Corners.picture))
                }
                Text(
                    text = name.word,
                    style = MaterialTheme.typography.titleSmall,
                    color = RetroTextPrimary,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                IconAction(icon = AppIcon.TRASH, label = "Hapus nama ${name.word}", onClick = { forgetting = name.word })
            }
            Hairline()
        }
    }
    forgetting?.let { word ->
        AskDialog(
            title = "Hapus nama ini?",
            text = "AI tidak lagi memakai nama \"$word\", dan foto contohnya ikut dihapus. Foto di galeri tidak berubah.",
            confirm = "Hapus",
            onConfirm = {
                forgetting = null
                onForget(word)
            },
            onDismiss = { forgetting = null },
        )
    }
}

/** Says how many looks were tried, and offers the others when this phone needs long for them. */
@Composable
private fun OthersHeader(state: AssistantState, onTryRemaining: () -> Unit) {
    val title = if (state.pictures.size >= state.lookCount) "Semua paket, dari yang paling cocok" else "Sudah dicoba ${state.pictures.size} dari ${state.lookCount} paket"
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
private fun SuggestionBlock(suggestion: StyleSuggestion, canEdit: Boolean, onUse: (withSetup: Boolean) -> Unit, onEdit: () -> Unit) {
    val combo = suggestion.combo
    Column {
        Column(
            modifier = Modifier.fillMaxWidth().background(RetroSurface).padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                EngravedLabel(suggestion.fit.label, color = suggestion.fit.color())
                Text(text = combo.displayName, style = MaterialTheme.typography.headlineSmall, color = RetroTextPrimary)
                Text(text = combo.suitedFor, style = MaterialTheme.typography.bodyMedium, color = RetroTextSecondary)
            }
            if (suggestion.reasons.isNotEmpty()) {
                IconLine(AppIcon.COMBO, "Alasan: " + suggestion.reasons.joinToString(", ") + ".")
            }
            suggestion.caution?.let { IconLine(AppIcon.EXPOSURE, "Perhatikan: $it.") }
            // Whoever judges a finished photo has nothing left to photograph.
            ComboGuide(combo, photographing = !canEdit)
            TextKey(text = "Pakai gaya ini di kamera", onClick = { onUse(false) }, tone = KeyTone.MAIN, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            if (!canEdit && combo.setup != ShootingSetup()) TextKey(text = "Pakai beserta setelannya", onClick = { onUse(true) }, modifier = Modifier.fillMaxWidth())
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
                IconLine(AppIcon.SEARCH, "Mengenali lebih dari 900 hal yang sering difoto, dari kucing dan motor sampai air, tembok, dan langit, lalu menghitung berapa persen gambar yang diisi masing-masing.")
                IconLine(AppIcon.LENS, "Melihat benda utamanya sekali lagi dari dekat. Bagian lain bisa Anda sentuh untuk bertanya.")
                IconLine(AppIcon.EDIT, "Belajar dari Anda: nama yang Anda ajarkan disimpan di HP ini dan dipakai untuk foto yang mirip.")
                IconLine(AppIcon.EXPOSURE, "Mengukur terang, warna, dan mencari wajah.")
                IconLine(AppIcon.COMBO, "Memilih ${StyleAssistant.LOOKS} paket yang paling menjanjikan untuk isi foto itu, lalu mencobanya satu per satu. Setiap hasil dinilai apakah bayangan masih terbaca, cahaya tidak memutih, dan warnanya wajar.")
                IconLine(AppIcon.STAR, "Mengurutkan paket menurut isi foto, hasil itu, dan tujuan yang Anda pilih.")
                IconLine(AppIcon.LOCK, "Semua dihitung di HP. Aplikasi ini tidak punya izin internet, jadi foto tidak bisa dikirim ke mana pun.")
                Text(
                    text = "AI bisa keliru. Benda kecil, foto gelap, dan benda yang mirip satu sama lain sering salah terbaca, dan selera tiap orang berbeda. " +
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
