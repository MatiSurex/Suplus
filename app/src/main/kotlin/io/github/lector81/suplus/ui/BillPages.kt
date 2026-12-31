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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.lector81.suplus.Settings
import io.github.lector81.suplus.core.BILL_EVERY
import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.CHECK_EVERY
import io.github.lector81.suplus.core.billDays
import io.github.lector81.suplus.core.money
import io.github.lector81.suplus.core.parseMoney
import io.github.lector81.suplus.core.unpaid
import java.time.LocalDate
import java.time.YearMonth

private val MONTH_NAMES = listOf("Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec", "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień")

private fun billColor(due: LocalDate, today: LocalDate, before: Int) = if (due < today) C.Red else if (due <= today.plusDays(before.toLong())) C.Orange else C.Blue

/** Dwie listy terminow na tej samej stronie: oplaty i przeglady. */
internal class Book(
    val list: (Settings) -> List<Bill>, val put: Settings.(List<Bill>) -> Settings, val before: (Settings) -> Int, val every: List<Pair<Int, String>>, val icon: () -> ImageVector,
    val tile: String, val open: String, val empty: String, val clear: String, val done: String, val last: String, val add: String, val fresh: String, val form: String, val hint: String,
    val sum: String, val ready: List<String> = emptyList(), val ask: Boolean = false /* od kiedy liczyc nastepny termin */,
)

internal val BILLS = Book(
    { it.bills }, { copy(bills = it) }, { it.billsBefore }, BILL_EVERY, { Icons.Bill }, "OPŁATA", "DO ZAPŁATY", "Dodaj pierwszy rachunek, np. prąd, wodę albo internet.", "Wszystko zapłacone.",
    "Zapłacone", "OSTATNIO ZAPŁACONE", "Dodaj rachunek", "NOWY RACHUNEK", "RACHUNEK", "Nazwa, np. Prąd", "Do zapłaty w tym miesiącu",
)
internal val CHECKS = Book(
    { it.checks }, { copy(checks = it) }, { it.checksBefore }, CHECK_EVERY, { Icons.Todo }, "PRZEGLĄDY", "NADCHODZĄCE", "Dodaj pierwszy termin, np. przegląd auta, OC albo kominiarza.", "Wszystko zrobione.",
    "Zrobione", "OSTATNIO ZROBIONE", "Dodaj termin", "NOWY TERMIN", "TERMIN", "Nazwa, np. Przegląd auta", "Koszty w tym miesiącu",
    listOf("Przegląd auta", "Ubezpieczenie auta", "Przegląd pompy ciepła", "Kominiarz", "Przegląd klimatyzacji", "Ubezpieczenie domu"), ask = true,
)

private fun LocalDate.short(today: LocalDate) = "$dayOfMonth ${MONTHS[monthValue - 1]}" + if (year != today.year) " $year" else ""

/** Kafelek na ekranie Dom: najblizsza oplata albo przeglad, bez kwoty, bo ekran widza tez goscie. */
@Composable
internal fun BillTile(ui: UiState, book: Book, short: Boolean, modifier: Modifier = Modifier, open: () -> Unit) {
    val today = ui.now.toLocalDate()
    val list = unpaid(book.list(ui.settings))
    val b = list.firstOrNull() ?: return
    val more = list.count { it.due == b.due } - 1
    val color = billColor(b.due, today, book.before(ui.settings))
    HomeTile(book.icon(), color, "otwórz terminy", modifier, open) {
        Column(Modifier.weight(1f)) {
            Txt("${book.tile} · ${if (short) shortDay(b.due) else dayText(b.due)}", T.s16, C.Mut, lines = 1)
            Txt(b.name + if (more > 0) " i jeszcze $more" else "", T.s20, lines = 1)
        }
        Txt(if (short && b.due < today) "po terminie" else billDays(b.due, today), T.s20, if (color == C.Blue) C.Fg else color, lines = 1)
    }
}

