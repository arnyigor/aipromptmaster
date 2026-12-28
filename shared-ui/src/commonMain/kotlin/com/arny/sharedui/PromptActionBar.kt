package com.arny.sharedui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arny.promptcontract.RenderedTemplate
import com.arny.promptcontract.estimateContextTokens

fun promptCopyConfirmation(missingKeys: List<String>): String =
    if (missingKeys.isEmpty()) {
        "Скопировано"
    } else {
        "Скопировано · не заполнены: ${missingKeys.joinToString(", ")}"
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromptActionBar(
    rendered: RenderedTemplate,
    onCopy: (String, List<String>) -> Unit,
    onSendToChat: ((String) -> Unit)? = null,
    onImprove: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = remember(rendered.text) { estimateContextTokens(rendered.text) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "~$tokens ток. · ${rendered.text.length} симв.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (rendered.missingKeys.isNotEmpty()) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Не заполнено: ${rendered.missingKeys.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(onClick = { onCopy(rendered.text, rendered.missingKeys) }) {
                    Text(if (rendered.replacedSpans.isNotEmpty()) "Копировать готовый" else "Копировать")
                }
                if (onSendToChat != null) {
                    OutlinedButton(
                        onClick = { onSendToChat(rendered.text) },
                        enabled = rendered.text.isNotBlank()
                    ) { Text("В чат") }
                }
                if (onImprove != null) {
                    OutlinedButton(
                        onClick = { onImprove(rendered.text) },
                        enabled = rendered.text.isNotBlank()
                    ) { Text("Улучшить") }
                }
            }
        }
    }
}
