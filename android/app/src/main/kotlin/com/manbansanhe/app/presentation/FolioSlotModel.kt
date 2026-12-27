package com.manbansanhe.app.presentation

import com.manbansanhe.app.contract.Card
import com.manbansanhe.app.contract.Pager

sealed interface FolioSlot {
    data class PrevPage(val targetPage: Int, val totalPages: Int?) : FolioSlot
    data class Book(val card: Card, val bookIndex: Int) : FolioSlot
    data class NextPage(val targetPage: Int, val totalPages: Int?) : FolioSlot
}

fun computeFolioSlots(cards: List<Card>, pager: Pager?): List<FolioSlot> {
    if (cards.isEmpty()) return emptyList()
    val slots = ArrayList<FolioSlot>(cards.size + 2)

    when (pager) {
        is Pager.Indexed -> {
            if (pager.page > 1) {
                slots += FolioSlot.PrevPage(
                    targetPage = (pager.page - 1).coerceAtLeast(1),
                    totalPages = pager.total,
                )
            }
        }
        is Pager.Cursor -> {
            if (pager.canPrev) {
                slots += FolioSlot.PrevPage(targetPage = 0, totalPages = null)
            }
        }
        null -> Unit
    }

    cards.forEachIndexed { index, card ->
        slots += FolioSlot.Book(card = card, bookIndex = index)
    }

    when (pager) {
        is Pager.Indexed -> {
            if (pager.page < pager.total) {
                slots += FolioSlot.NextPage(
                    targetPage = pager.page + 1,
                    totalPages = pager.total,
                )
            }
        }
        is Pager.Cursor -> {
            if (pager.canNext) {
                slots += FolioSlot.NextPage(targetPage = 0, totalPages = null)
            }
        }
        null -> Unit
    }

    return slots
}

fun folioBookIndexToSlotIndex(bookIndex: Int, slots: List<FolioSlot>): Int {
    val books = slots.mapIndexedNotNull { slotIndex, slot ->
        (slot as? FolioSlot.Book)?.let { slotIndex to it.bookIndex }
    }
    if (books.isEmpty()) return 0

    books.firstOrNull { it.second == bookIndex }?.let { return it.first }
    if (bookIndex <= books.first().second) return books.first().first
    if (bookIndex >= books.last().second) return books.last().first
    return books.minByOrNull { kotlin.math.abs(it.second - bookIndex) }!!.first
}

fun folioSlotToBookIndex(slotIndex: Int, slots: List<FolioSlot>, bookCount: Int): Int {
    return when (val slot = slots.getOrNull(slotIndex)) {
        is FolioSlot.Book -> slot.bookIndex
        is FolioSlot.PrevPage -> 0
        is FolioSlot.NextPage -> (bookCount - 1).coerceAtLeast(0)
        null -> if (slotIndex < 0) 0 else (bookCount - 1).coerceAtLeast(0)
    }
}

fun resolveCoverProgressBadge(card: Card): String? {
    val progress = card.progress
    return when {
        progress?.finished == true -> "✓ 已读"
        progress != null -> "P.${progress.anchor.pageIndex + 1}"
        card.offline -> "离线"
        else -> null
    }
}
