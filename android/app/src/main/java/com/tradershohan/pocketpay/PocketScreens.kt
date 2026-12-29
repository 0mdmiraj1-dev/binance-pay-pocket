package com.tradershohan.pocketpay

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import com.tradershohan.pocketpay.icons.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable fun LoginScreen(model: AppModel) {
    var email by rememberSaveable { mutableStateOf("") }; var password by remember { mutableStateOf("") }
    Section("Welcome back",trailing={InfoButton("Sign in","Use your existing Lovable Cloud account. If email confirmation is required, confirm your email before signing in.")}) {
        Field("Email",email,{email=it},enabled=!model.busy)
        Field("Password",password,{password=it},secret=true,enabled=!model.busy)
        ActionButton("Sign in",model,Operation.SIGN_IN) { model.authenticate(email,password,false); password="" }
        ActionButton("Create account",model,Operation.SIGN_UP,secondary=true) { model.authenticate(email,password,true);password="" }
    }
}
@Composable fun HomeScreen(model: AppModel,onSend: ()->Unit,onReceive: ()->Unit,onOrders: ()->Unit) {
    Section("Funding wallet",trailing={
        IconButton(onClick=model::balance,enabled=!model.busy&&model.hasKeys) {
            if(model.activeOperation==Operation.BALANCE) FourDots(label="Loading balance") else Icon(Icons.Outlined.Refresh,"Refresh balance")
        }
    }) {
        when {
            model.activeOperation==Operation.BALANCE && !model.balanceLoaded -> { SkeletonLine(.6f,36); DataSkeleton(2) }
            !model.balanceLoaded -> ActionButton("Load balance",model,Operation.BALANCE,enabled=model.hasKeys,secondary=true,onClick=model::balance)
            model.assets.isEmpty() -> EmptyState(Icons.Outlined.AccountBalanceWallet,"No wallet assets")
            else -> model.assets.forEach { asset -> Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(asset.name,style=MaterialTheme.typography.titleSmall)
                    if(asset.locked.toBigDecimalOrNull()?.signum()==1) Text("${asset.locked} locked",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
                Money(asset.free)
            } }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Button(onClick=onSend,modifier=Modifier.weight(1f).height(48.dp)) { Icon(Icons.Outlined.Send,null,Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Send") }
            OutlinedButton(onClick=onReceive,modifier=Modifier.weight(1f).height(48.dp)) { Icon(Icons.Outlined.QrCode,null,Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Receive") }
        }
    }
    Section("Today's sent",trailing={InfoButton("Payment limits","50 USDT per transaction, 100 USDT per UTC day. Limits on this device are advisory and based on paid/pending/initial Cloud records, not atomic across devices.")}) {
        if(!model.historyLoaded && model.historyLoading) { SkeletonLine(.7f,36); SkeletonLine(1f,6) }
        else if(!model.historyLoaded) Text("Today's total unavailable",color=MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)) { Money(model.sentToday+" USDT",true); Text("of 100 USDT today",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant) }
            LinearProgressIndicator(progress={((model.sentToday.toFloatOrNull() ?: 0f)/100f).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),trackColor=MaterialTheme.colorScheme.surfaceVariant)
        }
        Text("50 USDT / payment",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Section("Recent orders",trailing={TextButton(onClick=onOrders) { Text("View all") }}) {
        if(model.historyLoading && model.orders.isEmpty()) { DataSkeleton(); FourDots(label="Loading recent orders") }
        else if(model.orders.isEmpty()) EmptyState(Icons.Outlined.ReceiptLong,if(model.historyLoaded) "No orders yet" else "History unavailable")
        model.orders.take(3).forEach { CompactOrder(it,onClick=onOrders) }
    }
}
@Composable fun SettingsScreen(model: AppModel) {
    var api by remember { mutableStateOf("") }; var secret by remember { mutableStateOf("") }
    Section("Binance connection",trailing={InfoButton("Key import","Import copies the keys saved in your web account over HTTPS using your sign-in. The phone never uploads keys. They are stored with Android Keystore encryption.")}) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Icon(if(model.hasKeys) Icons.Outlined.CheckCircle else Icons.Outlined.Key,null,tint=MaterialTheme.colorScheme.primary)
            Text(if(model.hasKeys) "Device keys configured" else "No device keys",style=MaterialTheme.typography.bodyMedium)
        }
        ActionButton("Import from my account",model,Operation.IMPORT_KEYS,onClick=model::importKeys)
    }
    Section("Manual credentials") {
        Field("Binance API key",api,{api=it},secret=true,enabled=!model.busy)
        Field("Binance secret",secret,{secret=it},secret=true,enabled=!model.busy)
        ActionButton("Save device keys",model,Operation.SAVE_KEYS) { model.saveKeys(api,secret);api="";secret="" }
        ActionButton("Remove device keys",model,Operation.REMOVE_KEYS,enabled=model.hasKeys,secondary=true,onClick=model::removeKeys)
    }
    Section("Account & safety",trailing={InfoButton("About & safety","Binance calls run directly on this phone. Binance must accept its public IP, region and API permissions; app login alone is not API authorization. Keys and sessions use Keystore encryption. This is a debug APK for personal testing, not Play Store distribution. Cloud history does not prove settlement.")}) {
        ActionButton("Sign out",model,Operation.SIGN_OUT,secondary=true,onClick=model::logout)
    }
}
@Composable fun SendScreen(model: AppModel) {
    var raw by rememberSaveable { mutableStateOf("") }; var amount by rememberSaveable { mutableStateOf("") }
    var reading by remember { mutableStateOf(false) }
    val context=LocalContext.current; val scope=rememberCoroutineScope()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null) scope.launch {
            reading=true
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
                raw=text; model.clearPreview(); 
            } catch(e: kotlinx.coroutines.CancellationException) { throw e }
            catch(e: Exception) { model.notify("QR image could not be read. Try a clearer image or paste the link.", FeedbackKind.ERROR) }
            finally { reading=false }
        }
    }
    Section("Payment QR or link") {
        Field("QR content or Binance link",raw,{raw=it;model.clearPreview()},enabled=!model.busy&&!reading)
        OutlinedButton(onClick={picker.launch("image/*")},enabled=!model.busy&&!reading,modifier=Modifier.fillMaxWidth().height(48.dp)) {
            if(reading) FourDots(label="Reading QR image") else { Icon(Icons.Outlined.Image,null,Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Upload QR image") }
        }
        ActionButton("Preview receiver",model,Operation.PREVIEW,enabled=model.hasKeys&&!reading,onClick={model.preview(raw)})
        if(model.activeOperation==Operation.PREVIEW) DataSkeleton(2)
    }
    LaunchedEffect(model.parsed) { model.parsed?.preset?.let { amount=it.toPlainString() } }
    model.parsed?.let { qr -> Section("Receiver",trailing={InfoButton("Payment confirmation","Confirm only after checking the receiver and amount. Payment uses this exact preview. No automatic payment retries. If the result is unknown, check Binance history before paying again.")}) {
        DetailRow("Name",qr.payee.ifBlank { "Name not supplied" })
        DetailRow("Currency",qr.currency)
        if(qr.description.isNotBlank()) DetailRow("Description",qr.description)
        Field("Amount (USDT)",amount,{amount=it},decimal=true,enabled=!model.busy)
        ActionButton("Confirm and pay",model,Operation.PAY,onClick={model.pay(raw,amount)})
    } }
}
@Composable fun ReceiveScreen(model: AppModel) {
    var amount by rememberSaveable { mutableStateOf("") }; var note by rememberSaveable { mutableStateOf("") }
    val clipboard=LocalClipboardManager.current
    Section("Request USDT") {
        Field("Amount (USDT)",amount,{amount=it},decimal=true,enabled=!model.busy)
        Field("Description",note,{note=it},enabled=!model.busy)
        ActionButton("Generate receive QR",model,Operation.RECEIVE,enabled=model.hasKeys,onClick={model.createReceive(amount,note)})
    }
    if(model.activeOperation==Operation.RECEIVE && model.received==null) Section { Box(Modifier.fillMaxWidth().height(200.dp),contentAlignment=Alignment.Center) { FourDots(large=true,label="Generating receive QR") } }
    model.received?.let { code ->
        val bitmap=remember(code.content) {
            val matrix=MultiFormatWriter().encode(code.content,BarcodeFormat.QR_CODE,512,512)
            Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888).apply {
                for(y in 0 until 512) for(x in 0 until 512) setPixel(x,y,if(matrix[x,y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        DisposableEffect(bitmap) { onDispose { bitmap.recycle() } }
        Section("Payment QR",trailing={InfoButton("Receive status","The QR is ready to share. Creating it does not confirm that you received a payment. Receive status is not automatically verified.")}) {
            Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                Surface(color=MaterialTheme.colorScheme.onSurface,shape=MaterialTheme.shapes.small) {
                    Image(bitmap.asImageBitmap(),contentDescription="Binance receive payment QR",modifier=Modifier.padding(16.dp).widthIn(max=224.dp).fillMaxWidth().aspectRatio(1f))
                }
            }
            Text(code.link.ifBlank { code.content },style=MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick={clipboard.setText(AnnotatedString(code.link.ifBlank { code.content }));model.notify("Payment link copied",FeedbackKind.SUCCESS)},modifier=Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Outlined.ContentCopy,null,Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Copy payment link")
            }
        }
    }
}
@Composable private fun CompactOrder(order: Order,onClick: ()->Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
        Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=MaterialTheme.shapes.small) {
            Icon(if(order.direction=="send") Icons.Outlined.NorthEast else Icons.Outlined.SouthWest,null,Modifier.padding(10.dp).size(20.dp),tint=MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(if(order.direction=="send") "Sent" else "Received",style=MaterialTheme.typography.titleSmall)
            Text(order.created.take(16).replace("T"," "),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.widthIn(max=180.dp),horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(6.dp)) { Money("${order.amount} USDT"); StatusBadge(order.status) }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun OrdersScreen(model: AppModel) {
    var selected by remember { mutableStateOf<Order?>(null) }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { ActionButton("Refresh and sync",model,Operation.REFRESH,secondary=true,onClick=model::refresh) }
        if((model.historyLoading || model.activeOperation==Operation.REFRESH) && model.orders.isEmpty()) item { Section { DataSkeleton(5); FourDots(label="Loading orders") } }
        else if(model.orders.isEmpty()) item { Section { EmptyState(Icons.Outlined.ReceiptLong,if(model.historyLoaded) "No payment records yet" else "History unavailable") } }
        items(model.orders,key={it.id}) { order -> Section { CompactOrder(order,onClick={selected=order}) } }
    }
    selected?.let { original ->
        val order=model.orders.find { it.id==original.id } ?: original
        ModalBottomSheet(onDismissRequest={selected=null}) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=24.dp).padding(bottom=32.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Money("${order.amount} USDT",true); StatusBadge(order.status)
                DetailRow("Direction",order.direction.replaceFirstChar { it.uppercase() })
                DetailRow("Created",order.created)
                if(order.description.isNotBlank()) DetailRow("Description",order.description)
                if(order.payOrderId.isNotBlank()) DetailRow("Binance payment ID",order.payOrderId)
                if(order.direction=="send" && order.payOrderId.isNotBlank()) ActionButton("Query Binance status",model,Operation.ORDER,onClick={model.refreshOrder(order)})
                else if(order.direction=="receive") Section { Text("Receive status is not automatically verified.",style=MaterialTheme.typography.bodySmall) }
                else if(order.status=="PENDING") Section { Text("Unknown result: check Binance history before repeating the payment.",style=MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
