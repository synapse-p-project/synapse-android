package com.example.synapse.feature.auth

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class WithdrawalIsolationTest {
    @Test fun confirmedWithdrawalErasesOnlyActiveFilesAndCanRetry() = runBlocking {
        val storage = TestStorage()
        val files = mutableSetOf("app_settings")
        var fail = true
        val repo = LocalAuthRepository(storage, eraseData = { id ->
            eraseAccountFiles(id) { key ->
                if (fail && key.endsWith("_sms_discovery")) false else { files.remove(key); true }
            }
        })
        fun seed(id: String) = listOf("discovery", "sms_discovery", "app_settings")
            .map { accountStorageName(it, id) }.also { files.addAll(it) }
        val first = repo.createAccount("A", "a@example.test")
        val kept = seed(first.id)
        repo.signOut()
        val second = repo.createAccount("B", "b@example.test")
        seed(second.id)
        assertEquals(7, files.size)
        assertTrue(repo.withdraw() is AuthResult.Failure)
        assertEquals(AuthResult.Success(second), repo.restoreSession())
        fail = false
        assertEquals(AuthResult.Success(Unit), repo.withdraw())
        assertEquals(kept.toSet() + "app_settings", files)
        assertEquals(AuthResult.Success(null), repo.restoreSession())
        assertEquals(AuthResult.Success(first), repo.signIn("a@example.test", "Password123"))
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
