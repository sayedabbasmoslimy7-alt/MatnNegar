package com.matnnegar.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LegacyDataMigratorTest {
    private lateinit var context: Context
    private lateinit var database: MatnDatabase
    private lateinit var repository: DocumentRepository
    private lateinit var migrator: LegacyDataMigrator

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        listOf("matnnegar_local", "matnnegar_theme", "matnnegar_settings", "matnnegar_migration")
            .forEach { context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        database = Room.inMemoryDatabaseBuilder(context, MatnDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DocumentRepository(database.documents())
        migrator = LegacyDataMigrator(context, repository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun importsDocumentsAndRevisionsWithoutDeletingLegacySource() = runBlocking {
        val legacy = context.getSharedPreferences("matnnegar_local", Context.MODE_PRIVATE)
        val documentJson = """[{"id":"doc-1","title":"سند آزمایشی","body":"متن قدیمی","updated":1234}]"""
        val revisionJson = """[{"id":"rev-1","title":"عنوان قبلی","body":"نسخه قبلی","timestamp":1000}]"""
        legacy.edit()
            .putString("documents", documentJson)
            .putString("revisions_doc-1", revisionJson)
            .commit()

        assertEquals(1, migrator.migrateDocumentsIfNeeded())
        assertEquals("سند آزمایشی", repository.find("doc-1")?.title)
        assertEquals("نسخه قبلی", repository.revisions("doc-1").single().body)
        assertEquals(documentJson, legacy.getString("documents", null))
        assertEquals(0, migrator.migrateDocumentsIfNeeded())
        assertEquals(1, repository.revisions("doc-1").size)
    }

    @Test
    fun importsPersistedSettingsAndLegacyGetterDefaults() = runBlocking {
        val settings = context.getSharedPreferences("matnnegar_settings", Context.MODE_PRIVATE)
        settings.edit()
            .putFloat("font_size", 18f)
            .putBoolean("show_line_numbers", true)
            .putString("collapsed_doc-1", """["box-a","box-b"]""")
            .commit()

        migrator.migrateSettingsIfNeeded()
        val migrated = repository.settings().associate { it.key to it.value }

        assertEquals("dark", migrated["theme.theme"])
        assertEquals("18.0", migrated["settings.font_size"])
        assertEquals("1.4", migrated["settings.line_height"])
        assertEquals("false", migrated["settings.auto_night"])
        assertEquals("true", migrated["settings.show_line_numbers"])
        assertEquals("""["box-a","box-b"]""", migrated["settings.collapsed_doc-1"])
        assertNotNull(migrated["settings.font_size"])
        assertTrue(settings.contains("collapsed_doc-1"))
    }
}
