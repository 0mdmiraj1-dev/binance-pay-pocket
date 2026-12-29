package com.tradershohan.pocketpay
import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.File

data class PaidInfo(val amount: String, val receiver: String, val orderId: String, val time: String)
class AppModel(application: Application): AndroidViewModel(application) {
    private val store=SecureStore(application)
    private val cloud=CloudClient(store)
    private val updates=UpdateClient(application)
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
    var previewing by mutableStateOf(false); private set
    var previewError by mutableStateOf<String?>(null); private set
    var received by mutableStateOf<ReceiveCode?>(null); private set
    var hasKeys by mutableStateOf(false); private set
    var sentToday by mutableStateOf("0.00"); private set
    var paid by mutableStateOf<PaidInfo?>(null); private set
    var processing by mutableStateOf<PaidInfo?>(null); private set
    var processingHidden by mutableStateOf(false); private set
    var release by mutableStateOf<Release?>(null); private set
    var downloadProgress by mutableStateOf(0f); private set
    var updateFile by mutableStateOf<File?>(null); private set
    val version: String = BuildConfig.VERSION_NAME
    private var parsedRaw=""
    private var previewJob: Job?=null
    init { viewModelScope.launch {
        try { signedIn=cloud.restore(); if(signedIn) { hasKeys=creds().apiKey.isNotBlank(); reload(); runCatching { syncJournal(); recheck() } } }
        catch(e: Exception) { cloud.clearSession(); signedIn=false; notify(e.message ?: "Sign in again.", FeedbackKind.ERROR) }
        finally { ready=true }
        // A failed update check must never get in the way of the app.
        runCatching { release=updates.newer() }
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
            clearPreview(); received=null; sentToday="0.00"; paid=null; processing=null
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
        hasKeys=true; assets=emptyList(); balanceLoaded=false; notify("Keys imported and saved securely on this phone.", FeedbackKind.SUCCESS)
    }
    fun removeKeys()=action(Operation.REMOVE_KEYS) { store.remove("keys:${uid()}"); hasKeys=false; assets=emptyList(); balanceLoaded=false; clearPreview(); notify("Device keys removed.", FeedbackKind.INFO) }
    fun balance()=action(Operation.BALANCE) { assets=binance.balance(); balanceLoaded=true }
    fun refresh()=action(Operation.REFRESH) { syncJournal(); reload(); recheck() }
    /** Asks Binance again about recent sent payments that are still processing, or were marked failed too early. */
    private suspend fun recheck() {
        if(!hasKeys) return
        val since=java.time.Instant.now().minusSeconds(24*3600)
        val pending=orders.filter { o -> o.direction=="send" && o.payOrderId.isNotBlank() && (o.status=="INITIAL" || o.status=="FAILED") &&
            runCatching { java.time.OffsetDateTime.parse(o.created).toInstant().isAfter(since) }.getOrDefault(false) }.take(10)
        var changed=false
        for(order in pending) {
            val outcome=runCatching { binance.query(order.payOrderId,order.bizType) }.getOrDefault("PROCESSING")
            if(outcome=="PAID" || (outcome=="FAILED" && order.status=="INITIAL")) {
                if(runCatching { cloud.update(order.id,JSONObject().put("status",outcome)) }.isSuccess) changed=true
            }
        }
        if(changed) reload()
    }

    fun clearPreview() { previewJob?.cancel(); previewJob=null; previewing=false; parsed=null; parsedRaw=""; previewError=null }
    fun isPreviewOf(raw: String)=parsed!=null && parsedRaw==raw.trim()
    /** Runs on its own so a newer link always replaces an older, slower answer. */
    fun preview(raw: String) {
        val text=raw.trim()
        if(isPreviewOf(text) || activeOperation==Operation.PAY) return
        clearPreview()
        if(!hasKeys) { previewError="Add your Binance keys in Settings first."; return }
        previewing=true
        var job: Job?=null
        job=viewModelScope.launch {
            try { val qr=binance.parse(text); if(previewJob===job) { parsed=qr; parsedRaw=text } }
            catch(e: CancellationException) { throw e }
            catch(e: Exception) { if(previewJob===job) previewError=e.message ?: "This QR could not be read." }
            finally { if(previewJob===job) previewing=false }
        }
        previewJob=job
    }
    private fun journalName()="journal:${uid()}"
    private suspend fun syncJournal() {
        val raw=store.read(journalName()) ?: return
        val d=JSONObject(raw)
        val id=d.getString("id")
        val orderId=d.optString("orderId")
        val saved=d.optString("status")
        if(saved=="PAID" || saved=="FAILED") {
            val fields=JSONObject().put("status",saved); if(orderId.isNotBlank()) fields.put("pay_order_id",orderId)
            cloud.update(id,fields); store.remove(journalName()); return
        }
        if(PaymentRules.journalAction(orderId)==PaymentRules.JournalAction.CLEAR) {
            runCatching { cloud.update(id,JSONObject().put("status","FAILED")) }
            store.remove(journalName())
            return
        }
        // Binance has the payment: save its ID so later checks can settle it. Still processing keeps the record as it is.
        val outcome=runCatching { binance.query(orderId,d.getString("bizType")) }.getOrDefault("PROCESSING")
        val fields=JSONObject().put("pay_order_id",orderId); if(outcome!="PROCESSING") fields.put("status",outcome)
        cloud.update(id,fields)
        store.remove(journalName())
    }
    fun pay(raw: String,amountText: String)=action(Operation.PAY) {
        val qr=PaymentRules.previewForPayment(raw,parsedRaw,parsed)
        syncJournal()
        val amount=PaymentRules.amount(amountText)
        PaymentRules.checkQr(qr.currency,amount,qr.preset)
        PaymentRules.check(amount,cloud.usedToday("send"))
        // Held as INITIAL (shown as Processing) while Binance works on it; still counted in today's limit.
        val id=cloud.reserve(amount,"send",qr.description,qr,"INITIAL")
        val journal=JSONObject().put("id",id).put("bizType",qr.bizType)
        store.write(journalName(),journal.toString())
        val result=try { binance.confirm(qr,amount) } catch(e: Exception) {
            journal.put("status","FAILED"); store.write(journalName(),journal.toString())
            runCatching { cloud.update(id,JSONObject().put("status","FAILED")); store.remove(journalName()) }
            runCatching { reload() }
            notify("Payment failed. ${e.message.orEmpty()} No retry was made — if money left your wallet, check Binance history before paying again.", FeedbackKind.WARNING)
            return@action
        }
        // Without a payment ID a processing answer can never be checked again, so it cannot stay open.
        val outcome=if(result.status=="PROCESSING" && result.orderId.isBlank()) "FAILED" else result.status
        journal.put("orderId",result.orderId).put("status",outcome)
        store.write(journalName(),journal.toString())
        runCatching {
            val fields=JSONObject(); if(outcome!="PROCESSING") fields.put("status",outcome)
            if(result.orderId.isNotBlank()) fields.put("pay_order_id",result.orderId)
            cloud.update(id,fields); store.remove(journalName())
        }
        clearPreview(); runCatching { reload() }
        val info=PaidInfo(amount.toPlainString(),qr.payee,result.orderId,java.time.Instant.now().toString())
        when(outcome) {
            "PAID" -> paid=info
            "PROCESSING" -> watch(id,result.orderId,qr.bizType,info)
            else -> notify(if(result.status=="PROCESSING") "Binance gave no payment ID, so this payment is saved as Failed. Check Binance history before paying again."
                else "Binance did not complete this payment. It is saved as Failed.", if(result.status=="PROCESSING") FeedbackKind.WARNING else FeedbackKind.ERROR)
        }
    }
    /** Keeps asking Binance for the result of a processing payment. Only reads status; the payment is never sent again. */
    private fun watch(id: String,orderId: String,bizType: String,info: PaidInfo) {
        val owner=uid()
        processing=info; processingHidden=false
        viewModelScope.launch {
            var outcome="PROCESSING"
            for(wait in PaymentRules.pollDelays()) {
                delay(wait)
                if(cloud.session?.userId!=owner) return@launch
                outcome=runCatching { binance.query(orderId,bizType) }.getOrDefault("PROCESSING")
                if(outcome!="PROCESSING") break
            }
            if(cloud.session?.userId!=owner) return@launch
            if(outcome!="PROCESSING") runCatching { cloud.update(id,JSONObject().put("status",outcome)) }
            runCatching { reload() }
            if(processing===info) processing=null
            when(outcome) {
                "PAID" -> paid=info.copy(time=java.time.Instant.now().toString())
                "FAILED" -> notify("Binance reports this ${info.amount} USDT payment as failed.", FeedbackKind.ERROR)
                else -> notify("Still processing — check Orders shortly.", FeedbackKind.INFO)
            }
        }
    }
    fun hideProcessing() { processingHidden=true }
    fun dismissPaid() { paid=null }
    fun createReceive(amountText: String,note: String)=action(Operation.RECEIVE) {
        val amount=PaymentRules.receiveAmount(amountText)
        received=null
        val code=binance.receive(amount,note.trim())
        received=code
        try {
            val id=cloud.reserve(amount,"receive",note.trim())
            cloud.update(id,JSONObject().put("qr_content",code.content).put("checkout_url",code.link))
            reload()
        } catch(e: Exception) { notify("QR created, but history could not be saved: ${e.message}", FeedbackKind.ERROR) }
    }
    fun refreshOrder(order: Order)=action(Operation.ORDER) {
        require(order.direction=="send" && order.payOrderId.isNotBlank()) { "Only sent payments with a Binance payment ID can be checked." }
        val outcome=binance.query(order.payOrderId,order.bizType)
        if(outcome=="PROCESSING") { notify("Binance is still processing this payment."); return@action }
        cloud.update(order.id,JSONObject().put("status",outcome)); reload()
        notify(if(outcome=="PAID") "Binance confirms this payment is paid." else "Binance reports this payment as failed.", UiState.paymentKind(outcome))
    }
    fun deleteOrder(order: Order)=action(Operation.DELETE) {
        require(PaymentRules.canDelete(order.status)) { "Paid records stay in history and cannot be deleted." }
        cloud.delete(order.id); reload(); notify("Record deleted.", FeedbackKind.SUCCESS)
    }
    fun saveReceipt(order: Order,asPdf: Boolean)=action(Operation.EXPORT) {
        val where=withContext(Dispatchers.IO) { Receipts.save(getApplication(),order,asPdf) }
        notify(where, FeedbackKind.SUCCESS)
    }
    fun shareReceipt(order: Order,start: (Intent)->Unit)=action(Operation.EXPORT) {
        start(withContext(Dispatchers.IO) { Receipts.shareIntent(getApplication(),order) })
    }
    fun checkUpdate()=action(Operation.UPDATE_CHECK) {
        release=updates.newer()
        if(release==null) notify("You have the latest version (v$version).", FeedbackKind.SUCCESS)
    }
    fun dismissUpdate() { release=null; updateFile=null }
    fun canInstallUpdates()=updates.canInstall()
    fun installPermissionIntent()=updates.permissionIntent()
    fun installIntent(file: File)=updates.installIntent(file)
    fun downloadUpdate()=action(Operation.UPDATE_DOWNLOAD) {
        val target=release ?: return@action
        downloadProgress=0f
        updateFile=updates.download(target) { downloadProgress=it }
    }
}
