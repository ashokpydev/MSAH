package org.example.mobile.core.domain.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountRulesTest {
    @Test
    fun emailsAreTrimmedAndLowercased() {
        assertEquals(AccountIdentifier.Email("asha@example.org"), AccountRules.parseIdentifier("  Asha@Example.ORG "))
    }

    @Test
    fun indianMobileNumbersBecomeE164() {
        val expected = AccountIdentifier.Phone("+919876543210")
        listOf("9876543210", "+91 98765 43210", "098765-43210", "91 9876543210").forEach {
            assertEquals(it, expected, AccountRules.parseIdentifier(it))
        }
    }

    @Test
    fun internationalNumbersNeedAPlus() {
        assertEquals(AccountIdentifier.Phone("+14155550123"), AccountRules.parseIdentifier("+1 415 555 0123"))
        assertNull(AccountRules.parseIdentifier("14155550123"))
    }

    @Test
    fun invalidIdentifiersAreRejected() {
        listOf("", "12345", "1234567890", "asha@", "@example.org", "asha@example", "call me", "a b@example.org")
            .forEach { assertNull(it, AccountRules.parseIdentifier(it)) }
    }

    @Test
    fun passwordLengthMatchesTheServer() {
        assertEquals(AccountFailure.WEAK_PASSWORD, AccountRules.passwordProblem("short"))
        assertEquals(AccountFailure.WEAK_PASSWORD, AccountRules.passwordProblem("x".repeat(129)))
        assertNull(AccountRules.passwordProblem("x".repeat(12)))
    }

    @Test
    fun codesKeepDigitsOnly() {
        assertEquals("1234", AccountRules.cleanCode(" 12-34 "))
        assertEquals("12345678", AccountRules.cleanCode("1234567890"))
    }

    @Test
    fun identifiersAreMaskedForDisplay() {
        assertEquals("as••@example.org", AccountRules.mask("asha@example.org"))
        assertEquals("a•@example.org", AccountRules.mask("ab@example.org"))
        assertEquals("+91•••••••210", AccountRules.mask("+919876543210"))
    }
}
