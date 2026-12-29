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
    /**
     * Owner's rule: Paid on a success answer, Failed only when Binance says it failed.
     * Anything else means Binance is still processing and must be checked again, never treated as failed.
     */
    fun sendOutcome(raw: String): String = when (raw.trim().uppercase()) {
        "SUCCESS", "PAID", "COMPLETED" -> "PAID"
        "FAILED", "FAIL", "CLOSED", "CANCELED", "CANCELLED", "EXPIRED" -> "FAILED"
        else -> "PROCESSING"
    }
    /** Waits between status checks of a processing payment: every 5s for 30s, then every 10s, 120s in total. */
    fun pollDelays(): List<Long> = List(6) { 5_000L } + List(9) { 10_000L }
    /** Owner's rule: Paid records stay in history forever; only unpaid ones may be deleted. */
    fun canDelete(status: String): Boolean = status in setOf("PENDING", "FAILED", "EXPIRED", "CANCELED")
    /** Receiving has no limit; only the amount format is checked. */
    fun receiveAmount(text: String): BigDecimal = amount(text)
    /** Whether typed or pasted text is complete enough to preview automatically. */
    fun looksLikeQr(raw: String): Boolean {
        val text = raw.trim()
        return text.length in 12..2000 && text.none { it.isWhitespace() }
    }
    /** Receive requests keep Binance's own state, so they can stay Pending. */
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
/** In-app update rules: versions, the release file name and where an APK may be downloaded from. */
object Updates {
    const val REPOSITORY = "0mdmiraj1-dev/binance-pay-pocket"
    const val LATEST_URL = "https://api.github.com/repos/$REPOSITORY/releases/latest"
    private val hosts = setOf("api.github.com", "github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")
    fun parse(version: String): List<Int>? {
        val parts = version.trim().removePrefix("v").removePrefix("V").split(".")
        if (parts.size != 3) return null
        return parts.map { it.toIntOrNull()?.takeIf { n -> n in 0..9999 } ?: return null }
    }
    fun isNewer(latest: String, current: String): Boolean {
        val a = parse(latest) ?: return false
        val b = parse(current) ?: return false
        for (i in 0..2) if (a[i] != b[i]) return a[i] > b[i]
        return false
    }
    fun assetName(version: String): String = "pocketpay_v${version.trim().removePrefix("v")}_release.apk"
    fun allowedDownload(url: String): Boolean = try {
        val uri = java.net.URI(url)
        uri.scheme == "https" && uri.host in hosts && uri.userInfo == null && (uri.port == -1 || uri.port == 443)
    } catch (e: Exception) { false }
}
