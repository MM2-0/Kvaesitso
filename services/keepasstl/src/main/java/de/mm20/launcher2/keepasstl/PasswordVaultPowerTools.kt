package de.mm20.launcher2.keepasstl

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import java.security.SecureRandom
import kotlin.math.log2

enum class PasswordStrength { WEAK, FAIR, STRONG, EXCELLENT }

enum class VaultCategory { ALL, LOGIN, TWO_FA, BANKING, WIFI, SOCIAL, OTHER }

data class VaultAuditEntry(
    val id: String,
    val title: String,
    val url: String = "",
    val password: String,
    val hasTotp: Boolean = false,
    val expiresAtMs: Long? = null,
)

data class VaultAuditReport(
    val totalCount: Int,
    val healthScore: Int,
    val weakIds: List<String>,
    val reusedGroups: List<List<String>>,
    val missing2faHighValueIds: List<String>,
    val expiredIds: List<String>,
)

data class ParsedTotpUri(
    val secret: String,
    val issuer: String,
    val account: String,
    val digits: Int = 6,
    val periodSec: Int = 30,
)

/**
 * 100% offline Power Suite for Telos Password Manager (KeePass / Kotpass):
 * - Vault Health Auditor (weak, reused, expired, missing 2FA on high-value accounts)
 * - Smart Password & Diceware Passphrase Generator with live entropy estimation
 * - Android 13+ Sensitive Clipboard copy with automatic 30s clear
 * - 2FA (TOTP) URI parser & countdown helper
 * - Quick Category classifier
 */
object PasswordVaultPowerTools {
    private val secureRandom = SecureRandom()

    private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    private const val LOWER_NO_AMB = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val UPPER_NO_AMB = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "0123456789"
    private const val DIGITS_NO_AMB = "23456789"
    private const val SYMBOLS = "!@#$%^&*()-_=+[]{};:,.?"

    private val PASSPHRASE_WORDS = listOf(
        "amber", "atlas", "cedar", "cobalt", "comet", "coral", "delta", "ember",
        "falcon", "fjord", "forest", "glacier", "harbor", "horizon", "ivory", "jasper",
        "lagoon", "lantern", "lotus", "marble", "meadow", "nebula", "olive", "onyx",
        "orbit", "pebble", "phoenix", "prism", "quartz", "river", "saffron", "saturn",
        "sierra", "silver", "solaris", "summit", "timber", "topaz", "valley", "velvet",
        "vertex", "voyage", "willow", "zephyr",
    )

    private val HIGH_VALUE_KEYWORDS = listOf(
        "bank", "revolut", "paypal", "eurobank", "alpha", "winbank", "nbg", "gov.gr",
        "google", "gmail", "apple", "icloud", "proton", "microsoft", "github", "binance",
    )

    fun estimateEntropyBits(password: String): Double {
        if (password.isEmpty()) return 0.0
        var pool = 0
        if (password.any { it in 'a'..'z' }) pool += 26
        if (password.any { it in 'A'..'Z' }) pool += 26
        if (password.any { it in '0'..'9' }) pool += 10
        if (password.any { !it.isLetterOrDigit() }) pool += 32
        if (pool == 0) pool = 26
        return password.length * log2(pool.toDouble())
    }

    fun strengthOf(password: String): PasswordStrength {
        val bits = estimateEntropyBits(password)
        return when {
            bits < 45.0 || password.length < 8 -> PasswordStrength.WEAK
            bits < 65.0 -> PasswordStrength.FAIR
            bits < 90.0 -> PasswordStrength.STRONG
            else -> PasswordStrength.EXCELLENT
        }
    }

