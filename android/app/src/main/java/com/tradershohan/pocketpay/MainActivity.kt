package com.tradershohan.pocketpay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import com.tradershohan.pocketpay.icons.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PocketTheme { PocketPay() } }
    }
}
private enum class Tab(val title: String,val icon: ImageVector) {
    HOME("Home",Icons.Outlined.Home), SEND("Send",Icons.Outlined.Send),
    RECEIVE("Receive",Icons.Outlined.QrCode), ORDERS("Orders",Icons.Outlined.ReceiptLong), SETTINGS("Settings",Icons.Outlined.Settings)
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun PocketPay(model: AppModel=viewModel()) {
    key(model.signedIn) {
        var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
        val holder=rememberSaveableStateHolder()
        val snackbar=remember { SnackbarHostState() }
        val event=model.feedback.firstOrNull()
        val modal=event?.let { it.kind==FeedbackKind.WARNING || (it.kind==FeedbackKind.ERROR && it.text.length>150) } ?: false
        LaunchedEffect(event?.id) {
            if(event!=null && !modal) {
                snackbar.showSnackbar(event.text,withDismissAction=true,duration=if(event.kind==FeedbackKind.ERROR) SnackbarDuration.Long else SnackbarDuration.Short)
                model.dismissFeedback(event.id)
            }
        }
        val animate=motionEnabled()
        Scaffold(containerColor=MaterialTheme.colorScheme.background,
            topBar={ TopAppBar(title={Text(if(!model.signedIn || tab==Tab.HOME) "PocketPay" else tab.title,style=MaterialTheme.typography.titleLarge)},
                actions={if(model.signedIn) InfoButton(tab.title, when(tab) {
                    Tab.HOME -> "50 USDT per payment · 100 USDT per UTC day. Device checks use Cloud history and are not atomic across devices. Binance must accept your network and API permissions."
                    Tab.SEND -> "Paste a Binance QR link or upload its image. Check the receiver and amount before confirming. Payments are sent once with no automatic retry."
                    Tab.RECEIVE -> "Generate a Binance receive QR or payment link. Creating a QR does not verify that a payment was received."
                    Tab.ORDERS -> "Cloud history is bookkeeping, not proof of Binance settlement. Query send orders with a Binance payment ID to check their current status."
                    Tab.SETTINGS -> "Keys are encrypted using Android Keystore. Binance calls go directly from this phone; no relay or proxy. Debug APK is for personal testing."
                })}, colors=TopAppBarDefaults.topAppBarColors(containerColor=MaterialTheme.colorScheme.background)) },
            bottomBar={if(model.signedIn && model.ready) NavigationBar(containerColor=MaterialTheme.colorScheme.surface,tonalElevation=0.dp) {
                Tab.entries.forEach { item -> NavigationBarItem(selected=tab==item,onClick={tab=item},
                    icon={Icon(item.icon,item.title)},label={Text(item.title)},
                    colors=NavigationBarItemDefaults.colors(selectedIconColor=MaterialTheme.colorScheme.primary,
                        selectedTextColor=MaterialTheme.colorScheme.primary,indicatorColor=MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor=MaterialTheme.colorScheme.onSurfaceVariant,unselectedTextColor=MaterialTheme.colorScheme.onSurfaceVariant)) }
            }},
            snackbarHost={SnackbarHost(snackbar) { data ->
                Snackbar(modifier=Modifier.padding(horizontal=12.dp),shape=MaterialTheme.shapes.medium,
                    containerColor=MaterialTheme.colorScheme.surfaceVariant,
                    contentColor=MaterialTheme.colorScheme.onSurface,
                    dismissAction={IconButton(onClick={data.dismiss()}) { Icon(Icons.Outlined.Close,"Dismiss message") }}) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        Icon(when(event?.kind) { FeedbackKind.SUCCESS->Icons.Outlined.CheckCircle; FeedbackKind.ERROR->Icons.Outlined.ErrorOutline; else->Icons.Outlined.Info },null,
                            tint=when(event?.kind) { FeedbackKind.SUCCESS->MaterialTheme.colorScheme.tertiary; FeedbackKind.ERROR->MaterialTheme.colorScheme.error; else->MaterialTheme.colorScheme.primary })
                        Text(data.visuals.message,modifier=Modifier.weight(1f))
                    }
                }
            }}) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
                if(!model.ready) Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(24.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    FourDots(large=true,label="Restoring account")
                    Section { SkeletonLine(.5f,24); SkeletonLine(.8f,36); DataSkeleton() }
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
                        Tab.SETTINGS -> SettingsScreen(model)
                        Tab.ORDERS -> Unit
                    } }
                } }
            }
        }
        if(event!=null && modal) AlertDialog(onDismissRequest={model.dismissFeedback(event.id)},
            icon={Icon(Icons.Outlined.Warning,null,tint=MaterialTheme.colorScheme.primary)},
            title={Text(if(event.kind==FeedbackKind.WARNING) "Please check" else "Request failed")},
            text={Text(event.text,Modifier.verticalScroll(rememberScrollState()))},
            confirmButton={TextButton(onClick={model.dismissFeedback(event.id)}) { Text("Got it") }})
    }
}
@Composable private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=12.dp),
        verticalArrangement=Arrangement.spacedBy(16.dp),content=content)
}
