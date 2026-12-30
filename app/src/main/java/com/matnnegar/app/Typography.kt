package com.matnnegar.app

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

object AppTypography {
    private val vazirmatn = FontFamily(
        Font(R.font.vazirmatn_light, FontWeight.Light),
        Font(R.font.vazirmatn_regular, FontWeight.Normal),
        Font(R.font.vazirmatn_bold, FontWeight.Bold)
    )
    private val sahel = FontFamily(
        Font(R.font.sahel_light, FontWeight.Light),
        Font(R.font.sahel_regular, FontWeight.Normal),
        Font(R.font.sahel_bold, FontWeight.Bold)
    )
    private val notoNaskh = FontFamily(Font(R.font.noto_naskh_arabic, FontWeight.Normal))

    fun family(key: String): FontFamily = when (key) {
        "sahel" -> sahel
        "noto_naskh" -> notoNaskh
        "system" -> FontFamily.SansSerif
        else -> vazirmatn
    }

    fun weight(key: String): FontWeight = when (key) {
        "light" -> FontWeight.Light
        "bold" -> FontWeight.Bold
        else -> FontWeight.Normal
    }

    fun label(key: String): String = when (key) {
        "sahel" -> "Sahel — ساحل"
        "noto_naskh" -> "Noto Naskh Arabic"
        "system" -> "System Sans Serif"
        else -> "Vazirmatn — وزیرمتن"
    }
}
