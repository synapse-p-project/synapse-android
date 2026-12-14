package com.example.synapse.feature.support

import androidx.lifecycle.ViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Instant

enum class InquiryPage { Form, Success, Failure }

data class CustomerInquiryUiState(
    val draft: CustomerInquiryDraft = CustomerInquiryDraft(),
    val showValidationErrors: Boolean = false,
    val page: InquiryPage = InquiryPage.Form,
    val isSubmitting: Boolean = false,
    val receiptId: String? = null,
    val isDevelopmentMock: Boolean = false,
    val submissionMessage: String? = null,
    val debugScenario: DebugMockScenario = DebugMockScenario.Success,
)

class CustomerInquiryViewModel(
    private val repositoryForScenario: (DebugMockScenario) -> CustomerInquiryRepository,
    private val isDebugBuild: Boolean,
) : ViewModel() {
    var state by androidx.compose.runtime.mutableStateOf(CustomerInquiryUiState())
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pendingRequest: CustomerInquiryRequest? = null

    fun chooseType(type: InquiryType) = updateDraft { copy(type = type) }
    fun updateTitle(title: String) = updateDraft { copy(title = title) }
    fun updateMessage(message: String) = updateDraft { copy(message = message) }
    fun setAttachment(uri: String?) = updateDraft { copy(attachmentUri = uri) }

    fun setDebugScenario(scenario: DebugMockScenario) {
        if (isDebugBuild) state = state.copy(debugScenario = scenario, submissionMessage = null)
    }

    fun submit() {
        if (state.isSubmitting) return
        val draft = state.draft
        if (!draft.isValid) {
            state = state.copy(showValidationErrors = true, submissionMessage = null)
            return
        }
        state = state.copy(showValidationErrors = true, isSubmitting = true, submissionMessage = null)
        val request = pendingRequest ?: CustomerInquiryRequest(
            type = draft.type,
            title = draft.title.trim(),
            message = draft.message.trim(),
            attachmentUri = draft.attachmentUri,
            createdAtEpochMillis = Instant.now().toEpochMilli(),
        ).also { pendingRequest = it }
        scope.launch {
            val result = runCatching {
                repositoryForScenario(state.debugScenario).submit(request)
            }.getOrElse { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                InquirySubmissionResult.Failed("문의 전송 중 오류가 발생했어요.")
            }
            if (pendingRequest !== request) return@launch
            state = when (result) {
                is InquirySubmissionResult.Submitted -> state.copy(
                    draft = CustomerInquiryDraft(),
                    page = InquiryPage.Success,
                    isSubmitting = false,
                    receiptId = result.receiptId,
                    isDevelopmentMock = result.isDevelopmentMock,
                    submissionMessage = null,
                )
                is InquirySubmissionResult.Failed -> state.copy(
                    page = InquiryPage.Failure,
                    isSubmitting = false,
                    submissionMessage = result.message,
                )
                is InquirySubmissionResult.Unavailable -> state.copy(
                    page = InquiryPage.Form,
                    isSubmitting = false,
                    submissionMessage = result.message,
                )
            }
            if (result is InquirySubmissionResult.Submitted || result is InquirySubmissionResult.Unavailable) {
                pendingRequest = null
            }
        }
    }

    fun returnToForm() {
        state = state.copy(page = InquiryPage.Form, isSubmitting = false, receiptId = null)
    }

    fun clearAfterLeaving() {
        pendingRequest = null
        state = CustomerInquiryUiState(debugScenario = state.debugScenario)
    }

    private inline fun updateDraft(transform: CustomerInquiryDraft.() -> CustomerInquiryDraft) {
        if (state.isSubmitting) return
        val updated = state.draft.transform()
        if (updated != state.draft) pendingRequest = null
        val clearedRequiredField = (state.draft.title.isNotBlank() && updated.title.isBlank()) ||
            (state.draft.message.isNotBlank() && updated.message.isBlank())
        state = state.copy(
            draft = updated,
            showValidationErrors = state.showValidationErrors || clearedRequiredField,
            submissionMessage = null,
        )
    }

    override fun onCleared() {
        scope.cancel()
    }
}
