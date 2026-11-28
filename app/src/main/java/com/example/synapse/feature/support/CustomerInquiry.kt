package com.example.synapse.feature.support

import java.util.UUID

enum class InquiryType(val label: String) {
    AiExtraction("AI 일정 추출 오류"),
    AutoExtraction("자동 추출 오류"),
    MessageRecognition("SMS/카카오톡 인식 문제"),
    Other("기타 문의"),
}

data class CustomerInquiryRequest(
    val type: InquiryType,
    val title: String,
    val message: String,
    val attachmentUri: String?,
    val createdAtEpochMillis: Long,
    val requestId: String = UUID.randomUUID().toString(),
    val userId: String? = null,
)

sealed interface InquirySubmissionResult {
    data class Submitted(val receiptId: String, val isDevelopmentMock: Boolean) : InquirySubmissionResult
    data class Failed(val message: String) : InquirySubmissionResult
    data class Unavailable(val message: String) : InquirySubmissionResult
}

interface CustomerInquiryRepository {
    suspend fun submit(request: CustomerInquiryRequest): InquirySubmissionResult
}

enum class DebugMockScenario { Success, Failure }

/** Used in release builds until a real, approved inquiry API is available. */
object UnconfiguredCustomerInquiryRepository : CustomerInquiryRepository {
    override suspend fun submit(request: CustomerInquiryRequest): InquirySubmissionResult =
        InquirySubmissionResult.Unavailable("문의 서버 연동 준비 중이에요. 아직 전송되지 않았습니다.")
}

data class CustomerInquiryDraft(
    val type: InquiryType = InquiryType.AiExtraction,
    val title: String = "",
    val message: String = "",
    val attachmentUri: String? = null,
) {
    val titleIsValid: Boolean get() = title.isNotBlank()
    val messageIsValid: Boolean get() = message.isNotBlank()
    val isValid: Boolean get() = titleIsValid && messageIsValid
    val hasContent: Boolean get() = type != InquiryType.AiExtraction || title.isNotBlank() ||
        message.isNotBlank() || attachmentUri != null
}
