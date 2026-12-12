package de.mm20.launcher2.search

import org.koin.core.qualifier.named
import org.koin.dsl.module

val searchModule = module {
    single<SearchService> {
        SearchServiceImpl(
            appRepositoryLazy = lazy { get(named<Application>()) },
            appShortcutRepositoryLazy = lazy { get(named<AppShortcut>()) },
            calendarRepositoryLazy = lazy { get(named<CalendarEvent>()) },
            contactRepositoryLazy = lazy { get(named<Contact>()) },
            fileRepositoryLazy = lazy { get(named<File>()) },
            articleRepositoryLazy = lazy { get(named<Article>()) },
            locationRepositoryLazy = lazy { get(named<Location>()) },
            unitConverterRepositoryLazy = lazy { get() },
            calculatorRepositoryLazy = lazy { get() },
            websiteRepositoryLazy = lazy { get(named<Website>()) },
            searchActionServiceLazy = lazy { get() },
            customAttributesRepositoryLazy = lazy { get() },
            profileManagerLazy = lazy { get() },
        )
    }
}
