package com.arny.sharedui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PromptFacetsTest {
    private val cards = listOf(
        PromptCardUi("a", "A", hasVariables = true, isBilingual = true, isLocalOrModified = false),
        PromptCardUi("b", "B", hasVariables = true, isBilingual = false, isLocalOrModified = true),
        PromptCardUi("c", "C", hasVariables = false, isBilingual = true, isLocalOrModified = true)
    )

    @Test fun matchesFacetsByCombination() {
        assertTrue(matchesPromptFacets(cards[0], setOf(PromptFacet.HAS_VARIABLES, PromptFacet.BILINGUAL)))
        assertFalse(matchesPromptFacets(cards[1], setOf(PromptFacet.HAS_VARIABLES, PromptFacet.BILINGUAL)))
        assertTrue(matchesPromptFacets(cards[1], setOf(PromptFacet.HAS_VARIABLES, PromptFacet.LOCAL_OR_MODIFIED)))
        assertFalse(matchesPromptFacets(cards[2], setOf(PromptFacet.HAS_VARIABLES)))
        assertTrue(matchesPromptFacets(cards[2], setOf(PromptFacet.BILINGUAL, PromptFacet.LOCAL_OR_MODIFIED)))
        assertTrue(matchesPromptFacets(cards[0], emptySet()))
    }

    @Test fun countsRespectOtherActiveFacets() {
        assertEquals(
            mapOf(
                PromptFacet.HAS_VARIABLES to 2,
                PromptFacet.BILINGUAL to 2,
                PromptFacet.LOCAL_OR_MODIFIED to 2
            ),
            promptFacetCounts(cards, emptySet())
        )
        val active = setOf(PromptFacet.HAS_VARIABLES)
        assertEquals(2, promptFacetCount(cards, PromptFacet.HAS_VARIABLES, active))
        assertEquals(1, promptFacetCount(cards, PromptFacet.BILINGUAL, active))
        assertEquals(1, promptFacetCount(cards, PromptFacet.LOCAL_OR_MODIFIED, active))
    }
}
