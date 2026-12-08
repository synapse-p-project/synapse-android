package com.example.synapse.feature.auth

import android.content.Context

// Release build: accounts always live on synapse-backend (synapse.apiUrl must be an https:// address).

internal val usesDevelopmentAccounts: Boolean get() = false

internal fun createAuthRepository(context: Context): AuthRepository = RemoteAuthRepository(context.applicationContext)

internal fun activeAccountId(context: Context): String? = remoteActiveAccountId(context)

internal fun activeAccountStartedAt(context: Context): Long? = remoteActiveAccountStartedAt(context)

internal fun <T> withActiveAccount(context: Context, accountId: String, action: () -> T): T? =
    withRemoteActiveAccount(context, accountId, action)
