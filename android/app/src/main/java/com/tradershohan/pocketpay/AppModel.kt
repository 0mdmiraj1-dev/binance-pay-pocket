package com.tradershohan.pocketpay
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
class AppModel(application: Application): AndroidViewModel(application) {
    private val store=SecureStore(application)
    private val cloud=CloudClient(store)
    private fun uid()=cloud.session?.userId ?: error("Sign in first.")
    private fun creds(): Credentials {
        val d=JSONObject(store.read("keys:${uid()}") ?: "{}")
        return Credentials(d.optString("apiKey"),d.optString("secret"))
    }
    private val binance=BinanceClient(::creds)
    var signedIn by mutableStateOf(false); private set
    var ready by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var message by mutableStateOf(""); private set
    var orders by mutableStateOf<List<Order>>(emptyList()); private set
    var assets by mutableStateOf<List<Asset>>(emptyList()); private set
    var parsed by mutableStateOf<ParsedQr?>(null); private set
    var received by mutableStateOf<ReceiveCode?>(null); private set
    var hasKeys by mutableStateOf(false); private set
    var sentToday by mutableStateOf("0.00"); private set
    private var parsedRaw=""
    init { viewModelScope.launch {
        try { signedIn=cloud.restore(); if(signedIn) { hasKeys=creds().apiKey.isNotBlank(); reload() } }
        catch(e: Exception) { cloud.clearSession(); signedIn=false; message=e.message ?: "Sign in again." }
        finally { ready=true }
    } }
    private fun action(block: suspend () -> Unit) {
        if(busy || !ready) return
        busy=true; message=""
        viewModelScope.launch {
            try { block() }
            catch(e: CancellationException) { throw e }
            catch(e: Exception) { message=e.message ?: "Request failed." }
            finally { busy=false }
        }
    }
    private suspend fun reload() { orders=cloud.orders(); sentToday=cloud.usedToday("send").toPlainString() }
    fun authenticate(email: String,password: String,signup: Boolean)=action {
        require(email.contains("@") && password.length>=6) { "Enter a valid email and password (6+ characters)." }
        if(signup && !cloud.signup(email.trim(),password)) { message="Check your email to confirm your account, then sign in."; return@action }
        if(!signup) cloud.login(email.trim(),password)
        signedIn=true; hasKeys=creds().apiKey.isNotBlank(); reload()
    }
    fun logout()=action {
        try { cloud.logout() } finally {
            signedIn=false; hasKeys=false; orders=emptyList(); assets=emptyList()
            parsed=null; parsedRaw=""; received=null; sentToday="0.00"
        }
    }
    fun saveKeys(apiKey: String,secret: String)=action {
        require(apiKey.trim().length>=10 && secret.trim().length>=10) { "Enter both complete Binance credentials." }
        store.write("keys:${uid()}",JSONObject().put("apiKey",apiKey.trim()).put("secret",secret.trim()).toString())
        hasKeys=true; message="Keys saved securely on this phone only."
    }
    fun importKeys()=action {
        val owner=uid()
        val c=cloud.importKeys()
        require(c.apiKey.length>=10 && c.secret.length>=10) { "The keys saved in your web account look incomplete." }
        require(owner==uid()) { "Account changed during import. Try again." }
        store.write("keys:$owner",JSONObject().put("apiKey",c.apiKey).put("secret",c.secret).toString())
        hasKeys=true; assets=emptyList(); message="Keys imported from your account and saved securely on this phone."
    }
    fun removeKeys()=action { store.remove("keys:${uid()}"); hasKeys=false; assets=emptyList(); message="Device keys removed." }
    fun balance()=action { assets=binance.balance(); message="Funding balance loaded directly from Binance." }
    fun refresh()=action { syncJournal(); reload() }
    fun clearPreview() { parsed=null; parsedRaw="" }
    fun preview(raw: String)=action { parsed=null; parsedRaw=""; val qr=binance.parse(raw.trim()); parsed=qr; parsedRaw=raw.trim() }
    private fun journalName()="journal:${uid()}"
    private suspend fun syncJournal() {
        val raw=store.read(journalName()) ?: return
        val d=JSONObject(raw)
        val id=d.getString("id")
        val orderId=d.optString("orderId")
        if(orderId.isBlank()) error("An earlier payment has an unknown result. Do not pay again. Check Binance payment history before resolving this record.")
        val status=binance.query(orderId,d.getString("bizType"))
        cloud.update(id,JSONObject().put("pay_order_id",orderId).put("status",status))
        store.remove(journalName())
    }
    fun pay(raw: String,amountText: String)=action {
        require(parsed!=null && parsedRaw==raw.trim()) { "Preview the current QR first." }
        syncJournal()
        val amount=PaymentRules.amount(amountText)
        val qr=binance.parse(raw.trim())
        val previous=parsed!!
        require(qr.checkoutId==previous.checkoutId && qr.payee==previous.payee && qr.currency==previous.currency) {
            "Receiver changed. Preview the QR again."
        }
        PaymentRules.checkQr(qr.currency,amount,qr.preset)
        PaymentRules.check(amount,cloud.usedToday("send"))
        val id=cloud.reserve(amount,"send",qr.description,qr)
        val journal=JSONObject().put("id",id).put("bizType",qr.bizType)
        store.write(journalName(),journal.toString())
        val result=try { binance.confirm(qr,amount) } catch(e: Exception) {
            message="Payment result is unknown; no automatic retry. Check Binance history. ${e.message.orEmpty()}"
            reload(); return@action
        }
        journal.put("orderId",result.orderId).put("status",result.status)
        store.write(journalName(),journal.toString())
        try {
            cloud.update(id,JSONObject().put("pay_order_id",result.orderId).put("status",result.status))
            if(result.orderId.isNotBlank() || result.status!="PENDING") store.remove(journalName())
        } catch(e: Exception) {
            message="Binance returned ${result.status}; history sync needs retry. Do not pay again."
            clearPreview(); return@action
        }
        clearPreview(); reload(); message="Binance payment status: ${result.status}."
    }
    fun createReceive(amountText: String,note: String)=action {
        val amount=PaymentRules.amount(amountText); PaymentRules.check(amount,cloud.usedToday("receive"))
        received=null
        val code=binance.receive(amount,note.trim())
        received=code
        try {
            val id=cloud.reserve(amount,"receive",note.trim())
            cloud.update(id,JSONObject().put("qr_content",code.content).put("checkout_url",code.link))
            reload(); message="Receive QR created. Its receipt status is not automatically verified."
        } catch(e: Exception) { message="Binance created the QR, but Cloud history could not be saved: ${e.message}" }
    }
    fun refreshOrder(order: Order)=action {
        require(order.direction=="send" && order.payOrderId.isNotBlank()) { "Only send orders with a Binance payment ID can be queried." }
        val status=binance.query(order.payOrderId,order.bizType)
        cloud.update(order.id,JSONObject().put("status",status)); reload(); message="Binance status: $status."
    }
}
