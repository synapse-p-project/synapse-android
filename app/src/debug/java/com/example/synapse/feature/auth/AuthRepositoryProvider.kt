package com.example.synapse.feature.auth

import android.content.Context
import com.example.synapse.feature.sync.ApiClient

// Debug build: server accounts when synapse.apiUrl is set in local.properties,
// otherwise the on-device development mock (LocalAuthRepository).

internal val usesDevelopmentAccounts: Boolean get() = !ApiClient.configured

internal fun createAuthRepository(context: Context): AuthRepository =
    if (ApiClient.configured) RemoteAuthRepository(context.applicationContext) else LocalAuthRepository(context)

internal fun activeAccountId(context: Context): String? =
    if (ApiClient.configured) remoteActiveAccountId(context) else localActiveAccountId(context)

internal fun activeAccountStartedAt(context: Context): Long? =
    if (ApiClient.configured) remoteActiveAccountStartedAt(context) else localActiveAccountStartedAt(context)

internal fun <T> withActiveAccount(context: Context, accountId: String, action: () -> T): T? =
    if (ApiClient.configured) withRemoteActiveAccount(context, accountId, action)
    else withLocalActiveAccount(context, accountId, action)
