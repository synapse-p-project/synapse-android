package com.example.synapse.feature.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

private enum class PublicRoute { Login, Register, Reset }
private enum class AccountRoute { Settings, Profile, Name, Password, Withdraw }

@Composable
internal fun AuthNavigation(model: AuthViewModel) {
    when (val session = model.state.session) {
        AuthSessionState.Checking -> AuthPage("로그인") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        is AuthSessionState.SignedIn -> key(session.user.id) {
            AccountNavigation(model, session.user)
        }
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

@Composable
private fun AccountNavigation(model: AuthViewModel, user: AuthUser) {
    val nav = rememberNavController()
    val closeForm: () -> Unit = {
        model.clearAccountForm()
        nav.popBackStack(AccountRoute.Profile.name, inclusive = false)
    }
    NavHost(nav, startDestination = AccountRoute.Settings.name) {
        composable(AccountRoute.Settings.name) {
            AccountSettingsPreview(user) { nav.navigate(AccountRoute.Profile.name) { launchSingleTop = true } }
        }
        composable(AccountRoute.Profile.name) {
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
        composable(AccountRoute.Name.name) { NameChangeScreen(model, user, closeForm) }
        composable(AccountRoute.Password.name) {
            if (user.method == AuthMethod.Email) PasswordChangeScreen(model, closeForm)
        }
        composable(AccountRoute.Withdraw.name) { WithdrawScreen(model, closeForm) }
    }
}
