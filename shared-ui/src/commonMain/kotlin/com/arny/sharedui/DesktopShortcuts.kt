package com.arny.sharedui

import androidx.compose.ui.input.key.Key

/** Platform-neutral key identity used by the pure shortcut router. */
enum class DesktopShortcutKey {
    K, C, ENTER, I, D, ESCAPE, ONE, TWO, THREE, FOUR, OTHER
}

enum class DesktopShortcut {
    TOGGLE_COMMAND_PALETTE,
    CLOSE_COMMAND_PALETTE,
    SWITCH_TAB_1,
    SWITCH_TAB_2,
    SWITCH_TAB_3,
    SWITCH_TAB_4,
    PROMPT_COPY_READY,
    PROMPT_SEND_TO_CHAT,
    PROMPT_IMPROVE,
    PROMPT_TOGGLE_FAVORITE
}

data class DesktopShortcutContext(
    val paletteOpen: Boolean = false,
    val promptDetailActive: Boolean = false,
    val textInputFocused: Boolean = false,
    val promptEditing: Boolean = false,
    val improveAvailable: Boolean = true
)

/** Ctrl on Windows/Linux, Cmd on macOS. */
fun isPrimaryModifier(ctrlPressed: Boolean, metaPressed: Boolean): Boolean = ctrlPressed || metaPressed

fun Key.toDesktopShortcutKey(): DesktopShortcutKey = when (this) {
    Key.K -> DesktopShortcutKey.K
    Key.C -> DesktopShortcutKey.C
    Key.Enter -> DesktopShortcutKey.ENTER
    Key.I -> DesktopShortcutKey.I
    Key.D -> DesktopShortcutKey.D
    Key.Escape -> DesktopShortcutKey.ESCAPE
    Key.One -> DesktopShortcutKey.ONE
    Key.Two -> DesktopShortcutKey.TWO
    Key.Three -> DesktopShortcutKey.THREE
    Key.Four -> DesktopShortcutKey.FOUR
    else -> DesktopShortcutKey.OTHER
}

fun resolveDesktopShortcut(
    key: DesktopShortcutKey,
    primary: Boolean,
    shift: Boolean,
    context: DesktopShortcutContext
): DesktopShortcut? {
    // Ctrl/Cmd+K toggles the palette everywhere, including from text fields.
    if (primary && !shift && key == DesktopShortcutKey.K) {
        return DesktopShortcut.TOGGLE_COMMAND_PALETTE
    }
    // Esc closes the palette first; otherwise it belongs to the focused screen.
    if (key == DesktopShortcutKey.ESCAPE) {
        return if (context.paletteOpen) DesktopShortcut.CLOSE_COMMAND_PALETTE else null
    }
    if (primary && !shift) {
        when (key) {
            DesktopShortcutKey.ONE -> return DesktopShortcut.SWITCH_TAB_1
            DesktopShortcutKey.TWO -> return DesktopShortcut.SWITCH_TAB_2
            DesktopShortcutKey.THREE -> return DesktopShortcut.SWITCH_TAB_3
            DesktopShortcutKey.FOUR -> return DesktopShortcut.SWITCH_TAB_4
            else -> Unit
        }
    }
    if (context.paletteOpen) return null

    if (!context.promptDetailActive || context.promptEditing) return null
    if (primary && shift && key == DesktopShortcutKey.C && !context.textInputFocused) {
        return DesktopShortcut.PROMPT_COPY_READY
    }
    if (primary && !shift && key == DesktopShortcutKey.ENTER) {
        return DesktopShortcut.PROMPT_SEND_TO_CHAT
    }
    if (primary && shift && key == DesktopShortcutKey.I && context.improveAvailable) {
        return DesktopShortcut.PROMPT_IMPROVE
    }
    if (primary && !shift && key == DesktopShortcutKey.D && !context.textInputFocused) {
        return DesktopShortcut.PROMPT_TOGGLE_FAVORITE
    }
    return null
}
