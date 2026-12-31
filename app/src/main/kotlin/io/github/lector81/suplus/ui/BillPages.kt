package io.github.lector81.suplus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.lector81.suplus.core.BILL_EVERY
import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.billDays
import io.github.lector81.suplus.core.money
import io.github.lector81.suplus.core.parseMoney
import io.github.lector81.suplus.core.unpaid
import java.time.LocalDate
import java.time.YearMonth

private val MONTH_NAMES = listOf("Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec", "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień")

private fun billColor(due: LocalDate, today: LocalDate, before: Int) = if (due < today) C.Red else if (due <= today.plusDays(before.toLong())) C.Orange else C.Blue

/** Kafelek na ekranie Dom: najblizsza oplata, bez kwoty, bo ekran widza tez goscie. */
@Composable
internal fun BillTile(ui: UiState, modifier: Modifier = Modifier, open: () -> Unit) {
    val today = ui.now.toLocalDate()
    val list = unpaid(ui.settings.bills)
    val b = list.firstOrNull() ?: return
    val more = list.count { it.due == b.due } - 1
    val color = billColor(b.due, today, ui.settings.billsBefore)
    HomeTile(Icons.Bill, color, "otwórz opłaty", modifier, open) {
        Column(Modifier.weight(1f)) {
            Txt("OPŁATA · ${dayText(b.due)}", T.s16, C.Mut, lines = 1)
            Txt(b.name + if (more > 0) " i jeszcze $more" else "", T.s20, lines = 1)
        }
        Txt(billDays(b.due, today), T.s20, if (color == C.Blue) C.Fg else color, lines = 1)
    }
}

