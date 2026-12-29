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
    @Test fun ambiguousProviderStatusStaysPending() { assertEquals("PENDING",PaymentRules.status("PROCESSING")) }
    @Test fun successMeansPaid() { assertEquals("PAID",PaymentRules.status("SUCCESS")) }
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