    fun generatePassword(
        length: Int = 20,
        includeUpper: Boolean = true,
        includeLower: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true,
        excludeAmbiguous: Boolean = true,
    ): String {
        val safeLen = length.coerceIn(8, 64)
        val pools = mutableListOf<String>()
        if (includeLower) pools += if (excludeAmbiguous) LOWER_NO_AMB else LOWER
        if (includeUpper) pools += if (excludeAmbiguous) UPPER_NO_AMB else UPPER
        if (includeDigits) pools += if (excludeAmbiguous) DIGITS_NO_AMB else DIGITS
        if (includeSymbols) pools += SYMBOLS
        if (pools.isEmpty()) pools += LOWER_NO_AMB

        val combined = pools.joinToString("")
        val chars = CharArray(safeLen)
        // Guarantee at least one character from each selected pool
        for (i in pools.indices) {
            if (i < safeLen) {
                val p = pools[i]
                chars[i] = p[secureRandom.nextInt(p.length)]
            }
        }
        for (i in pools.size until safeLen) {
            chars[i] = combined[secureRandom.nextInt(combined.length)]
        }
        // Fisher-Yates shuffle
        for (i in safeLen - 1 downTo 1) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    fun generatePassphrase(
        wordCount: Int = 4,
        separator: String = "-",
        includeNumber: Boolean = true,
    ): String {
        val count = wordCount.coerceIn(3, 8)
        val words = MutableList(count) {
            PASSPHRASE_WORDS[secureRandom.nextInt(PASSPHRASE_WORDS.size)]
        }
        if (includeNumber) {
            val idx = secureRandom.nextInt(count)
            words[idx] = "${words[idx]}${secureRandom.nextInt(90) + 10}"
        }
        return words.joinToString(separator)
    }

    fun classifyEntry(title: String, url: String, hasTotp: Boolean): VaultCategory {
        val hay = "$title $url".lowercase()
        return when {
            hasTotp -> VaultCategory.TWO_FA
            hay.contains("wifi") || hay.contains("wi-fi") || hay.contains("ssid") -> VaultCategory.WIFI
            listOf("bank", "revolut", "paypal", "visa", "mastercard", "eurobank", "alpha", "winbank", "nbg").any { it in hay } -> VaultCategory.BANKING
            listOf("instagram", "facebook", "twitter", "x.com", "tiktok", "reddit", "discord", "linkedin").any { it in hay } -> VaultCategory.SOCIAL
            url.isNotBlank() -> VaultCategory.LOGIN
            else -> VaultCategory.OTHER
        }
    }

    fun auditVault(
        entries: List<VaultAuditEntry>,
        nowMs: Long = System.currentTimeMillis(),
    ): VaultAuditReport {
        if (entries.isEmpty()) {
            return VaultAuditReport(0, 100, emptyList(), emptyList(), emptyList(), emptyList())
        }
        val weak = entries.filter { strengthOf(it.password) == PasswordStrength.WEAK }.map { it.id }
        val reused = entries
            .filter { it.password.isNotBlank() }
            .groupBy { it.password }
            .values
            .filter { it.size > 1 }
            .map { group -> group.map { it.id } }
        val missing2fa = entries.filter { entry ->
            !entry.hasTotp && HIGH_VALUE_KEYWORDS.any { kw ->
                entry.title.contains(kw, ignoreCase = true) || entry.url.contains(kw, ignoreCase = true)
            }
        }.map { it.id }
        val expired = entries.filter { it.expiresAtMs != null && it.expiresAtMs < nowMs }.map { it.id }

        val penalty = (weak.size * 12) + (reused.sumOf { it.size - 1 } * 10) + (expired.size * 6) + (missing2fa.size * 4)
        val score = (100 - (penalty * 100 / (entries.size * 20).coerceAtLeast(100))).coerceIn(0, 100)

        return VaultAuditReport(
            totalCount = entries.size,
            healthScore = score,
            weakIds = weak,
            reusedGroups = reused,
            missing2faHighValueIds = missing2fa,
            expiredIds = expired,
        )
    }

    fun parseOtpAuthUri(uri: String): ParsedTotpUri? {
        if (!uri.startsWith("otpauth://totp/", ignoreCase = true)) return null
        val withoutScheme = uri.substringAfter("otpauth://totp/")
        val labelPart = withoutScheme.substringBefore('?')
        val queryPart = withoutScheme.substringAfter('?', "")
        val params = queryPart.split('&').mapNotNull { kv ->
            val idx = kv.indexOf('=')
            if (idx <= 0) null else kv.substring(0, idx).lowercase() to kv.substring(idx + 1)
        }.toMap()
        val secret = params["secret"]?.trim().orEmpty()
        if (secret.isBlank()) return null
        val issuer = params["issuer"]?.ifBlank { null } ?: labelPart.substringBefore(':', "")
        val account = labelPart.substringAfter(':', labelPart)
        val digits = params["digits"]?.toIntOrNull()?.coerceIn(6, 8) ?: 6
        val period = params["period"]?.toIntOrNull()?.coerceIn(15, 120) ?: 30
        return ParsedTotpUri(secret, issuer, account, digits, period)
    }

    fun totpRemainingSeconds(nowEpochSeconds: Long, periodSec: Int = 30): Int {
        val p = periodSec.coerceAtLeast(1)
        return (p - (nowEpochSeconds % p)).toInt()
    }

    fun copySensitive(
        context: Context,
        label: String,
        secret: String,
        autoClearMs: Long = 30_000L,
    ) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, secret)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        cm.setPrimaryClip(clip)
        if (autoClearMs > 0L) {
            Handler(Looper.getMainLooper()).postDelayed({
                runCatching {
                    val current = cm.primaryClip?.getItemAt(0)?.text?.toString()
                    if (current == secret) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            cm.clearPrimaryClip()
                        } else {
                            cm.setPrimaryClip(ClipData.newPlainText("", ""))
                        }
                    }
                }
            }, autoClearMs)
        }
    }
}
