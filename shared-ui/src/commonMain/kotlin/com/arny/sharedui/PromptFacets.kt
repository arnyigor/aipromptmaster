package com.arny.sharedui

enum class PromptFacet(val title: String) {
    HAS_VARIABLES("С переменными"),
    BILINGUAL("RU/EN"),
    LOCAL_OR_MODIFIED("Мои")
}

fun matchesPromptFacets(card: PromptCardUi, activeFacets: Set<PromptFacet>): Boolean =
    activeFacets.all { facet ->
        when (facet) {
            PromptFacet.HAS_VARIABLES -> card.hasVariables
            PromptFacet.BILINGUAL -> card.isBilingual
            PromptFacet.LOCAL_OR_MODIFIED -> card.isLocalOrModified
        }
    }

fun promptFacetCount(
    cards: List<PromptCardUi>,
    facet: PromptFacet,
    activeFacets: Set<PromptFacet>
): Int {
    val probe = activeFacets + facet
    return cards.count { matchesPromptFacets(it, probe) }
}

fun promptFacetCounts(
    cards: List<PromptCardUi>,
    activeFacets: Set<PromptFacet>
): Map<PromptFacet, Int> = PromptFacet.entries.associateWith { promptFacetCount(cards, it, activeFacets) }
