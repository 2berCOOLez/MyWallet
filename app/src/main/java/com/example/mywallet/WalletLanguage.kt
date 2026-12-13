package com.example.mywallet

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

internal fun Context.withWalletLanguage(): Context {
    val configuration = Configuration(resources.configuration)
    val preferredLocales = configuration.locales
    val locale = (0 until preferredLocales.size())
        .map { preferredLocales[it] }
        .firstOrNull { it.language == "ru" || it.language == "en" }
        ?: Locale.ENGLISH
    configuration.setLocale(locale)
    return createConfigurationContext(configuration)
}
