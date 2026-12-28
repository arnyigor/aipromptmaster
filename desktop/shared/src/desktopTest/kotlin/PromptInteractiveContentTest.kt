import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import com.arny.promptcontract.VariableJson
import com.arny.sharedui.PromptFormUi
import com.arny.sharedui.PromptInteractiveContent
import com.arny.sharedui.PromptTheme
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

@OptIn(ExperimentalComposeUiApi::class)
class PromptInteractiveContentTest {
    private val vacationDefinitions = listOf(
        VariableJson(
            name = "month",
            description = "месяц",
            defaultValue = "",
            type = "list",
            examples = listOf(
                "январе", "феврале", "марте", "апреле", "мае", "июне",
                "июле", "августе", "сентябре", "октябре", "ноябре", "декабре"
            )
        ),
        VariableJson(name = "days_count", description = "количество дней", defaultValue = "", type = "number"),
        VariableJson(name = "summ", description = "сумма", defaultValue = "", type = "string", examples = listOf("200 000 руб")),
        VariableJson(name = "target", description = "пляжи, горы, города", defaultValue = "", type = "list", examples = listOf("пляжи", "горы", "города")),
        VariableJson(name = "destination", description = "направление", defaultValue = "", type = "string")
    )

    private val vacationForm = PromptFormUi(
        title = "Как спланировать отпуск с помощью ChatGPT",
        description = "Планирование отпуска по шагам",
        category = "entertainment",
        tags = listOf("отпуск", "планирование"),
        ru = "Я хочу поехать в отпуск в [month] на [days_count] дней. Бюджет [summ]. Мне нравятся [target]. Выбрал [destination].",
        en = ""
    )

    @Test fun rendersVacationInteractivePromptAtCompactAndExpandedWidths() {
        renderToScreenshots("vacation", vacationForm, vacationDefinitions, widths = listOf(480, 1100), height = 1500)
    }

    @Test fun rendersAutoDetectedPlaceholdersWithoutDeclaredDefinitions() {
        val form = PromptFormUi(
            title = "Промпт с [темой]",
            description = "",
            category = "general",
            tags = emptyList(),
            ru = "Напиши текст на [тема] и не упоминай [Canvas].",
            en = ""
        )
        renderToScreenshots("undeclared", form, emptyList(), widths = listOf(480), height = 1000)
    }

    @Test fun rendersPlainPromptWithoutVariablePanels() {
        val form = PromptFormUi(
            title = "Обычный промпт",
            description = "Без переменных",
            category = "general",
            tags = listOf("plain"),
            ru = "Просто текст промпта без плейсхолдеров.",
            en = ""
        )
        renderToScreenshots("plain", form, emptyList(), widths = listOf(480), height = 900)
    }

    private fun renderToScreenshots(
        name: String,
        form: PromptFormUi,
        definitions: List<VariableJson>,
        widths: List<Int>,
        height: Int
    ) {
        val output = System.getenv("PROMPT_SCREENSHOT_DIR")
        for (width in widths) {
            val scene = ImageComposeScene(width, height)
            try {
                scene.setContent {
                    PromptTheme(dark = false) {
                        androidx.compose.material3.Surface(
                            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.background
                        ) {
                            PromptInteractiveContent(
                                promptId = "fixture-$name",
                                form = form,
                                definitions = definitions,
                                storedValues = emptyMap(),
                                onCopy = { _, _ -> },
                                onSendToChat = {}
                            )
                        }
                    }
                }
                scene.render(0).close()
                scene.render(1_000_000_000L).use { image ->
                    if (output != null) {
                        File(output).mkdirs()
                        image.encodeToData(EncodedImageFormat.PNG)!!.use { data ->
                            File(output, "prompt-interactive-$name-$width.png").writeBytes(data.bytes)
                        }
                    }
                }
            } finally {
                scene.close()
            }
        }
    }
}
