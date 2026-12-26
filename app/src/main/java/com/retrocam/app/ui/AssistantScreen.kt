package com.retrocam.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.retrocam.app.assistant.AssistantSession
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.ui.kit.bodyPaint

@Composable
fun AssistantScreen(
    session: AssistantSession,
    catalog: RecipeCatalog,
    onUseCombo: (ComboSpec, withSetup: Boolean) -> Unit,
    onEditPhoto: (Uri, ComboSpec) -> Unit,
    onBack: () -> Unit,
) {
    // The system picker needs no storage permission and hands over only the chosen photo.
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) session.startWithPhoto(uri, catalog) }

    AssistantLayout(
        state = session.state,
        onChooseGoal = session::chooseGoal,
        onPickPhoto = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onUse = onUseCombo,
        onEdit = { combo -> session.photo?.let { onEditPhoto(it, combo) } },
        onTryRemaining = session::tryRemaining,
        onJudge = session::judge,
        onClearTally = session::clearTally,
        onAsk = session::ask,
        onTeach = session::teach,
        onForget = session::forget,
        suggest = { typed -> session.suggest(typed) },
        onBack = onBack,
        modifier = Modifier
            .bodyPaint()
            .systemBarsPadding()
            .displayCutoutPadding(),
    )
}
