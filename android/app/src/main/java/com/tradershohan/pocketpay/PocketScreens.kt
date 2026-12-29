package com.tradershohan.pocketpay

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import com.tradershohan.pocketpay.icons.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable fun LoginScreen(model: AppModel) {
    var email by rememberSaveable { mutableStateOf("") }; var password by remember { mutableStateOf("") }
    Spacer(Modifier.height(32.dp))
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Image(painterResource(R.drawable.ic_header),"Pocket Pay",Modifier.height(44.dp))
        Spacer(Modifier.height(16.dp))
        Text("Sign in",style=MaterialTheme.typography.titleLarge)
        Text("Pay and get paid with Binance",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Panel {
        Field("Email",email,{email=it},enabled=!model.busy,placeholder="you@email.com")
        Field("Password",password,{password=it},secret=true,enabled=!model.busy)
        ActionButton("Sign in",model,Operation.SIGN_IN) { model.authenticate(email,password,false); password="" }
        ActionButton("Create account",model,Operation.SIGN_UP,secondary=true) { model.authenticate(email,password,true);password="" }
    }
}
@Composable private fun StatCard(modifier: Modifier,icon: ImageVector,label: String,value: String?,caption: String,onClick: (()->Unit)?=null) {
    Surface(modifier.then(if(onClick!=null) Modifier.clickable(onClick=onClick) else Modifier),shape=MaterialTheme.shapes.medium,
        color=MaterialTheme.colorScheme.surface,border=border()) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Icon(icon,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.primary)
            if(value==null) { SkeletonLine(.7f,24); SkeletonLine(.5f,10) }
            else {
                Text(value,style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(caption,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Text(label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable private fun QuickAction(modifier: Modifier,icon: ImageVector,text: String,onClick: ()->Unit) {
    Surface(modifier,shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface,border=border()) {
        OutlinedButton(onClick=onClick,modifier=Modifier.padding(10.dp).fillMaxWidth().height(44.dp),shape=MaterialTheme.shapes.small,border=border()) {
            Icon(icon,null,Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(text)
        }
    }
}
@Composable fun HomeScreen(model: AppModel,onSend: ()->Unit,onReceive: ()->Unit,onOrders: ()->Unit) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Image(painterResource(R.drawable.ic_header),"Pocket Pay",Modifier.height(36.dp))
        Spacer(Modifier.weight(1f))
        InfoButton("Limits","Sending: up to 50 USDT per payment and 100 USDT per day (UTC). Receiving has no limit. These checks run on this phone from your history.")
    }
    val usdt=model.assets.firstOrNull { it.name.equals("USDT",true) }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        SectionLabel("Overview")
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            StatCard(Modifier.weight(1f).fillMaxHeight(),Icons.AutoMirrored.Outlined.Send,"Sent today",
                if(!model.historyLoaded && model.historyLoading) null else if(model.historyLoaded) model.sentToday else "—","of 100 USDT")
            StatCard(Modifier.weight(1f).fillMaxHeight(),Icons.Outlined.AccountBalanceWallet,"Funding wallet",
                if(model.activeOperation==Operation.BALANCE) null else if(model.balanceLoaded) (usdt?.free ?: "0") else "—",
                if(model.balanceLoaded) "USDT" else if(model.hasKeys) "Tap to load" else "Add keys in Settings",
                onClick=if(model.hasKeys && !model.busy) model::balance else null)
        }
        if(model.historyLoaded) LinearProgressIndicator(progress={((model.sentToday.toFloatOrNull() ?: 0f)/100f).coerceIn(0f,1f)},
            modifier=Modifier.fillMaxWidth().height(6.dp),trackColor=MaterialTheme.colorScheme.surfaceVariant,drawStopIndicator={})
    }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        SectionLabel("Quick actions")
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            QuickAction(Modifier.weight(1f),Icons.AutoMirrored.Outlined.Send,"Send",onSend)
            QuickAction(Modifier.weight(1f),Icons.Outlined.QrCode,"Receive",onReceive)
        }
    }
    val others=model.assets.filter { it!==usdt }
    if(model.balanceLoaded && others.isNotEmpty()) Section("Other assets") {
        others.forEach { asset -> Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(asset.name,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall); Money(asset.free)
        } }
    }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        SectionLabel("Recent orders",trailing={TextButton(onClick=onOrders,contentPadding=PaddingValues(horizontal=8.dp)) { Text("View all") }})
        if(model.historyLoading && model.orders.isEmpty()) Panel { DataSkeleton() }
        else if(model.orders.isEmpty()) Panel { EmptyState(Icons.Outlined.ReceiptLong,if(model.historyLoaded) "No orders yet" else "History unavailable") }
        else ListGroup { model.orders.take(3).forEachIndexed { i,order -> if(i>0) RowDivider(); OrderRow(order,Modifier.clickable(onClick=onOrders)) } }
    }
}
private enum class SettingsPage { MAIN, KEYS, LIMITS, UPDATE, ABOUT }
@Composable fun SettingsScreen(model: AppModel,onUpdate: ()->Unit) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    BackHandler(page!=SettingsPage.MAIN) { page=SettingsPage.MAIN }
    val back={ page=SettingsPage.MAIN }
    when(page) {
        SettingsPage.MAIN -> {
            PageHeader(Icons.Outlined.Settings,"Settings","Keys, limits and updates")
            Panel(padding=14) { Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                Surface(Modifier.size(52.dp),shape=MaterialTheme.shapes.small,color=MaterialTheme.colorScheme.surfaceVariant,border=border()) {
                    Box(contentAlignment=Alignment.Center) { Image(painterResource(R.drawable.ic_mark),null,Modifier.height(28.dp)) }
                }
                Column(Modifier.weight(1f)) {
                    Text("PocketPay",style=MaterialTheme.typography.titleMedium)
                    Text("Version ${model.version}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if(model.hasKeys) Badge("Connected",Positive) else Badge("No keys",MaterialTheme.colorScheme.primary)
            } }
            ListGroup {
                ListRow(Icons.Outlined.Key,"Binance keys","Import or enter your API keys") { page=SettingsPage.KEYS }; RowDivider()
                ListRow(Icons.Outlined.Speed,"Limits","Sending 50 per payment, 100 per day") { page=SettingsPage.LIMITS }; RowDivider()
                ListRow(Icons.Outlined.SystemUpdate,"Update",if(model.release!=null) "Version ${model.release?.version} is available" else "Check for a new version") { page=SettingsPage.UPDATE }; RowDivider()
                ListRow(Icons.Outlined.Info,"About","How payments and keys are handled") { page=SettingsPage.ABOUT }
            }
            ActionButton("Sign out",model,Operation.SIGN_OUT,danger=true,icon=Icons.AutoMirrored.Outlined.ExitToApp,onClick=model::logout)
        }
        SettingsPage.KEYS -> {
            var api by remember { mutableStateOf("") }; var secret by remember { mutableStateOf("") }
            PageHeader(Icons.Outlined.Key,"Binance keys",if(model.hasKeys) "Keys are saved on this phone" else "No keys on this phone",onBack=back) {
                InfoButton("Binance keys","Import copies the keys saved in your web account to this phone using your sign-in. The phone never uploads keys. They are kept encrypted on this phone.")
            }
            Section("From your account") { ActionButton("Import from my account",model,Operation.IMPORT_KEYS,onClick=model::importKeys) }
            Section("Enter manually") {
                Field("Binance API key",api,{api=it},secret=true,enabled=!model.busy)
                Field("Binance secret",secret,{secret=it},secret=true,enabled=!model.busy)
                ActionButton("Save keys",model,Operation.SAVE_KEYS) { model.saveKeys(api,secret);api="";secret="" }
            }
            if(model.hasKeys) ActionButton("Remove keys from this phone",model,Operation.REMOVE_KEYS,danger=true,onClick=model::removeKeys)
        }
        SettingsPage.LIMITS -> {
            PageHeader(Icons.Outlined.Speed,"Limits","What this app allows",onBack=back)
            Section("Sending") { DetailRow("Per payment","50 USDT"); DetailRow("Per day (UTC)","100 USDT"); DetailRow("Sent today",if(model.historyLoaded) "${model.sentToday} USDT" else "—") }
            Section("Receiving") { DetailRow("Limit","None") }
        }
        SettingsPage.UPDATE -> {
            PageHeader(Icons.Outlined.SystemUpdate,"Update","Installed version ${model.version}",onBack=back)
            val release=model.release
            Section("Status") {
                DetailRow("Installed","v${model.version}")
                DetailRow("Latest",if(release!=null) "v${release.version}" else "No newer version found")
                if(release!=null) Button(onClick=onUpdate,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=MaterialTheme.shapes.small,enabled=!model.busy) { Text("Update to v${release.version}") }
                ActionButton("Check for update",model,Operation.UPDATE_CHECK,secondary=true,onClick=model::checkUpdate)
            }
        }
        SettingsPage.ABOUT -> {
            PageHeader(Icons.Outlined.Info,"About","PocketPay ${model.version}",onBack=back)
            Section("Payments") { DetailRow("Connection","This phone to Binance"); DetailRow("Retries","Never automatic"); DetailRow("History","Saved to your account") }
            Section("Keys") { DetailRow("Stored","Encrypted on this phone"); DetailRow("Uploaded","Never") }
        }
    }
}
private suspend fun readQr(context: android.content.Context,uri: android.net.Uri): String = withContext(Dispatchers.IO) {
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
@Composable fun SendScreen(model: AppModel) {
    var raw by rememberSaveable { mutableStateOf("") }; var amount by rememberSaveable { mutableStateOf("") }
    var instant by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    val context=LocalContext.current; val scope=rememberCoroutineScope(); val clipboard=LocalClipboardManager.current
    val paying=model.activeOperation==Operation.PAY
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null) scope.launch {
            reading=true
            try { instant=true; raw=readQr(context,uri) }
            catch(e: kotlinx.coroutines.CancellationException) { throw e }
            catch(e: Exception) { model.notify("QR image could not be read. Try a clearer image or paste the link.", FeedbackKind.ERROR) }
            finally { reading=false }
        }
    }
    // Typed text waits for a pause; a pasted link or an uploaded QR previews at once.
    LaunchedEffect(raw) {
        if(model.isPreviewOf(raw)) return@LaunchedEffect
        model.clearPreview()
        if(PaymentRules.looksLikeQr(raw)) { if(!instant) delay(700); instant=false; model.preview(raw) }
    }
    LaunchedEffect(model.paid) { if(model.paid!=null) { raw=""; amount="" } }
    LaunchedEffect(model.parsed) { model.parsed?.preset?.let { amount=it.toPlainString() } }
    PageHeader(Icons.AutoMirrored.Outlined.Send,"Send","Pay a Binance QR or link") {
        InfoButton("Send","Paste a Binance payment link or upload its QR image. The receiver loads by itself. Check the name and amount, then pay. A payment is sent once and never retried.")
    }
    Section("Payment QR or link") {
        Field("Link or QR content",raw,{raw=it},enabled=!paying&&!reading,placeholder="https://app.binance.com/…",trailing={
            IconButton(onClick={ clipboard.getText()?.text?.trim()?.takeIf { it.isNotBlank() }?.let { instant=true; raw=it } ?: model.notify("Clipboard is empty.") },enabled=!paying&&!reading) {
                Icon(Icons.Outlined.ContentPaste,"Paste from clipboard",tint=MaterialTheme.colorScheme.primary)
            }
        })
        OutlinedButton(onClick={picker.launch("image/*")},enabled=!paying&&!reading,modifier=Modifier.fillMaxWidth().height(48.dp),shape=MaterialTheme.shapes.small,border=border()) {
            if(reading) FourDots(label="Reading QR image") else { Icon(Icons.Outlined.Image,null,Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Upload QR image") }
        }
    }
    if(model.previewing) Section("Receiver") { DataSkeleton(2) }
    model.previewError?.let { message -> Panel { Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.ErrorOutline,null,tint=MaterialTheme.colorScheme.error)
        Text(message,Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
    } } }
    model.parsed?.let { qr -> Section("Receiver") {
        DetailRow("Name",qr.payee.ifBlank { "Not supplied" })
        DetailRow("Currency",qr.currency)
        if(qr.description.isNotBlank()) DetailRow("Note",qr.description)
        Field("Amount (USDT)",amount,{amount=it},decimal=true,enabled=!model.busy&&qr.preset==null,placeholder="0.00")
        ActionButton(if(amount.isBlank()) "Pay" else "Pay $amount USDT",model,Operation.PAY,onClick={model.pay(raw,amount)})
    } }
}
@Composable fun ReceiveScreen(model: AppModel) {
    var amount by rememberSaveable { mutableStateOf("") }; var note by rememberSaveable { mutableStateOf("") }
    val clipboard=LocalClipboardManager.current
    PageHeader(Icons.Outlined.QrCode,"Receive","Create a payment QR or link") {
        InfoButton("Receive","Create a Binance QR or link for any amount and share it. A new request stays Pending; creating it does not mean you were paid.")
    }
    Section("Request") {
        Field("Amount (USDT)",amount,{amount=it},decimal=true,enabled=!model.busy,placeholder="0.00")
        Field("Note",note,{note=it},enabled=!model.busy,placeholder="Optional")
        ActionButton("Create QR and link",model,Operation.RECEIVE,enabled=model.hasKeys,onClick={model.createReceive(amount,note)})
    }
    if(model.activeOperation==Operation.RECEIVE && model.received==null) Panel { Box(Modifier.fillMaxWidth().height(200.dp),contentAlignment=Alignment.Center) { FourDots(large=true,label="Creating payment QR") } }
    model.received?.let { code ->
        val bitmap=remember(code.content) {
            val matrix=MultiFormatWriter().encode(code.content,BarcodeFormat.QR_CODE,512,512)
            Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888).apply {
                for(y in 0 until 512) for(x in 0 until 512) setPixel(x,y,if(matrix[x,y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        DisposableEffect(bitmap) { onDispose { bitmap.recycle() } }
        val link=code.link.ifBlank { code.content }
        Section("Payment QR") {
            Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                Surface(color=Color.White,shape=MaterialTheme.shapes.small) {
                    Image(bitmap.asImageBitmap(),contentDescription="Binance receive payment QR",modifier=Modifier.padding(12.dp).widthIn(max=224.dp).fillMaxWidth().aspectRatio(1f))
                }
            }
            Text(link,Modifier.fillMaxWidth(),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center,maxLines=2,overflow=TextOverflow.Ellipsis)
            OutlinedButton(onClick={clipboard.setText(AnnotatedString(link));model.notify("Payment link copied",FeedbackKind.SUCCESS)},modifier=Modifier.fillMaxWidth().height(48.dp),shape=MaterialTheme.shapes.small,border=border()) {
                Icon(Icons.Outlined.ContentCopy,null,Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Copy payment link")
            }
        }
    }
}
@Composable private fun OrderRow(order: Order,modifier: Modifier=Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
        IconTile(if(order.direction=="send") Icons.Outlined.NorthEast else Icons.Outlined.SouthWest,size=38)
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(Receipts.title(order),style=MaterialTheme.typography.titleSmall)
            Text(order.created.take(16).replace("T"," "),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(4.dp)) { Money("${order.amount} USDT"); StatusBadge(order.status) }
    }
}
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable fun OrdersScreen(model: AppModel) {
    var details by remember { mutableStateOf<Order?>(null) }
    var menu by remember { mutableStateOf<Order?>(null) }
    var deleting by remember { mutableStateOf<Order?>(null) }
    val haptics=LocalHapticFeedback.current; val context=LocalContext.current
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { PageHeader(Icons.Outlined.ReceiptLong,"Orders","Hold a record for more options") {
            SquareButton(Icons.Outlined.Refresh,"Refresh orders",enabled=!model.busy,loading=model.activeOperation==Operation.REFRESH,onClick=model::refresh)
        } }
        if((model.historyLoading || model.activeOperation==Operation.REFRESH) && model.orders.isEmpty()) item { Panel { DataSkeleton(5) } }
        else if(model.orders.isEmpty()) item { Panel { EmptyState(Icons.Outlined.ReceiptLong,if(model.historyLoaded) "No payment records yet" else "History unavailable") } }
        items(model.orders,key={it.id}) { order ->
            Surface(Modifier.fillMaxWidth().animateItem(),shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface,border=border()) {
                OrderRow(order,Modifier.combinedClickable(onClick={details=order},onLongClick={haptics.performHapticFeedback(HapticFeedbackType.LongPress); menu=order}))
            }
        }
    }
    details?.let { original ->
        val order=model.orders.find { it.id==original.id } ?: original
        ModalBottomSheet(onDismissRequest={details=null},containerColor=MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=24.dp).padding(bottom=32.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) { Money("${order.amount} USDT",true); StatusBadge(order.status) }
                DetailRow("Type",Receipts.title(order))
                if(order.receiver.isNotBlank()) DetailRow("Receiver",order.receiver)
                DetailRow("Date",Receipts.time(order))
                if(order.description.isNotBlank()) DetailRow("Note",order.description)
                if(order.payOrderId.isNotBlank()) DetailRow("Binance payment ID",order.payOrderId)
                if(order.direction=="send" && order.payOrderId.isNotBlank()) ActionButton("Check with Binance",model,Operation.ORDER,secondary=true,onClick={model.refreshOrder(order)})
            }
        }
    }
    menu?.let { order ->
        ModalBottomSheet(onDismissRequest={menu=null},containerColor=MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.fillMaxWidth().padding(bottom=24.dp)) {
                Text("${Receipts.title(order)} · ${order.amount} USDT",Modifier.padding(horizontal=24.dp,vertical=8.dp),style=MaterialTheme.typography.titleMedium)
                @Composable fun option(icon: ImageVector,text: String,color: Color=MaterialTheme.colorScheme.onSurface,action: ()->Unit) {
                    Row(Modifier.fillMaxWidth().clickable { menu=null; action() }.padding(horizontal=24.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                        Icon(icon,null,tint=color); Text(text,color=color,style=MaterialTheme.typography.bodyLarge)
                    }
                }
                option(Icons.Outlined.Share,"Share") { model.shareReceipt(order) { context.startActivity(it) } }
                option(Icons.Outlined.Image,"Download as PNG") { model.saveReceipt(order,false) }
                option(Icons.Outlined.PictureAsPdf,"Download as PDF") { model.saveReceipt(order,true) }
                if(PaymentRules.canDelete(order.status)) option(Icons.Outlined.Delete,"Delete",MaterialTheme.colorScheme.error) { deleting=order }
            }
        }
    }
    deleting?.let { order -> PocketDialog(Icons.Outlined.Delete,"Delete this record?","${Receipts.title(order)} · ${order.amount} USDT · ${Receipts.statusLabel(order)}. This cannot be undone.",
        "Delete",onConfirm={deleting=null; model.deleteOrder(order)},onDismiss={deleting=null},dismiss="Cancel",danger=true) }
}
