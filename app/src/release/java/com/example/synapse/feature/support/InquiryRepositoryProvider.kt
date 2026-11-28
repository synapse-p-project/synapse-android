package com.example.synapse.feature.support

internal fun customerInquiryRepository(
    isDebugBuild: Boolean,
    scenario: DebugMockScenario = DebugMockScenario.Success,
): CustomerInquiryRepository = UnconfiguredCustomerInquiryRepository
