package com.arny.aiprompts.presentation.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.arkivanov.decompose.extensions.compose.stack.Children
import com.arkivanov.decompose.extensions.compose.stack.animation.fade
import com.arkivanov.decompose.extensions.compose.stack.animation.stackAnimation
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import com.arny.aiprompts.domain.model.Prompt
import com.arny.aiprompts.presentation.navigation.MainComponent
import com.arny.aiprompts.presentation.navigation.MainScreen
import com.arny.aiprompts.presentation.ui.detail.AdaptivePromptDetailLayout
import com.arny.aiprompts.presentation.ui.importer.ImporterScreen
import com.arny.aiprompts.presentation.ui.llm.LlmScreen
import com.arny.aiprompts.presentation.ui.prompts.PromptsScreen
import com.arny.aiprompts.presentation.ui.scraperwizard.ScraperWizardScreen
import com.arny.aiprompts.presentation.ui.settings.SettingsScreen
import com.arny.sharedui.CommandPalette
import com.arny.sharedui.CommandPaletteItem
import com.arny.sharedui.DesktopShortcut
import com.arny.sharedui.DesktopShortcutContext
import com.arny.sharedui.SyncTabPager
import com.arny.sharedui.isPrimaryModifier
import com.arny.sharedui.resolveDesktopShortcut
import com.arny.sharedui.toDesktopShortcutKey
import java.util.UUID

