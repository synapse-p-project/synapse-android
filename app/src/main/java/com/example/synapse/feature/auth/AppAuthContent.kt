package com.example.synapse.feature.auth

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.synapse.feature.schedule.ScheduleReminders
import com.example.synapse.feature.settings.NotificationTarget
import com.example.synapse.feature.settings.ThemePreference
import com.example.synapse.ui.navigation.SynapseNavigation

@Composable
internal fun AppAuthContent(
    activity: ComponentActivity,
    theme: ThemePreference,
    exactAlarmAvailability: Boolean,
    notificationTarget: NotificationTarget?,
    onNotificationHandled: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
) {
    val context = activity.applicationContext
    val model = remember(activity) {
        ViewModelProvider(activity, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AuthViewModel(createAuthRepository(context)) as T
        })[AuthViewModel::class.java]
    }
    val user = model.user
    if (user == null) {
        if (model.state.session != AuthSessionState.Checking) {
            LaunchedEffect(Unit) { onNotificationHandled() }
        }
        key(model.publicNavigationKey) { PublicAuthNavigation(model) }
    } else {
        key(user.id) {
            LaunchedEffect(exactAlarmAvailability) { ScheduleReminders(context, user.id).restore() }
            CompositionLocalProvider(LocalViewModelStoreOwner provides model.accountOwner) {
                SynapseNavigation(
                    theme,
                    notificationTarget?.takeIf { it.accountId == user.id },
                    onNotificationHandled,
                    onThemeChange,
                    account = user,
                    profileRoute = AccountRoute.Profile.name,
                    accountDestinations = { accountDestinations(it, model) },
                )
            }
        }
    }
}
