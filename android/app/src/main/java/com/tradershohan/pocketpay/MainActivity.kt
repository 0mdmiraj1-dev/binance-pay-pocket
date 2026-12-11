package com.tradershohan.pocketpay
import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
class MainActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFFF0B90B),onPrimary=Color(0xFF181A20),
                background=Color(0xFF181A20),surface=Color(0xFF20232B))) {
                Surface(Modifier.fillMaxSize()) { PocketPay() }
            }
        }
    }
}
@Composable private fun Field(label: String,value: String,change: (String)->Unit,secret: Boolean=false,decimal: Boolean=false) {
    OutlinedTextField(value=value,onValueChange=change,label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true,
        visualTransformation=if(secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=if(secret) KeyboardType.Password else if(decimal) KeyboardType.Decimal else KeyboardType.Text))
}
@Composable private fun PocketPay(model: AppModel=viewModel()) {
    var tab by remember { mutableStateOf("Home") }
    LaunchedEffect(model.signedIn) { tab="Home" }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("PocketPay",style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.primary)
        Text("Native Android · Direct Binance connection",style=MaterialTheme.typography.labelMedium)
        if(model.busy || !model.ready) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(model.message.isNotBlank()) Text(model.message,color=MaterialTheme.colorScheme.primary)
        if(!model.ready) return@Column
        if(!model.signedIn) { Login(model); return@Column }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            listOf("Home","Send","Receive","Orders","Settings").forEach { name ->
                TextButton(onClick={tab=name},enabled=!model.busy,contentPadding=PaddingValues(3.dp)) { Text(name) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            when(tab) {
                "Home" -> {
                    Text("Funding wallet",style=MaterialTheme.typography.titleLarge)
                    Text("Today's sent total: ${model.sentToday} / 100 USDT (UTC)")
                    Button(onClick=model::balance,enabled=!model.busy && model.hasKeys) { Text("Load balance") }
                    model.assets.forEach { Text("${it.name}: ${it.free} available · ${it.locked} locked") }
                    Text("50 USDT per payment · 100 USDT per day")
                    Text("Limits are checked on this device using Cloud records, not tamper-proof or atomic across devices.")
                    Text("Your phone's public IP and API permissions must be accepted by Binance. App login alone does not authorize the API.")
                }
                "Send" -> Send(model)
                "Receive" -> Receive(model)
                "Orders" -> {
                    Text("Payment history",style=MaterialTheme.typography.titleLarge)
                    Button(onClick=model::refresh,enabled=!model.busy) { Text("Refresh and sync") }
                    if(model.orders.isEmpty()) Text("No payment records yet.")
                    model.orders.forEach { order ->
                        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Text("${order.direction.uppercase()} · ${order.amount} USDT · ${order.status}")
                            Text(order.description); Text(order.created)
                            if(order.direction=="send" && order.payOrderId.isNotBlank()) {
                                Text("Binance ID: ${order.payOrderId}")
                                TextButton(onClick={model.refreshOrder(order)},enabled=!model.busy) { Text("Query Binance status") }
                            } else if(order.direction=="receive") Text("Receive status is not automatically verified.")
                            else if(order.status=="PENDING") Text("Unknown result: check Binance history; do not repeat the payment.")
                        } }
                    }
                }
                "Settings" -> Settings(model)
            }
        }
    }
}
@Composable private fun Login(model: AppModel) {
    var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Sign in with your existing Cloud account")
        Field("Email",email,{email=it}); Field("Password",password,{password=it},secret=true)
        Button(onClick={model.authenticate(email,password,false);password=""},enabled=!model.busy) { Text("Sign in") }
        OutlinedButton(onClick={model.authenticate(email,password,true);password=""},enabled=!model.busy) { Text("Create account") }
        Text("If email confirmation is required, confirm the email before signing in.")
    }
}
@Composable private fun Settings(model: AppModel) {
    var api by remember { mutableStateOf("") }; var secret by remember { mutableStateOf("") }
    Text("Device API keys",style=MaterialTheme.typography.titleLarge)
    Text(if(model.hasKeys) "Keys configured for this account on this phone." else "No device keys saved.")
    Button(onClick=model::importKeys,enabled=!model.busy) { Text("Import from my account") }
    Text("Copies the keys saved in your web account to this phone over HTTPS, using your sign-in. Or enter them manually:")
    Field("Binance API key",api,{api=it},secret=true); Field("Binance secret",secret,{secret=it},secret=true)
    Button(onClick={model.saveKeys(api,secret);api="";secret=""},enabled=!model.busy) { Text("Save device keys") }
    OutlinedButton(onClick=model::removeKeys,enabled=!model.busy && model.hasKeys) { Text("Remove device keys") }
    Text("Stored with Android Keystore encryption. Keys are only downloaded when you tap Import; this phone never uploads them.")
    Text("No relay or proxy. Debug APK is for personal testing, not Play Store distribution.")
    OutlinedButton(onClick=model::logout,enabled=!model.busy) { Text("Sign out") }
}
@Composable private fun Send(model: AppModel) {
    var raw by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
    var imageError by remember { mutableStateOf("") }
    val context=LocalContext.current; val scope=rememberCoroutineScope()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null) scope.launch {
            try {
                val text=withContext(Dispatchers.IO) {
                    val bytes=context.contentResolver.openInputStream(uri)?.use { stream ->
                        val output=java.io.ByteArrayOutputStream()
                        val buffer=ByteArray(8192)
                        while(true) {
                            val count=stream.read(buffer)
                            if(count<0) break
                            require(output.size()+count<=16*1024*1024) { "QR image must be under 16 MB." }
                            output.write(buffer,0,count)
                        }
                        output.toByteArray()
                    } ?: error("Cannot read image.")
                    require(bytes.size<=16*1024*1024) { "QR image must be under 16 MB." }
                    val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
                    require(options.outWidth>0 && options.outHeight>0) { "Not a supported image." }
                    var sample=1
                    while(maxOf(options.outWidth,options.outHeight)/sample>2048) sample*=2
                    val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply { inSampleSize=sample })
                        ?: error("Could not decode image.")
                    try {
                        val pixels=IntArray(bitmap.width*bitmap.height); bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
                        val source=RGBLuminanceSource(bitmap.width,bitmap.height,pixels)
                        MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text
                    } finally { bitmap.recycle() }
                }
                raw=text; model.clearPreview(); imageError=""
            } catch(e: Exception) { imageError="QR image could not be read. Try a clearer image or paste the link." }
        }
    }
    Text("Send USDT",style=MaterialTheme.typography.titleLarge)
    Field("QR content or Binance link",raw,{raw=it;model.clearPreview()})
    OutlinedButton(onClick={picker.launch("image/*")},enabled=!model.busy) { Text("Upload QR image") }
    if(imageError.isNotBlank()) Text(imageError)
    Button(onClick={model.preview(raw)},enabled=!model.busy && model.hasKeys) { Text("Preview receiver") }
    LaunchedEffect(model.parsed) { model.parsed?.preset?.let { amount=it.toPlainString() } }
    model.parsed?.let { qr ->
        Text("Receiver: ${qr.payee.ifBlank { "Name not supplied" }}")
        Text("Currency: ${qr.currency} · ${qr.description}")
        Field("Amount (USDT)",amount,{amount=it},decimal=true)
        Text("Confirm only after checking the receiver and amount. No automatic payment retries.")
        Button(onClick={model.pay(raw,amount)},enabled=!model.busy) { Text("Confirm and pay") }
    }
}
@Composable private fun Receive(model: AppModel) {
    var amount by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    val clipboard=LocalClipboardManager.current
    Text("Request USDT",style=MaterialTheme.typography.titleLarge)
    Field("Amount (USDT)",amount,{amount=it},decimal=true); Field("Description",note,{note=it})
    Button(onClick={model.createReceive(amount,note)},enabled=!model.busy && model.hasKeys) { Text("Generate receive QR") }
    model.received?.let { code ->
        val bitmap=remember(code.content) {
            val matrix=MultiFormatWriter().encode(code.content,BarcodeFormat.QR_CODE,512,512)
            Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888).apply {
                for(y in 0 until 512) for(x in 0 until 512) setPixel(x,y,if(matrix[x,y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        Image(bitmap.asImageBitmap(),contentDescription="Binance receive payment QR",modifier=Modifier.size(256.dp))
        Text(code.link.ifBlank { code.content })
        OutlinedButton(onClick={clipboard.setText(AnnotatedString(code.link.ifBlank { code.content }))}) { Text("Copy payment link") }
    }
}
