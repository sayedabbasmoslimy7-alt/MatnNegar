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
}
