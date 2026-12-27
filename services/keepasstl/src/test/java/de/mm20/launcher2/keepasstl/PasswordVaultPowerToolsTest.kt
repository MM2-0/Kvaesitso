package de.mm20.launcher2.keepasstl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordVaultPowerToolsTest {

    @Test
    fun generatePassword_respectsLengthAndExcludesAmbiguous() {
        val pw = PasswordVaultPowerTools.generatePassword(length = 24, excludeAmbiguous = true)
        assertEquals(24, pw.length)
        assertFalse(pw.any { it in setOf('0', 'O', '1', 'l', 'I') })
        assertTrue(PasswordVaultPowerTools.strengthOf(pw) in setOf(PasswordStrength.STRONG, PasswordStrength.EXCELLENT))
    }

    @Test
    fun generatePassphrase_producesRequestedWordCount() {
        val phrase = PasswordVaultPowerTools.generatePassphrase(wordCount = 4, separator = "-", includeNumber = true)
        val parts = phrase.split("-")
        assertEquals(4, parts.size)
        assertTrue(phrase.any { it.isDigit() })
    }

    @Test
    fun auditVault_flagsWeakReusedExpiredAndMissing2fa() {
        val now = 1_700_000_000_000L
        val report = PasswordVaultPowerTools.auditVault(
            entries = listOf(
                VaultAuditEntry("1", "Eurobank", "https://ebanking.eurobank.gr", "123456", hasTotp = false),
                VaultAuditEntry("2", "Forum", "https://example.com", "123456", hasTotp = false, expiresAtMs = now - 1000L),
                VaultAuditEntry("3", "GitHub", "https://github.com", "X9!kP4@mQ2#vL8\$nR5", hasTotp = true),
            ),
            nowMs = now,
        )
        assertEquals(3, report.totalCount)
        assertTrue("1" in report.weakIds)
        assertEquals(1, report.reusedGroups.size)
        assertTrue("1" in report.missing2faHighValueIds)
        assertEquals(listOf("2"), report.expiredIds)
        assertTrue(report.healthScore < 100)
    }

    @Test
    fun parseOtpAuthUri_extractsFieldsAndCountdown() {
        val parsed = PasswordVaultPowerTools.parseOtpAuthUri(
            "otpauth://totp/Google:user@gmail.com?secret=JBSWY3DPEHPK3PXP&issuer=Google&digits=6&period=30"
        )
        assertNotNull(parsed)
        assertEquals("JBSWY3DPEHPK3PXP", parsed?.secret)
        assertEquals("Google", parsed?.issuer)
        assertEquals(6, parsed?.digits)
        assertEquals(20, PasswordVaultPowerTools.totpRemainingSeconds(100L, 30))
    }

    @Test
    fun classifyEntry_mapsCategoriesAccurately() {
        assertEquals(VaultCategory.BANKING, PasswordVaultPowerTools.classifyEntry("Revolut", "https://app.revolut.com", false))
        assertEquals(VaultCategory.TWO_FA, PasswordVaultPowerTools.classifyEntry("GitHub", "https://github.com", true))
        assertEquals(VaultCategory.WIFI, PasswordVaultPowerTools.classifyEntry("Home Wi-Fi", "", false))
    }
}
