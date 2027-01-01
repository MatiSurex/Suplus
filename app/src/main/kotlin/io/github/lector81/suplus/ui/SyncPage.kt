package io.github.lector81.suplus.ui

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.lector81.suplus.Peer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Oplaty, przeglady i smieci wspolne z innymi urzadzeniami w domu. */
@Composable
internal fun SyncPage(ui: UiState, actions: Actions, ask: (Question) -> Unit) = Card("WSPÓLNE DANE") {
    val s = ui.sync
    Txt("Opłaty, przeglądy i wywóz śmieci mogą być takie same na kilku urządzeniach. Zmiana na jednym pojawia się na drugim, gdy oba mają otwarte OneHome w tej samej sieci domowej. Dane nie przechodzą przez internet.", T.s16, C.Mut)
    if (!s.on) {
        Line("Połącz z drugim urządzeniem", "Na jednym pokaż kod, na drugim go wpisz. Niczego to nie usuwa: wpisy z obu urządzeń się połączą.") {
            Btn({ actions.linkDevice(true) }, Modifier.height(48.dp), "Pokaż kod", style = T.s16, bg = C.Acc, fg = C.OnAcc)
            Btn({ actions.linkDevice(false) }, Modifier.height(48.dp), "Wpisz kod", style = T.s16)
        }
        return@Card
    }
    if (s.peers.isEmpty()) Txt("Czekam, aż drugie urządzenie się odezwie.", T.s20)
    for (p in s.peers) Line(p.name, seen(p, ui.now.toLocalDate())) {}
    Line("Uzgodnij teraz", if (s.joining) "Dane z drugiego urządzenia jeszcze nie przyszły. Otwórz na nim OneHome." else "Dzieje się to samo po otwarciu, po zmianie i co minutę. Przycisk pomaga, gdy router zmienił adresy.") {
        Btn(actions::syncNow, Modifier.height(48.dp), if (s.busy) "Uzgadniam..." else "Uzgodnij", style = T.s16, enabled = !s.busy)
    }
    if (!s.joining) Line("Kolejne urządzenie", "Pokaż tu kod i wpisz go na nowym urządzeniu.") { Btn({ actions.linkDevice(true) }, Modifier.height(48.dp), "Pokaż kod", style = T.s16) }
    Line("Rozłącz to urządzenie", "Wpisy zostają na wszystkich urządzeniach, ale to przestanie się z nimi uzgadniać.") {
        Btn({ ask(Question("Rozłączyć to urządzenie?", "Opłaty, przeglądy i wywóz śmieci zostaną, ale zmiany nie będą już wspólne.", "Rozłącz") { actions.unlink() }) }, Modifier.height(48.dp), "Rozłącz", style = T.s16, fg = C.Red)
    }
}

private val AT = DateTimeFormatter.ofPattern("HH:mm")
private val DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("pl"))

private fun seen(p: Peer, today: LocalDate): String {
    if (p.at == 0L) return "Jeszcze nie uzgodniono"
    val t = Instant.ofEpochMilli(p.at).atZone(ZoneId.systemDefault())
    return "Ostatnio uzgodniono " + (if (t.toLocalDate() == today) "dziś" else t.format(DAY)) + " o " + t.format(AT)
}
