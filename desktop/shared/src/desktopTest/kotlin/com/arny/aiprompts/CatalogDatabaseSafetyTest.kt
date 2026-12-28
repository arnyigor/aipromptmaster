package com.arny.aiprompts

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.arny.aiprompts.data.db.AppDatabase
import com.arny.aiprompts.data.db.entities.PromptEntity
import com.arny.aiprompts.data.db.migrations.ALL_MIGRATIONS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.Test
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class CatalogDatabaseSafetyTest {
    @Test fun `transaction preserves private and favorite records when processing tombstones`() = runTest {
        val directory = Files.createTempDirectory("catalog-room").toFile()
        val db = Room.databaseBuilder<AppDatabase>(name = File(directory, "test.db").absolutePath)
            .setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        try {
            val dao = db.promptDao()
            fun record(id: String, personal: Boolean = false, favorite: Boolean = false) =
                PromptEntity(id = id, title = id, description = null, status = "active", isLocal = personal, isFavorite = favorite)
            dao.insertPrompts(listOf(record("private", true), record("favorite", favorite = true), record("public")))
            dao.syncCatalog(listOf(record("private").copy(title = "remote"), record("new")), listOf("private", "favorite", "public"))
            assertEquals("private", dao.getById("private")?.title)
            assertNotNull(dao.getById("favorite"))
            assertEquals(null, dao.getById("public"))
            assertNotNull(dao.getById("new"))
        } finally {
            db.close()
            directory.deleteRecursively()
        }
    }

    @Test fun `category change updates same id and preserves favorite notes variables and local copies`() = runTest {
        val directory = Files.createTempDirectory("catalog-category-change").toFile()
        val db = Room.databaseBuilder<AppDatabase>(name = File(directory, "test.db").absolutePath)
            .setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        try {
            val dao = db.promptDao()
            fun entity(id: String, category: String = "general", variables: String = "vars", local: Boolean = false, favorite: Boolean = false, notes: String = "", title: String = "Remote $id") =
                PromptEntity(id = id, title = title, description = null, contentRu = "ru-$id", contentEn = "en-$id",
                    variablesJson = variables, category = category, status = "active", isLocal = local,
                    isFavorite = favorite, notes = notes)
            dao.insertPrompts(listOf(
                entity("r1", favorite = true, notes = "fav note"),
                entity("r2"),
            ))
            dao.insertPrompts(listOf(
                entity("r2", local = true, title = "My local edit", notes = "local note", favorite = true, variables = "local-vars"),
                entity("personal", local = true, notes = "private", favorite = true, variables = "personal-vars", title = "Personal"),
            ))

            dao.syncCatalog(listOf(
                entity("r1", category = "cooking", variables = "vars"),
                entity("r2", category = "history", variables = "remote-vars"),
            ), emptyList())

            val rows = dao.getAllPrompts().associateBy { it.id }
            assertEquals(3, rows.size)
            val updated = assertNotNull(rows["r1"])
            assertEquals("cooking", updated.category)
            assertEquals(true, updated.isFavorite)
            assertEquals("fav note", updated.notes)
            assertEquals("vars", updated.variablesJson)

            val edited = assertNotNull(rows["r2"])
            assertEquals(true, edited.isLocal)
            assertEquals("My local edit", edited.title)
            assertEquals("general", edited.category)
            assertEquals("local-vars", edited.variablesJson)
            assertEquals("local note", edited.notes)
            assertEquals(true, edited.isFavorite)

            val kept = assertNotNull(rows["personal"])
            assertEquals(true, kept.isLocal)
            assertEquals("personal-vars", kept.variablesJson)
            assertEquals("private", kept.notes)
        } finally {
            db.close()
            directory.deleteRecursively()
        }
    }

    @Test fun `exported desktop schemas migrate without losing private data`() = runTest {
        for (version in 1..3) {
            val directory = Files.createTempDirectory("catalog-migration").toFile()
            val file = File(directory, "test.db")
            val schema = Json.parseToJsonElement(File("schemas/com.arny.aiprompts.data.db.AppDatabase/$version.json").readText()).jsonObject.getValue("database").jsonObject
            BundledSQLiteDriver().open(file.absolutePath).use { connection ->
                fun sql(value: String) { connection.prepare(value).use { it.step() } }
                schema.getValue("entities").jsonArray.forEach { element ->
                    val entity = element.jsonObject
                    val table = entity.getValue("tableName").jsonPrimitive.content
                    sql(entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                    entity.getValue("indices").jsonArray.forEach { sql(it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
                }
                schema.getValue("setupQueries").jsonArray.forEach { sql(it.jsonPrimitive.content) }
                sql("PRAGMA user_version = $version")
                sql("INSERT INTO prompts VALUES ('private','Private',NULL,'Text','','{}','','general','',1,1,0,0,'active','','','','','1','','')")
            }
            val db = Room.databaseBuilder<AppDatabase>(name = file.absolutePath).addMigrations(*ALL_MIGRATIONS)
                .setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
            try {
                assertEquals("Text", db.promptDao().getById("private")?.contentRu)
            } finally {
                db.close()
                directory.deleteRecursively()
            }
        }
    }
}
