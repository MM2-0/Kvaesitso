package de.mm20.launcher2.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import de.mm20.launcher2.preferences.LauncherDataStore
import de.mm20.launcher2.themes.ThemeRepository
import de.mm20.launcher2.themes.colors.Colors
import de.mm20.launcher2.themes.shapes.Shapes
import de.mm20.launcher2.themes.transparencies.Transparencies
import de.mm20.launcher2.themes.typography.Typography
import de.mm20.launcher2.ui.locals.LocalDarkTheme
import de.mm20.launcher2.ui.theme.colorscheme.darkColorSchemeOf
import de.mm20.launcher2.ui.theme.colorscheme.lightColorSchemeOf
import de.mm20.launcher2.ui.theme.shapes.shapesOf
import de.mm20.launcher2.ui.theme.transparency.LocalTransparencyScheme
import de.mm20.launcher2.ui.theme.transparency.transparencySchemeOf
import de.mm20.launcher2.ui.theme.typography.typographyOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject
import de.mm20.launcher2.preferences.ColorScheme as ColorSchemePref

private data class ResolvedThemeBundle(
    val colors: Colors,
    val shapes: Shapes,
    val typography: Typography,
    val transparencies: Transparencies,
    val colorSchemePref: ColorSchemePref,
)

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun LauncherTheme(
    content: @Composable () -> Unit
) {
    val dataStore: LauncherDataStore = koinInject()
    val themeRepository: ThemeRepository = koinInject()

    // Synchronous Frame-1 fast-path for built-in themes (eliminates blank frames & 4 async DB waits on cold start!)
    val initialTheme = remember(dataStore, themeRepository) {
        val snap = dataStore.currentValue
        val c = themeRepository.colors.getBuiltInOrNull(snap?.uiColorsId)
        val s = themeRepository.shapes.getBuiltInOrNull(snap?.uiShapesId)
        val t = themeRepository.typographies.getBuiltInOrNull(snap?.uiTypographyId)
        val tr = themeRepository.transparencies.getBuiltInOrNull(snap?.uiTransparenciesId)
        if (c != null && s != null && t != null && tr != null) {
            ResolvedThemeBundle(
                colors = c,
                shapes = s,
                typography = t,
                transparencies = tr,
                colorSchemePref = snap?.uiColorScheme ?: ColorSchemePref.System,
            )
        } else {
            null
        }
    }

    val resolvedTheme by remember(dataStore, themeRepository) {
        dataStore.data
            .map {
                ThemeIds(
                    colorsId = it.uiColorsId,
                    shapesId = it.uiShapesId,
                    typographyId = it.uiTypographyId,
                    transparenciesId = it.uiTransparenciesId,
                    colorSchemePref = it.uiColorScheme,
                )
            }
            .distinctUntilChanged()
            .flatMapLatest { ids ->
                combine(
                    themeRepository.colors.getOrDefault(ids.colorsId),
                    themeRepository.shapes.getOrDefault(ids.shapesId),
                    themeRepository.typographies.getOrDefault(ids.typographyId),
                    themeRepository.transparencies.getOrDefault(ids.transparenciesId),
                ) { c, s, t, tr ->
                    ResolvedThemeBundle(c, s, t, tr, ids.colorSchemePref)
                }
            }
    }.collectAsState(initialTheme)

    val theme = resolvedTheme ?: return

    val darkTheme =
        theme.colorSchemePref == ColorSchemePref.Dark ||
                theme.colorSchemePref == ColorSchemePref.System && isSystemInDarkTheme()

    val colorScheme = if (darkTheme) {
        darkColorSchemeOf(theme.colors)
    } else {
        lightColorSchemeOf(theme.colors)
    }

    val shapes = shapesOf(theme.shapes)
    val typography = typographyOf(theme.typography)
    val transparencyScheme = transparencySchemeOf(theme.transparencies)

    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalTransparencyScheme provides transparencyScheme,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}

private data class ThemeIds(
    val colorsId: java.util.UUID?,
    val shapesId: java.util.UUID?,
    val typographyId: java.util.UUID?,
    val transparenciesId: java.util.UUID?,
    val colorSchemePref: ColorSchemePref,
)
