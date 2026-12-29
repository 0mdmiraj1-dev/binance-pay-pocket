package com.tradershohan.pocketpay
import org.junit.Test
import org.junit.Assert.*
import java.math.BigDecimal
import java.time.Instant
class PaymentRulesTest {
    @Test fun acceptsFiftyPerTransaction() { PaymentRules.check(BigDecimal("50"),BigDecimal.ZERO) }
    @Test fun rejectsOverFifty() { assertThrows(IllegalArgumentException::class.java) { PaymentRules.check(BigDecimal("50.01"),BigDecimal.ZERO) } }
    @Test fun acceptsExactlyOneHundredDaily() { PaymentRules.check(BigDecimal("50"),BigDecimal("50")) }
    @Test fun rejectsOverOneHundredDaily() { assertThrows(IllegalArgumentException::class.java) { PaymentRules.check(BigDecimal("0.01"),BigDecimal("100")) } }
    @Test fun utcDayResetsAtMidnight() { assertEquals(Instant.parse("2026-12-11T00:00:00Z"),PaymentRules.utcStart(Instant.parse("2026-12-11T23:59:59Z"))) }
    @Test fun pendingAndPaidCount() { assertEquals(setOf("INITIAL","PENDING","PAID"),PaymentRules.activeStatuses) }
    @Test fun rejectsDifferentPreset() { assertThrows(IllegalArgumentException::class.java) { PaymentRules.checkQr("USDT",BigDecimal("1"),BigDecimal("2")) } }
    @Test fun onlyUsdtSupported() { assertThrows(IllegalArgumentException::class.java) { PaymentRules.checkQr("BTC",BigDecimal("1"),null) } }
    @Test fun receiveRequestCanStayPending() { assertEquals("PENDING",PaymentRules.status("PROCESSING")) }
    @Test fun successMeansPaid() { assertEquals("PAID",PaymentRules.status("SUCCESS")) }
    @Test fun sentPaymentIsPaidOnSuccess() { assertEquals("PAID",PaymentRules.sendOutcome("SUCCESS")) }
    @Test fun processingIsNeverFailed() {
        for(raw in listOf("PROCESSING","PENDING","INITIAL","UNKNOWN","")) assertEquals("PROCESSING",PaymentRules.sendOutcome(raw))
    }
    @Test fun onlyAnExplicitFailureIsFailed() {
        for(raw in listOf("FAILED","FAIL","CLOSED","CANCELED","EXPIRED")) assertEquals("FAILED",PaymentRules.sendOutcome(raw))
    }
    @Test fun processingIsCheckedForTwoMinutes() {
        val waits=PaymentRules.pollDelays()
        assertEquals(120_000L,waits.sum()); assertEquals(5_000L,waits.first()); assertTrue(waits.all { it==5_000L || it==10_000L })
    }
    @Test fun receivingHasNoLimit() { assertEquals(BigDecimal("5000.00"),PaymentRules.receiveAmount("5000")) }
    @Test fun sendingStillLimitedToFifty() { assertThrows(IllegalArgumentException::class.java) { PaymentRules.check(BigDecimal("5000"),BigDecimal.ZERO) } }
    @Test fun paidRecordsCannotBeDeleted() { assertFalse(PaymentRules.canDelete("PAID")); assertFalse(PaymentRules.canDelete("INITIAL")) }
    @Test fun pendingAndFailedRecordsCanBeDeleted() { assertTrue(PaymentRules.canDelete("PENDING")); assertTrue(PaymentRules.canDelete("FAILED")) }
    @Test fun completeLinkPreviewsAutomatically() { assertTrue(PaymentRules.looksLikeQr(" https://app.binance.com/uni-qr/WG1dD8PK ")) }
    @Test fun shortOrSpacedTextDoesNotPreview() { assertFalse(PaymentRules.looksLikeQr("https://a")); assertFalse(PaymentRules.looksLikeQr("pay me twenty dollars")) }
    @Test fun newerReleaseIsOffered() { assertTrue(Updates.isNewer("v1.0.2","1.0.1")); assertTrue(Updates.isNewer("1.1.0","1.0.9")) }
    @Test fun sameOrOlderReleaseIsNotOffered() { assertFalse(Updates.isNewer("1.0.1","1.0.1")); assertFalse(Updates.isNewer("1.0.0","1.0.1")); assertFalse(Updates.isNewer("latest","1.0.1")) }
    @Test fun releaseFileName() { assertEquals("pocketpay_v1.0.1_release.apk",Updates.assetName("1.0.1")) }
    @Test fun updatesOnlyDownloadFromGithubOverHttps() {
        assertTrue(Updates.allowedDownload("https://github.com/0mdmiraj1-dev/binance-pay-pocket/releases/download/v1.0.2/pocketpay_v1.0.2_release.apk"))
        assertFalse(Updates.allowedDownload("http://github.com/x.apk")); assertFalse(Updates.allowedDownload("https://github.com.evil.example/x.apk"))
    }
    @Test fun rejectsExtraPrecisionInsteadOfRounding() { assertThrows(IllegalArgumentException::class.java) { PaymentRules.amount("1.001") } }
    @Test fun rejectsNegativeAmount() { assertThrows(IllegalArgumentException::class.java) { PaymentRules.amount("-1") } }
    @Test fun paymentUsesTheExactPreviewWithoutReparsing() {
        val preview=ParsedQr("checkout-1","C2C_QR_CODE","User-1a85f95e","USDT",null,"")
        assertSame(preview,PaymentRules.previewForPayment(" https://app.binance.com/uni-qr/WG1dD8PK ","https://app.binance.com/uni-qr/WG1dD8PK",preview))
    }
    @Test fun paymentRejectsChangedQr() {
        val preview=ParsedQr("checkout-1","C2C_QR_CODE","User-1a85f95e","USDT",null,"")
        assertThrows(IllegalArgumentException::class.java) { PaymentRules.previewForPayment("new-qr","old-qr",preview) }
    }
    @Test fun unresolvedJournalNeverBlocksPayment() {
        assertEquals(PaymentRules.JournalAction.CLEAR,PaymentRules.journalAction(""))
    }
    @Test fun knownOrderIsQueriedBeforePaying() {
        assertEquals(PaymentRules.JournalAction.QUERY,PaymentRules.journalAction("123456789"))
    }
}
