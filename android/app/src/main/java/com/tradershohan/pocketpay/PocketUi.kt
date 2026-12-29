package com.tradershohan.pocketpay

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import com.tradershohan.pocketpay.icons.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp

private val PocketColors = darkColorScheme(
    primary=Color(0xFFF0B90B), onPrimary=Color(0xFF181A20),
    primaryContainer=Color(0xFF3A321A), onPrimaryContainer=Color(0xFFF0B90B),
    background=Color(0xFF181A20), onBackground=Color(0xFFEAECEF),
    surface=Color(0xFF20232B), onSurface=Color(0xFFEAECEF),
    surfaceVariant=Color(0xFF2B2F38), onSurfaceVariant=Color(0xFF9CA4B2),
    outline=Color(0xFF414753), error=Color(0xFFFF838A),
    tertiary=Color(0xFF61CEA0), onTertiary=Color(0xFF10281F)
)
@Composable fun PocketTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme=PocketColors, shapes=Shapes(
        small=RoundedCornerShape(10.dp), medium=RoundedCornerShape(16.dp), large=RoundedCornerShape(20.dp)
    ), content=content)
}
@Composable fun motionEnabled(): Boolean {
    val resolver=LocalContext.current.contentResolver
    var enabled by remember { mutableStateOf(Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)>0f) }
    DisposableEffect(resolver) {
        val observer=object: ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { enabled=Settings.Global.getFloat(resolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),false,observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return enabled
}
@Composable fun FourDots(large: Boolean=false, label: String="Loading", modifier: Modifier=Modifier) {
    val wide=LocalConfiguration.current.screenWidthDp>=576
    val width=if(large) { if(wide) 88 else 72 } else { if(wide) 72 else 44 }
    val dot=if(large) { if(wide) 16 else 12 } else { if(wide) 12 else 8 }
    val animate=motionEnabled()
    val transition=if(animate) rememberInfiniteTransition(label="Four dot loading") else null
    Row(modifier.width(width.dp).height((dot+8).dp).semantics {
        contentDescription=label; progressBarRangeInfo=ProgressBarRangeInfo.Indeterminate
    }, horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
        repeat(4) { index ->
            val pulse=transition?.animateFloat(initialValue=.45f,targetValue=1f,
                animationSpec=infiniteRepeatable(keyframes {
                    durationMillis=1000
                    .45f at 0; 1f at 250; .45f at 500; .45f at 1000
                }, initialStartOffset=StartOffset(index*140)),label="Dot $index")?.value ?: .75f
            Box(Modifier.size(dot.dp).scale(.7f+.3f*pulse).alpha(pulse)
                .background(LocalContentColor.current,RoundedCornerShape(50)))
        }
    }
}
@Composable fun SkeletonLine(width: Float=1f, height: Int=16) {
    val transition=if(motionEnabled()) rememberInfiniteTransition(label="Skeleton") else null
    val opacity=transition?.animateFloat(.35f,.65f,infiniteRepeatable(tween(850),RepeatMode.Reverse),label="Skeleton pulse")?.value ?: .5f
    Box(Modifier.fillMaxWidth(width).height(height.dp).alpha(opacity)
        .background(MaterialTheme.colorScheme.surfaceVariant,MaterialTheme.shapes.small))
}
@Composable fun DataSkeleton(rows: Int=3) {
    Column(Modifier.fillMaxWidth().semantics { contentDescription="Loading data" },verticalArrangement=Arrangement.spacedBy(16.dp)) {
        repeat(rows) { Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceVariant,MaterialTheme.shapes.small))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) { SkeletonLine(.7f); SkeletonLine(.4f,10) }
        } }
    }
}
@Composable fun ActionButton(text: String, model: AppModel, operation: Operation, enabled: Boolean=true,
    secondary: Boolean=false, onClick: () -> Unit) {
    val loading=UiState.loading(model.activeOperation,operation)
    val content: @Composable RowScope.() -> Unit = {
        Box(contentAlignment=Alignment.Center) {
            if(loading) {
                Text(text,Modifier.alpha(0f).clearAndSetSemantics {})
                FourDots(label="$text in progress")
            } else Text(text)
        }
    }
    if(secondary) OutlinedButton(onClick,Modifier.fillMaxWidth().heightIn(min=48.dp),enabled=enabled&&!model.busy,content=content)
    else Button(onClick,Modifier.fillMaxWidth().heightIn(min=48.dp),enabled=enabled&&!model.busy,content=content)
}
@Composable fun Field(label: String,value: String,change: (String)->Unit,secret: Boolean=false,decimal: Boolean=false,enabled: Boolean=true) {
    OutlinedTextField(value,onValueChange=change,label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true,enabled=enabled,
        shape=MaterialTheme.shapes.small,
        visualTransformation=if(secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=if(secret) KeyboardType.Password else if(decimal) KeyboardType.Decimal else KeyboardType.Text))
}
@Composable fun Section(title: String?=null, trailing: @Composable (() -> Unit)?=null, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            if(title!=null) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(title,style=MaterialTheme.typography.titleSmall,modifier=Modifier.weight(1f))
                trailing?.invoke()
            }
            content()
        }
    }
}
@Composable fun InfoButton(title: String,text: String) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick={open=true},modifier=Modifier.size(48.dp)) { Icon(Icons.Outlined.Info,contentDescription="About $title",tint=MaterialTheme.colorScheme.onSurfaceVariant) }
    if(open) AlertDialog(onDismissRequest={open=false},icon={Icon(Icons.Outlined.Info,null)},title={Text(title)},text={Text(text,Modifier.verticalScroll(rememberScrollState()))},
        confirmButton={TextButton(onClick={open=false}) { Text("Got it") }})
}
@Composable fun EmptyState(icon: ImageVector,title: String) {
    Column(Modifier.fillMaxWidth().padding(vertical=32.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Icon(icon,null,Modifier.size(32.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun DetailRow(label: String,value: String) {
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value,style=MaterialTheme.typography.bodyMedium)
    }
}
@Composable fun StatusBadge(status: String) {
    val color=when(UiState.paymentKind(status)) {
        FeedbackKind.SUCCESS -> MaterialTheme.colorScheme.tertiary
        FeedbackKind.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(color=color.copy(alpha=.12f),shape=MaterialTheme.shapes.small) {
        Text(status,Modifier.padding(horizontal=8.dp,vertical=4.dp),color=color,style=MaterialTheme.typography.labelSmall)
    }
}
@Composable fun Money(text: String,large: Boolean=false) {
    Text(text,fontFamily=FontFamily.Monospace,style=if(large) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium)
}
