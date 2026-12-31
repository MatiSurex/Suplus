package io.github.lector81.suplus.ui

import io.github.lector81.suplus.Settings
import io.github.lector81.suplus.core.BoxItem
import io.github.lector81.suplus.core.Boxes
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.HomeBox
import io.github.lector81.suplus.core.ItemKind
import io.github.lector81.suplus.core.Tab
import io.github.lector81.suplus.core.channelsFor
import io.github.lector81.suplus.core.channelsIn
import io.github.lector81.suplus.core.ordered
import io.github.lector81.suplus.core.roomsOf
import io.github.lector81.suplus.core.tabOf
import io.github.lector81.suplus.core.visibleTabs

/** Karta, na ktorej stoja boksy: Dom, rodzaj urzadzen albo lokalizacja. Kazda ma wlasny uklad, osobny dla obu sposobow grupowania. */
internal data class BoxPage(val key: String, val title: String, val tab: Tab, val room: Int = 0) {
    val main get() = tab == Tab.HOME
    /** Czujniki, liczniki i termometry jako male wiersze w jednym boksie. */
    val compact get() = main || tab == Tab.ROOM
}

internal val HOME_PAGE = BoxPage("dom", Tab.HOME.title, Tab.HOME)

internal fun pagesOf(ui: UiState): List<BoxPage> = listOf(HOME_PAGE) +
    if (ui.settings.byLocation) roomsOf(ui.channels, ui.settings.hidden).map { BoxPage("r${it.id}", it.name, Tab.ROOM, it.id) }
    else visibleTabs(ui.channels, ui.settings.hidden).filter { it != Tab.HOME && it != Tab.PANEL }.sorted().map { BoxPage(it.name, it.title, it) }

/** null = karta bez boksow: ustawienia, sceny, grupy, kamery i pompa. */
internal fun pageOf(ui: UiState, tab: Tab, room: Int): BoxPage? = when (tab) {
    Tab.HOME -> HOME_PAGE
    Tab.PANEL, Tab.SCENES, Tab.GROUPS, Tab.CAMERAS, Tab.PUMP, Tab.WASTE, Tab.BILLS, Tab.CHECKS -> null
    else -> pagesOf(ui).firstOrNull { it.tab == tab && it.room == room }
}

/** Uklad ustawiony przez uzytkownika; null = karta uklada sie sama. */
internal fun Settings.layout(p: BoxPage): List<HomeBox>? = if (p.main) boxes else pages[p.key]
internal fun Settings.withLayout(p: BoxPage, list: List<HomeBox>?): Settings =
    if (p.main) copy(boxes = list) else copy(pages = if (list == null) pages - p.key else pages + (p.key to list))

/** Karta, na ktorej kanal stoi z powodu swojego rodzaju albo lokalizacji. */
internal fun ownPage(ui: UiState, v: ChannelView): BoxPage? = pagesOf(ui).firstOrNull { !it.main && if (ui.settings.byLocation) it.room == v.room?.id else it.tab == tabOf(v) }

/** Kanaly nalezace do karty, w ustawionej kolejnosci. */
internal fun ownChannels(ui: UiState, p: BoxPage, hidden: Set<Int> = ui.hidden): List<ChannelView> = ordered(ui.channels, ui.settings.order).let { all ->
    if (p.tab == Tab.ROOM) channelsIn(p.room, all, hidden) else channelsFor(p.tab, all, ui.settings.homeChannels, hidden)
}

/** Kanaly z ekranu glownego bez wlasnego ukladu boksow: wybrane przez uzytkownika albo przez panel. */
private fun homeOf(ui: UiState, s: Settings): List<Int> = s.homeChannels ?: channelsFor(Tab.HOME, ordered(ui.channels, s.order), null, s.hidden).map { it.id }

/** Czy kanal naprawde stoi na ekranie glownym, takze z wyboru panelu. */
internal fun channelOnHome(ui: UiState, id: Int): Boolean = ui.settings.let { s -> if (s.boxes != null) s.onHome(BoxItem(ItemKind.CHANNEL, id)) else id in homeOf(ui, s) }

/** Pierwsza zmiana zaczyna od tego, co panel sam wybral, wiec pozostale kanaly zostaja na ekranie. */
internal fun Settings.flipChannelHome(ui: UiState, id: Int, title: String): Settings =
    (if (boxes == null) copy(favourites = homeOf(ui, this)) else this).flipHome(BoxItem(ItemKind.CHANNEL, id), title)

/** Gdzie pozycja jest teraz widoczna. */
internal fun placesOf(ui: UiState, item: BoxItem): List<BoxPage> = pagesOf(ui).filter { p -> Boxes.has(ui.settings.layout(p) ?: boxesOf(ui, p), item) }

/** Kanaly karty, ktorych nie ma w jej boksach. [lost] = tylko te, ktorych nie widac na zadnej karcie. */
internal fun outside(ui: UiState, p: BoxPage, lost: Boolean): List<ChannelView> {
    val own = ui.settings.layout(p)
    if (p.main || own == null) return emptyList()
    val out = ownChannels(ui, p, ui.settings.hidden).filter { !Boxes.has(own, BoxItem(ItemKind.CHANNEL, it.id)) }
    if (!lost || out.isEmpty()) return out
    val seen = pagesOf(ui).filter { it != p }.flatMap { q -> (ui.settings.layout(q) ?: boxesOf(ui, q)).flatMap { it.items } }.toSet()
    return out.filter { BoxItem(ItemKind.CHANNEL, it.id) !in seen }
}

/** Przenosi kanal do boksu na wskazanej karcie; box = null tworzy tam nowy. Z karty, na ktorej stal, znika. */
internal fun moveTo(ui: UiState, s: Settings, item: BoxItem, from: BoxPage?, to: BoxPage, box: Int?, title: String): Settings {
    var out = s
    if (from != null && from != to) out = out.withLayout(from, Boxes.take(out.layout(from) ?: boxesOf(ui, from), item))
    val list = Boxes.take(out.layout(to) ?: boxesOf(ui, to), item)
    val b = list.firstOrNull { it.id == box }
    return out.withLayout(to, if (b != null) Boxes.items(list, b.id, b.items + item) else list + HomeBox(Boxes.nextId(list), Boxes.clip(title), 0, Boxes.rows(list), 2, Boxes.NEW_H, listOf(item)))
}
