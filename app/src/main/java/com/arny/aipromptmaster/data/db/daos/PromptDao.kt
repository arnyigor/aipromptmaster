package com.arny.aipromptmaster.data.db.daos

import com.arny.aipromptmaster.data.mappers.toDomain
import com.arny.aipromptmaster.data.mappers.toEntity
import com.arny.aipromptmaster.data.mappers.toExportJson
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.arny.aipromptmaster.data.db.entities.PromptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PromptDao {
    @Transaction
    suspend fun applyPersonalVault(expected: com.arny.promptcontract.PersonalVaultSnapshot, result: com.arny.promptcontract.PersonalVaultSnapshot) {
        val records = getAllPrompts()
        val personal = records.filter { it.isLocal }.map { it.toDomain().toExportJson() }.sortedBy { it.id }
        require(com.arny.promptcontract.PersonalVaultSnapshot(prompts = personal).checked() == expected) { "Локальные промпты изменились. Проверьте изменения снова" }
        val publicIds = records.filterNot { it.isLocal }.map { it.id }.toSet()
        require(result.checked().prompts.none { it.id in publicIds }) { "ID личного промпта совпадает с публичным каталогом" }
        val keep = result.prompts.map { it.id }.toSet()
        val deleted = personal.mapNotNull { it.id }.filterNot { it in keep }
        if (deleted.isNotEmpty()) deletePromptsByIds(deleted)
        insertPrompts(result.checked().prompts.map { it.toDomain().toEntity() })
    }

    @Query(
        """
        SELECT * FROM prompts 
        ORDER BY 
            is_local DESC, -- Сначала локальные
            modified_at DESC
    """
    )
    fun getAllPromptsFlow(): Flow<List<PromptEntity>>

    @Query("SELECT * FROM prompts")
    fun getAllPrompts(): List<PromptEntity>

    @Query("SELECT _id FROM prompts")
    fun getAllPromptIds(): List<String>

    @Query("DELETE FROM prompts WHERE _id IN (:ids)")
    suspend fun deletePromptsByIds(ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrompt(prompt: PromptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrompts(prompts: List<PromptEntity>): List<Long>

    @Update
    suspend fun updatePrompt(prompt: PromptEntity): Int

    @Query("DELETE FROM prompts WHERE _id = :promptId")
    suspend fun delete(promptId: String)

    @Query("SELECT * FROM prompts WHERE _id = :promptId")
    fun observeById(promptId: String): Flow<PromptEntity?>

    @Query("SELECT * FROM prompts WHERE _id = :promptId")
    suspend fun getById(promptId: String): PromptEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM prompts WHERE LOWER(title) = LOWER(:title) AND (:excludeId IS NULL OR _id <> :excludeId))")
    suspend fun existsByTitle(title: String, excludeId: String?): Boolean


    @Query(
        """
    SELECT *, 
    CASE 
        WHEN LOWER(title) LIKE LOWER('%' || :search || '%') THEN 3
        WHEN LOWER(content_ru) LIKE LOWER('%' || :search || '%') THEN 2
        WHEN LOWER(content_en) LIKE LOWER('%' || :search || '%') THEN 2
        WHEN LOWER(tags) LIKE LOWER('%' || :search || '%') THEN 1
        ELSE 0
    END as relevance
    FROM prompts
    WHERE 
    /* Поиск по всем полям */
    (:search = '' OR 
        LOWER(title) LIKE LOWER('%' || :search || '%') OR 
        LOWER(content_ru) LIKE LOWER('%' || :search || '%') OR 
        LOWER(content_en) LIKE LOWER('%' || :search || '%') OR
        LOWER(tags) LIKE LOWER('%' || :search || '%')
    )
    /* Фильтр по категории */
    AND (:category IS NULL OR LOWER(category) = LOWER(:category))
    /* Фильтр по статусу и избранному */
    AND (
        CASE 
            WHEN :status = 'favorite' THEN is_favorite = 1
            WHEN :status IS NULL THEN 1
            ELSE status = :status
        END
    )
    /* Фильтр по тегам */
    AND (:tags = '' OR LOWER(tags) LIKE LOWER('%' || :tags || '%'))
    /* Сортировка по релевантности и дате модификации */
    ORDER BY 
        is_favorite DESC,
        relevance DESC, 
        modified_at DESC
    LIMIT :limit OFFSET :offset
    """
    )
    suspend fun getPrompts(
        search: String = "",
        category: String? = null,
        status: String? = null,
        tags: String = "",
        limit: Int,
        offset: Int
    ): List<PromptEntity>

    @Query("SELECT DISTINCT category FROM prompts WHERE category IS NOT NULL AND category != ''")
    suspend fun getCategories(): List<String>

    @Query("SELECT tags FROM prompts")
    suspend fun getTags(): List<String>

    @Transaction
    suspend fun syncPrompts(prompts: List<PromptEntity>, ids: List<String>) {
        val existing = getAllPrompts().associateBy { it.id }
        val merged = prompts.map { incoming ->
            val local = existing[incoming.id]
            when {
                local?.isLocal == true -> local
                local != null -> incoming.copy(isFavorite = local.isFavorite, notes = local.notes)
                else -> incoming
            }
        }
        val deletable = ids.filter { id ->
            existing[id]?.let { !it.isLocal && !it.isFavorite && it.notes.isBlank() } == true
        }
        // Защита: удалённое по manifest не должно вернуться из того же архива,
        // поэтому сначала вставляем выжившие, потом удаляем (REPLACE не复活 deletable).
        val survivors = merged.filterNot { it.id in deletable }
        insertPrompts(survivors)
        if (deletable.isNotEmpty()) deletePromptsByIds(deletable)
    }
}
