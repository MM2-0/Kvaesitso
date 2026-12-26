package de.mm20.launcher2.icons.providers

import android.content.Context
import android.util.LruCache
import de.mm20.launcher2.icons.LauncherIcon
import de.mm20.launcher2.icons.StaticLauncherIcon
import de.mm20.launcher2.icons.TelosBuiltInIconPack
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.search.SavableSearchable
import de.mm20.launcher2.search.TelosIconThemeEngine

/**
 * Automatic on-the-fly Rondo/Numix 2026 [IconProvider] for installed Android apps.
 *
 * - Runs on [de.mm20.launcher2.coroutines.TelosDispatchers.Icon] via [de.mm20.launcher2.icons.IconService].
 * - Automatically styles newly installed or updated apps on first render without manual icon-pack updates.
 * - Caches synthesized icons in a fast in-memory [LruCache] keyed by package + theme state.
 */
class TelosAutoIconProvider(
    private val context: Context,
) : IconProvider {

    private val synthesizedCache = LruCache<String, StaticLauncherIcon>(512)

    override suspend fun getIcon(searchable: SavableSearchable, size: Int): LauncherIcon? {
        if (searchable !is Application) return null
        if (!TelosIconThemeEngine.isUniversalAutoThemeEnabled(context)) return null

        val pkg = searchable.componentName.packageName
        val style = TelosIconThemeEngine.getStyle(context)
        val isDark = TelosIconThemeEngine.isSystemDarkMode(context)
        val cacheKey = "$pkg|${style.key}|$isDark"

        synthesizedCache.get(cacheKey)?.let { return it }

        val sourceDrawable = runCatching {
            context.packageManager.getActivityIcon(searchable.componentName)
        }.getOrNull() ?: runCatching {
            context.packageManager.getApplicationIcon(pkg)
        }.getOrNull() ?: return null

        val synthesized = TelosBuiltInIconPack.synthesizeAppIcon(
            context = context,
            packageName = pkg,
            sourceIcon = sourceDrawable,
        ) ?: return null

        synthesizedCache.put(cacheKey, synthesized)
        return synthesized
    }

    fun invalidatePackage(packageName: String) {
        val snapshot = synthesizedCache.snapshot().keys
        for (key in snapshot) {
            if (key.startsWith("$packageName|")) {
                synthesizedCache.remove(key)
            }
        }
    }

    fun clearCache() {
        synthesizedCache.evictAll()
    }
}
