package com.tradershohan.pocketpay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.json.JSONArray
import java.math.BigDecimal
import java.time.Instant
import java.util.concurrent.TimeUnit

data class Session(val access: String, val refresh: String, val userId: String, val expiry: Long)
data class Order(val id: String, val amount: String, val direction: String, val status: String,
    val description: String, val created: String, val payOrderId: String, val bizType: String, val receiver: String = "")
/** Cloud Auth + PostgREST, plus the one-time signed-in key import. It never sends Binance requests. */
class CloudClient(private val store: SecureStore) {
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(30, TimeUnit.SECONDS).build()
    private val refreshLock = Mutex()
    var session: Session? = null; private set
    private val media = "application/json".toMediaType()
    private fun persist(d: JSONObject) {
        val user = d.getJSONObject("user").getString("id")
        val expiry = System.currentTimeMillis() / 1000 + d.optLong("expires_in", 3600)
        session = Session(d.getString("access_token"), d.getString("refresh_token"), user, expiry)
        store.write("session", JSONObject().put("access", session!!.access).put("refresh", session!!.refresh)
            .put("user", user).put("expiry", expiry).toString())
    }
    suspend fun restore(): Boolean {
        val raw = store.read("session") ?: return false
        val d = JSONObject(raw)
        session = Session(d.getString("access"),d.getString("refresh"),d.getString("user"),d.getLong("expiry"))
        val user = JSONObject(request("GET", "/auth/v1/user", authenticated = true)).getString("id")
        require(user == session!!.userId) { "Stored session user mismatch." }
        return true
    }
    suspend fun login(email: String, password: String) {
        persist(JSONObject(request("POST", "/auth/v1/token", JSONObject().put("email",email).put("password",password),
            mapOf("grant_type" to "password"))))
    }
    suspend fun signup(email: String, password: String): Boolean {
        val d = JSONObject(request("POST", "/auth/v1/signup", JSONObject().put("email",email).put("password",password)))
        if (d.optString("access_token").isNotBlank()) { persist(d); return true }
        return false
    }
    suspend fun logout() {
        try { request("POST", "/auth/v1/logout", JSONObject(), authenticated = true) }
        finally { session = null; store.remove("session") }
    }
    fun clearSession() { session = null; store.remove("session") }
    private suspend fun token(): String = refreshLock.withLock {
        var s = session ?: error("Sign in first.")
        if (s.expiry <= System.currentTimeMillis()/1000 + 60) {
            val d = JSONObject(request("POST", "/auth/v1/token", JSONObject().put("refresh_token",s.refresh),
                mapOf("grant_type" to "refresh_token")))
            persist(d); s = session!!
        }
        s.access
    }
    private suspend fun request(method: String, path: String, body: JSONObject? = null,
        query: Map<String,String> = emptyMap(), authenticated: Boolean = false, representation: Boolean = false): String {
        val bearer = if (authenticated) token() else null
        return withContext(Dispatchers.IO) {
            val url = (CloudConfig.URL + path).toHttpUrl().newBuilder()
            query.forEach { (k,v) -> url.addQueryParameter(k,v) }
            val b = Request.Builder().url(url.build()).header("apikey",CloudConfig.PUBLISHABLE_KEY)
            if (bearer != null) b.header("Authorization","Bearer $bearer")
            if (representation) b.header("Prefer","return=representation")
            b.method(method, if (method == "GET") null else (body?.toString() ?: "{}").toRequestBody(media))
            http.newCall(b.build()).execute().use { r ->
                val text = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    val d = runCatching { JSONObject(text) }.getOrNull()
                    val detail = d?.optString("msg")?.takeIf { it.isNotBlank() }
                        ?: d?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: d?.optString("error_description")?.takeIf { it.isNotBlank() } ?: "Request rejected"
                    error("Lovable Cloud HTTP ${r.code}: $detail")
                }
                text
            }
        }
    }
    /** Downloads the keys saved in the owner's web account. Fixed HTTPS address, own sign-in token, no redirects. */
    suspend fun importKeys(): Credentials {
        val bearer = token()
        return withContext(Dispatchers.IO) {
            val req = Request.Builder().url(CloudConfig.IMPORT_URL).header("Authorization","Bearer $bearer")
                .header("Accept","application/json").post("{}".toRequestBody(media)).build()
            http.newCall(req).execute().use { r ->
                val d = runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull()
                val code = d?.optString("error").orEmpty()
                when {
                    r.isSuccessful && d != null -> Credentials(d.getString("apiKey").trim(), d.getString("secret").trim())
                    r.code == 404 && code == "no_credentials" -> error("No Binance keys are saved in your web account yet. Save them in the web app Settings first.")
                    r.code == 401 && code == "unauthorized" -> error("Sign out and sign in again, then retry the import.")
                    else -> error("Key import is not available (HTTP ${r.code}). Publish the latest web app, then try again.")
                }
            }
        }
    }
    private fun userId(): String = session?.userId ?: error("Sign in first.")
    suspend fun orders(): List<Order> {
        val a = JSONArray(request("GET","/rest/v1/payments", query = mapOf(
            "select" to "id,amount,direction,status,description,created_at,pay_order_id,biz_type,receiver",
            "user_id" to "eq.${userId()}", "status" to "neq.INITIAL", "order" to "created_at.desc", "limit" to "100"), authenticated = true))
        return (0 until a.length()).map { i -> val d=a.getJSONObject(i)
            Order(d.getString("id"),d.getString("amount"),d.getString("direction"),d.getString("status"),
                d.optString("description"),d.getString("created_at"),d.optString("pay_order_id").takeUnless { it == "null" }.orEmpty(),
                d.optString("biz_type").takeUnless { it == "null" }.orEmpty(),
                d.optString("receiver").takeUnless { it == "null" }.orEmpty()) }
    }
    suspend fun usedToday(direction: String): BigDecimal {
        var total=BigDecimal.ZERO; var offset=0
        while (true) {
            val a=JSONArray(request("GET","/rest/v1/payments",query=mapOf(
                "select" to "amount", "user_id" to "eq.${userId()}","direction" to "eq.$direction",
                "status" to "in.(INITIAL,PENDING,PAID)", "created_at" to "gte.${PaymentRules.utcStart()}",
                "order" to "created_at.asc,id.asc", "limit" to "500", "offset" to offset.toString()),authenticated=true))
            for(i in 0 until a.length()) total+=a.getJSONObject(i).getString("amount").toBigDecimal()
            if(a.length()<500) return total
            offset+=500
        }
    }
    suspend fun reserve(amount: BigDecimal, direction: String, note: String, qr: ParsedQr? = null, status: String = "PENDING"): String {
        val d=JSONObject().put("user_id",userId()).put("merchant_trade_no","A"+java.util.UUID.randomUUID().toString().replace("-",""))
            .put("amount",amount).put("currency","USDT").put("description",note.take(120))
            .put("direction",direction).put("status",status)
        if(qr!=null) d.put("receiver",qr.payee).put("biz_type",qr.bizType)
        val a=JSONArray(request("POST","/rest/v1/payments",d,authenticated=true,representation=true))
        return a.getJSONObject(0).getString("id")
    }
    suspend fun update(id: String, fields: JSONObject) {
        fields.put("updated_at",Instant.now().toString())
        val a=JSONArray(request("PATCH","/rest/v1/payments",fields,
            mapOf("id" to "eq.$id","user_id" to "eq.${userId()}"),true,true))
        require(a.length()==1) { "Payment history update did not match a record." }
    }
    /** The database refuses Paid records, so a refusal leaves nothing deleted. */
    suspend fun delete(id: String) {
        val a=JSONArray(request("DELETE","/rest/v1/payments",null,
            mapOf("id" to "eq.$id","user_id" to "eq.${userId()}"),true,true))
        require(a.length()==1) { "This record cannot be deleted. Paid records stay in history." }
    }
}
