package com.example.synapse

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.example.synapse.feature.auth.AuthResult
import com.example.synapse.feature.auth.LocalAuthRepository
import com.example.synapse.feature.auth.accountStorageName
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.rules.ExternalResource
import java.util.UUID

class SignedInTestAccount(private val keepSessionArgument: String? = null) : ExternalResource() {
    lateinit var id: String
        private set

    override fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = LocalAuthRepository(context)
        runBlocking {
            assumeTrue("The test requires a signed-out app", repository.restoreSession() == AuthResult.Success(null))
            val email = "${UUID.randomUUID()}@example.test"
            check(repository.requestVerification(email) == AuthResult.Success(Unit))
            check(repository.confirmVerification(email, "123456") == AuthResult.Success(Unit))
            check(repository.register("QA", email, "TestPassword123") == AuthResult.Success(Unit))
            id = (repository.signIn(email, "TestPassword123") as AuthResult.Success).value.id
        }
    }

    override fun after() {
        if (keepSessionArgument != null && InstrumentationRegistry.getArguments()
                .getString(keepSessionArgument) == "true"
        ) return
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = LocalAuthRepository(context)
        runBlocking {
            val session = repository.restoreSession() as? AuthResult.Success
            if (session?.value?.id == id) repository.withdraw()
        }
        listOf("discovery", "sms_discovery", "app_settings").forEach {
            context.deleteSharedPreferences(accountStorageName(it, id))
        }
    }
}

internal fun ComposeTestRule.awaitMainScreen() {
    waitUntil(15_000) { onAllNodesWithText("오늘").fetchSemanticsNodes().isNotEmpty() }
}
