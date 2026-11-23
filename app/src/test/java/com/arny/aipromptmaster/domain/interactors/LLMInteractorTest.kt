package com.arny.aipromptmaster.domain.interactors

import com.arny.aipromptmaster.domain.models.Chat
import com.arny.aipromptmaster.domain.models.ChatMessage
import com.arny.aipromptmaster.domain.models.ChatRole
import com.arny.aipromptmaster.domain.models.Conversation
import com.arny.aipromptmaster.domain.models.DataResult
import com.arny.aipromptmaster.domain.models.FileAttachment
import com.arny.aipromptmaster.domain.models.LlmModel
import com.arny.aipromptmaster.domain.models.StreamResult
import com.arny.aipromptmaster.domain.models.errors.DomainError
import com.arny.aipromptmaster.domain.repositories.IChatHistoryRepository
import com.arny.aipromptmaster.domain.repositories.IFileRepository
import com.arny.aipromptmaster.domain.repositories.IOpenRouterRepository
import com.arny.aipromptmaster.domain.repositories.ISettingsRepository
import com.arny.aipromptmaster.domain.repositories.ModelRepository
import io.mockk.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.assertFailsWith
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class LLMInteractorTest {

    private val openRouterRepository = mockk<IOpenRouterRepository>(relaxed = true)
    private val settingsRepository = mockk<ISettingsRepository>(relaxed = true)
    private val historyRepo = mockk<IChatHistoryRepository>(relaxed = true)
    private val fileRepo = mockk<IFileRepository>(relaxed = true)
    private val modelRepository = mockk<ModelRepository>(relaxed = true)

    private val historyRepoObserveBuffer = MutableStateFlow<Map<String, String>>(emptyMap())

    private fun createInteractor(): LLMInteractor =
        LLMInteractor(
            routerRepository = openRouterRepository,
            settingsRepository = settingsRepository,
            historyRepository = historyRepo,
            fileRepository = fileRepo,
            modelRepository = modelRepository
        ).also { stubGenerationDefaults() }

    private fun stubGenerationDefaults() {
        coEvery { settingsRepository.getApiKey() } returns "key"
        coEvery { settingsRepository.loadProviders() } returns com.arny.promptcontract.ProviderConfig()
        coEvery { modelRepository.getSelectedModel() } returns LlmModel(
            id = "test-model", name = "Test Model", description = "", created = 0,
            contextLength = "8192", pricingPrompt = "0", pricingCompletion = "0", pricingImage = null,
            inputModalities = emptyList(), outputModalities = emptyList(), isSelected = true
        )
        coEvery { historyRepo.getSystemPrompt(any()) } returns ""
        coEvery { historyRepo.getFullHistory(any()) } returns emptyList()
        every { settingsRepository.getChatGeneration(any()) } returns null
        every { historyRepo.observeStreamingBuffer() } returns historyRepoObserveBuffer
    }

    @Test
    fun `sendMessageWithFallback should add user and assistant messages when no files`() = runTest {
        val interactor = createInteractor()
        coEvery { historyRepo.getConversation(any()) } returns Conversation(
            id = "conv1",
            title = "test",
            systemPrompt = null
        )
        coEvery { historyRepo.addMessage(any(), any()) } returns "msgId"

        interactor.sendMessageWithFallback(
            conversationId = "conv1",
            userMessageText = "Hello world"
        )

        val users = mutableListOf<ChatMessage>()
        coVerify {
            historyRepo.addMessage("conv1", capture(users))
        }
        coVerify {
            historyRepo.addMessage(any(), match { it.role == ChatRole.ASSISTANT && it.content == "Думает..." })
        }
        assertEquals(2, users.size)
        assertEquals(ChatRole.USER, users[0].role)
        assertEquals("Hello world", users[0].content)
    }

    @Test
    fun `sendMessageWithFallback creates new conversation when missing`() = runTest {
        val interactor = createInteractor()

        coEvery { historyRepo.getConversation(any()) } returns null
        coEvery { historyRepo.createNewConversation(any()) } returns "conv2"
        coEvery { historyRepo.addMessage(any(), any()) } returns "msgId"

        interactor.sendMessageWithFallback(
            conversationId = null,
            userMessageText = "Hi"
        )

        coVerify {
            historyRepo.createNewConversation("Hi")
            historyRepo.addMessage(any(), any())
        }
    }

    @Test
    fun `sendMessageWithFallback handles multiple attached files`() = runTest {
        val interactor = createInteractor()
        coEvery { historyRepo.getConversation(any()) } returns Conversation(
            id = "conv1",
            title = "",
            systemPrompt = null
        )
        coEvery { fileRepo.saveTemporaryFile(any()) } returns "tmpId"
        coEvery { historyRepo.addMessage(any(), any()) } returns "msgId"
        val files = listOf(
            FileAttachment("f1", "file.txt", "txt", 100, "text/plain", "content1"),
            FileAttachment("f2", "file2.kt", "kt", 200, "text/x-kotlin", "code")
        )

        coEvery {
            openRouterRepository.getChatCompletionStream(
                model = any(),
                messages = any(),
                apiKey = any(),
                attachedFiles = any(),
                llmModel = any(),
                generation = any()
            )
        } returns emptyFlow()

        interactor.sendMessageWithFallback(
            conversationId = "conv1",
            userMessageText = "msg",
            attachedFiles = files
        )

        coVerify {
            fileRepo.saveTemporaryFile(any())
        }
        coVerify {
            historyRepo.addMessage(any(), match { it.fileAttachment?.fileId == "f1" })
        }
        coVerify {
            historyRepo.addMessage(any(), match { it.content.isEmpty() && it.fileAttachment?.fileId == "f2" })
        }
    }

    @Test
    fun `sendMessageWithFallback deletes assistant message on stream error`() = runTest {
        val interactor = createInteractor()
        coEvery { historyRepo.getConversation(any()) } returns Conversation(
            id = "c1",
            title = "",
            systemPrompt = null
        )
        coEvery { historyRepo.addMessage(any(), any()) } returns "assistantMsg"

        val error = DomainError.Generic("API error")
        coEvery {
            openRouterRepository.getChatCompletionStream(
                model = any(),
                messages = any(),
                apiKey = any(),
                attachedFiles = any(),
                llmModel = any(),
                generation = any()
            )
        } returns flowOf(DataResult.Error(error))

        runCatching {
            interactor.sendMessageWithFallback(
                conversationId = "c1",
                userMessageText = "test"
            )
        }

        coVerify { historyRepo.deleteMessage("assistantMsg") }    }

    @Test
    fun `stream ending with reasoning only keeps message with reasoning`() = runTest {
        val interactor = createInteractor()
        coEvery { historyRepo.getConversation(any()) } returns Conversation(
            id = "c1",
            title = "",
            systemPrompt = null
        )
        coEvery { historyRepo.addMessage(any(), any()) } returns "assistantMsg"

        coEvery {
            openRouterRepository.getChatCompletionStream(
                model = any(),
                messages = any(),
                apiKey = any(),
                attachedFiles = any(),
                llmModel = any(),
                generation = any()
            )
        } returns flowOf(
            DataResult.Success(StreamResult(content = "", reasoning = "Думаю над задачей"))
        )

        interactor.sendMessageWithFallback(
            conversationId = "c1",
            userMessageText = "test"
        )

        coVerify(exactly = 0) { historyRepo.deleteMessage(any()) }
        coVerify {
            historyRepo.updateMessageReasoning("assistantMsg", "Думаю над задачей", 17)
        }
        coVerify { historyRepo.updateMessageContent("assistantMsg", "") }
    }

    @Test
    fun `cancelled stream after reasoning keeps message with reasoning`() = runTest {
        val interactor = createInteractor()
        coEvery { historyRepo.getConversation(any()) } returns Conversation(
            id = "c1",
            title = "",
            systemPrompt = null
        )
        coEvery { historyRepo.addMessage(any(), any()) } returns "assistantMsg"

        coEvery {
            openRouterRepository.getChatCompletionStream(
                model = any(),
                messages = any(),
                apiKey = any(),
                attachedFiles = any(),
                llmModel = any(),
                generation = any()
            )
        } returns flow {
            emit(DataResult.Success(StreamResult(content = "", reasoning = "Думаю над задачей")))
            throw CancellationException("STOP")
        }

        runCatching {
            interactor.sendMessageWithFallback(
                conversationId = "c1",
                userMessageText = "test",
                onReasoning = { }
            )
        }

        coVerify(exactly = 0) { historyRepo.deleteMessage(any()) }
        coVerify {
            historyRepo.updateMessageContent("assistantMsg", "")
        }
        coVerify {
            historyRepo.updateMessageReasoning("assistantMsg", any(), any())
        }
    }

    @Test
    fun `estimateTokens calculates correctly`() = runTest {
        val interactor = createInteractor()
        val text = "a".repeat(10) // 10 chars -> ceil(10/2.5)=4
        val files = listOf(
            FileAttachment("f1", "txt", "txt", 100, "text/plain", "b".repeat(50))
        )
        val systemPrompt = "s".repeat(7) // 7 chars -> ceil(7/2.5)=3

        val tokens = interactor.estimateTokens(text, files, systemPrompt, emptyList())

        assertEquals(27, tokens)
    }

    @Test
    fun `getChatList forwards flow from repository`() = runTest {
        val interactor = createInteractor()
        val listFlow = MutableStateFlow(listOf(Chat(id = "c1", name = "Test", timestamp = 0, lastMessage = null)))
        coEvery { historyRepo.getChatList() } returns listFlow

        val observed = interactor.getChatList().first()

        assertTrue(observed.any { it.id == "c1" })
    }

    @Test
    fun `export includes reasoning only when requested`() = runTest {
        val interactor = createInteractor()
        coEvery { historyRepo.getConversation("c1") } returns Conversation(
            id = "c1", title = "Chat", systemPrompt = null
        )
        coEvery { historyRepo.getFullHistory("c1") } returns listOf(
            ChatMessage(id = "u1", role = ChatRole.USER, content = "вопрос"),
            ChatMessage(id = "a1", role = ChatRole.ASSISTANT, content = "ответ", reasoning = "мои размышления")
        )

        val withReasoning = interactor.getFullChatForExport("c1")
        assertTrue("вопрос" in withReasoning && "ответ" in withReasoning)
        assertTrue("мои размышления" in withReasoning)

        val withoutReasoning = interactor.getFullChatForExport("c1", includeReasoning = false)
        assertTrue("ответ" in withoutReasoning)
        assertTrue("мои размышления" !in withoutReasoning)
    }
}
