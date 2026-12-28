package com.sublite.app.i18n

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

fun resolveStrings(code: String): LocalizedStrings = when (AppLanguage.fromCode(code)) {
    AppLanguage.TR -> trStrings
    AppLanguage.EN -> enStrings
    AppLanguage.FR -> frStrings
    AppLanguage.DE -> deStrings
}

val LocalStrings = staticCompositionLocalOf { trStrings }

/**
 * Helper for applying the user-selected [AppLanguage] locale to an Android [Context].
 * Prepares the foundation for full XML resource localization (values-tr, values-en, values-fr, values-de).
 */
object LocaleHelper {
    fun toLocale(languageCode: String): Locale {
        return when (AppLanguage.fromCode(languageCode)) {
            AppLanguage.TR -> Locale.forLanguageTag("tr")
            AppLanguage.EN -> Locale.ENGLISH
            AppLanguage.FR -> Locale.FRENCH
            AppLanguage.DE -> Locale.GERMAN
        }
    }

    fun applyLocale(context: Context, languageCode: String): Context {
        val locale = toLocale(languageCode)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }
}
