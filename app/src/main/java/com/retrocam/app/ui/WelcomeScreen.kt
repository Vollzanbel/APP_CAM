package com.retrocam.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.ui.theme.RetroDarkBackground
import kotlinx.coroutines.launch

/** Guide shown once after installing; settings can open it again. */
@Composable
fun WelcomeScreen(catalog: RecipeCatalog, templates: List<PhotoTemplate>, onDone: () -> Unit) {
    val pager = rememberPagerState { WelcomePage.entries.size }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = pager.currentPage > 0) {
        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    WelcomeLayout(
        catalog = catalog,
        templates = templates,
        pager = pager,
        onDone = onDone,
        modifier = Modifier
            .background(RetroDarkBackground)
            .systemBarsPadding()
            .displayCutoutPadding(),
    )
}
