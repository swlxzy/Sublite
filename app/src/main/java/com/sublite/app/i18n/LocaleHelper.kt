package com.sublite.app.i18n

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Helper for wrapping a Context with an explicit Locale so native Android
 * locale-specific strings.xml resources match the user's in-app language choice.
 */
object LocaleHelper {
    fun wrap(context: Context, languageCode: String): Context {
        val code = AppLanguage.fromCode(languageCode).code
        val locale = Locale.forLanguageTag(code)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}
