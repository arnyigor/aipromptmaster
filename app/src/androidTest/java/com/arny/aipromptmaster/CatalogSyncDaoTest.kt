package com.arny.aipromptmaster

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.arny.aipromptmaster.data.db.AppDatabase
import com.arny.aipromptmaster.data.db.entities.PromptEntity
import com.arny.aipromptmaster.data.mappers.toDomain
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Инварианты повторного импорта каталога (идемпотентность syncPrompts):
 * личные записи не перезаписываются, избранное и заметки переживают апдейт,
 * удалённые по manifest затрагивают только публичные не-избранные записи,
 * повторный импорт не создаёт дубликатов.
 */
class CatalogSyncDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: com.arny.aipromptmaster.data.db.daos.PromptDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.promptDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun remote(id: String, title: String = "Remote $id", favorite: Boolean = false) =
        PromptEntity(id = id, title = title, description = null, contentRu = "ru", contentEn = "en", status = "active", isLocal = false, isFavorite = favorite)

    private fun local(id: String, title: String = "Local $id", favorite: Boolean = false, notes: String = "") =
        PromptEntity(id = id, title = title, description = null, contentRu = "my", status = "active", isLocal = true, isFavorite = favorite, notes = notes)

    @Test fun secondImportDoesNotDuplicateAndKeepsFavorite() = runBlocking {
        dao.syncPrompts(listOf(remote("r1")), emptyList())
        dao.syncPrompts(listOf(remote("r1", favorite = true)), emptyList())
        val all = dao.getAllPrompts()
        assertEquals("повторный импорт не должен создавать дубликаты", 1L, all.size.toLong())
        assertTrue(!all.single().isLocal)
    }

    @Test fun personalRecordsAreNotOverwrittenByCatalog() = runBlocking {
        dao.syncPrompts(listOf(local("p1", favorite = true, notes = "private")), emptyList())
        dao.syncPrompts(listOf(remote("p1")), emptyList())
        val all = dao.getAllPrompts()
        assertEquals(1, all.size)
        val kept = all.single()
        assertTrue("личная запись не должна быть перезаписана каталогом", kept.isLocal)
        assertTrue(kept.isFavorite && kept.notes == "private")
        assertEquals("my", kept.contentRu)
    }

    @Test fun favoriteAndNotesSurviveCatalogUpdate() = runBlocking {
        dao.syncPrompts(listOf(remote("r1")), emptyList())
        val stored = dao.getAllPrompts().single()
        // пользователь пометил избранное и добавил заметку
        dao.insertPrompts(listOf(stored.copy(isFavorite = true, notes = "note")))
        dao.syncPrompts(listOf(remote("r1", title = "Remote updated")), emptyList())
        val updated = dao.getAllPrompts().single()
        assertEquals("Remote updated", updated.title)
        assertTrue("избранное и заметки должны сохраняться при апдейте", updated.isFavorite && updated.notes == "note")
    }

    @Test fun manifestDeletionsSpareLocalFavoriteAndNotedRecords() = runBlocking {
        dao.syncPrompts(
            listOf(
                remote("gone"),
                remote("keep-fav", favorite = true),
                local("keep-local", notes = "x"),
            ),
            emptyList()
        )
        dao.syncPrompts(listOf(remote("gone"), remote("keep-fav"), remote("keep-local")), listOf("gone"))
        val ids = dao.getAllPrompts().map { it.id }.toSet()
        assertTrue("публичная не-избранная запись удаляется по manifest", "gone" !in ids)
        assertTrue("избранная и личная записи удаляться не должны", ids.containsAll(setOf("keep-fav", "keep-local")))
    }

    @Test fun replacedPromptMapsToDomainConsistently() = runBlocking {
        dao.syncPrompts(listOf(remote("r1", title = "v1")), emptyList())
        dao.syncPrompts(listOf(remote("r1", title = "v2")), emptyList())
        val domain = dao.getAllPrompts().single().toDomain()
        assertEquals("v2", domain.title)
        assertEquals("r1", domain.id)
    }

    @Test fun categoryChangeUpdatesSameIdAndPreservesUserData() = runBlocking {
        val favourite = remote("r1").copy(
            category = "general", isFavorite = true, notes = "fav note", variablesJson = "vars"
        )
        val editedBeforeSync = remote("r2").copy(
            category = "general", isLocal = true, title = "My local edit",
            contentRu = "edited", variablesJson = "local-vars", isFavorite = true, notes = "local note"
        )
        val personal = local("personal", favorite = true, notes = "private").copy(
            category = "general", variablesJson = "personal-vars"
        )
        dao.syncPrompts(listOf(favourite, remote("r2").copy(category = "general")), emptyList())
        dao.insertPrompts(listOf(editedBeforeSync, personal))

        dao.syncPrompts(
            listOf(
                remote("r1").copy(category = "cooking", variablesJson = "vars"),
                remote("r2").copy(category = "history", variablesJson = "remote-vars"),
            ),
            emptyList()
        )

        val rows = dao.getAllPrompts().associateBy { it.id }
        assertEquals(3, rows.size)
        val updated = rows.getValue("r1")
        assertEquals("cooking", updated.category)
        assertEquals(true, updated.isFavorite)
        assertEquals("fav note", updated.notes)
        assertEquals("vars", updated.variablesJson)

        val edited = rows.getValue("r2")
        assertEquals(true, edited.isLocal)
        assertEquals("My local edit", edited.title)
        assertEquals("edited", edited.contentRu)
        assertEquals("general", edited.category)
        assertEquals("local-vars", edited.variablesJson)
        assertEquals("local note", edited.notes)
        assertEquals(true, edited.isFavorite)

        val kept = rows.getValue("personal")
        assertEquals(true, kept.isLocal)
        assertEquals("personal-vars", kept.variablesJson)
        assertEquals("private", kept.notes)
    }
}
