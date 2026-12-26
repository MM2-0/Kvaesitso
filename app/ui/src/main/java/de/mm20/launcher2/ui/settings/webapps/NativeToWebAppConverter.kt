package de.mm20.launcher2.ui.settings.webapps

import android.content.Context

data class NativeToWebAppMapping(
    val packageName: String,
    val name: String,
    val url: String,
    val category: String,
)

/**
 * Detects installed native Android apps that have full-featured WebApp equivalents
 * (AI, Social, Messaging, Banking/Greek Finance, Shopping/Food, Media, Productivity)
 * so users can convert them into lightweight Telos WebApps with one tap.
 */
object NativeToWebAppConverter {

    val CATALOG: List<NativeToWebAppMapping> = listOf(
        // AI
        NativeToWebAppMapping("com.google.android.apps.antigravity", "Antigravity", "https://antigravity.google/", "AI"),
        NativeToWebAppMapping("com.google.android.apps.bard", "Gemini", "https://gemini.google.com/", "AI"),
        NativeToWebAppMapping("com.openai.chatgpt", "ChatGPT", "https://chatgpt.com/", "AI"),
        NativeToWebAppMapping("com.anthropic.claude", "Claude", "https://claude.ai/", "AI"),
        NativeToWebAppMapping("ai.perplexity.app.android", "Perplexity", "https://www.perplexity.ai/", "AI"),
        NativeToWebAppMapping("com.microsoft.copilot", "Copilot", "https://copilot.microsoft.com/", "AI"),
        NativeToWebAppMapping("ai.x.grok", "Grok", "https://grok.com/", "AI"),
        NativeToWebAppMapping("com.deepseek.chat", "DeepSeek", "https://chat.deepseek.com/", "AI"),

        // Social & Messaging
        NativeToWebAppMapping("com.facebook.katana", "Facebook", "https://www.facebook.com/", "Social"),
        NativeToWebAppMapping("com.instagram.android", "Instagram", "https://www.instagram.com/", "Social"),
        NativeToWebAppMapping("com.twitter.android", "X", "https://x.com/", "Social"),
        NativeToWebAppMapping("com.reddit.frontpage", "Reddit", "https://www.reddit.com/", "Social"),
        NativeToWebAppMapping("com.zhiliaoapp.musically", "TikTok", "https://www.tiktok.com/", "Social"),
        NativeToWebAppMapping("com.linkedin.android", "LinkedIn", "https://www.linkedin.com/", "Social"),
        NativeToWebAppMapping("com.pinterest", "Pinterest", "https://www.pinterest.com/", "Social"),
        NativeToWebAppMapping("com.instagram.barcelona", "Threads", "https://www.threads.net/", "Social"),
        NativeToWebAppMapping("com.whatsapp", "WhatsApp Web", "https://web.whatsapp.com/", "Messaging"),
        NativeToWebAppMapping("org.telegram.messenger", "Telegram Web", "https://web.telegram.org/", "Messaging"),
        NativeToWebAppMapping("com.facebook.orca", "Messenger", "https://www.messenger.com/", "Messaging"),
        NativeToWebAppMapping("com.discord", "Discord", "https://discord.com/app", "Messaging"),
        NativeToWebAppMapping("com.Slack", "Slack", "https://app.slack.com/client", "Messaging"),

        // Banking & Finance (Global + Greek)
        NativeToWebAppMapping("com.revolut.revolut", "Revolut", "https://app.revolut.com/", "Banking"),
        NativeToWebAppMapping("com.paypal.android.p2pmobile", "PayPal", "https://www.paypal.com/", "Banking"),
        NativeToWebAppMapping("gr.eurobank.mobile", "Eurobank", "https://ebanking.eurobank.gr/", "Banking"),
        NativeToWebAppMapping("gr.alpha.mobile", "Alpha Bank", "https://myalpha.alpha.gr/", "Banking"),
        NativeToWebAppMapping("gr.winbank.mobile", "Piraeus Winbank", "https://www.winbank.gr/", "Banking"),
        NativeToWebAppMapping("gr.nbg.mobilebanking", "NBG i-bank", "https://ibank.nbg.gr/", "Banking"),
        NativeToWebAppMapping("gr.gov.wallet", "Gov.gr", "https://www.gov.gr/", "Banking"),

        // Shopping & Food (Global + Greek)
        NativeToWebAppMapping("com.amazon.mShop.android.shopping", "Amazon", "https://www.amazon.com/", "Shopping"),
        NativeToWebAppMapping("gr.skroutz.app", "Skroutz", "https://www.skroutz.gr/", "Shopping"),
        NativeToWebAppMapping("com.e_food.android", "efood", "https://www.e-food.gr/", "Food"),
        NativeToWebAppMapping("com.wolt.android", "Wolt", "https://wolt.com/", "Food"),
        NativeToWebAppMapping("com.einnovation.temu", "Temu", "https://www.temu.com/", "Shopping"),

        // Media & Productivity
        NativeToWebAppMapping("com.google.android.youtube", "YouTube", "https://www.youtube.com/", "Media"),
        NativeToWebAppMapping("com.google.android.apps.youtube.music", "YouTube Music", "https://music.youtube.com/", "Media"),
        NativeToWebAppMapping("com.spotify.music", "Spotify", "https://open.spotify.com/", "Media"),
        NativeToWebAppMapping("com.netflix.mediaclient", "Netflix", "https://www.netflix.com/", "Media"),
        NativeToWebAppMapping("tv.twitch.android.app", "Twitch", "https://www.twitch.tv/", "Media"),
        NativeToWebAppMapping("com.google.android.gm", "Gmail", "https://mail.google.com/", "Work"),
        NativeToWebAppMapping("com.google.android.apps.docs", "Google Drive", "https://drive.google.com/", "Work"),
        NativeToWebAppMapping("com.google.android.calendar", "Google Calendar", "https://calendar.google.com/", "Work"),
        NativeToWebAppMapping("notion.id", "Notion", "https://www.notion.so/", "Work"),
        NativeToWebAppMapping("com.github.android", "GitHub", "https://github.com/", "Work"),
        NativeToWebAppMapping("ch.protonmail.android", "Proton Mail", "https://mail.proton.me/", "Work"),
        NativeToWebAppMapping("com.microsoft.office.outlook", "Outlook", "https://outlook.live.com/mail/", "Work"),
    )

    fun matchInstalledPackages(
        installedPackages: Set<String>,
        existingWebAppUrls: Set<String>,
    ): List<NativeToWebAppMapping> {
        val existingComparable = existingWebAppUrls.mapTo(HashSet()) { WebAppPresets.comparableUrl(it) }
        return CATALOG.filter { mapping ->
            mapping.packageName in installedPackages &&
                WebAppPresets.comparableUrl(mapping.url) !in existingComparable
        }
    }

    fun findConvertibleInstalledApps(
        context: Context,
        existingWebAppUrls: Set<String>,
    ): List<NativeToWebAppMapping> {
        val pm = context.packageManager
        val installed = runCatching {
            pm.getInstalledPackages(0).mapTo(HashSet()) { it.packageName }
        }.getOrDefault(emptySet())
        return matchInstalledPackages(installed, existingWebAppUrls)
    }
}
