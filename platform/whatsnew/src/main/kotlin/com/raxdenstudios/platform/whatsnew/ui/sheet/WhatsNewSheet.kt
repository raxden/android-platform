package com.raxdenstudios.platform.whatsnew.ui.sheet

import androidx.activity.compose.BackHandler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The what's new bottom sheet with [release]. It calls [onClose] once, when the user closes it: the button and the
 * back gesture hide the sheet first, a drag down or a tap outside has already hidden it. Nothing is called when the
 * sheet leaves the composition without being closed, for example when its activity is destroyed.
 *
 * `ModalBottomSheet` keeps its own window open until it leaves the composition, so the sheet is only composed while
 * it is shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WhatsNewSheet(
    release: WhatsNewRelease,
    onClose: (WhatsNewCloseMethod) -> Unit,
) {
    var isShowing by remember { mutableStateOf(true) }
    // Set by the first way out, so a dismiss request during the hide animation of the button does not answer twice.
    var isClosing by remember { mutableStateOf(false) }
    if (!isShowing) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    fun hideAndClose(
        method: WhatsNewCloseMethod,
    ) {
        if (isClosing) return
        isClosing = true
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            // The answer is sent even if the hide animation was interrupted. A cancelled scope means the sheet left
            // the composition: whoever removed it already has its answer.
            if (!scope.isActive) return@invokeOnCompletion
            isShowing = false
            onClose(method)
        }
    }

    fun onDismissed() {
        if (isClosing) return
        isClosing = true
        isShowing = false
        onClose(WhatsNewCloseMethod.SWIPE)
    }

    ModalBottomSheet(
        onDismissRequest = ::onDismissed,
        sheetState = sheetState,
    ) {
        // Registered after the sheet's own back callback, so it wins and back is told apart from a swipe.
        BackHandler { hideAndClose(WhatsNewCloseMethod.BACK) }
        WhatsNewSheetContent(
            release = release,
            onClose = ::hideAndClose,
        )
    }
}
