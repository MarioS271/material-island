package net.marios271.material_island.core

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList

/** The languages chosen for the app, empty if it follows the system. */
fun Context.appLocales(): LocaleList =
    if (Build.VERSION.SDK_INT >= 33) getSystemService(LocaleManager::class.java).applicationLocales
    else LocaleList.getEmptyLocaleList()

/**
 * A context with the resources in the language of the app. Services do not reliably receive it from
 * the system, so they ask for it themselves.
 */
fun Context.localized(): Context {
    val locales = appLocales()
    if (locales.isEmpty) return this
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocales(locales) })
}
