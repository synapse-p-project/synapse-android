package com.example.synapse.feature.auth

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MockAuthRepositoryTest {
    @Test
    fun signupVerificationLoginProfilePasswordAndWithdrawalStayInMemory() = runBlocking {
        val repository = MockAuthRepository(responseDelay = 0)
        val email = "new@example.test"
        assertEquals(AuthResult.Success(null), repository.restoreSession())
        assertEquals(AuthResult.Failure(AuthError.DuplicateEmail),
            repository.checkRegistrationEmail("DEMO@EXAMPLE.TEST"))
        assertEquals(AuthResult.Failure(AuthError.VerificationRequired),
            repository.register("테스트", email, "Password1"))
        assertEquals(AuthResult.Success(Unit), repository.requestVerification(email))
        assertEquals(AuthResult.Failure(AuthError.VerificationRequired),
            repository.confirmVerification("other@example.test"))
        assertEquals(AuthResult.Success(Unit), repository.confirmVerification(email))
        assertEquals(AuthResult.Success(Unit), repository.register("테스트", email, "Password1"))
        assertEquals(AuthResult.Success(null), repository.restoreSession())
        assertEquals(AuthResult.Failure(AuthError.InvalidCredentials), repository.signIn(email, "Wrong1"))
        assertTrue(repository.signIn(email, "Password1") is AuthResult.Success)
        val changed = repository.changeName("새 이름") as AuthResult.Success
        assertEquals("새 이름", changed.value.name)
        assertEquals(AuthResult.Failure(AuthError.InvalidCurrentPassword),
            repository.changePassword("Wrong1", "Password2"))
        assertEquals(AuthResult.Success(Unit), repository.changePassword("Password1", "Password2"))
        assertEquals(AuthResult.Success(Unit), repository.signOut())
        assertEquals(AuthResult.Success(null), repository.restoreSession())
        assertTrue(repository.signIn(email, "Password2") is AuthResult.Success)
        assertEquals(AuthResult.Success(Unit), repository.withdraw())
        assertEquals(AuthResult.Success(null), repository.restoreSession())
        assertEquals(AuthResult.Failure(AuthError.InvalidCredentials), repository.signIn(email, "Password2"))
        assertEquals(AuthResult.Success(Unit), repository.requestPasswordReset("unknown@example.test"))
        assertEquals(AuthResult.Success(Unit), MockAuthRepository(0).checkRegistrationEmail(email))
    }

    @Test
    fun kakaoUsesFallbacksAndDoesNotHaveAnAppPassword() = runBlocking {
        val repository = MockAuthRepository(0)
        val account = (repository.signInWithKakao() as AuthResult.Success).value
        assertEquals(AuthMethod.Kakao, account.method)
        assertEquals("카카오 사용자", account.displayName)
        assertEquals("카카오 계정", account.accountLabel)
        assertEquals(AuthResult.Failure(AuthError.Unavailable), repository.changePassword("current", "Password1"))
        assertEquals(AuthResult.Success(Unit), repository.withdraw())
        val newAccount = (repository.signInWithKakao() as AuthResult.Success).value
        assertNotEquals(account.id, newAccount.id)
    }
}
