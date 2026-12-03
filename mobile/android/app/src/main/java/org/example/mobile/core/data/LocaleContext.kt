package org.example.mobile.core.data

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import org.example.mobile.core.domain.LanguagePreference
import java.util.Locale

object LocaleContext {
    fun wrap(context: Context): Context {
        val stored = context.getSharedPreferences(
            AndroidSettingsRepository.PREFERENCES_NAME,
            Context.MODE_PRIVATE,
        ).getString(AndroidSettingsRepository.KEY_LANGUAGE, LanguagePreference.SYSTEM.name)
        val language = LanguagePreference.entries.firstOrNull { it.name == stored }
            ?: LanguagePreference.SYSTEM
        val locale = when (language) {
            LanguagePreference.SYSTEM -> return context
            LanguagePreference.ENGLISH -> Locale.forLanguageTag("en")
            LanguagePreference.TELUGU -> Locale.forLanguageTag("te-IN")
        }
        val configuration = Configuration(context.resources.configuration).apply {
            setLocales(LocaleList(locale))
            setLayoutDirection(locale)
        }
        return context.createConfigurationContext(configuration)
    }
}
