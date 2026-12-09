package com.clicklocal.vvn.android.common

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager

/**
 * Oculta el teclado cuando el usuario deja de escribir, quitando el foco del campo
 * con [FocusManager.clearFocus] (a diferencia de `SoftwareKeyboardController.hide()`,
 * no deja el cursor activo). Equivale a `.scrollDismissesKeyboard` de iOS:
 *
 * - Al arrastrar la lista: solo con scroll del usuario ([NestedScrollSource.UserInput]),
 *   para no cerrar el teclado cuando Compose desplaza la lista para mostrar el campo
 *   con foco.
 * - Al tocar una zona vacía: los toques que consumen botones, campos o el propio
 *   scroll no llegan aquí.
 *
 * Uso: `LazyColumn(Modifier.then(rememberKeyboardDismissModifier()))`.
 */
@Composable
fun rememberKeyboardDismissModifier(): Modifier {
    val focusManager = LocalFocusManager.current
    return remember(focusManager) {
        Modifier
            .nestedScroll(ClearFocusOnUserScroll(focusManager))
            .pointerInput(focusManager) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
    }
}

private class ClearFocusOnUserScroll(private val focusManager: FocusManager) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y != 0f) focusManager.clearFocus()
        return Offset.Zero
    }
}
