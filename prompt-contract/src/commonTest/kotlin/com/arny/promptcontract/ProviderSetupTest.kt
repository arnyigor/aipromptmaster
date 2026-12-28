package com.arny.promptcontract

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProviderSetupTest {
    @Test
    fun formatsModelCountsWithRussianPlurals() {
        assertEquals("0 моделей", formatModelsCountRu(0))
        assertEquals("1 модель", formatModelsCountRu(1))
        assertEquals("2 модели", formatModelsCountRu(2))
        assertEquals("4 модели", formatModelsCountRu(4))
        assertEquals("5 моделей", formatModelsCountRu(5))
        assertEquals("11 моделей", formatModelsCountRu(11))
        assertEquals("12 моделей", formatModelsCountRu(12))
        assertEquals("14 моделей", formatModelsCountRu(14))
        assertEquals("21 модель", formatModelsCountRu(21))
        assertEquals("22 модели", formatModelsCountRu(22))
        assertEquals("25 моделей", formatModelsCountRu(25))
    }
    @Test
    fun normalizesLocalHostPortAndPastedEndpoint() {
        assertEquals("http://192.168.0.1:11434/v1", LocalEndpointNormalizer.normalize("192.168.0.1:11434"))
        assertEquals("http://192.168.0.1:11434/v1", LocalEndpointNormalizer.normalize("192.168.0.1", "11434"))
        assertEquals("http://192.168.0.1:11434/v1", LocalEndpointNormalizer.normalize("http://192.168.0.1:11434/v1/"))
        assertEquals("http://10.0.2.2:1234/v1", LocalEndpointNormalizer.normalize("10.0.2.2", "1234"))
        assertEquals("http://localhost:11434/v1", LocalEndpointNormalizer.normalize("http://localhost:11434/v1/models"))
        assertEquals("http://localhost:8080/v1", LocalEndpointNormalizer.normalize("localhost:8080"))
        assertEquals("https://openrouter.ai/api/v1", LocalEndpointNormalizer.normalize("https://openrouter.ai/api/v1"))
        assertEquals("localhost" to "11434", LocalEndpointNormalizer.hostAndPort("http://localhost:11434/v1"))
    }

    @Test
    fun rejectsInvalidLocalEndpoint() {
        for ((raw, port) in listOf("" to "", "ftp://host:1234" to "", "192.168.0.1" to "0", "192.168.0.1" to "abc", "user:pass@host:1234" to "")) {
            assertFailsWith<IllegalArgumentException> { LocalEndpointNormalizer.normalize(raw, port) }
        }
    }

    @Test
    fun diagnosticsExplainTimeoutRefusedCleartextAndHttpWithoutSecrets() {
        val timeout = ProviderDiagnostics.messageFor(RuntimeException("SocketTimeoutException: timeout"))
        assertContains(timeout, "Wi-Fi")
        assertContains(timeout, "OLLAMA_HOST=0.0.0.0")
        assertContains(ProviderDiagnostics.messageFor(RuntimeException("Connection refused")), "не запущен")
        assertContains(ProviderDiagnostics.messageFor(RuntimeException("CLEARTEXT communication not permitted")), "HTTP")
        assertContains(ProviderDiagnostics.messageFor(ModelProbeHttpError(401)), "401")
        assertContains(ProviderDiagnostics.messageFor(ModelProbeHttpError(404)), "404")
        assertFalse(ProviderDiagnostics.messageFor(RuntimeException("SECRET-KEY-123 timeout")).contains("SECRET"))
    }

    @Test
    fun presetsExposeCloudAndLocalQuickConnectMetadata() {
        assertTrue(ProviderPreset.OPENROUTER_FREE.freeOnlyDefault)
        assertContains(ProviderPreset.OPENROUTER_FREE.keyUrl.orEmpty(), "openrouter.ai/keys")
        assertTrue(ProviderPreset.GROQ.requiresKey && !ProviderPreset.GROQ.keyUrl.isNullOrBlank())
        assertTrue(ProviderPreset.GEMINI.requiresKey && !ProviderPreset.GEMINI.keyUrl.isNullOrBlank())
        val local = ProviderPreset.entries.filter { it.local }
        assertTrue(local.map { it.title }.containsAll(listOf("Ollama", "LM Studio", "Jan", "llama.cpp")))
        for (preset in local) {
            assertFalse(preset.requiresKey)
            assertTrue((preset.port ?: 0) in 1..65535)
        }
    }

    @Test
    fun quickConnectLocalPresetCreatesDraftWithPortAndNoKeyRequirement() = runTest {
        val store = object : ProviderStore {
            var config = ProviderConfig()
            override fun loadProviders() = config
            override fun saveProviders(config: ProviderConfig) { this.config = config }
        }
        val manager = ProviderManager(store, ProviderProbe { emptyList() }, this)
        manager.onAction(ProviderAction.Create(ProviderPreset.OLLAMA))
        val draft = manager.state.value.draft
        assertEquals("http://localhost:11434/v1", draft?.baseUrl)
        assertFalse(draft?.requiresKey ?: true)
        assertFalse(draft?.freeOnlyModels ?: true)
    }
}
