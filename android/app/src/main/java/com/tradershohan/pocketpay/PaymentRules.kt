package com.tradershohan.pocketpay
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneOffset
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
object PaymentRules {
    val perTransaction = BigDecimal("50.00")
    val perDay = BigDecimal("100.00")
    val activeStatuses = setOf("INITIAL", "PENDING", "PAID")
    fun amount(text: String): BigDecimal {
        val value = text.trim().toBigDecimalOrNull() ?: error("Enter a valid USDT amount.")
        require(value.signum() > 0 && value.stripTrailingZeros().scale() <= 2) {
            "Use a positive amount with at most two decimal places."
        }
        return value.setScale(2)
    }
    fun check(amount: BigDecimal, used: BigDecimal) {
        require(amount.signum() > 0) { "Amount must be positive." }
        require(amount <= perTransaction) { "Maximum payment is 50 USDT." }
        require(used + amount <= perDay) { "Daily total cannot exceed 100 USDT (UTC)." }
    }
    fun checkQr(currency: String, amount: BigDecimal, preset: BigDecimal?) {
        require(currency.uppercase() == "USDT") { "This Android app supports USDT only." }
        require(preset == null || preset.compareTo(amount) == 0) { "Amount differs from the QR preset." }
    }
    fun previewForPayment(raw: String, previewRaw: String, preview: ParsedQr?): ParsedQr {
        require(preview != null && previewRaw == raw.trim()) { "Preview the current QR first." }
        return preview
    }
    enum class JournalAction { CLEAR, QUERY }
    /** Owner's choice: an earlier record with no Binance payment ID must never block a new payment. */
    fun journalAction(orderId: String): JournalAction =
        if (orderId.isBlank()) JournalAction.CLEAR else JournalAction.QUERY
    fun utcStart(now: Instant = Instant.now()): Instant =
        now.atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant()
    fun status(raw: String): String = when (raw.uppercase()) {
        "SUCCESS", "PAID", "COMPLETED" -> "PAID"
        "FAILED", "FAIL", "CLOSED", "CANCELED", "CANCELLED", "EXPIRED" -> "FAILED"
        else -> "PENDING"
    }
}
object BinanceSigning {
    fun hmac(algorithm: String, secret: String, message: String): String {
        val mac = Mac.getInstance(algorithm)
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), algorithm))
        return mac.doFinal(message.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
    fun pay(secret: String, timestamp: String, nonce: String, body: String): String =
        hmac("HmacSHA512", secret, "$timestamp\n$nonce\n$body\n").uppercase()
    fun payUrl(path: String): String {
        require(path in setOf(
            "/binancepay/openapi/user/c2c/parseQr",
            "/binancepay/openapi/user/c2c/confirmPayment",
            "/binancepay/openapi/user/c2c/queryPaymentStatus",
            "/binancepay/openapi/user/c2c/createReceive"
        )) { "Unsupported Binance API path." }
        return "https://bpay.binanceapi.com$path"
    }
}
