package com.example.synapse.feature.auth

import org.junit.Assert.*
import org.junit.Test

class AuthValidationTest {
    @Test
    fun validatesEmailAndPasswordsIndependently() {
        assertTrue(AuthValidation.email(" name+test@example.test "))
        listOf("", "missing.test", "a@localhost", "a b@example.test", "a..b@example.test", "a@-example.test")
            .forEach { assertFalse(it, AuthValidation.email(it)) }
        assertTrue(AuthValidation.loginPassword("legacy"))
        assertFalse(AuthValidation.loginPassword("some password"))
        assertTrue(AuthValidation.newPassword("Password1"))
        listOf("Small1", "abcdefgh", "12345678", "Password 1")
            .forEach { assertFalse(AuthValidation.newPassword(it)) }
    }

    @Test
    fun signupRequiresEveryConditionAndChangingEmailClearsVerificationAndCooldown() {
        val ready = RegistrationDraft(
            name = "테스트", email = "new@example.test", password = "Password1", confirmation = "Password1",
            emailCheck = EmailCheck.Available, emailProof = EmailProof.Confirmed, resendAt = 42,
            policies = AuthPolicy.entries.toSet(),
        )
        assertTrue(ready.canRegister)
        assertFalse(ready.update(name = " ").canRegister)
        assertFalse(ready.update(confirmation = "Password2").canRegister)
        assertFalse(ready.update(policies = setOf(AuthPolicy.Terms)).canRegister)
        assertFalse(ready.update(emailCheck = EmailCheck.Taken).canRegister)
        assertFalse(ready.update(emailProof = EmailProof.Sent).canRegister)
        val edited = ready.update(email = "other@example.test")
        assertEquals(EmailCheck.Unchecked, edited.emailCheck)
        assertEquals(EmailProof.Unsent, edited.emailProof)
        assertEquals(0L, edited.resendAt)
        assertEquals(ready.policies, edited.policies)
        assertFalse(edited.canRegister)
    }

    @Test
    fun passwordChangeRequiresValidDistinctAndMatchingPassword() {
        assertTrue(PasswordChange("previous", "Password1", "Password1").valid)
        assertFalse(PasswordChange(" ", "Password1", "Password1").valid)
        assertFalse(PasswordChange("Password1", "Password1", "Password1").valid)
        assertFalse(PasswordChange("previous", "Password1", "Password2").valid)
    }
}
