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
    var activeOperation by mutableStateOf<Operation?>(null); private set
    val busy get() = activeOperation != null
    var feedback by mutableStateOf<List<Feedback>>(emptyList()); private set
    private var nextFeedbackId = 0L
    var balanceLoaded by mutableStateOf(false); private set
    var historyLoading by mutableStateOf(false); private set
    var historyLoaded by mutableStateOf(false); private set
    fun notify(text: String, kind: FeedbackKind = FeedbackKind.INFO) {
        feedback = feedback + Feedback(++nextFeedbackId, kind, text)
    }
    fun dismissFeedback(id: Long) { feedback = UiState.consume(feedback, id) }
    var orders by mutableStateOf<List<Order>>(emptyList()); private set
    var assets by mutableStateOf<List<Asset>>(emptyList()); private set
    var parsed by mutableStateOf<ParsedQr?>(null); private set
    var received by mutableStateOf<ReceiveCode?>(null); private set
    var hasKeys by mutableStateOf(false); private set
    var sentToday by mutableStateOf("0.00"); private set
    private var parsedRaw=""
    init { viewModelScope.launch {
        try { signedIn=cloud.restore(); if(signedIn) { hasKeys=creds().apiKey.isNotBlank(); reload() } }
        catch(e: Exception) { cloud.clearSession(); signedIn=false; notify(e.message ?: "Sign in again.", FeedbackKind.ERROR) }
        finally { ready=true }
    } }
    private fun action(operation: Operation, block: suspend () -> Unit) {
        if(busy || !ready) return
        activeOperation=operation
        viewModelScope.launch {
            try { block() }
            catch(e: CancellationException) { throw e }
            catch(e: Exception) { notify(e.message ?: "Request failed.", FeedbackKind.ERROR) }
            finally { activeOperation=null }
        }
    }
    private suspend fun reload() {
        historyLoading=true
        try { orders=cloud.orders(); sentToday=cloud.usedToday("send").toPlainString(); historyLoaded=true }
        finally { historyLoading=false }
    }
    fun authenticate(email: String,password: String,signup: Boolean)=action(if(signup) Operation.SIGN_UP else Operation.SIGN_IN) {
        require(email.contains("@") && password.length>=6) { "Enter a valid email and password (6+ characters)." }
        if(signup && !cloud.signup(email.trim(),password)) { notify("Check your email to confirm your account, then sign in."); return@action }
        if(!signup) cloud.login(email.trim(),password)
        signedIn=true; hasKeys=creds().apiKey.isNotBlank(); reload()
    }
    fun logout()=action(Operation.SIGN_OUT) {
        try { cloud.logout() } finally {
            signedIn=false; hasKeys=false; orders=emptyList(); assets=emptyList(); balanceLoaded=false; historyLoaded=false; feedback=emptyList()
            parsed=null; parsedRaw=""; received=null; sentToday="0.00"
        }
    }
    fun saveKeys(apiKey: String,secret: String)=action(Operation.SAVE_KEYS) {
        require(apiKey.trim().length>=10 && secret.trim().length>=10) { "Enter both complete Binance credentials." }
        store.write("keys:${uid()}",JSONObject().put("apiKey",apiKey.trim()).put("secret",secret.trim()).toString())
        hasKeys=true; notify("Keys saved securely on this phone only.", FeedbackKind.SUCCESS)
    }
    fun importKeys()=action(Operation.IMPORT_KEYS) {
        val owner=uid()
        val c=cloud.importKeys()
        require(c.apiKey.length>=10 && c.secret.length>=10) { "The keys saved in your web account look incomplete." }
        require(owner==uid()) { "Account changed during import. Try again." }
        store.write("keys:$owner",JSONObject().put("apiKey",c.apiKey).put("secret",c.secret).toString())
        hasKeys=true; assets=emptyList(); balanceLoaded=false; notify("Keys imported from your account and saved securely on this phone.", FeedbackKind.SUCCESS)
    }
    fun removeKeys()=action(Operation.REMOVE_KEYS) { store.remove("keys:${uid()}"); hasKeys=false; assets=emptyList(); balanceLoaded=false; notify("Device keys removed.", FeedbackKind.INFO) }
    fun balance()=action(Operation.BALANCE) { assets=binance.balance(); balanceLoaded=true; notify("Funding balance loaded directly from Binance.", FeedbackKind.SUCCESS) }
    fun refresh()=action(Operation.REFRESH) { syncJournal(); reload() }
    fun clearPreview() { parsed=null; parsedRaw="" }
    fun preview(raw: String)=action(Operation.PREVIEW) { parsed=null; parsedRaw=""; val qr=binance.parse(raw.trim()); parsed=qr; parsedRaw=raw.trim() }
    private fun journalName()="journal:${uid()}"
    private suspend fun syncJournal() {
        val raw=store.read(journalName()) ?: return
        val d=JSONObject(raw)
        val id=d.getString("id")
        val orderId=d.optString("orderId")
        if(PaymentRules.journalAction(orderId)==PaymentRules.JournalAction.CLEAR) {
            runCatching { cloud.update(id,JSONObject().put("status","FAILED")) }
            store.remove(journalName())
            notify("Earlier unresolved payment record cleared; you can pay again.", FeedbackKind.INFO)
            return
        }
        val status=binance.query(orderId,d.getString("bizType"))
        cloud.update(id,JSONObject().put("pay_order_id",orderId).put("status",status))
        store.remove(journalName())
    }
    fun pay(raw: String,amountText: String)=action(Operation.PAY) {
        val qr=PaymentRules.previewForPayment(raw,parsedRaw,parsed)
        syncJournal()
        val amount=PaymentRules.amount(amountText)
        PaymentRules.checkQr(qr.currency,amount,qr.preset)
        PaymentRules.check(amount,cloud.usedToday("send"))
        val id=cloud.reserve(amount,"send",qr.description,qr)
        val journal=JSONObject().put("id",id).put("bizType",qr.bizType)
        store.write(journalName(),journal.toString())
        val result=try { binance.confirm(qr,amount) } catch(e: Exception) {
            notify("Payment result is unknown; no automatic retry. Check Binance history. ${e.message.orEmpty()}", FeedbackKind.WARNING)
            reload(); return@action
        }
        journal.put("orderId",result.orderId).put("status",result.status)
        store.write(journalName(),journal.toString())
        try {
            cloud.update(id,JSONObject().put("pay_order_id",result.orderId).put("status",result.status))
            if(result.orderId.isNotBlank() || result.status!="PENDING") store.remove(journalName())
        } catch(e: Exception) {
            notify("Binance returned ${result.status}; history sync needs retry. Do not pay again.", FeedbackKind.WARNING)
            clearPreview(); return@action
        }
        clearPreview(); reload(); notify("Binance payment status: ${result.status}.", UiState.paymentKind(result.status))
    }
    fun createReceive(amountText: String,note: String)=action(Operation.RECEIVE) {
        val amount=PaymentRules.amount(amountText); PaymentRules.check(amount,cloud.usedToday("receive"))
        received=null
        val code=binance.receive(amount,note.trim())
        received=code
        try {
            val id=cloud.reserve(amount,"receive",note.trim())
            cloud.update(id,JSONObject().put("qr_content",code.content).put("checkout_url",code.link))
            reload(); notify("Receive QR created. Its receipt status is not automatically verified.", FeedbackKind.INFO)
        } catch(e: Exception) { notify("Binance created the QR, but Cloud history could not be saved: ${e.message}", FeedbackKind.WARNING) }
    }
    fun refreshOrder(order: Order)=action(Operation.ORDER) {
        require(order.direction=="send" && order.payOrderId.isNotBlank()) { "Only send orders with a Binance payment ID can be queried." }
        val status=binance.query(order.payOrderId,order.bizType)
        cloud.update(order.id,JSONObject().put("status",status)); reload(); notify("Binance status: $status.", UiState.paymentKind(status))
    }
}
