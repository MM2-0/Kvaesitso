package de.mm20.launcher2.themes

import de.mm20.launcher2.backup.Backupable
import org.koin.core.qualifier.named
import org.koin.dsl.module

val themesModule = module {
    single { ThemeRepository(get(), lazy { get() }) }
    factory<Backupable>(named<ThemeRepository>()) { get<ThemeRepository>() }
}
