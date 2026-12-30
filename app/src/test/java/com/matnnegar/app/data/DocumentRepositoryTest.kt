package com.matnnegar.app.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DocumentRepositoryTest {
    private lateinit var database: MatnDatabase
    private lateinit var repository: DocumentRepository

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        database = Room.inMemoryDatabaseBuilder(context, MatnDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DocumentRepository(database.documents())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun listsDocumentsAndSearchesTitlesAndBodiesOffline() = runBlocking {
        val first = repository.createDocument("درس زیست‌شناسی")
        repository.save(first.copy(body = "سلول و ژنتیک"))
        val second = repository.createDocument("یادداشت برنامه‌نویسی")
        repository.save(second.copy(body = "Kotlin Compose"))

        assertEquals(2, repository.allDocuments().size)
        assertEquals(listOf(first.id), repository.searchDocuments("ژنتیک").map { it.id })
        assertEquals(listOf(second.id), repository.searchDocuments("برنامه‌نویسی").map { it.id })
        assertEquals(emptyList<DocumentEntity>(), repository.searchDocuments("عبارت ناموجود"))
        assertEquals(emptyList<DocumentEntity>(), repository.searchDocuments(" "))
    }
    @Test
    fun workingCopyIsRecoveredAfterDatabaseReopen() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val databaseName = "working-copy-recovery-test.db"
        context.deleteDatabase(databaseName)
        val firstDatabase = Room.databaseBuilder(context, MatnDatabase::class.java, databaseName)
            .allowMainThreadQueries()
            .build()
        var documentId: String? = null
        try {
            val firstRepository = DocumentRepository(firstDatabase.documents())
            val created = firstRepository.createDocument("بازیابی پس از راه‌اندازی")
            documentId = created.id
            firstRepository.persistWorkingCopy(created.copy(body = "حرف پس از ریستارت"))
        } finally {
            firstDatabase.close()
        }

        val reopenedDatabase = Room.databaseBuilder(context, MatnDatabase::class.java, databaseName)
            .allowMainThreadQueries()
            .build()
        try {
            val reopenedRepository = DocumentRepository(reopenedDatabase.documents())
            assertEquals("حرف پس از ریستارت", reopenedRepository.find(requireNotNull(documentId))?.body)
        } finally {
            reopenedDatabase.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun workingCopySurvivesWithoutCreatingRevisionUntilExplicitSave() = runBlocking {
        val created = repository.createDocument("سند کاری")
        repository.persistWorkingCopy(created.copy(body = "حرف نوشته‌شده"))

        assertEquals("حرف نوشته‌شده", repository.find(created.id)?.body)
        assertEquals(emptyList<DocumentRevisionEntity>(), repository.revisions(created.id))
        assertEquals(
            "true",
            repository.settings().single { it.key == "document.file_dirty.${created.id}" }.value
        )

        repository.save(repository.find(created.id)!!.copy(body = "حرف نوشته‌شده"))
        assertEquals(1, repository.revisions(created.id).size)
    }

    @Test
    fun backupRoundTripRestoresDocumentsHistoryAndSettingsWithoutLoss() = runBlocking {
        val original = repository.createDocument("سند پشتیبان")
        repository.save(original.copy(body = "متن فارسی و English"))
        repository.saveSetting("theme.theme", "dark")
        val json = BackupManager(repository).exportJson()

        val target = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            MatnDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val targetRepository = DocumentRepository(target.documents())
            val restored = BackupManager(targetRepository).restoreMerge(json)
            assertEquals(1, restored.documents)
            assertEquals(1, restored.revisions)
            assertEquals(1, restored.settings)
            assertEquals("متن فارسی و English", targetRepository.find(original.id)?.body)
            assertEquals("dark", targetRepository.settings().single().value)

            val secondRestore = BackupManager(targetRepository).restoreMerge(json)
            assertEquals(0, secondRestore.documents)
            assertEquals(0, secondRestore.revisions)
            assertEquals(0, secondRestore.settings)
        } finally {
            target.close()
        }
    }

    @Test
    fun deletingDocumentAlsoDeletesItsRevisionHistory() = runBlocking {
        val document = repository.createDocument("برای حذف")
        repository.save(document.copy(body = "نسخه اول"))
        assertEquals(1, repository.revisions(document.id).size)

        repository.deleteDocument(document.id)

        assertEquals(null, repository.find(document.id))
        assertEquals(emptyList<DocumentRevisionEntity>(), repository.revisions(document.id))
    }

}
