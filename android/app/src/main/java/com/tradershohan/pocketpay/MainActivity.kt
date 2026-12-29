package com.tradershohan.pocketpay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import com.tradershohan.pocketpay.icons.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

class MainActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContent { PocketTheme { PocketPay() } }
    }
}
private enum class Tab(val title: String,val icon: ImageVector) {
    HOME("Home",Icons.Outlined.Home), SEND("Send",Icons.AutoMirrored.Outlined.Send),
    RECEIVE("Receive",Icons.Outlined.QrCode), ORDERS("Orders",Icons.Outlined.ReceiptLong), SETTINGS("Settings",Icons.Outlined.Settings)
}
@Composable private fun BottomBar(current: Tab,select: (Tab)->Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(60.dp)) {
            Tab.entries.forEach { item ->
                val active=item==current
                val color=if(active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() },null,role=Role.Tab) { select(item) },
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(Modifier.width(28.dp).height(3.dp).background(if(active) color else Color.Transparent,RoundedCornerShape(bottomStart=3.dp,bottomEnd=3.dp)))
                    Spacer(Modifier.weight(1f))
                    Icon(item.icon,null,Modifier.size(22.dp),tint=color)
                    Spacer(Modifier.height(3.dp))
                    Text(item.title,style=MaterialTheme.typography.labelSmall,color=color)
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
@Composable private fun Toast(event: Feedback,dismiss: ()->Unit) {
    val (icon,tint)=when(event.kind) {
        FeedbackKind.SUCCESS -> Icons.Outlined.CheckCircle to Positive
        FeedbackKind.ERROR -> Icons.Outlined.ErrorOutline to MaterialTheme.colorScheme.error
        else -> Icons.Outlined.Info to MaterialTheme.colorScheme.primary
    }
    Surface(Modifier.fillMaxWidth().semantics { liveRegion=LiveRegionMode.Polite },shape=MaterialTheme.shapes.medium,
        color=MaterialTheme.colorScheme.surfaceContainerHigh,border=border(),shadowElevation=8.dp) {
        Row(Modifier.padding(start=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Icon(icon,null,Modifier.size(20.dp),tint=tint)
            Text(event.text,Modifier.weight(1f).padding(vertical=12.dp),style=MaterialTheme.typography.bodyMedium,maxLines=4)
            IconButton(onClick=dismiss) { Icon(Icons.Outlined.Close,"Dismiss message",Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
/** Binance-style confirmation shown only after Binance answered success. */
@Composable private fun PaidScreen(info: PaidInfo,animate: Boolean,done: ()->Unit) {
    BackHandler(onBack=done)
    val pop=remember { Animatable(if(animate) .4f else 1f) }
    LaunchedEffect(Unit) { if(animate) pop.animateTo(1f,spring(dampingRatio=Spring.DampingRatioMediumBouncy,stiffness=Spring.StiffnessLow)) }
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(96.dp).scale(pop.value).background(Positive.copy(alpha=.14f),CircleShape),contentAlignment=Alignment.Center) {
                Box(Modifier.size(68.dp).background(Positive,CircleShape),contentAlignment=Alignment.Center) {
                    Icon(Icons.Outlined.Check,"Paid",Modifier.size(40.dp),tint=Color(0xFF06231A))
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Payment successful",style=MaterialTheme.typography.titleMedium,color=Positive)
            Spacer(Modifier.height(8.dp))
            Text("${info.amount} USDT",style=MaterialTheme.typography.displaySmall,textAlign=TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Panel {
                DetailRow("To",info.receiver.ifBlank { "Binance user" })
                if(info.orderId.isNotBlank()) DetailRow("Payment ID",info.orderId)
                DetailRow("Time",info.time.take(19).replace("T"," ")+" UTC")
            }
            Spacer(Modifier.weight(1.4f))
            Button(onClick=done,modifier=Modifier.fillMaxWidth().height(52.dp),shape=MaterialTheme.shapes.small) { Text("Done") }
        }
    }
}
/** Shown while Binance is still working on a payment it accepted; turns into the success screen when paid. */
@Composable private fun ProcessingScreen(info: PaidInfo,hide: ()->Unit) {
    BackHandler(onBack=hide)
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            BrandLoader("Processing payment")
            Spacer(Modifier.height(24.dp))
            Text("Processing payment",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text("${info.amount} USDT",style=MaterialTheme.typography.displaySmall,textAlign=TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Panel {
                DetailRow("To",info.receiver.ifBlank { "Binance user" })
                if(info.orderId.isNotBlank()) DetailRow("Payment ID",info.orderId)
                DetailRow("Status","Checking with Binance")
            }
            Spacer(Modifier.weight(1.4f))
            OutlinedButton(onClick=hide,modifier=Modifier.fillMaxWidth().height(52.dp),shape=MaterialTheme.shapes.small,border=border()) { Text("Continue in background") }
        }
    }
}
@Composable private fun PocketPay(model: AppModel=viewModel()) {
    val context=LocalContext.current
    val animate=motionEnabled()
    var updateOpen by rememberSaveable { mutableStateOf(true) }
    val startUpdate={
        if(model.canInstallUpdates()) model.downloadUpdate()
        else { model.notify("Allow PocketPay to install apps, then come back and tap Update again."); context.startActivity(model.installPermissionIntent()) }
    }
    LaunchedEffect(model.updateFile) { model.updateFile?.let { runCatching { context.startActivity(model.installIntent(it)) }.onFailure { model.notify("Could not open the installer.",FeedbackKind.ERROR) } } }
    key(model.signedIn) {
        var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
        val holder=rememberSaveableStateHolder()
        val event=model.feedback.firstOrNull()
        val modal=event?.kind==FeedbackKind.WARNING
        LaunchedEffect(event?.id) {
            if(event!=null && !modal) { delay(if(event.kind==FeedbackKind.ERROR) 6000 else 3000); model.dismissFeedback(event.id) }
        }
        Scaffold(containerColor=MaterialTheme.colorScheme.background,contentWindowInsets=WindowInsets.statusBars,
            bottomBar={if(model.signedIn && model.ready) BottomBar(tab) { tab=it }}) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
                if(!model.ready) Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(28.dp,Alignment.CenterVertically),horizontalAlignment=Alignment.CenterHorizontally) {
                    BrandLoader("Restoring account")
                    Panel { SkeletonLine(.5f,24); DataSkeleton() }
                } else if(!model.signedIn) ScreenColumn { LoginScreen(model) }
                else AnimatedContent(tab,transitionSpec={
                    if(animate) (fadeIn(tween(160))+slideInHorizontally(tween(180)) { it/24 }) togetherWith fadeOut(tween(90))
                    else EnterTransition.None togetherWith ExitTransition.None
                },label="Tab transition") { current -> holder.SaveableStateProvider(current.name) {
                    if(current==Tab.ORDERS) OrdersScreen(model)
                    else ScreenColumn { when(current) {
                        Tab.HOME -> HomeScreen(model,onSend={tab=Tab.SEND},onReceive={tab=Tab.RECEIVE},onOrders={tab=Tab.ORDERS})
                        Tab.SEND -> SendScreen(model)
                        Tab.RECEIVE -> ReceiveScreen(model)
                        Tab.SETTINGS -> SettingsScreen(model,onUpdate=startUpdate)
                        Tab.ORDERS -> Unit
                    } }
                } }
                Box(Modifier.align(Alignment.TopCenter).padding(horizontal=12.dp,vertical=8.dp)) {
                    AnimatedVisibility(event!=null && !modal,
                        enter=if(animate) fadeIn(tween(160))+slideInVertically(tween(200)) { -it } else EnterTransition.None,
                        exit=if(animate) fadeOut(tween(120)) else ExitTransition.None) {
                        var shown by remember { mutableStateOf(event) }
                        if(event!=null && !modal) shown=event
                        shown?.let { toast -> Toast(toast) { model.dismissFeedback(toast.id) } }
                    }
                }
            }
        }
        if(event!=null && modal) PocketDialog(Icons.Outlined.Warning,"Please check",event.text,"Got it",
            onConfirm={model.dismissFeedback(event.id)},onDismiss={model.dismissFeedback(event.id)})
    }
    val paidNow=model.paid
    val processingNow=model.processing.takeIf { !model.processingHidden }
    AnimatedVisibility(paidNow!=null || processingNow!=null,enter=if(animate) fadeIn(tween(180)) else EnterTransition.None,exit=if(animate) fadeOut(tween(140)) else ExitTransition.None) {
        var lastPaid by remember { mutableStateOf(paidNow) }
        var lastProcessing by remember { mutableStateOf(processingNow) }
        if(paidNow!=null) lastPaid=paidNow else if(processingNow!=null) { lastProcessing=processingNow; lastPaid=null }
        val shownPaid=lastPaid; val shownProcessing=lastProcessing
        if(shownPaid!=null) PaidScreen(shownPaid,animate,model::dismissPaid)
        else if(shownProcessing!=null) ProcessingScreen(shownProcessing,model::hideProcessing)
    }
    val release=model.release
    val downloading=model.activeOperation==Operation.UPDATE_DOWNLOAD
    if(release!=null && model.ready && (updateOpen || downloading)) AlertDialog(onDismissRequest={ if(!downloading) updateOpen=false },
        containerColor=MaterialTheme.colorScheme.surfaceContainerHigh,shape=MaterialTheme.shapes.large,
        icon={Icon(Icons.Outlined.SystemUpdate,null,tint=MaterialTheme.colorScheme.primary)},
        title={Text("Update available")},
        text={Column(verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Text("PocketPay v${release.version} is ready. You have v${model.version}.",color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(downloading) {
                LinearProgressIndicator(progress={model.downloadProgress},modifier=Modifier.fillMaxWidth().height(6.dp),trackColor=MaterialTheme.colorScheme.surfaceVariant,drawStopIndicator={})
                Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) { FourDots(label="Downloading update") } }
            }
        }},
        confirmButton={TextButton(onClick=startUpdate,enabled=!model.busy) { Text(if(model.updateFile!=null) "Install" else "Update") }},
        dismissButton={TextButton(onClick={updateOpen=false},enabled=!downloading) { Text("Later",color=MaterialTheme.colorScheme.onSurfaceVariant) }})
}
@Composable private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=12.dp),
        verticalArrangement=Arrangement.spacedBy(18.dp),content=content)
}
