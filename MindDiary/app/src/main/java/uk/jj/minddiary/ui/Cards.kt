// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uk.jj.minddiary.data.Card
import uk.jj.minddiary.data.Store
import uk.jj.minddiary.logic.Dates
import kotlin.math.absoluteValue

private val cardSkies = listOf(
    listOf(Color(0xFFCFE9E3), Color(0xFFF9E7DA)),
    listOf(Color(0xFFE3DAF3), Color(0xFFF8E1E6)),
    listOf(Color(0xFFF8DCC8), Color(0xFFF4EBD3)),
    listOf(Color(0xFFD7E7D3), Color(0xFFEFF2DA)),
    listOf(Color(0xFFD6E4F1), Color(0xFFE8DDF2)),
)
private val cardSkiesDark = listOf(
    listOf(Color(0xFF2E4A47), Color(0xFF4A3B40)),
    listOf(Color(0xFF3A3150), Color(0xFF4E3443)),
    listOf(Color(0xFF4E3A30), Color(0xFF4A4330)),
    listOf(Color(0xFF34453A), Color(0xFF424532)),
    listOf(Color(0xFF2F3D52), Color(0xFF3F3452)),
)

/** One coping card, drawn like a soft printed card with the butterfly in the corner. */
@Composable
fun CopingCard(card: Card, index: Int, modifier: Modifier = Modifier, height: Dp = 300.dp) {
    val p = LocalPalette.current
    val sky = (if (p.dark) cardSkiesDark else cardSkies)[index.mod(cardSkies.size)]
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(sky)).padding(26.dp)) {
        val compact = height < 240.dp
        Column(Modifier.fillMaxSize().padding(bottom = 30.dp), verticalArrangement = Arrangement.Center) {
            if (!compact) Text("\u201C", style = Type.display.copy(fontSize = Type.display.fontSize * 1.8f), color = p.ink.copy(alpha = 0.25f))
            Text(
                card.text,
                style = Type.title.copy(fontSize = Type.title.fontSize * (if (compact) 0.74f else if (card.text.length > 120) 0.78f else 0.92f), lineHeight = Type.title.lineHeight * (if (compact) 0.78f else 0.95f)),
                color = p.ink, maxLines = if (compact) 4 else 8, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        Row(Modifier.align(Alignment.BottomStart), verticalAlignment = Alignment.CenterVertically) {
            Text(if (card.entryId != 0L) "From a deep dive · ${Dates.short(card.created)}" else "My words · ${Dates.short(card.created)}", style = Type.small, color = p.inkSoft)
        }
        Box(Modifier.align(Alignment.BottomEnd)) { Butterfly(42.dp) }
        if (card.favourite) Icon(Icons.Outlined.Favorite, "Favourite", tint = familyColor("sad", p.dark), modifier = Modifier.align(Alignment.TopEnd).size(22.dp))
    }
}

/** Cards that tilt and settle as they're swiped. */
@Composable
fun CardPager(cards: List<Card>, state: PagerState, height: Dp, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    HorizontalPager(state, modifier.fillMaxWidth().testTag("deck"), contentPadding = PaddingValues(horizontal = 28.dp), pageSpacing = 12.dp) { page ->
        // With Reduce motion on, cards slide flat: no tilt, shrink or fade.
        val off = if (reduce) 0f else ((state.currentPage - page) + state.currentPageOffsetFraction).coerceIn(-1f, 1f)
        CopingCard(cards[page], page, Modifier.graphicsLayer {
            val s = 1f - 0.08f * off.absoluteValue
            scaleX = s; scaleY = s
            rotationZ = off * -3f
            alpha = 1f - 0.35f * off.absoluteValue
        }, height)
    }
}

@Composable
fun CardsScreen(store: Store, platform: Platform, nav: Nav) {
    val p = LocalPalette.current
    val all by store.cards.collectAsState()
    val s by store.settings.collectAsState()
    val cards = all.sortedWith(compareByDescending<Card> { it.favourite }.thenByDescending { it.created })
    val state = rememberPagerState { cards.size }
    var adding by rememberDraft("adding") { mutableStateOf(false) }
    var editingId by rememberDraft("editing") { mutableStateOf(0L) }
    var text by rememberDraft("text") { mutableStateOf("") }
    val editing = all.firstOrNull { it.id == editingId }
    val half = (adding || editing != null) && text.trim() != (editing?.text ?: "")
    fun edit(c: Card) { adding = false; editingId = c.id; text = c.text }
    fun shut() { adding = false; editingId = 0; text = "" }
    var swap by remember { mutableStateOf<Card?>(null) }
    swap?.let { c -> DeleteDialog("Leave this card?", "What you've written on it won't be kept.", "Leave it", { swap = null }) { edit(c); swap = null } }
    var deleting by remember { mutableStateOf<Card?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Coping cards", onBack = leaving(half) { nav.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Text("Your own fairer thoughts, ready for when it's hard. Swipe through them, or read one slowly.", style = Type.body, color = p.inkSoft, modifier = Modifier.padding(horizontal = 22.dp))
            Gap(18.dp)
            if (cards.isEmpty()) {
                Column(Modifier.padding(horizontal = 22.dp)) {
                    EmptyState("No cards yet", "Each balanced thought from a deep dive becomes a card here. You can also write your own.")
                }
            } else {
                CardPager(cards, state, 320.dp)
                Gap(14.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    cards.indices.forEach { i ->
                        Box(Modifier.padding(3.dp).size(if (i == state.currentPage) 9.dp else 6.dp).clip(CircleShape).background(if (i == state.currentPage) p.accent else p.line))
                    }
                }
                val current = cards.getOrNull(state.currentPage)
                if (current != null) {
                    Gap(8.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        IconButton(onClick = { store.saveCard(current.copy(favourite = !current.favourite)) }, modifier = Modifier.testTag("fav")) {
                            Icon(if (current.favourite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder, "Favourite", tint = if (current.favourite) familyColor("sad", p.dark) else p.inkSoft)
                        }
                        Spacer(Modifier.width(18.dp))
                        IconButton(onClick = { if (half && editing?.id != current.id) swap = current else if (editing?.id != current.id) edit(current) }, modifier = Modifier.testTag("edit_card")) { Icon(Icons.Outlined.Edit, "Edit", tint = p.inkSoft) }
                        Spacer(Modifier.width(18.dp))
                        IconButton(onClick = { deleting = current }) { Icon(Icons.Outlined.DeleteOutline, "Remove", tint = p.inkSoft) }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 22.dp)) {
                Gap(10.dp)
                if (adding || editing != null) {
                    CalmCard(Modifier.fillMaxWidth()) {
                        Text(if (editing != null) "Edit card" else "A new coping card", style = Type.heading, color = p.ink)
                        Text("Something true and kind to read when your mind is loud.", style = Type.small, color = p.inkSoft)
                        Gap(10.dp)
                        Field(text, { text = it.take(240) }, "When I feel like this, I remind myself…", minHeight = 110.dp, tag = "card_text")
                        Gap(10.dp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButtonCalm("Cancel") { shut() }
                            Spacer(Modifier.weight(1f))
                            PrimaryButton("Save card", Modifier.testTag("card_save"), enabled = text.isNotBlank()) {
                                val e = editing
                                if (e != null) store.saveCard(e.copy(text = text.trim())) else store.saveCard(Card(store.nextId(), text.trim(), platform.now()))
                                shut()
                            }
                        }
                    }
                } else PrimaryButton("Write my own card", Modifier.fillMaxWidth().testTag("add_card")) { editingId = 0; text = ""; adding = true }
                Gap(16.dp)
                CalmCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
                    ListRow(null, "Add balanced thoughts automatically", "Each deep dive's balanced thought becomes a card", trailing = {
                        CalmSwitch(s.autoCards) { v -> store.updateSettings { it.copy(autoCards = v) } }
                    })
                }
                Gap(24.dp)
            }
        }
    }
    deleting?.takeIf { !LocalLocked.current }?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null }, containerColor = p.surface,
            title = { Text("Remove this card?", style = Type.heading, color = p.ink) },
            text = { Text(if (c.entryId != 0L) "The balanced thought stays in your diary entry." else "It will be removed from this phone.", style = Type.body, color = p.inkSoft) },
            confirmButton = { TextButtonCalm("Remove", color = p.danger) { store.deleteCard(c.id); deleting = null } },
            dismissButton = { TextButtonCalm("Keep it", color = p.ink) { deleting = null } },
        )
    }
}

/** A small swipeable deck for Today. */
@Composable
fun TodayDeck(cards: List<Card>, nav: Nav) {
    if (cards.isEmpty()) return
    val list = cards.sortedWith(compareByDescending<Card> { it.favourite }.thenByDescending { it.created }).take(6)
    val state = rememberPagerState { list.size }
    SectionLabel("Your coping cards", trailing = { TextButtonCalm("All") { nav.go(Route.Cards) } })
    Box(Modifier.padding(horizontal = 0.dp)) {
        HorizontalPager(state, Modifier.fillMaxWidth().testTag("today_deck"), pageSpacing = 10.dp) { page ->
            val off = ((state.currentPage - page) + state.currentPageOffsetFraction).coerceIn(-1f, 1f)
            CopingCard(list[page], page, Modifier.clickable { nav.go(Route.Cards) }.graphicsLayer {
                val s = 1f - 0.06f * off.absoluteValue; scaleX = s; scaleY = s
            }, 190.dp)
        }
    }
}
