package com.tradershohan.pocketpay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.json.JSONArray
import java.math.BigDecimal
import java.net.Proxy
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class Credentials(val apiKey: String, val secret: String)
data class ParsedQr(val checkoutId: String, val bizType: String, val payee: String,
    val currency: String, val preset: BigDecimal?, val description: String)
data class PaymentResult(val orderId: String, val status: String)
data class ReceiveCode(val content: String, val link: String)
data class Asset(val name: String, val free: String, val locked: String)
class BinanceError(val httpStatus: Int, message: String): Exception(message)
/** Every call is on-device. No Cloud worker, connector, relay, proxy or WebView. */
class BinanceClient(private val credentials: () -> Credentials) {
    private val http = OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS).build()
    private val random = SecureRandom()
    private val media = "application/json; charset=utf-8".toMediaType()
    private suspend fun post(path: String, payload: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val creds = credentials()
        require(creds.apiKey.isNotBlank() && creds.secret.isNotBlank()) { "Save your Binance keys in Settings first." }
        val body = payload.toString()
        val timestamp = System.currentTimeMillis().toString()
        val nonce = ByteArray(16).also { random.nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val request = Request.Builder().url(BinanceSigning.payUrl(path)).post(body.toRequestBody(media))
            .header("BinancePay-Timestamp", timestamp).header("BinancePay-Nonce", nonce)
            .header("BinancePay-Certificate-SN", creds.apiKey)
            .header("BinancePay-Signature", BinanceSigning.pay(creds.secret, timestamp, nonce, body))
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (response.code in 300..399) throw BinanceError(response.code, "Binance redirect rejected.")
            if (response.code == 451) throw BinanceError(451, "Binance blocks this phone's current network or region (451).")
            val obj = runCatching { JSONObject(text) }.getOrNull()
            if (!response.isSuccessful || obj?.optString("status") != "SUCCESS") {
                val detail = obj?.optString("errorMessage")?.takeIf { it.isNotBlank() }
                    ?: obj?.optString("code")?.takeIf { it.isNotBlank() } ?: "Non-JSON response"
                throw BinanceError(response.code, "Binance HTTP ${response.code}: $detail")
            }
            obj.getJSONObject("data")
        }
    }
    suspend fun parse(raw: String): ParsedQr {
        require(raw.length in 4..2000) { "Paste a Binance QR link or upload a QR image." }
        val d = post("/binancepay/openapi/user/c2c/parseQr", JSONObject().put("rawQr", raw))
        return ParsedQr(d.getString("checkoutId"), d.optString("bizType").ifBlank { "C2C_QR_CODE" },
            d.optString("nickname"), d.optString("currency").ifBlank { "USDT" },
            if (d.optBoolean("hasPresetAmount")) d.optString("amount").toBigDecimalOrNull() else null,
            d.optString("description"))
    }
    suspend fun confirm(qr: ParsedQr, amount: BigDecimal): PaymentResult {
        val d = post("/binancepay/openapi/user/c2c/confirmPayment", JSONObject()
            .put("checkoutId", qr.checkoutId).put("bizType", qr.bizType)
            .put("currency", "USDT").put("amount", amount))
        return PaymentResult(d.optString("payOrderId"), PaymentRules.sendStatus(d.optString("status").ifBlank { "SUCCESS" }))
    }
    suspend fun query(id: String, bizType: String): String = PaymentRules.sendStatus(post(
        "/binancepay/openapi/user/c2c/queryPaymentStatus",
        JSONObject().put("payOrderId", id).put("bizType", bizType)).optString("status"))
    suspend fun receive(amount: BigDecimal, note: String): ReceiveCode {
        require(note.length <= 120) { "Description is too long." }
        val d = post("/binancepay/openapi/user/c2c/createReceive", JSONObject()
            .put("currency", "USDT").put("amount", amount.toPlainString()).put("description", note))
        val link = d.optString("shareLink")
        val content = d.optString("qrContent").ifBlank { link }
        require(content.isNotBlank()) { "Binance returned no QR content." }
        return ReceiveCode(content, link)
    }
    /** SAPI may need separate permissions; a balance failure does not disable Pay C2C. */
    suspend fun balance(): List<Asset> = withContext(Dispatchers.IO) {
        val c = credentials()
        require(c.apiKey.isNotBlank() && c.secret.isNotBlank()) { "Save your Binance keys first." }
        val timeRequest = Request.Builder().url("https://api.binance.com/api/v3/time").get().build()
        val timestamp = http.newCall(timeRequest).execute().use { r ->
            require(r.isSuccessful) { "Binance time sync failed (HTTP ${r.code})." }
            JSONObject(r.body?.string().orEmpty()).getLong("serverTime")
        }
        val query = "recvWindow=10000&timestamp=$timestamp"
        val sig = BinanceSigning.hmac("HmacSHA256", c.secret, query)
        val req = Request.Builder().url("https://api.binance.com/sapi/v1/asset/get-funding-asset?$query&signature=$sig")
            .header("X-MBX-APIKEY", c.apiKey).post(ByteArray(0).toRequestBody(null)).build()
        http.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) {
                val msg = runCatching { JSONObject(text).optString("msg") }.getOrNull().orEmpty()
                throw BinanceError(r.code, "Funding balance HTTP ${r.code}: ${msg.ifBlank { "Check SAPI permissions and authorized IP." }}")
            }
            val a = JSONArray(text)
            (0 until a.length()).map { i ->
                val d = a.getJSONObject(i)
                Asset(d.optString("asset"), d.optString("free", "0"), d.optString("locked", "0"))
            }
        }
    }
}
