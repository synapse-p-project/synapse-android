package com.example.synapse.feature.auth

internal fun accountStorageName(base: String, accountId: String): String =
    "account_${accountId}_$base"
