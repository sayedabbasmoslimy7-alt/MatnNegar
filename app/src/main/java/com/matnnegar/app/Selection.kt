package com.matnnegar.app

data class SelectionHighlight(
    val docId: String,
    val start: Int,
    val end: Int,
    val nonce: Long = System.nanoTime()
)