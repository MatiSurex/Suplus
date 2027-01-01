package io.github.lector81.suplus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.lector81.suplus.ShareState
import io.github.lector81.suplus.core.ShareCode

/** Przekazanie wygladu: kod na jednym urzadzeniu, pole do wpisania na drugim. */
@Composable
internal fun ShareBox(state: ShareState, actions: Actions) = Shade(actions::closeShare, step = state::class) {
    Column(Modifier.width(620.dp).background(C.Card, RoundedCornerShape(28.dp)).keepTaps().padding(32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        when (state) {
            is ShareState.Sending -> {
                Txt(if (state.pair) "Połącz urządzenia" else "Wyślij wygląd", T.s24)
                Txt(if (state.pair) "Na drugim urządzeniu otwórz Ustawienia → Urządzenie → Wspólne dane → Wpisz kod:" else "Na drugim urządzeniu otwórz Panel → Wygląd → Odbierz i wpisz ten kod:", T.s20, C.Mut)
                Column(Modifier.fillMaxWidth().background(C.Tile, RoundedCornerShape(18.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) { Txt(ShareCode.pretty(state.code), T.s60, C.Green, lines = 1) }
                Txt("Kod działa raz, dopóki to okno jest otwarte.", T.s16, C.Mut)
            }

            is ShareState.Entering -> {
                var code by remember { mutableStateOf("") }
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                val ready = code.length == 9 && !state.busy
                Txt(if (state.pair) "Połącz urządzenia" else "Odbierz wygląd", T.s24)
                Txt("Wpisz 9 cyfr z drugiego urządzenia.", T.s20, C.Mut)
                OutlinedTextField(
                    code, { t -> code = t.filter { it.isDigit() }.take(9) }, Modifier.fillMaxWidth().focusRequester(focus), textStyle = T.s36, singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { if (ready) actions.shareCode(code) }),
                )
                if (state.error.isNotEmpty()) Txt(state.error, T.s16, C.Orange)
                Btn({ actions.shareCode(code) }, Modifier.fillMaxWidth().height(60.dp), if (state.pair) { if (state.busy) "Łączę..." else "Połącz" } else if (state.busy) "Odbieram..." else "Odbierz", style = T.s24, bg = C.Acc, fg = C.OnAcc, enabled = ready)
            }

            is ShareState.Done -> { Txt("Gotowe", T.s24, C.Green); Txt(state.text, T.s20, C.Mut) }
            is ShareState.Failed -> { Txt("Nie udało się", T.s24, C.Orange); Txt(state.text, T.s20, C.Mut) }
            ShareState.Off -> Unit
        }
        val end = state is ShareState.Done || state is ShareState.Failed
        Row { Btn(actions::closeShare, Modifier.fillMaxWidth().height(56.dp), if (end) "Zamknij" else "Anuluj", style = T.s20) }
    }
}
