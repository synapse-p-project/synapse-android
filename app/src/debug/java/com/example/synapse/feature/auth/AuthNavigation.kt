package com.example.synapse.feature.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

private enum class PublicRoute { Login, Register, Reset }
internal enum class AccountRoute { Profile, Name, Password, Withdraw }

@Composable
internal fun PublicAuthNavigation(model: AuthViewModel) {
    when (model.state.session) {
        AuthSessionState.Checking -> AuthPage("로그인") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        is AuthSessionState.SignedIn -> Unit
        else -> PublicNavigation(model)
    }
}

@Composable
private fun PublicNavigation(model: AuthViewModel) {
    val nav = rememberNavController()
    val returnToLogin: () -> Unit = {
        model.closePublicForm()
        nav.popBackStack(PublicRoute.Login.name, inclusive = false)
    }
    NavHost(nav, startDestination = PublicRoute.Login.name) {
        composable(PublicRoute.Login.name) {
            LoginScreen(
                model,
                openRegister = { nav.navigate(PublicRoute.Register.name) { launchSingleTop = true } },
                openReset = { nav.navigate(PublicRoute.Reset.name) { launchSingleTop = true } },
            )
        }
        composable(PublicRoute.Register.name) {
            RegistrationScreen(model, returnToLogin) { policy ->
                nav.navigate("policy/${policy.name}") { launchSingleTop = true }
            }
        }
        AuthPolicy.entries.forEach { policy ->
            composable("policy/${policy.name}") { AuthPolicyScreen(policy) { nav.popBackStack() } }
        }
        composable(PublicRoute.Reset.name) {
            PasswordResetScreen(model, returnToLogin)
        }
    }
}

internal fun NavGraphBuilder.accountDestinations(nav: NavHostController, model: AuthViewModel) {
    val closeForm: () -> Unit = {
        model.clearAccountForm()
        nav.popBackStack(AccountRoute.Profile.name, inclusive = false)
    }
    composable(AccountRoute.Profile.name) {
        val user = model.user ?: return@composable
        MyAccountScreen(
            model, user,
            onBack = { nav.popBackStack() },
            onName = {
                model.beginNameChange()
                nav.navigate(AccountRoute.Name.name) { launchSingleTop = true }
            },
            onPassword = {
                model.clearAccountForm()
                nav.navigate(AccountRoute.Password.name) { launchSingleTop = true }
            },
            onWithdraw = {
                model.clearAccountForm()
                nav.navigate(AccountRoute.Withdraw.name) { launchSingleTop = true }
            },
        )
    }
    composable(AccountRoute.Name.name) {
        model.user?.let { NameChangeScreen(model, it, closeForm) }
    }
    composable(AccountRoute.Password.name) {
        if (model.user?.method == AuthMethod.Email) PasswordChangeScreen(model, closeForm)
    }
    composable(AccountRoute.Withdraw.name) {
        if (model.user != null) WithdrawScreen(model, closeForm)
    }
}
