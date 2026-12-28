package com.arny.promptcontract

import kotlinx.serialization.json.Json
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Local-only check: run with PROMPT_CATALOG_DIR=<path to aiprompts/prompts>. */
class PromptTemplateCorpusSmokeTest {
    @Test fun reportsUndeclaredPlaceholdersAcrossLocalCatalog() {
        val dirPath = System.getenv("PROMPT_CATALOG_DIR")
        assumeTrue("Local catalog directory not supplied (set PROMPT_CATALOG_DIR)", dirPath != null)
        val json = Json { ignoreUnknownKeys = true }
        val files = File(dirPath!!).walkTopDown()
            .filter { it.isFile && it.extension == "json" }
            .sortedBy { it.path }
            .toList()
        assertTrue(files.isNotEmpty(), "No JSON prompts in $dirPath")

        var promptsWithDeclared = 0
        var promptsWithDeclaredInText = 0
        var promptsWithUndeclared = 0
        var promptsEmptyVarsWithPlaceholders = 0
        var declaredInText = 0
        var detectedUndeclared = 0
        var declaredNotFound = 0
        val undeclaredCounts = HashMap<String, Int>()
        val undeclaredSamples = HashMap<String, String>()

        for (file in files) {
            val prompt = json.decodeFromString<PromptJson>(file.readText())
            val content = prompt.content.values.filter { it.isNotBlank() }.joinToString("\n")
            val analysis = PromptTemplateEngine.analyze(content, prompt.variables)
            if (prompt.variables.isNotEmpty()) promptsWithDeclared++
            if (analysis.declaredInTextCount > 0) promptsWithDeclaredInText++
            if (analysis.detectedUndeclaredCount > 0) {
                promptsWithUndeclared++
                if (prompt.variables.isEmpty()) promptsEmptyVarsWithPlaceholders++
            }
            declaredInText += analysis.declaredInTextCount
            detectedUndeclared += analysis.detectedUndeclaredCount
            declaredNotFound += analysis.declaredNotFoundCount
            analysis.variables
                .filter { it.binding == VariableBinding.DETECTED_UNDECLARED }
                .forEach { variable ->
                    undeclaredCounts[variable.key] = (undeclaredCounts[variable.key] ?: 0) + variable.occurrences
                    undeclaredSamples.putIfAbsent(variable.key, prompt.title.orEmpty())
                }
        }

        println(
            "SMOKE prompts=${files.size} withDeclared=$promptsWithDeclared " +
                "withDeclaredInText=$promptsWithDeclaredInText withUndeclared=$promptsWithUndeclared " +
                "emptyVarsWithPlaceholders=$promptsEmptyVarsWithPlaceholders"
        )
        println(
            "SMOKE declaredInText=$declaredInText detectedUndeclared=$detectedUndeclared " +
                "declaredNotFound=$declaredNotFound distinctUndeclared=${undeclaredCounts.size}"
        )
        println("SMOKE TOP UNDECLARED:")
        undeclaredCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(30)
            .forEach { (key, count) ->
                println("SMOKE   [$key] x$count  <- ${undeclaredSamples[key]}")
            }
        assertTrue(declaredInText > 0, "Expected declared placeholders in the catalog")
    }
}
