package com.example.synapse.feature.auth

internal fun accountStorageName(base: String, accountId: String?): String =
    if (accountId == null) base else "account_${accountId}_$base"
