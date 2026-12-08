package com.example.synapse.feature.auth

import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class LocalAuthRepositoryTest {
    @Test
    fun registrationPersistsOnlyTheAccountAndExplicitLoginRestoresAcrossRepositoryInstances() = runBlocking {
        val storage = TestStorage()
        val first = LocalAuthRepository(storage)
        assertEquals(AuthResult.Success(null), first.restoreSession())
        assertEquals(AuthResult.Failure(AuthError.VerificationRequired),
            first.register("First", "first@example.test", "Password123"))

        first.confirmAddress("First@example.test")
        assertEquals(AuthResult.Success(Unit), first.register("First", "First@example.test", "Password123"))
        val restarted = LocalAuthRepository(storage)
        assertEquals(AuthResult.Success(null), first.restoreSession())
        assertEquals(AuthResult.Success(null), restarted.restoreSession())
        assertNull(storage["session"])
        assertNull(storage["session_started_at"])
        assertEquals(AuthResult.Failure(AuthError.InvalidCredentials),
            restarted.signIn("first@example.test", "WrongPassword1"))
        val account = (restarted.signIn(" FIRST@EXAMPLE.TEST ", "Password123") as AuthResult.Success).value
        assertEquals(account.id, java.util.UUID.fromString(account.id).toString())
        assertEquals("First@example.test", account.email)
        assertFalse(account.emailVerified)
        assertTrue(account.isLocalDevelopmentAccount)
        assertFalse(storage.values.containsValue("Password123"))
        assertNotNull(storage["${account.id}/hash"])
        assertNotNull(storage["${account.id}/salt"])

        assertEquals(AuthResult.Success(account), LocalAuthRepository(storage).restoreSession())
        assertEquals(AuthResult.Failure(AuthError.DuplicateEmail),
            restarted.checkRegistrationEmail(" FIRST@EXAMPLE.TEST "))
        assertEquals(AuthResult.Success(Unit), restarted.signOut())
        assertEquals(AuthResult.Success(null), LocalAuthRepository(storage).restoreSession())
        assertEquals(AuthResult.Failure(AuthError.InvalidCredentials),
            restarted.signIn("first@example.test", "WrongPassword1"))
        assertEquals(AuthResult.Success(account), restarted.signIn("first@example.test", "Password123"))
    }

    @Test
    fun profilePasswordLogoutAndWithdrawalAffectOnlyTheActiveAccount() = runBlocking {
        val storage = TestStorage()
        val cleanedUp = mutableListOf<String>()
        val repository = LocalAuthRepository(storage) { cleanedUp.add(it) }
        val first = repository.createAccount("First", "first@example.test")
        val originalSalt = storage["${first.id}/salt"]
        assertEquals(AuthResult.Failure(AuthError.InvalidCurrentPassword),
            repository.changePassword("WrongPassword1", "Changed123"))
        assertEquals(AuthResult.Success(Unit), repository.changePassword("Password123", "Changed123"))
        assertNotEquals(originalSalt, storage["${first.id}/salt"])
        val renamed = first.copy(name = "Updated")
        assertEquals(AuthResult.Success(renamed), repository.changeName("Updated"))
        assertEquals(AuthResult.Success(renamed), LocalAuthRepository(storage).restoreSession())

        repository.signOut()
        val second = repository.createAccount("Second", "second@example.test")
        assertNotEquals(first.id, second.id)
        assertEquals(AuthResult.Success(Unit), repository.withdraw())
        assertEquals(listOf(first.id, second.id), cleanedUp)
        assertTrue(storage.values.keys.none { it.startsWith("${second.id}/") })
        assertEquals(AuthResult.Success(null), repository.restoreSession())
        assertEquals(AuthResult.Failure(AuthError.InvalidCredentials),
            repository.signIn("second@example.test", "Password123"))
        assertEquals(AuthResult.Failure(AuthError.InvalidCredentials),
            repository.signIn("first@example.test", "Password123"))
        assertEquals(AuthResult.Success(renamed), repository.signIn("first@example.test", "Changed123"))

        repository.signOut()
        val recreatedSecond = repository.createAccount("Second again", "second@example.test")
        assertNotEquals(second.id, recreatedSecond.id)
    }

    @Test
    fun concurrentRegistrationChecksDuplicatesAgainAtWriteTime() = runBlocking {
        val storage = TestStorage()
        val first = LocalAuthRepository(storage)
        val second = LocalAuthRepository(storage)
        first.confirmAddress("Case@example.test")
        second.confirmAddress("case@example.test")
        val a = async { first.register("First", "Case@example.test", "Password123") }
        val b = async { second.register("Second", "case@example.test", "Password123") }
        val results = listOf(a.await(), b.await())
        assertEquals(1, results.count { it is AuthResult.Success })
        assertEquals(1, results.count { it == AuthResult.Failure(AuthError.DuplicateEmail) })
    }

    @Test
    fun mockResetAndKakaoDoNotCreateASession() = runBlocking {
        val repository = LocalAuthRepository(TestStorage())
        assertEquals(AuthResult.Success(Unit), repository.requestPasswordReset("missing@example.test"))
        assertEquals(AuthResult.Failure(AuthError.KakaoUnavailable), repository.signInWithKakao())
        assertEquals(AuthResult.Success(null), repository.restoreSession())
    }

    private suspend fun LocalAuthRepository.confirmAddress(email: String) {
        assertEquals(AuthResult.Success(Unit), requestVerification(email))
        assertEquals(AuthResult.Success(Unit), confirmVerification(email, "123456"))
    }

    private suspend fun LocalAuthRepository.createAccount(name: String, email: String): AuthUser {
        confirmAddress(email)
        assertEquals(AuthResult.Success(Unit), register(name, email, "Password123"))
        return (signIn(email, "Password123") as AuthResult.Success).value
    }

    private class TestStorage : LocalAuthStorage {
        val values = mutableMapOf<String, String>()

        override fun get(key: String): String? = values[key]

        override fun update(changes: Map<String, String?>) {
            changes.forEach { (key, value) ->
                if (value == null) values.remove(key) else values[key] = value
            }
        }
    }
}
