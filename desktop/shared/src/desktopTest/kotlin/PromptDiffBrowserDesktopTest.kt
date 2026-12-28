import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import com.arny.sharedui.ImprovementUi
import com.arny.sharedui.PromptBrowser
import com.arny.sharedui.PromptBrowserUi
import com.arny.sharedui.PromptCardUi
import com.arny.sharedui.PromptFacet
import com.arny.sharedui.PromptImprovementPane
import com.arny.sharedui.PromptTheme
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

@OptIn(ExperimentalComposeUiApi::class)
class PromptDiffBrowserDesktopTest {
    private val improvementState = ImprovementUi(
        language = "RU",
        source = "Ты — редактор. Улучши текст.\nСохрани смысл.\nОтветь кратко.",
        result = "Ты — опытный редактор текста.\n1. Улучши текст, сохранив смысл.\n2. Ответь кратко и по делу.\nДобавь примеры при необходимости.",
        model = "test/model",
        instructions = "",
        temperature = 0.7f,
        maxTokens = "2048",
        stream = false,
        running = false,
        canApply = true
    )

    @Test fun rendersImprovementDiffWideAndNarrow() {
        render("improvement-diff-1100", 1100, 1000) {
            PromptImprovementPane(state = improvementState, onAction = {}, modifier = Modifier.fillMaxSize())
        }
        render("improvement-diff-480", 480, 1000) {
            PromptImprovementPane(state = improvementState, onAction = {}, modifier = Modifier.fillMaxSize())
        }
    }

    @Test fun rendersPromptBrowserEmptyStates() {
        render("prompt-browser-empty-search", 520, 760) {
            PromptBrowser(
                state = PromptBrowserUi(
                    prompts = emptyList(),
                    query = "отпуск",
                    favoritesOnly = false,
                    loading = false
                ),
                onQuery = {},
                onCategory = {},
                onOpen = {},
                onFavorite = {},
                onCreate = {},
                onFacet = {},
                onImproveQuery = {}
            )
        }
        render("prompt-browser-empty-facets", 520, 760) {
            PromptBrowser(
                state = PromptBrowserUi(
                    prompts = listOf(
                        PromptCardUi(
                            id = "p1",
                            title = "Обычный промпт",
                            hasVariables = false,
                            isBilingual = false,
                            isLocalOrModified = false
                        )
                    ),
                    query = "",
                    activeFacets = setOf(PromptFacet.BILINGUAL),
                    loading = false
                ),
                onQuery = {},
                onCategory = {},
                onOpen = {},
                onFavorite = {},
                onCreate = {},
                onFacet = {}
            )
        }
    }

    private fun render(name: String, width: Int, height: Int, content: @androidx.compose.runtime.Composable () -> Unit) {
        val scene = ImageComposeScene(width, height)
        try {
            scene.setContent {
                PromptTheme(dark = false) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        content()
                    }
                }
            }
            scene.render(0).close()
            scene.render(1_000_000_000L).close()
            val output = System.getenv("PROMPT_SCREENSHOT_DIR") ?: return
            scene.render(2_000_000_000L).use { image ->
                File(output).mkdirs()
                image.encodeToData(EncodedImageFormat.PNG)!!.use { data ->
                    File(output, "$name.png").writeBytes(data.bytes)
                }
            }
        } finally {
            scene.close()
        }
    }
}
