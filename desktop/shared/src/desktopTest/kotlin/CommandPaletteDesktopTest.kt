import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.arny.sharedui.CommandPalette
import com.arny.sharedui.CommandPaletteItem
import com.arny.sharedui.PromptCardContent
import com.arny.sharedui.PromptCardUi
import com.arny.sharedui.PromptTheme
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class CommandPaletteDesktopTest {
    private val commands = listOf(
        CommandPaletteItem.Command(
            id = "new-prompt",
            title = "Создать новый промпт",
            subtitle = "Пустой черновик",
            keywords = listOf("создать", "новый")
        ),
        CommandPaletteItem.Command(
            id = "settings",
            title = "Настройки",
            subtitle = "Провайдеры и синхронизация",
            keywords = listOf("настройки", "провайдеры")
        )
    )
    private val prompts = listOf(
        CommandPaletteItem.Prompt(
            id = "vacation",
            title = "Как спланировать отпуск",
            category = "entertainment",
            tags = listOf("отпуск"),
            content = "Я хочу поехать в отпуск в [month]",
            hasVariables = true,
            favorite = true,
            previewSnippet = "Я хочу поехать в отпуск"
        ),
        CommandPaletteItem.Prompt(
            id = "review",
            title = "Код-ревью",
            category = "development",
            tags = listOf("kotlin"),
            content = "review checklist",
            previewSnippet = "review checklist"
        )
    )

    @Test fun rendersEmptyAndFilteredPalette() {
        renderPalette("command-palette-empty", initialQuery = "")
        renderPalette("command-palette-filtered", initialQuery = "отпуск")
    }

    @Test fun promptCardHoverActionsKeepMeasuredHeight() {
        var height = 0
        var before = 0
        val scene = ImageComposeScene(520, 320)
        try {
            scene.setContent {
                PromptTheme(dark = false) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize()) {
                            PromptCardContent(
                                prompt = PromptCardUi(
                                    id = "p1",
                                    title = "Заголовок промпта для проверки",
                                    description = "Короткое описание",
                                    tags = listOf("тег1", "тег2"),
                                    favorite = false,
                                    hasVariables = true
                                ),
                                onOpen = {},
                                onFavorite = {},
                                onQuickCopy = {},
                                onQuickSendToChat = {},
                                onQuickFavorite = {},
                                modifier = Modifier.fillMaxWidth().onGloballyPositioned { height = it.size.height }
                            )
                        }
                    }
                }
            }
            scene.render(0).close()
            scene.render(10_000_000L).close()
            before = height
            assertTrue(before > 0, "card was not measured")
            saveScreenshot(scene, "prompt-card-before-hover")

            scene.sendPointerEvent(PointerEventType.Move, Offset(120f, 60f))
            scene.render(20_000_000L).close()
            scene.render(30_000_000L).close()
            assertEquals(before, height, "hover actions must not change card height")
            saveScreenshot(scene, "prompt-card-hover")
        } finally {
            scene.close()
        }
    }

    private fun renderPalette(name: String, initialQuery: String) {
        val scene = ImageComposeScene(900, 720)
        try {
            scene.setContent {
                com.arny.sharedui.PromptTheme(dark = false) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        CommandPalette(
                            commands = commands,
                            prompts = prompts,
                            onDismiss = {},
                            onOpenPrompt = {},
                            onCreatePrompt = {},
                            initialQuery = initialQuery
                        )
                    }
                }
            }
            scene.render(0).close()
            scene.render(1_000_000_000L).close()
            saveScreenshot(scene, name)
        } finally {
            scene.close()
        }
    }

    private fun saveScreenshot(scene: ImageComposeScene, name: String) {
        val output = System.getenv("PROMPT_SCREENSHOT_DIR") ?: return
        scene.render(2_000_000_000L).use { image ->
            File(output).mkdirs()
            image.encodeToData(EncodedImageFormat.PNG)!!.use { data ->
                File(output, "$name.png").writeBytes(data.bytes)
            }
        }
    }
}
