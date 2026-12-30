package com.matnnegar.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "document_revisions",
    indices = [Index(value = ["documentId", "timestamp"])]
)
data class DocumentRevisionEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val title: String,
    val body: String,
    val timestamp: Long
)
