package dev.izumi.appopsnext.settings

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList

/** Uses the host's Android per-app locale on API 33+, safely falling back on older Android versions. */
class ApplicationLanguageManager(context: Context) {
    private val appContext = context.applicationContext

    fun currentLanguage(): AppLanguage {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = appContext.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                return AppLanguage.fromLanguageTags(localeManager.applicationLocales.toLanguageTags())
            }
        }
        return AppLanguage.fromLanguageTags(appContext.resources.configuration.locales.toLanguageTags())
    }

    fun setLanguage(language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.getSystemService(LocaleManager::class.java)?.applicationLocales =
                LocaleList.forLanguageTags(language.languageTags)
        }
    }
}
