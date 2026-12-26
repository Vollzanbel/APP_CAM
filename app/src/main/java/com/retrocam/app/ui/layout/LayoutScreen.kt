package com.retrocam.app.ui.layout

import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.FeatureTip
import com.retrocam.app.ui.FeatureTipCard
import com.retrocam.app.ui.PanelSize
import com.retrocam.app.ui.ScreenHeader
import com.retrocam.app.ui.ViewfinderStatus
import com.retrocam.app.ui.kit.AskDialog
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.bodyPaint

/**
 * Opens the photo picker of the phone, for one place or for all empty ones, and gives the [session] what was
 * chosen. [layout] chooses a layout for so many photos when there are none yet.
 */
@Composable
fun rememberLayoutPicker(
    session: LayoutSession,
    onPicked: () -> Unit = {},
    onNothing: () -> Unit = {},
    layout: ((Int) -> PhotoTemplate?)? = null,
): (Int?) -> Unit {
    // The app may be closed while the picker lies open; the place is still known afterwards.
    var place by rememberSaveable { mutableStateOf<Int?>(null) }
    fun take(uris: List<Uri>) {
        if (uris.isEmpty()) onNothing() else session.fill(uris, place, layout).also { onPicked() }
    }
    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { take(listOfNotNull(it)) }
    val several = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MOST_PHOTOS)) { take(it) }
    return { at ->
        place = at
        (if (at == null) several else one).launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

/** What the back key does on the desk of a layout: first it closes what lies on top. */
@Composable
fun LayoutBackHandler(session: LayoutSession, onBack: () -> Unit) {
    val desk = session.desk
    BackHandler {
        when {
            session.busy != null -> Unit
            desk.listing -> desk.listing = false
            desk.swapping -> desk.swapping = false
            else -> onBack()
        }
    }
}

/** Puts photos together that were there already. [photo] is the first one; without it the user chooses some at once. */
@Composable
fun LayoutScreen(
    session: LayoutSession,
    shelf: LayoutShelf,
    catalog: RecipeCatalog,
    /** The packages of the user, whose names can stand under the photos. */
    own: List<OwnCombo>,
    photo: Uri?,
    tipsSeen: Set<String>,
    onTipSeen: (FeatureTip) -> Unit,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val touch = LocalTouch.current
    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val bench = session.bench
    val pick = rememberLayoutPicker(session, onNothing = { if (bench.photos.isEmpty()) onBack() }, layout = shelf::startFor)
    val notes = remember(bench.photos, bench.palette, own) { bench.notes(catalog, own) }

    // What the screen was opened with is dealt with once.
    var begun by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(session.ready) {
        if (!session.ready || begun) return@LaunchedEffect
        begun = true
        when {
            photo == null -> if (bench.photos.isEmpty()) pick(null)
            bench.photos.isEmpty() -> session.fill(listOf(photo), layout = shelf::startFor)
            else -> asking = true
        }
    }
    LaunchedEffect(session.saved) {
        if (!session.saved) return@LaunchedEffect
        session.saved = false
        session.clear()
        touch.feel(Feel.DONE)
        Toast.makeText(context, "Susunan foto tersimpan", Toast.LENGTH_SHORT).show()
        onSaved()
    }

    LayoutBackHandler(session, onBack)
    val tip = FeatureTip.LAYOUT.takeIf { bench.photos.isNotEmpty() && session.busy == null && !asking && it.name !in tipsSeen }
    BackHandler(enabled = tip != null) { tip?.let(onTipSeen) }

    Box(modifier = Modifier.fillMaxSize().bodyPaint().systemBarsPadding().displayCutoutPadding()) {
        if (bench.template == null) {
            ScreenHeader(title = "Atur susunan", onBack = onBack)
            val wait = session.busy ?: if (session.ready) null else "Memuat susunan"
            if (wait != null) ViewfinderStatus(icon = AppIcon.TEMPLATE, text = wait, modifier = Modifier.align(Alignment.Center))
        } else {
            LayoutEditor(
                bench = bench,
                desk = session.desk,
                notes = notes,
                shelf = shelf,
                busy = session.busy,
                message = session.message,
                onMessage = { session.message = it },
                onSave = { session.save(catalog, own, shelf.memory) },
                onStartOver = {
                    session.clear()
                    pick(null)
                },
                onPick = pick,
                onBack = onBack,
                landscape = landscape,
                size = if (configuration.screenHeightDp < (if (landscape) 380 else 740)) PanelSize.COMPACT else PanelSize.NORMAL,
                gridHeight = layoutGridHeight(configuration.screenHeightDp),
            )
        }
        if (asking) {
            AskDialog(
                title = "Ada susunan yang belum selesai",
                text = "Mulai yang baru dengan foto ini? Susunan yang lama dilepas.",
                confirm = "Mulai baru",
                dismiss = "Buka yang lama",
                onConfirm = {
                    asking = false
                    session.clear()
                    photo?.let { session.fill(listOf(it), layout = shelf::startFor) }
                },
                onDismiss = { asking = false },
            )
        }
        if (tip != null) FeatureTipCard(tip = tip, onDone = { onTipSeen(tip) })
    }
}

/** The list of layouts leaves something of the picture above it visible. */
fun layoutGridHeight(screenHeightDp: Int): Dp = (screenHeightDp - 440).coerceIn(172, 460).dp

/** As many photos as the largest layout has places. */
private const val MOST_PHOTOS = 9