private fun promptPaletteSnippet(prompt: Prompt): String {
    val text = prompt.content?.ru?.takeIf { it.isNotBlank() } ?: prompt.content?.en.orEmpty()
    return text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty().take(80)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContentDesktopImpl(component: MainComponent) {
    val state by component.state.collectAsState()
    val childStack by component.childStack.subscribeAsState()
    val activeChild = childStack.active.instance
    val prompts by component.prompts.collectAsState()

    val isMac = remember { System.getProperty("os.name").orEmpty().contains("mac", ignoreCase = true) }
    val primaryLabel = if (isMac) "Cmd" else "Ctrl"

    val destinations = remember {
        buildList {
            add(com.arny.sharedui.AppDestination("PROMPTS", "Промпты", Icons.AutoMirrored.Filled.List))
            add(com.arny.sharedui.AppDestination("CHAT", "Чаты", Icons.AutoMirrored.Filled.Chat))
            if (MainComponent.IS_IMPORT_ENABLED) {
                add(com.arny.sharedui.AppDestination("SCRAPER_WIZARD", "Сбор", Icons.Default.Download))
                add(com.arny.sharedui.AppDestination("IMPORT", "Импорт", Icons.Default.ImportExport))
            }
            add(com.arny.sharedui.AppDestination("SETTINGS", "Настройки", Icons.Default.Settings))
        }
    }
    val pager = rememberPagerState(
        initialPage = destinations.indexOfFirst { it.id == state.currentScreen.name }.coerceAtLeast(0),
        pageCount = { destinations.size }
    )
    fun select(screen: MainScreen) = when (screen) {
        MainScreen.PROMPTS -> component.navigateToPrompts()
        MainScreen.CHAT -> component.navigateToChat()
        MainScreen.SCRAPER_WIZARD -> component.navigateToScraperWizard()
        MainScreen.IMPORT -> component.navigateToImport(emptyList())
        MainScreen.SETTINGS -> component.navigateToSettings()
    }
    SyncTabPager(pager, destinations.indexOfFirst { it.id == state.currentScreen.name }) { page ->
        select(MainScreen.valueOf(destinations[page].id))
    }

    var paletteOpen by rememberSaveable { mutableStateOf(false) }
    val rootFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { rootFocusRequester.requestFocus() }
    LaunchedEffect(paletteOpen) { if (!paletteOpen) rootFocusRequester.requestFocus() }
    LaunchedEffect(activeChild) {
        if (!paletteOpen && activeChild !is MainComponent.Child.PromptDetails) {
            rootFocusRequester.requestFocus()
        }
    }

    val paletteCommands = remember(component, primaryLabel, destinations) {
        buildList {
            add(
                CommandPaletteItem.Command(
                    id = "new-prompt",
                    title = "Создать новый промпт",
                    subtitle = "Пустой черновик",
                    keywords = listOf("создать", "новый", "промпт"),
                    icon = Icons.Default.Add,
                    onExecute = { component.navigateToPromptDetails(UUID.randomUUID().toString()) }
                )
            )
            destinations.forEachIndexed { index, destination ->
                add(
                    CommandPaletteItem.Command(
                        id = "nav:${destination.id}",
                        title = "Перейти: ${destination.title}",
                        subtitle = "Раздел приложения",
                        shortcutHint = if (index < 4) "$primaryLabel+${index + 1}" else null,
                        icon = destination.icon,
                        keywords = listOf("перейти", "раздел", destination.title.lowercase()),
                        onExecute = { select(MainScreen.valueOf(destination.id)) }
                    )
                )
            }
        }
    }
    val palettePrompts = remember(prompts) {
        prompts.map { prompt ->
            val content = listOf(
                prompt.content?.ru.orEmpty(),
                prompt.content?.en.orEmpty(),
                prompt.description.orEmpty()
            ).filter { it.isNotBlank() }.joinToString("\n")
            CommandPaletteItem.Prompt(
                id = prompt.id,
                title = prompt.title,
                category = prompt.category,
                tags = prompt.tags,
                content = content,
                hasVariables = prompt.wireDocument?.variables?.isNotEmpty() == true || prompt.variables.isNotEmpty(),
                favorite = prompt.isFavorite,
                previewSnippet = promptPaletteSnippet(prompt)
            )
        }
    }

    Box(
        Modifier.fillMaxSize()
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val shortcut = resolveDesktopShortcut(
                    key = event.key.toDesktopShortcutKey(),
                    primary = isPrimaryModifier(event.isCtrlPressed, event.isMetaPressed),
                    shift = event.isShiftPressed,
                    context = DesktopShortcutContext(
                        paletteOpen = paletteOpen,
                        promptDetailActive = false,
                        improveAvailable = false
                    )
                ) ?: return@onPreviewKeyEvent false
                when (shortcut) {
                    DesktopShortcut.TOGGLE_COMMAND_PALETTE -> {
                        paletteOpen = !paletteOpen
                        true
                    }
                    DesktopShortcut.CLOSE_COMMAND_PALETTE -> {
                        paletteOpen = false
                        true
                    }
                    DesktopShortcut.SWITCH_TAB_1, DesktopShortcut.SWITCH_TAB_2,
                    DesktopShortcut.SWITCH_TAB_3, DesktopShortcut.SWITCH_TAB_4 -> {
                        val index = when (shortcut) {
                            DesktopShortcut.SWITCH_TAB_1 -> 0
                            DesktopShortcut.SWITCH_TAB_2 -> 1
                            DesktopShortcut.SWITCH_TAB_3 -> 2
                            else -> 3
                        }
                        val destination = destinations.getOrNull(index)
                        if (destination != null) {
                            paletteOpen = false
                            select(MainScreen.valueOf(destination.id))
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        com.arny.sharedui.AdaptiveAppShell(
            destinations = destinations,
            selectedId = state.currentScreen.name,
            onSelect = { id -> select(MainScreen.valueOf(id)) },
            sidebarFooter = {
                Text(
                    "Каталог · ${prompts.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        ) { layout ->
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f)) {
                    com.arny.sharedui.TabPager(pager, swipeEnabled = childStack.backStack.isEmpty()) { page ->
                        // Components retain state independently; only the active page may own modal windows.
                        if (page == pager.currentPage) {
                            Children(
                                stack = component.stackFor(MainScreen.valueOf(destinations[page].id)),
                                animation = stackAnimation(fade())
                            ) { child ->
                                when (val instance = child.instance) {
                                    is MainComponent.Child.Prompts -> PromptsScreen(
                                        component = instance.component,
                                        searchShortcutHint = "$primaryLabel+K",
                                        onOpenChatWithText = component::sendTextToChat
                                    )
                                    is MainComponent.Child.PromptDetails -> AdaptivePromptDetailLayout(instance.component)
                                    is MainComponent.Child.Chat -> LlmScreen(instance.component, templatePrompts = prompts)
                                    is MainComponent.Child.ScraperWizard -> ScraperWizardScreen(instance.component, onNavigateBack = component::navigateToPrompts)
                                    is MainComponent.Child.Import -> ImporterScreen(instance.component)
                                    is MainComponent.Child.Settings -> SettingsScreen(instance.component)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (paletteOpen) {
            CommandPalette(
                commands = paletteCommands,
                prompts = palettePrompts,
                onDismiss = { paletteOpen = false },
                onOpenPrompt = { prompt -> component.navigateToPromptDetails(prompt.id) },
                onCreatePrompt = { component.navigateToPromptDetails(UUID.randomUUID().toString()) },
                maxPrompts = 10
            )
        }
    }
}
