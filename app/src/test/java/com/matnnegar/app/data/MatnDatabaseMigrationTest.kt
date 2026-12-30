package com.matnnegar.app.data

import android.database.sqlite.SQLiteDatabase
import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MatnDatabaseMigrationTest {
    private lateinit var context: Context
    private val databaseName = "matnnegar-room-upgrade-test.db"

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(databaseName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun upgradesVersionOneDatabaseToVersionThreeWithoutLosingDocuments() = runBlocking {
        val file = context.getDatabasePath(databaseName)
        file.parentFile?.mkdirs()

        // Re-create the exact documents table shape from Room schema version 1.
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        legacy.execSQL(
            "CREATE TABLE documents (id TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(id))"
        )
        legacy.execSQL(
            "INSERT INTO documents (id, title, body, updatedAt) VALUES (?, ?, ?, ?)",
            arrayOf("legacy-doc-1", "سند قدیمی", "متن فارسی و English باید حفظ شود.", 123456L)
        )
        legacy.version = 1
        legacy.close()

        val migrated = Room.databaseBuilder(context, MatnDatabase::class.java, databaseName)
            .addMigrations(MatnDatabase.MIGRATION_1_2, MatnDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = migrated.documents()
            val document = dao.findById("legacy-doc-1")

            assertNotNull("The original document must survive the 1→2→3 upgrade", document)
            assertEquals("سند قدیمی", document?.title)
            assertEquals("متن فارسی و English باید حفظ شود.", document?.body)
            assertEquals(123456L, document?.updatedAt)

            // Exercise both tables introduced by the two migrations.
            dao.upsertRevision(
                DocumentRevisionEntity(
                    id = "revision-after-upgrade",
                    documentId = "legacy-doc-1",
                    title = "نسخه بازیابی",
                    body = "محتوای تاریخچه",
                    timestamp = 123457L
                )
            )
            dao.upsertSetting(AppSettingEntity("settings.font_size", "18.0"))

            assertEquals(1, dao.revisions("legacy-doc-1").size)
            assertEquals(
                "settings.font_size",
                dao.allSettings().single().key
            )
            assertEquals("18.0", dao.allSettings().single().value)
        } finally {
            migrated.close()
        }
    }
}
