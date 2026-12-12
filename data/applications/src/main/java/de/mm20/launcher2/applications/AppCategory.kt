package de.mm20.launcher2.applications

import android.content.pm.ApplicationInfo
import de.mm20.launcher2.search.Application

enum class AppCategory {
    SOCIAL, GAMES, ENTERTAINMENT, CREATIVITY, PRODUCTIVITY, FINANCE, SHOPPING,
    TRAVEL_MAPS, NEWS, UTILITIES, OTHER;

    companion object {
        fun classify(app: Application): AppCategory = classify(
            app.componentName.packageName,
            app.androidCategory,
            (app as? LauncherApp)?.isSystemApp == true,
        )

        internal fun classify(
            packageName: String,
            androidCategory: Int?,
            isSystemApp: Boolean = false,
        ): AppCategory = when (androidCategory) {
            ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> AppCategory.ENTERTAINMENT
            ApplicationInfo.CATEGORY_IMAGE -> AppCategory.CREATIVITY
            ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
            ApplicationInfo.CATEGORY_NEWS -> AppCategory.NEWS
            ApplicationInfo.CATEGORY_MAPS -> AppCategory.TRAVEL_MAPS
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
            ApplicationInfo.CATEGORY_ACCESSIBILITY -> AppCategory.UTILITIES
            else -> fallbacks[packageName] ?: if (isSystemApp) systemCategory(packageName) else OTHER
        }

        // OEMs use different prefixes for the same built-in tools. Match only the final segment.
        private fun systemCategory(packageName: String): AppCategory {
            return when (packageName.substringAfterLast('.').lowercase()) {
                "calculator", "calculator2", "clock", "deskclock", "alarmclock", "compass",
                "documentsui", "filemanager", "myfiles", "files", "phonemanager", "safecenter",
                "settings", "irremote", "soundrecorder", "recorder" -> UTILITIES
                "camera", "camera2", "gallery", "gallery3d", "photos" -> CREATIVITY
                "notes", "note", "notepad", "calendar" -> PRODUCTIVITY
                else -> OTHER
            }
        }

        // Many apps leave their Android category undefined. Keep the fallback
        // list local so browsing never needs a network connection.
        private val fallbacks = mapOf(
            "com.adobe.lrmobile" to CREATIVITY,
            "com.adobe.reader" to PRODUCTIVITY,
            "com.alibaba.aliexpresshd" to SHOPPING,
            "com.amazon.avod.thirdpartyclient" to ENTERTAINMENT,
            "com.amazon.mShop.android.shopping" to SHOPPING,
            "com.android.calendar" to PRODUCTIVITY,
            "com.android.camera2" to CREATIVITY,
            "com.android.chrome" to UTILITIES,
            "com.android.contacts" to UTILITIES,
            "com.android.deskclock" to UTILITIES,
            "com.android.dialer" to UTILITIES,
            "com.android.documentsui" to UTILITIES,
            "com.android.gallery3d" to CREATIVITY,
            "com.android.messaging" to SOCIAL,
            "com.android.settings" to UTILITIES,
            "com.android.vending" to SHOPPING,
            "com.aum.nammametro" to TRAVEL_MAPS,
            "com.bbc.news" to NEWS,
            "com.booking" to TRAVEL_MAPS,
            "com.bt.bms" to ENTERTAINMENT,
            "com.canva.editor" to CREATIVITY,
            "com.cnn.mobile.android.phone" to NEWS,
            "com.coinbase.android" to FINANCE,
            "com.discord" to SOCIAL,
            "com.disha.quickride" to TRAVEL_MAPS,
            "com.disney.disneyplus" to ENTERTAINMENT,
            "com.dropbox.android" to PRODUCTIVITY,
            "com.duckduckgo.mobile.android" to UTILITIES,
            "com.duolingo" to PRODUCTIVITY,
            "com.ebay.mobile" to SHOPPING,
            "com.facebook.katana" to SOCIAL,
            "com.facebook.orca" to SOCIAL,
            "com.google.android.GoogleCamera" to CREATIVITY,
            "com.google.android.apps.books" to ENTERTAINMENT,
            "com.google.android.apps.docs" to PRODUCTIVITY,
            "com.google.android.apps.docs.editors.docs" to PRODUCTIVITY,
            "com.google.android.apps.docs.editors.sheets" to PRODUCTIVITY,
            "com.google.android.apps.docs.editors.slides" to PRODUCTIVITY,
            "com.google.android.apps.drive" to PRODUCTIVITY,
            "com.google.android.apps.maps" to TRAVEL_MAPS,
            "com.google.android.apps.messaging" to SOCIAL,
            "com.google.android.apps.nbu.paisa.user" to FINANCE,
            "com.google.android.apps.news" to NEWS,
            "com.google.android.apps.photos" to CREATIVITY,
            "com.google.android.apps.photosgo" to CREATIVITY,
            "com.google.android.apps.podcasts" to ENTERTAINMENT,
            "com.google.android.apps.sheets" to PRODUCTIVITY,
            "com.google.android.apps.slides" to PRODUCTIVITY,
            "com.google.android.apps.tachyon" to SOCIAL,
            "com.google.android.apps.translate" to UTILITIES,
            "com.google.android.apps.walletnfcrel" to FINANCE,
            "com.google.android.apps.youtube.music" to ENTERTAINMENT,
            "com.google.android.calculator" to UTILITIES,
            "com.google.android.calendar" to PRODUCTIVITY,
            "com.google.android.contacts" to UTILITIES,
            "com.google.android.deskclock" to UTILITIES,
            "com.google.android.dialer" to UTILITIES,
            "com.google.android.documentsui" to UTILITIES,
            "com.google.android.gm" to PRODUCTIVITY,
            "com.google.android.googlequicksearchbox" to UTILITIES,
            "com.google.android.keep" to PRODUCTIVITY,
            "com.google.android.marvin.talkback" to UTILITIES,
            "com.google.android.play.games" to GAMES,
            "com.google.android.wallet" to FINANCE,
            "com.google.android.youtube" to ENTERTAINMENT,
            "com.google.android.youtube.music" to ENTERTAINMENT,
            "com.instagram.android" to SOCIAL,
            "com.linkedin.android" to SOCIAL,
            "com.microsoft.office.outlook" to PRODUCTIVITY,
            "com.microsoft.teams" to PRODUCTIVITY,
            "com.mojang.minecraftpe" to GAMES,
            "com.netflix.mediaclient" to ENTERTAINMENT,
            "com.notion.id" to PRODUCTIVITY,
            "com.paypal.android.p2pmobile" to FINANCE,
            "com.pinterest" to SOCIAL,
            "com.reddit.frontpage" to SOCIAL,
            "com.roblox.client" to GAMES,
            "com.samsung.android.accessibility.talkback" to UTILITIES,
            "com.skyscanner.android.main" to TRAVEL_MAPS,
            "com.slack" to PRODUCTIVITY,
            "com.snapchat.android" to SOCIAL,
            "com.spotify.music" to ENTERTAINMENT,
            "com.supercell.clashofclans" to GAMES,
            "com.todoist" to PRODUCTIVITY,
            "com.twitter.android" to SOCIAL,
            "com.ubercab" to TRAVEL_MAPS,
            "com.valvesoftware.android.steam.community" to GAMES,
            "com.waze" to TRAVEL_MAPS,
            "com.whatsapp" to SOCIAL,
            "com.whatsapp.w4b" to SOCIAL,
            "in.amazon.mShop.android.shopping" to SHOPPING,
            "org.fdroid.fdroid" to UTILITIES,
            "org.telegram.messenger" to SOCIAL,
            "org.thoughtcrime.securesms" to SOCIAL,
        )
    }
}
