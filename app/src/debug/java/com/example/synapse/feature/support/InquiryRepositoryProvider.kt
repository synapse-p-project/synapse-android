package com.example.synapse.feature.support

import kotlinx.coroutines.delay

internal fun customerInquiryRepository(
    isDebugBuild: Boolean,
    scenario: DebugMockScenario = DebugMockScenario.Success,
): CustomerInquiryRepository = if (isDebugBuild) DebugMockCustomerInquiryRepository(scenario)
else UnconfiguredCustomerInquiryRepository

/** Local-only debug responses. Request content is never persisted or transmitted. */
internal class DebugMockCustomerInquiryRepository(
    private val scenario: DebugMockScenario,
) : CustomerInquiryRepository {
    override suspend fun submit(request: CustomerInquiryRequest): InquirySubmissionResult {
        delay(450)
        return when (scenario) {
            DebugMockScenario.Success -> InquirySubmissionResult.Submitted(
                receiptId = "TEST-${request.requestId.take(8).uppercase()}",
                isDevelopmentMock = true,
            )
            DebugMockScenario.Failure -> InquirySubmissionResult.Failed(
                "개발용 Mock 실패 응답입니다. 실제 서버 요청은 발생하지 않았어요.",
            )
        }
    }
}
