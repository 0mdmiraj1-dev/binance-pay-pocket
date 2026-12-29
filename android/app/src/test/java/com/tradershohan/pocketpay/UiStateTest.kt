package com.tradershohan.pocketpay
import org.junit.Assert.*
import org.junit.Test
class UiStateTest {
    @Test fun onlyPaidIsSuccess() {
        assertEquals(FeedbackKind.SUCCESS, UiState.paymentKind("PAID"))
        assertEquals(FeedbackKind.INFO, UiState.paymentKind("PENDING"))
        assertEquals(FeedbackKind.INFO, UiState.paymentKind("UNKNOWN"))
        assertEquals(FeedbackKind.ERROR, UiState.paymentKind("FAILED"))
    }
    @Test fun repeatedMessagesAreSeparateEventsAndDismissOnlyOnce() {
        val a = Feedback(1, FeedbackKind.INFO, "Copied")
        val b = Feedback(2, FeedbackKind.INFO, "Copied")
        assertEquals(listOf(b), UiState.consume(listOf(a,b), 1))
        assertEquals(listOf(b), UiState.consume(listOf(b), 1))
    }
    @Test fun onlyActiveActionHasLoading() {
        assertTrue(UiState.loading(Operation.PAY, Operation.PAY))
        assertFalse(UiState.loading(Operation.PAY, Operation.RECEIVE))
        assertFalse(UiState.loading(null, Operation.PAY))
        assertFalse(UiState.loading(Operation.SIGN_UP, Operation.SIGN_IN))
        assertTrue(UiState.loading(Operation.SIGN_UP, Operation.SIGN_UP))
    }
}
