package com.arny.sharedui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopShortcutsTest {
    @Test fun primaryModifierIsCtrlOrMeta() {
        assertTrue(isPrimaryModifier(ctrlPressed = true, metaPressed = false))
        assertTrue(isPrimaryModifier(ctrlPressed = false, metaPressed = true))
        assertFalse(isPrimaryModifier(ctrlPressed = false, metaPressed = false))
    }

    @Test fun ctrlKOpensPaletteEverywhereIncludingTextFields() {
        assertEquals(
            DesktopShortcut.TOGGLE_COMMAND_PALETTE,
            resolveDesktopShortcut(
                DesktopShortcutKey.K,
                primary = true,
                shift = false,
                context = DesktopShortcutContext(promptDetailActive = true, textInputFocused = true)
            )
        )
        assertEquals(
            DesktopShortcut.TOGGLE_COMMAND_PALETTE,
            resolveDesktopShortcut(
                DesktopShortcutKey.K,
                primary = true,
                shift = false,
                context = DesktopShortcutContext(paletteOpen = true)
            )
        )
        assertNull(
            resolveDesktopShortcut(
                DesktopShortcutKey.K,
                primary = false,
                shift = false,
                context = DesktopShortcutContext()
            )
        )
    }

    @Test fun escapeClosesPaletteBeforeScreen() {
        assertEquals(
            DesktopShortcut.CLOSE_COMMAND_PALETTE,
            resolveDesktopShortcut(
                DesktopShortcutKey.ESCAPE,
                primary = false,
                shift = false,
                context = DesktopShortcutContext(paletteOpen = true, promptDetailActive = true)
            )
        )
        assertNull(
            resolveDesktopShortcut(
                DesktopShortcutKey.ESCAPE,
                primary = false,
                shift = false,
                context = DesktopShortcutContext(paletteOpen = false, promptDetailActive = true)
            )
        )
    }

    @Test fun promptCopyAndFavoriteAreSkippedInTextFieldsAndWhileEditing() {
        val detail = DesktopShortcutContext(promptDetailActive = true)
        assertEquals(
            DesktopShortcut.PROMPT_COPY_READY,
            resolveDesktopShortcut(DesktopShortcutKey.C, primary = true, shift = true, context = detail)
        )
        assertNull(
            resolveDesktopShortcut(
                DesktopShortcutKey.C, primary = true, shift = true,
                context = detail.copy(textInputFocused = true)
            )
        )
        assertNull(
            resolveDesktopShortcut(
                DesktopShortcutKey.C, primary = true, shift = true,
                context = detail.copy(promptEditing = true)
            )
        )
        assertNull(
            resolveDesktopShortcut(
                DesktopShortcutKey.C, primary = true, shift = true,
                context = DesktopShortcutContext(promptDetailActive = false)
            )
        )

        assertEquals(
            DesktopShortcut.PROMPT_TOGGLE_FAVORITE,
            resolveDesktopShortcut(DesktopShortcutKey.D, primary = true, shift = false, context = detail)
        )
        assertNull(
            resolveDesktopShortcut(
                DesktopShortcutKey.D, primary = true, shift = false,
                context = detail.copy(textInputFocused = true)
            )
        )
        assertNull(
            resolveDesktopShortcut(
                DesktopShortcutKey.D, primary = true, shift = false,
                context = detail.copy(promptEditing = true)
            )
        )
    }

    @Test fun promptSendAndImproveRouting() {
        val detail = DesktopShortcutContext(promptDetailActive = true)
        assertEquals(
            DesktopShortcut.PROMPT_SEND_TO_CHAT,
            resolveDesktopShortcut(DesktopShortcutKey.ENTER, primary = true, shift = false, context = detail)
        )
        assertEquals(
            DesktopShortcut.PROMPT_IMPROVE,
            resolveDesktopShortcut(DesktopShortcutKey.I, primary = true, shift = true, context = detail)
        )
        assertNull(
            resolveDesktopShortcut(
                DesktopShortcutKey.I, primary = true, shift = true,
                context = detail.copy(improveAvailable = false)
            )
        )
        assertNull(
            resolveDesktopShortcut(
                DesktopShortcutKey.ENTER, primary = false, shift = false, context = detail
            )
        )
    }

    @Test fun ctrlDigitsSwitchTabsGlobally() {
        val mapping = listOf(
            DesktopShortcutKey.ONE to DesktopShortcut.SWITCH_TAB_1,
            DesktopShortcutKey.TWO to DesktopShortcut.SWITCH_TAB_2,
            DesktopShortcutKey.THREE to DesktopShortcut.SWITCH_TAB_3,
            DesktopShortcutKey.FOUR to DesktopShortcut.SWITCH_TAB_4
        )
        for ((key, expected) in mapping) {
            assertEquals(expected, resolveDesktopShortcut(key, primary = true, shift = false, context = DesktopShortcutContext()))
            assertEquals(
                expected,
                resolveDesktopShortcut(key, primary = true, shift = false, context = DesktopShortcutContext(paletteOpen = true))
            )
            assertNull(resolveDesktopShortcut(key, primary = false, shift = false, context = DesktopShortcutContext()))
            assertNull(resolveDesktopShortcut(key, primary = true, shift = true, context = DesktopShortcutContext()))
        }
    }

    @Test fun paletteOpenSuppressesPromptDetailShortcuts() {
        val context = DesktopShortcutContext(paletteOpen = true, promptDetailActive = true)
        assertNull(resolveDesktopShortcut(DesktopShortcutKey.ENTER, primary = true, shift = false, context = context))
        assertNull(resolveDesktopShortcut(DesktopShortcutKey.C, primary = true, shift = true, context = context))
        assertNull(resolveDesktopShortcut(DesktopShortcutKey.I, primary = true, shift = true, context = context))
        assertNull(resolveDesktopShortcut(DesktopShortcutKey.D, primary = true, shift = false, context = context))
    }
}