@Composable
internal fun BillsPage(ui: UiState, actions: Actions, ask: (Question) -> Unit) {
    val today = ui.now.toLocalDate()
    var editing by remember { mutableStateOf<Bill?>(null) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val save = { f: (List<Bill>) -> List<Bill> -> actions.change { it.copy(bills = f(it.bills)) } }
    val replace = { id: Long, f: (Bill) -> Bill -> save { l -> l.map { if (it.id == id) f(it) else it } } }
    BackHandler(editing != null) { editing = null }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        editing?.let { b ->
            return@Column BillForm(b, today, { editing = null }, {
                ask(Question("Usunąć „${b.name}”?", "Zniknie też historia zapłat tego rachunku.", "Usuń") { save { l -> l.filter { it.id != b.id } }; editing = null })
            }) { n -> save { l -> if (l.any { it.id == n.id }) l.map { if (it.id == n.id) n else it } else l + n }; editing = null }
        }
        val bills = ui.settings.bills
        val open = unpaid(bills)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Card("DO ZAPŁATY") {
                    if (open.isEmpty()) Txt(if (bills.isEmpty()) "Dodaj pierwszy rachunek, np. prąd, wodę albo internet." else "Wszystko zapłacone.", T.s20, if (bills.isEmpty()) C.Mut else C.Green)
                    for (b in open) Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "zmień") { editing = b }.heightIn(min = 60.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        val color = billColor(b.due, today, ui.settings.billsBefore)
                        Box(Modifier.size(14.dp).background(color, CircleShape))
                        Column(Modifier.weight(1f)) {
                            Txt(b.name, T.s20, lines = 1)
                            Txt("${b.due.dayOfMonth} ${MONTHS[b.due.monthValue - 1]} · ${billDays(b.due, today)}", T.s16, if (color == C.Blue) C.Mut else color, lines = 1)
                        }
                        b.cents?.let { Txt(money(it), T.s20, lines = 1) }
                        Btn({ replace(b.id) { it.pay(today) } }, Modifier.height(48.dp), "Zapłacone", label = "Zapłacone: ${b.name}", style = T.s16)
                    }
                    Btn({ editing = Bill(System.currentTimeMillis(), "", null, picked?.takeIf { it >= today } ?: today, 1) }, Modifier.height(52.dp), "Dodaj rachunek", bg = C.Acc, fg = C.OnAcc)
                }
                val paid = bills.mapNotNull { b -> b.paid.lastOrNull()?.let { b to it } }.sortedByDescending { it.second.on }.take(8)
                if (paid.isNotEmpty()) Card("OSTATNIO ZAPŁACONE") {
                    for ((b, p) in paid) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Check, null, Modifier.size(16.dp), tint = C.Green)
                        Column(Modifier.weight(1f)) {
                            Txt(b.name, T.s20, lines = 1)
                            Txt("${p.on.dayOfMonth} ${MONTHS[p.on.monthValue - 1]}, termin ${p.due.dayOfMonth} ${MONTHS[p.due.monthValue - 1]}", T.s16, C.Mut, lines = 1)
                        }
                        p.cents?.let { Txt(money(it), T.s16, C.Mut, lines = 1) }
                        Btn({ replace(b.id) { it.undo() } }, Modifier.height(44.dp), "Cofnij", label = "Cofnij: ${b.name}", style = T.s16)
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Card("KALENDARZ") {
                    val due = bills.mapNotNull { b -> b.dueIn(month)?.let { b to it } }.sortedBy { it.second }
                    val paid = bills.flatMap { b -> b.paid.filter { YearMonth.from(it.due) == month }.map { b to it } }
                    MonthGrid(month, { month = it; picked = null }, today, picked, { d ->
                        due.filter { it.second == d }.map { billColor(d, today, ui.settings.billsBefore) } + paid.filter { it.second.due == d }.map { C.Green }
                    }) { picked = if (picked == it) null else it }
                    val day = picked
                    val rows = due.map { (b, d) -> Triple(d, b.name, b.cents) }.filter { day == null || it.first == day }
                    val gone = paid.map { (b, p) -> Triple(p.due, b.name, p.cents) }.filter { day == null || it.first == day }
                    if (day != null) {
                        Txt(dayText(day), T.s16, C.Mut)
                        for ((_, n, c) in rows) DayRow(n, c, C.Fg)
                        for ((_, n, c) in gone) DayRow("$n, zapłacone", c, C.Green)
                        if (rows.isEmpty() && gone.isEmpty()) Txt("Brak opłat.", T.s20, C.Mut)
                    } else {
                        DayRow("Do zapłaty w tym miesiącu", rows.sumOf { it.third ?: 0 }, C.Fg)
                        if (gone.isNotEmpty()) DayRow("Zapłacone", gone.sumOf { it.third ?: 0 }, C.Green)
                        val none = rows.count { it.third == null }
                        if (none > 0) Txt("Bez wpisanej kwoty: $none", T.s16, C.Mut)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRow(name: String, cents: Long?, color: Color) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Txt(name, T.s20, color, Modifier.weight(1f), lines = 1)
    if (cents != null) Txt(money(cents), T.s20, color, lines = 1)
}

/** Miesiac od poniedzialku; kropki pod dniem to oplaty. */
@Composable
private fun MonthGrid(month: YearMonth, onMonth: (YearMonth) -> Unit, today: LocalDate, picked: LocalDate?, dots: (LocalDate) -> List<Color>, onDay: (LocalDate) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Btn({ onMonth(month.minusMonths(1)) }, Modifier.size(48.dp), icon = Icons.Left, label = "Poprzedni miesiąc")
        Txt("${MONTH_NAMES[month.monthValue - 1]} ${month.year}", T.s20, modifier = Modifier.weight(1f), lines = 1, align = TextAlign.Center)
        Btn({ onMonth(month.plusMonths(1)) }, Modifier.size(48.dp), icon = Icons.Right, label = "Następny miesiąc")
    }
    Row { for (d in listOf("pn", "wt", "śr", "cz", "pt", "so", "nd")) Txt(d, T.s16, C.Mut, Modifier.weight(1f).padding(top = 6.dp), align = TextAlign.Center) }
    val shift = month.atDay(1).dayOfWeek.value - 1
    for (week in 0 until (shift + month.lengthOfMonth() + 6) / 7) Row {
        for (i in 0..6) {
            val n = week * 7 + i - shift + 1
            if (n !in 1..month.lengthOfMonth()) { Box(Modifier.weight(1f)); continue }
            val d = month.atDay(n)
            val shape = RoundedCornerShape(12.dp)
            Column(
                Modifier.weight(1f).height(46.dp).ring(shape).clip(shape).background(if (d == picked) C.Btn else Color.Transparent)
                    .then(if (d == today) Modifier.border(2.dp, C.Acc, shape) else Modifier).clickable { onDay(d) }.semantics { contentDescription = "$n ${MONTHS[month.monthValue - 1]}" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Txt("$n", T.s16, lines = 1)
                Row(Modifier.height(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) { for (c in dots(d).take(4)) Box(Modifier.size(7.dp).background(c, CircleShape)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BillForm(b: Bill, today: LocalDate, close: () -> Unit, remove: () -> Unit, save: (Bill) -> Unit) = Card(if (b.name.isEmpty()) "NOWY RACHUNEK" else "RACHUNEK") {
    var name by remember { mutableStateOf(b.name) }
    var sum by remember { mutableStateOf(b.cents?.let { money(it).removeSuffix("\u00a0zł") } ?: "") }
    var every by remember { mutableStateOf(b.every) }
    var due by remember { mutableStateOf(b.due) }
    var month by remember { mutableStateOf(YearMonth.from(b.due)) }
    var wrong by remember { mutableStateOf("") }
    val done = {
        val cents = parseMoney(sum)
        wrong = if (name.isBlank()) "Wpisz nazwę rachunku." else if (sum.isNotBlank() && cents == null) "Wpisz kwotę cyframi, np. 129,90." else ""
        if (wrong.isEmpty()) save(b.copy(name = name.trim(), cents = cents, every = every).move(due))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Column(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Field("Nazwa, np. Prąd", name, KeyboardType.Text) { name = it.take(40) }
            Field("Kwota w zł, możesz zostawić puste", sum, KeyboardType.Decimal, done) { sum = it.take(14) }
            Txt("Powtarzanie", T.s16, C.Mut)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { for ((n, t) in BILL_EVERY) Option(t, every == n) { every = n } }
            if (wrong.isNotEmpty()) Txt(wrong, T.s20, C.Red)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Btn(done, Modifier.weight(1f).height(56.dp), "Zapisz", bg = C.Acc, fg = C.OnAcc)
                Btn(close, Modifier.weight(1f).height(56.dp), "Anuluj")
                if (b.name.isNotEmpty()) Btn(remove, Modifier.weight(1f).height(56.dp), "Usuń", fg = C.Red)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt("Termin: ${dayText(due)} ${due.year}", T.s20, lines = 1)
            MonthGrid(month, { month = it }, today, due, { emptyList() }) { due = it }
        }
    }
}

@Composable
internal fun BillsSetup(ui: UiState, actions: Actions) = Card("OPŁATY") {
    val s = ui.settings
    Txt("Rachunki dodajesz w zakładce Opłaty. Są zapisane tylko na tym urządzeniu, bez kopii: odinstalowanie aplikacji je usunie.", T.s16, C.Mut)
    Switch("Zakładka Opłaty", s.billsTab, "Wyłączenie chowa zakładkę i kafelek, rachunki zostają.") { v -> actions.change { it.copy(billsTab = v) } }
    if (!s.billsTab) return@Card
    Switch("Kafelek na ekranie Dom", s.billsHome, "Pokazuje najbliższą opłatę, bez kwoty.") { v -> actions.change { it.copy(billsHome = v) } }
    Switch("Przypomnienia", s.billsRemind, "Powiadomienie w panelu przed terminem, w dniu terminu i dzień po nim, od 8:00. Panel musi być włączony.") { v -> actions.change { it.copy(billsRemind = v) } }
    Line("Ile dni wcześniej", "Od tego dnia opłata jest też pomarańczowa.") { for (n in listOf(1, 3, 5, 7)) Option("$n", s.billsBefore == n) { actions.change { it.copy(billsBefore = n) } } }
}
