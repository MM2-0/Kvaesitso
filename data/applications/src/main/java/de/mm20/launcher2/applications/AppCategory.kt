package de.mm20.launcher2.applications

import android.content.pm.ApplicationInfo
import de.mm20.launcher2.search.Application

enum class AppCategory {
    SOCIAL, GAMES, ENTERTAINMENT, CREATIVITY, PRODUCTIVITY, FINANCE, SHOPPING,
    TRAVEL_MAPS, NEWS, UTILITIES, HEALTH_FITNESS, EDUCATION, DEVELOPER_TOOLS, OTHER;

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
        ): AppCategory = when (val match = fallbacks[packageName]) {
            // Android has no categories for these groups.
            HEALTH_FITNESS, EDUCATION, DEVELOPER_TOOLS -> match
            else -> fromAndroidCategory(androidCategory) ?: match ?: if (isSystemApp) systemCategory(packageName) else OTHER
        }

        private fun fromAndroidCategory(androidCategory: Int?): AppCategory? = when (androidCategory) {
            ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> AppCategory.ENTERTAINMENT
            ApplicationInfo.CATEGORY_IMAGE -> AppCategory.CREATIVITY
            ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
            ApplicationInfo.CATEGORY_NEWS -> AppCategory.NEWS
            ApplicationInfo.CATEGORY_MAPS -> AppCategory.TRAVEL_MAPS
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
            ApplicationInfo.CATEGORY_ACCESSIBILITY -> AppCategory.UTILITIES
            else -> null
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
            "com.application.zomato" to SHOPPING,
            "com.aum.nammametro" to TRAVEL_MAPS,
            "com.axis.mobile" to FINANCE,
            "com.bbc.news" to NEWS,
            "com.booking" to TRAVEL_MAPS,
            "com.bt.bms" to ENTERTAINMENT,
            "com.canva.editor" to CREATIVITY,
            "com.cnn.mobile.android.phone" to NEWS,
            "com.coinbase.android" to FINANCE,
            "com.coloros.video" to ENTERTAINMENT,
            "com.csam.icici.bank.imobile" to FINANCE,
            "com.discord" to SOCIAL,
            "com.disha.quickride" to TRAVEL_MAPS,
            "com.disney.disneyplus" to ENTERTAINMENT,
            "com.dropbox.android" to PRODUCTIVITY,
            "com.duckduckgo.mobile.android" to UTILITIES,
            "com.duolingo" to EDUCATION,
            "com.ebay.mobile" to SHOPPING,
            "com.facebook.katana" to SOCIAL,
            "com.facebook.orca" to SOCIAL,
            "com.fitbit.FitbitMobile" to HEALTH_FITNESS,
            "com.flipkart.android" to SHOPPING,
            "com.foxdebug.acodefree" to DEVELOPER_TOOLS,
            "com.github.android" to DEVELOPER_TOOLS,
            "com.google.android.GoogleCamera" to CREATIVITY,
            "com.google.android.apps.authenticator2" to UTILITIES,
            "com.google.android.apps.books" to ENTERTAINMENT,
            "com.google.android.apps.classroom" to EDUCATION,
            "com.google.android.apps.docs" to PRODUCTIVITY,
            "com.google.android.apps.docs.editors.docs" to PRODUCTIVITY,
            "com.google.android.apps.docs.editors.sheets" to PRODUCTIVITY,
            "com.google.android.apps.docs.editors.slides" to PRODUCTIVITY,
            "com.google.android.apps.drive" to PRODUCTIVITY,
            "com.google.android.apps.fitness" to HEALTH_FITNESS,
            "com.google.android.apps.maps" to TRAVEL_MAPS,
            "com.google.android.apps.messaging" to SOCIAL,
            "com.google.android.apps.nbu.files" to UTILITIES,
            "com.google.android.apps.nbu.paisa.user" to FINANCE,
            "com.google.android.apps.news" to NEWS,
            "com.google.android.apps.photos" to CREATIVITY,
            "com.google.android.apps.photosgo" to CREATIVITY,
            "com.google.android.apps.pixel.health" to HEALTH_FITNESS,
            "com.google.android.apps.podcasts" to ENTERTAINMENT,
            "com.google.android.apps.recorder" to UTILITIES,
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
            "com.healthifyme.basic" to HEALTH_FITNESS,
            "com.hevy" to HEALTH_FITNESS,
            "com.instagram.android" to SOCIAL,
            "com.jio.myjio" to UTILITIES,
            "com.leetcode.android" to DEVELOPER_TOOLS,
            "com.linkedin.android" to SOCIAL,
            "com.mi.android.globalFileexplorer" to UTILITIES,
            "com.microsoft.office.outlook" to PRODUCTIVITY,
            "com.microsoft.teams" to PRODUCTIVITY,
            "com.miui.android.fashiongallery" to CREATIVITY,
            "com.miui.calculator" to UTILITIES,
            "com.mojang.minecraftpe" to GAMES,
            "com.motorola.camera3" to CREATIVITY,
            "com.myntra.android" to SHOPPING,
            "com.netflix.mediaclient" to ENTERTAINMENT,
            "com.notion.id" to PRODUCTIVITY,
            "com.olacabs.customer" to TRAVEL_MAPS,
            "com.oneplus.deskclock" to UTILITIES,
            "com.oneplus.mall" to SHOPPING,
            "com.oneplus.note" to PRODUCTIVITY,
            "com.paypal.android.p2pmobile" to FINANCE,
            "com.phonepe.app" to FINANCE,
            "com.pinterest" to SOCIAL,
            "com.quizlet.quizletandroid" to EDUCATION,
            "com.rapido.passenger" to TRAVEL_MAPS,
            "com.reddit.frontpage" to SOCIAL,
            "com.rhmsoft.code" to DEVELOPER_TOOLS,
            "com.roblox.client" to GAMES,
            "com.samsung.android.accessibility.talkback" to UTILITIES,
            "com.samsung.android.app.notes" to PRODUCTIVITY,
            "com.samsung.android.app.watchmanager" to UTILITIES,
            "com.samsung.android.calendar" to PRODUCTIVITY,
            "com.samsung.android.oneconnect" to UTILITIES,
            "com.sec.android.app.clockpackage" to UTILITIES,
            "com.sec.android.app.myfiles" to UTILITIES,
            "com.sec.android.app.popupcalculator" to UTILITIES,
            "com.sec.android.app.sbrowser" to UTILITIES,
            "com.sec.android.app.shealth" to HEALTH_FITNESS,
            "com.skyscanner.android.main" to TRAVEL_MAPS,
            "com.slack" to PRODUCTIVITY,
            "com.snapchat.android" to SOCIAL,
            "com.sololearn" to EDUCATION,
            "com.spotify.music" to ENTERTAINMENT,
            "com.strava" to HEALTH_FITNESS,
            "com.supercell.clashofclans" to GAMES,
            "com.termux" to DEVELOPER_TOOLS,
            "com.todoist" to PRODUCTIVITY,
            "com.twitter.android" to SOCIAL,
            "com.ubercab" to TRAVEL_MAPS,
            "com.udemy.android" to EDUCATION,
            "com.valvesoftware.android.steam.community" to GAMES,
            "com.waze" to TRAVEL_MAPS,
            "com.whatsapp" to SOCIAL,
            "com.whatsapp.w4b" to SOCIAL,
            "com.xiaomi.hm.health" to HEALTH_FITNESS,
            "cris.org.in.prs.ima" to TRAVEL_MAPS,
            "in.amazon.mShop.android.shopping" to SHOPPING,
            "in.org.npci.upiapp" to FINANCE,
            "in.swiggy.android" to SHOPPING,
            "net.one97.paytm" to FINANCE,
            "net.oneplus.forums" to SOCIAL,
            "org.fdroid.fdroid" to UTILITIES,
            "org.khanacademy.android" to EDUCATION,
            "org.telegram.messenger" to SOCIAL,
            "org.thoughtcrime.securesms" to SOCIAL,
            "pes.pesu" to EDUCATION,
        )
    }
}
