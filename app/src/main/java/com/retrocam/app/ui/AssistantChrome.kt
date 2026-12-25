package com.retrocam.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.retrocam.app.assistant.AdviceTopic
import com.retrocam.app.assistant.AssistantState
import com.retrocam.app.assistant.StyleFit
import com.retrocam.app.assistant.StyleSuggestion
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.StyleGoal
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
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
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The user may look at another suggestion; a new order starts at the best one again.
    var shownId by remember(state.suggestions) { mutableStateOf(state.suggestions.firstOrNull()?.combo?.id) }
    val shown = state.suggestions.firstOrNull { it.combo.id == shownId }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RetroDarkBackground),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScreenHeader(
            title = "Asisten AI",
            subtitle = "Bekerja di HP ini, tanpa internet",
            onBack = onBack,
            actions = { IconAction(icon = AppIcon.GALLERY, label = "Pilih foto dari HP", onClick = onPickPhoto) },
        )
        LazyColumn(
            state = list,
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (state.picture != null) {
                item(key = "picture") { JudgedPicture(state, state.pictures[shownId]) }
            }
            if (state.error != null) {
                item(key = "error") {
                    Text(
                        text = state.error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (state.picture == null) {
                item(key = "start") { StartCard(state, onPickPhoto) }
            }
            item(key = "goals") { GoalPills(state.goal, onChooseGoal) }
            if (shown != null) {
                item(key = "shown") {
                    SuggestionCard(
                        suggestion = shown,
                        canEdit = state.fromPhone,
                        onUse = { onUse(shown.combo) },
                        onEdit = { onEdit(shown.combo) },
                    )
                }
            }
            if (state.advice.isNotEmpty()) {
                item(key = "advice") {
                    InfoCard(title = "Saran memotret di kondisi ini") {
                        for (advice in state.advice) IconLine(advice.topic.icon(), advice.text)
                    }
                }
            }
            item(key = "how") { HowItWorks(startOpen = state.picture == null) }
            if (state.suggestions.size > 1) {
                item(key = "others") { SectionTitle("Semua paket, dari yang paling cocok") }
                items(state.suggestions, key = { it.combo.id }) { suggestion ->
                    SuggestionRow(
                        suggestion = suggestion,
                        picture = state.pictures[suggestion.combo.id],
                        selected = suggestion.combo.id == shownId,
                        onClick = {
                            shownId = suggestion.combo.id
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
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PICTURE_HEIGHT),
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
            state.step?.let { ViewfinderStatus(icon = AppIcon.ASSISTANT, text = it.text, progress = it.progress) }
            if (comparing && styled != null) {
                ViewfinderChip(text = "Asli", active = false, modifier = Modifier.align(Alignment.TopCenter).padding(12.dp))
            }
        }
        state.scene?.let { scene ->
            Text(
                text = "Yang terbaca: " + scene.findings.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun StartCard(state: AssistantState, onPickPhoto: () -> Unit) {
    InfoCard(title = "Bingung pilih gaya?") {
        Text(
            text = "Asisten mencoba semua paket pada foto Anda, lalu menyarankan yang paling cocok beserta alasannya.",
            style = MaterialTheme.typography.bodyMedium,
            color = RetroTextSecondary,
        )
        val step = state.step
        if (step != null) {
            Text(text = step.text, style = MaterialTheme.typography.bodySmall, color = RetroTextPrimary)
            LoadingLine(modifier = Modifier.fillMaxWidth())
        } else {
            PrimaryButton(text = "Pilih foto dari HP", onClick = onPickPhoto, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun GoalPills(goal: StyleGoal?, onChooseGoal: (StyleGoal?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Mau memotret apa?")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "auto") { FilterPill(text = "Otomatis", selected = goal == null, onClick = { onChooseGoal(null) }) }
            items(StyleGoal.entries, key = { it.name }) { entry ->
                FilterPill(
                    text = entry.label,
                    selected = entry == goal,
                    onClick = { onChooseGoal(if (entry == goal) null else entry) },
                )
            }
        }
    }
}

@Composable
private fun SuggestionCard(suggestion: StyleSuggestion, canEdit: Boolean, onUse: () -> Unit, onEdit: () -> Unit) {
    InfoCard(title = suggestion.combo.displayName, badge = suggestion.fit) {
        Text(text = suggestion.combo.suitedFor, style = MaterialTheme.typography.bodyMedium, color = RetroTextSecondary)
        if (suggestion.reasons.isNotEmpty()) {
            IconLine(AppIcon.COMBO, "Alasan: " + suggestion.reasons.joinToString(", ") + ".")
        }
        suggestion.caution?.let { IconLine(AppIcon.EXPOSURE, "Perhatikan: $it.") }
        IconLine(AppIcon.STAR, suggestion.combo.tip)
        PrimaryButton(text = "Pakai gaya ini di kamera", onClick = onUse, modifier = Modifier.fillMaxWidth())
        if (canEdit) {
            TextButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Edit foto ini dengan gaya ini", color = RetroTextPrimary)
            }
        }
        Text(
            text = "AI bisa keliru. Pakai sebagai saran, lalu nilai dengan mata Anda.",
            style = MaterialTheme.typography.labelSmall,
            color = RetroTextSecondary,
        )
    }
}

@Composable
private fun SuggestionRow(suggestion: StyleSuggestion, picture: ImageBitmap?, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(RetroSurface)
            .then(if (selected) Modifier.border(1.5.dp, RetroAmber, shape) else Modifier)
            .clickable(role = Role.Button, onClickLabel = "Lihat ${suggestion.combo.displayName}", onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (picture != null) {
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = suggestion.combo.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) RetroAmber else RetroTextPrimary,
            )
            Text(text = suggestion.fit.label, style = MaterialTheme.typography.labelMedium, color = suggestion.fit.color())
            val remark = suggestion.reasons.firstOrNull()?.replaceFirstChar(Char::uppercase)
                ?: suggestion.caution?.replaceFirstChar(Char::uppercase)
            Text(
                text = remark?.plus(".") ?: suggestion.combo.suitedFor,
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
                maxLines = 2,
            )
        }
    }
}

/** Explains the assistant honestly: what it does, what it does not do, and that it can be wrong. */
@Composable
private fun HowItWorks(startOpen: Boolean) {
    var open by rememberSaveable(startOpen) { mutableStateOf(startOpen) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(RetroSurface)
            .clickable(role = Role.Button, onClickLabel = if (open) "Tutup penjelasan" else "Buka penjelasan") { open = !open }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Cara kerja asisten",
                style = MaterialTheme.typography.titleSmall,
                color = RetroTextPrimary,
                modifier = Modifier.weight(1f),
            )
            LineIcon(
                icon = AppIcon.CHEVRON,
                tint = RetroTextSecondary,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = if (open) 270f else 90f },
            )
        }
        if (open) {
            IconLine(AppIcon.EXPOSURE, "Membaca kondisi foto: terang dan gelapnya, warnanya, dan apakah ada wajah.")
            IconLine(AppIcon.COMBO, "Mencoba setiap paket pada foto itu, lalu menilai apakah bayangan masih terbaca, cahaya tidak memutih, dan warnanya wajar.")
            IconLine(AppIcon.STAR, "Mengurutkan paket menurut hasil itu dan tujuan yang Anda pilih.")
            IconLine(AppIcon.LOCK, "Semua dihitung di HP dengan aturan penilaian. Foto tidak dikirim ke mana pun dan tidak disimpan.")
            Text(
                text = "AI bisa keliru. Wajah dari samping atau yang kecil sering tidak terbaca, dan selera tiap orang berbeda. " +
                    "Bila tebakannya kurang pas, pilih sendiri tujuannya di atas.",
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
            )
        }
    }
}

@Composable
private fun InfoCard(title: String, badge: StyleFit? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(RetroSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = RetroTextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (badge != null) {
                Text(
                    text = badge.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = badge.color(),
                    modifier = Modifier
                        .border(1.dp, badge.color(), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        content()
    }
}

/** Small icon with a sentence beside it. */
@Composable
fun IconLine(icon: AppIcon, text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LineIcon(icon = icon, tint = RetroAmber, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = RetroTextPrimary)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, color = RetroTextPrimary)
}

private fun StyleFit.color() = if (this == StyleFit.TRY) RetroTextSecondary else RetroAmber

private fun AdviceTopic.icon(): AppIcon = when (this) {
    AdviceTopic.FLASH -> AppIcon.FLASH_ON
    AdviceTopic.STEADY, AdviceTopic.TIMER -> AppIcon.TIMER
    AdviceTopic.BRIGHTNESS -> AppIcon.EXPOSURE
    AdviceTopic.PRO -> AppIcon.PRO
    AdviceTopic.GRID -> AppIcon.GRID
    AdviceTopic.ZOOM -> AppIcon.SEARCH
    AdviceTopic.TEMPLATE -> AppIcon.TEMPLATE
}

private val PICTURE_HEIGHT = 300.dp
