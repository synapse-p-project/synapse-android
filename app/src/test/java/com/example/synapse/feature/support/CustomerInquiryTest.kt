package com.example.synapse.feature.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerInquiryTest {
    @Test
    fun inquiryTypeStartsWithAiExtractionAndExposesFourChoices() {
        val draft = CustomerInquiryDraft()
        assertEquals(InquiryType.AiExtraction, draft.type)
        assertEquals(4, InquiryType.entries.size)
    }

    @Test
    fun titleAndMessageAreBothRequiredAndWhitespaceIsInvalid() {
        assertFalse(CustomerInquiryDraft(title = "제목", message = " ").isValid)
        assertFalse(CustomerInquiryDraft(title = "  ", message = "내용").isValid)
        assertFalse(CustomerInquiryDraft(title = "", message = "").isValid)
        assertTrue(CustomerInquiryDraft(title = "제목", message = "내용").isValid)
    }

    @Test
    fun optionalAttachmentDoesNotAffectRequiredFieldValidation() {
        val draft = CustomerInquiryDraft(attachmentUri = "content://test/image")
        assertFalse(draft.isValid)
        assertTrue(draft.hasContent)
    }

    @Test
    fun releaseRepositoryIsUnavailableAndNeverUsesDebugMock() {
        assertTrue(customerInquiryRepository(isDebugBuild = false) === UnconfiguredCustomerInquiryRepository)
    }

    @Test
    fun debugRepositoryUsesOnlyTheSelectedLocalScenario() {
        assertTrue(customerInquiryRepository(true, DebugMockScenario.Success) is DebugMockCustomerInquiryRepository)
        assertTrue(customerInquiryRepository(true, DebugMockScenario.Failure) is DebugMockCustomerInquiryRepository)
    }
}
