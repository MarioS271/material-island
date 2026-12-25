package net.marios271.material_island.ui.screens

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.marios271.material_island.R
import net.marios271.material_island.ui.GroupRow
import net.marios271.material_island.ui.Page
import net.marios271.material_island.ui.groupShape

/** The languages of the app. Their names are written in the language itself. */
enum class Language(val tag: String, val flag: String, val nativeName: String?) {
    System("", "🌐", null),
    English("en", "🇬🇧", "English"),
    German("de", "🇩🇪", "Deutsch"),
}

@RequiresApi(33)
fun Context.appLanguage(): Language {
    val tag = getSystemService(LocaleManager::class.java).applicationLocales.get(0)?.language.orEmpty()
    return Language.entries.find { it.tag == tag } ?: Language.System
}

@RequiresApi(33)
private fun Context.setAppLanguage(language: Language) {
    val manager = getSystemService(LocaleManager::class.java)
    // The region of the phone stays, so that times and dates keep the usual format.
    val region = manager.systemLocales.get(0).country
    val tag = if (language == Language.System || region.isEmpty()) language.tag else "${language.tag}-$region"
    manager.applicationLocales = LocaleList.forLanguageTags(tag)
}

@Composable
fun Language.label(): String = nativeName ?: stringResource(R.string.language_system)

@RequiresApi(33)
@Composable
fun LanguageScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    // Changing the language recreates the activity, so this is read again.
    val current = context.appLanguage()
    Page(stringResource(R.string.language_title), onBack) {
        itemsIndexed(Language.entries) { index, language ->
            GroupRow(
                title = language.label(),
                shape = groupShape(index, Language.entries.size),
                leading = {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(15.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        Alignment.Center,
                    ) { Text(language.flag, style = MaterialTheme.typography.titleLarge) }
                },
                onClick = { context.setAppLanguage(language) },
            ) {
                if (language == current) {
                    Icon(painterResource(R.drawable.ic_check), stringResource(R.string.language_selected), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
