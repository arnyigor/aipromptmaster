package com.arny.aipromptmaster.data.mappers

import com.arny.aipromptmaster.data.db.entities.PromptEntity
import com.arny.aipromptmaster.data.models.PromptJson
import com.arny.aipromptmaster.data.models.PromptVariantJson
import com.arny.aipromptmaster.data.utils.toIsoDate
import com.arny.aipromptmaster.data.utils.toIsoString
import com.arny.aipromptmaster.domain.models.Author
import com.arny.aipromptmaster.domain.models.DomainPromptVariant
import com.arny.aipromptmaster.domain.models.DomainVariantId
import com.arny.aipromptmaster.domain.models.Prompt
import com.arny.aipromptmaster.domain.models.PromptContent
import com.arny.aipromptmaster.domain.models.PromptMetadata
import com.arny.promptcontract.PromptStorage
import com.arny.promptcontract.StoredPromptData
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.util.UUID

val jsonParser = Json {
    ignoreUnknownKeys = true   // <‑‑ без этого парсинг с ошибками
    isLenient = true           // если в ответе могут быть «не‑приведённые» JSON
}

fun Prompt.toEntity(): PromptEntity = PromptEntity(
    id = id,
    title = title,
    contentRu = content.ru,
    contentEn = content.en,
    description = description,
    variablesJson = com.arny.promptcontract.PromptStorage.encode(variables, wireDocument),
    category = category,
    status = status,
    tags = tags.joinToString(","),
    isLocal = isLocal,
    isFavorite = isFavorite,
    rating = rating,
    ratingVotes = ratingVotes,
    compatibleModels = compatibleModels.joinToString(),
    author = metadata.author.name,
    authorId = metadata.author.id,
    source = metadata.source,
    notes = metadata.notes,
    version = version,
    createdAt = createdAt.toIsoString(),
    promptVariantsJson = jsonParser.encodeToString(promptVariants),
    modifiedAt = modifiedAt.toIsoString(),
)

fun PromptEntity.toDomain(): Prompt {
    // Decode the storage envelope once per row: list rendering maps hundreds of rows per emission.
    // Malformed legacy rows must not crash the list: log the row id and render with empty variables.
    val stored = PromptStorage.decodeOrNull(variablesJson) ?: run {
        Timber.w("Invalid prompt storage data for id=%s; using empty variables", id)
        StoredPromptData()
    }
    return Prompt(
        variables = stored.variables,
        wireDocument = stored.document,
        id = id,
        title = title,
        content = PromptContent(
            ru = contentRu,
            en = contentEn
        ),
        description = description,
        category = category,
        status = status,
        tags = tags.split(",").filter { it.isNotBlank() },
        isLocal = isLocal,
        isFavorite = isFavorite,
        rating = rating,
        ratingVotes = ratingVotes,
        compatibleModels = compatibleModels.split(","),
        metadata = PromptMetadata(
            author = Author(
                id = authorId,
                name = author
            ),
            source = source,
            notes = notes
        ),
        version = version,
        promptVariants = jsonParser.decodeFromString(promptVariantsJson),
        createdAt = createdAt.toIsoDate(),
        modifiedAt = modifiedAt.toIsoDate(),
    )
}

fun PromptJson.toDomain(): Prompt {
    val variablesMap = variables.associate { it.name to it.defaultValue.orEmpty() }

    val domainVariants = promptVariants.map { it.toDomain() }

    return Prompt(
        wireDocument = this,
        id = id ?: UUID.randomUUID().toString(),
        title = title.orEmpty(),
        description = description,
        content = PromptContent.fromMap(content),
        variables = variablesMap,
        promptVariants = domainVariants, // Добавляем варианты
        compatibleModels = compatibleModels,
        category = category.orEmpty().lowercase(),
        tags = tags,
        isLocal = isLocal,
        isFavorite = isFavorite,
        rating = rating?.score ?: 0.0f,
        ratingVotes = rating?.votes ?: 0,
        status = status.orEmpty().lowercase(),
        metadata = PromptMetadata(
            author = Author(
                id = metadata?.author?.id.orEmpty(),
                name = metadata?.author?.name.orEmpty()
            ),
            source = metadata?.source.orEmpty(),
            notes = metadata?.notes.orEmpty()
        ),
        version = version.orEmpty(),
        createdAt = createdAt.orEmpty().toIsoDate(),
        modifiedAt = updatedAt.orEmpty().toIsoDate()
    )
}

fun PromptVariantJson.toDomain(): DomainPromptVariant = DomainPromptVariant(
    variantId = DomainVariantId(
        type = this.variantId?.type.orEmpty(),
        id = this.variantId?.id.orEmpty(),
        priority = this.priority ?: this.variantId?.priority ?: 0
    ),
    content = PromptContent.fromMap(this.content)
)
