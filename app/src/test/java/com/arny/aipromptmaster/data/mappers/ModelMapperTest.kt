package com.arny.aipromptmaster.data.mappers

import com.arny.aipromptmaster.data.db.entities.ModelEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelMapperTest {
    @Test
    fun unknownLocalPricesDoNotBreakEntityMapping() {
        val model = ModelEntity(
            id = "local-test",
            providerId = "provider-1",
            name = "local-test",
            description = "OpenAI-совместимая модель",
            contextLength = 0,
            pricingPrompt = "unknown",
            pricingCompletion = "unknown",
            pricingImage = null,
            inputModalities = "[\"text\"]",
            outputModalities = "[\"text\"]",
            isMultimodal = false,
            isFree = false,
            lastUpdated = 0,
        ).toDomain()

        assertEquals("unknown", model.pricingPrompt)
        assertEquals("unknown", model.pricingCompletion)
        assertEquals("0k", model.contextLength)
    }
}
