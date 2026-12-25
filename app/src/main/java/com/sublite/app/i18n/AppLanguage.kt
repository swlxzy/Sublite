package com.sublite.app.i18n

import androidx.compose.runtime.staticCompositionLocalOf

fun resolveStrings(code: String): LocalizedStrings = when (AppLanguage.fromCode(code)) {
    AppLanguage.TR -> trStrings
    AppLanguage.EN -> enStrings
    AppLanguage.FR -> frStrings
    AppLanguage.DE -> deStrings
}

val LocalStrings = staticCompositionLocalOf { trStrings }