@Composable
internal fun BillsPage(ui: UiState, book: Book, actions: Actions, ask: (Question) -> Unit) {
    val today = ui.now.toLocalDate()
    val before = book.before(ui.settings)
    var editing by remember { mutableStateOf<Bill?>(null) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val save = { f: (List<Bill>) -> List<Bill> -> actions.change { book.run { it.put(f(list(it))) } } }
    val replace = { id: Long, f: (Bill) -> Bill -> save { l -> l.map { if (it.id == id) f(it) else it } } }
    val pay = { b: Bill ->
        val a = b.nextDue(today, false)
        val c = b.nextDue(today, true)
        if (!book.ask || a == c) replace(b.id) { it.pay(today) }
        else ask(Question(b.name, "Od kiedy liczyć następny termin?", "", listOf(
            "Od dziś: ${c.dayOfMonth} ${MONTHS[c.monthValue - 1]} ${c.year}" to { replace(b.id) { it.pay(today, true) } },
            "Od poprzedniego terminu: ${a.dayOfMonth} ${MONTHS[a.monthValue - 1]} ${a.year}" to { replace(b.id) { it.pay(today) } },
        )) {})
    }
    val any = book.list(ui.settings).isNotEmpty()
    LaunchedEffect(any) { if (any) actions.allowReminders(false) }
    BackHandler(editing != null) { editing = null }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        editing?.let { b ->
            return@Column BillForm(b, book, today, { editing = null }, {
                ask(Question("Usunąć „${b.name}”?", "Zniknie też historia tego wpisu.", "Usuń") { save { l -> l.filter { it.id != b.id } }; editing = null })
            }) { n -> save { l -> if (l.any { it.id == n.id }) l.map { if (it.id == n.id) n else it } else l + n }; editing = null }
        }
        val bills = book.list(ui.settings)
        val open = unpaid(bills)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Card(book.open) {
                    if (open.isEmpty()) Txt(if (bills.isEmpty()) book.empty else book.clear, T.s20, if (bills.isEmpty()) C.Mut else C.Green)
                    for (b in open) Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "zmień") { editing = b }.heightIn(min = 60.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        val color = billColor(b.due, today, before)
                        Box(Modifier.size(14.dp).background(color, CircleShape))
                        Column(Modifier.weight(1f)) {
                            Txt(b.name, T.s20, lines = 1)
                            Txt("${b.due.short(today)} · ${billDays(b.due, today)}", T.s16, if (color == C.Blue) C.Mut else color, lines = 1)
                        }
                        b.cents?.let { Txt(money(it), T.s20, lines = 1) }
                        Btn({ pay(b) }, Modifier.height(48.dp), book.done, label = "${book.done}: ${b.name}", style = T.s16)
                    }
                    Btn({ editing = Bill(System.currentTimeMillis(), "", null, picked?.takeIf { it >= today } ?: today, book.every[0].first) }, Modifier.height(52.dp), book.add, bg = C.Acc, fg = C.OnAcc)
                }
                val paid = bills.mapNotNull { b -> b.paid.lastOrNull()?.let { b to it } }.sortedByDescending { it.second.on }.take(8)
                if (paid.isNotEmpty()) Card(book.last) {
                    for ((b, p) in paid) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Check, null, Modifier.size(16.dp), tint = C.Green)
                        Column(Modifier.weight(1f)) {
                            Txt(b.name, T.s20, lines = 1)
                            Txt("${p.on.short(today)}, termin ${p.due.short(today)}", T.s16, C.Mut, lines = 1)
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
                        due.filter { it.second == d }.map { billColor(d, today, before) } + paid.filter { it.second.due == d }.map { C.Green }
                    }) { picked = if (picked == it) null else it }
                    val day = picked
                    val rows = due.map { (b, d) -> Triple(d, b.name, b.cents) }.filter { day == null || it.first == day }
                    val gone = paid.map { (b, p) -> Triple(p.due, b.name, p.cents) }.filter { day == null || it.first == day }
                    if (day != null) {
                        Txt(dayText(day), T.s16, C.Mut)
                        for ((_, n, c) in rows) DayRow(n, c, C.Fg)
                        for ((_, n, c) in gone) DayRow("$n, ${book.done.lowercase()}", c, C.Green)
                        if (rows.isEmpty() && gone.isEmpty()) Txt("Brak opłat.", T.s20, C.Mut)
                    } else {
                        DayRow(book.sum, rows.sumOf { it.third ?: 0 }, C.Fg)
                        if (gone.isNotEmpty()) DayRow(book.done, gone.sumOf { it.third ?: 0 }, C.Green)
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
private fun BillForm(b: Bill, book: Book, today: LocalDate, close: () -> Unit, remove: () -> Unit, save: (Bill) -> Unit) = Card(if (b.name.isEmpty()) book.fresh else book.form) {
    var name by remember { mutableStateOf(b.name) }
    var sum by remember { mutableStateOf(b.cents?.let { money(it).removeSuffix("\u00a0zł") } ?: "") }
    var every by remember { mutableStateOf(b.every) }
    var due by remember { mutableStateOf(b.due) }
    var month by remember { mutableStateOf(YearMonth.from(b.due)) }
    var wrong by remember { mutableStateOf("") }
    val done = {
        val cents = parseMoney(sum)
        wrong = if (name.isBlank()) "Wpisz nazwę." else if (sum.isNotBlank() && cents == null) "Wpisz kwotę cyframi, np. 129,90." else ""
        if (wrong.isEmpty()) save(b.copy(name = name.trim(), cents = cents, every = every).move(due))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Column(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (b.name.isEmpty() && book.ready.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { for (t in book.ready) Option(t, name == t) { name = t } }
            Field(book.hint, name, KeyboardType.Text) { name = it.take(40) }
            Field("Kwota w zł, możesz zostawić puste", sum, KeyboardType.Decimal, done) { sum = it.take(14) }
            Txt("Powtarzanie", T.s16, C.Mut)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { for ((n, t) in book.every) Option(t, every == n) { every = n } }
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
internal fun BillsSetup(ui: UiState, actions: Actions, ask: (Question) -> Unit) = Card("OPŁATY") {
    val s = ui.settings
    Txt("Rachunki dodajesz w zakładce Opłaty. Są zapisane tylko na tym urządzeniu.", T.s16, C.Mut)
    Switch("Zakładka Opłaty", s.billsTab, "Wyłączenie chowa zakładkę i kafelek, rachunki zostają.") { v -> actions.change { it.copy(billsTab = v) } }
    if (!s.billsTab) return@Card
    Switch("Kafelek na ekranie Dom", s.billsHome, "Pojawia się dopiero, gdy termin jest blisko albo minął. Bez kwoty.") { v -> actions.change { it.copy(billsHome = v) } }
    Switch("Przypomnienia", s.billsRemind, "Około 8:00: przed terminem, w dniu terminu i dzień po nim. Także gdy aplikacja jest zamknięta.") { v -> actions.change { it.copy(billsRemind = v) } }
    Allow(ui, s.billsRemind, actions)
    Line("Ile dni wcześniej", "Od tego dnia widać kafelek, a opłata jest pomarańczowa.") { for (n in listOf(3, 5, 7, 14)) Option("$n", s.billsBefore == n) { actions.change { it.copy(billsBefore = n) } } }
    CopyLine(actions, ask)
}

@Composable
internal fun ChecksSetup(ui: UiState, actions: Actions, ask: (Question) -> Unit) = Card("PRZEGLĄDY") {
    val s = ui.settings
    Txt("Przeglądy i ubezpieczenia dodajesz w zakładce Przeglądy. Są zapisane tylko na tym urządzeniu.", T.s16, C.Mut)
    Switch("Zakładka Przeglądy", s.checksTab, "Wyłączenie chowa zakładkę i kafelek, terminy zostają.") { v -> actions.change { it.copy(checksTab = v) } }
    if (!s.checksTab) return@Card
    Switch("Kafelek na ekranie Dom", s.checksHome, "Pojawia się dopiero, gdy termin jest blisko albo minął.") { v -> actions.change { it.copy(checksHome = v) } }
    Switch("Przypomnienia", s.checksRemind, "Około 8:00: przed terminem, na tydzień przed, w dniu terminu i dzień po nim. Także gdy aplikacja jest zamknięta.") { v -> actions.change { it.copy(checksRemind = v) } }
    Allow(ui, s.checksRemind, actions)
    Line("Ile dni wcześniej", "Od tego dnia widać kafelek.") { for (n in listOf(7, 14, 21, 30, 60)) Option("$n", s.checksBefore == n) { actions.change { it.copy(checksBefore = n) } } }
    CopyLine(actions, ask)
}

@Composable
internal fun Allow(ui: UiState, on: Boolean, actions: Actions, why: String = "Bez zgody Androida przypomnienia zobaczysz tylko w otwartym panelu.") {
    if (on && !ui.canNotify) Line("Powiadomienia są wyłączone", why) { Btn({ actions.allowReminders(true) }, Modifier.height(48.dp), "Włącz", style = T.s16, bg = C.Acc, fg = C.OnAcc) }
}

@Composable
private fun CopyLine(actions: Actions, ask: (Question) -> Unit) = Line("Kopia w pliku", "Opłaty, przeglądy i harmonogram śmieci: na nowe urządzenie albo na wypadek odinstalowania.") {
    Btn(actions::saveDates, Modifier.height(48.dp), "Zapisz", style = T.s16)
    Btn({ ask(Question("Wczytać terminy z pliku?", "Obecne opłaty, przeglądy i harmonogram śmieci zostaną zastąpione.", "Wczytaj") { actions.loadDates() }) }, Modifier.height(48.dp), "Wczytaj", style = T.s16)
}
