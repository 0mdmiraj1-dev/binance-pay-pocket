package com.tradershohan.pocketpay

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import com.tradershohan.pocketpay.icons.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Positive = Color(0xFF2EBD85)
private val PocketColors = darkColorScheme(
    primary=Color(0xFFFFBF19), onPrimary=Color(0xFF16120A),
    primaryContainer=Color(0xFF2A2210), onPrimaryContainer=Color(0xFFFFBF19),
    background=Color(0xFF0A0C11), onBackground=Color(0xFFF9F9F7),
    surface=Color(0xFF10131A), onSurface=Color(0xFFF9F9F7),
    surfaceVariant=Color(0xFF191D27), onSurfaceVariant=Color(0xFF8F98A8),
    surfaceContainerHigh=Color(0xFF151922), surfaceContainerLow=Color(0xFF10131A), surfaceContainer=Color(0xFF12151D),
    outline=Color(0xFF2A3040), outlineVariant=Color(0xFF1E2330),
    error=Color(0xFFF2616B), onError=Color(0xFF1B0709),
    tertiary=Positive, onTertiary=Color(0xFF06231A)
)
@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: Int) = Font(R.font.manrope, FontWeight(weight),
    variationSettings=FontVariation.Settings(FontVariation.weight(weight)))
val Manrope = FontFamily(manrope(400), manrope(500), manrope(600), manrope(700), manrope(800))
private val base = Typography()
private fun TextStyle.brand(weight: Int) = copy(fontFamily=Manrope, fontWeight=FontWeight(weight))
private val PocketType = Typography(
    displayLarge=base.displayLarge.brand(800), displayMedium=base.displayMedium.brand(800), displaySmall=base.displaySmall.brand(800),
    headlineLarge=base.headlineLarge.brand(800), headlineMedium=base.headlineMedium.brand(800), headlineSmall=base.headlineSmall.brand(700),
    titleLarge=base.titleLarge.brand(700), titleMedium=base.titleMedium.brand(700), titleSmall=base.titleSmall.brand(600),
    bodyLarge=base.bodyLarge.brand(500), bodyMedium=base.bodyMedium.brand(500), bodySmall=base.bodySmall.brand(500),
    labelLarge=base.labelLarge.brand(700), labelMedium=base.labelMedium.brand(600), labelSmall=base.labelSmall.brand(600)
)
@Composable fun PocketTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme=PocketColors, typography=PocketType, shapes=Shapes(
        extraSmall=RoundedCornerShape(8.dp), small=RoundedCornerShape(10.dp), medium=RoundedCornerShape(14.dp), large=RoundedCornerShape(18.dp)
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
/** The owner's loader artwork: the mark inside a turning ring. */
@Composable fun BrandLoader(label: String="Loading", size: Int=96) {
    val transition=if(motionEnabled()) rememberInfiniteTransition(label="Brand loader") else null
    val angle=transition?.animateFloat(0f,360f,infiniteRepeatable(tween(1000,easing=LinearEasing)),label="Ring")?.value ?: 0f
    val color=MaterialTheme.colorScheme.primary
    Box(Modifier.size(size.dp).semantics { contentDescription=label; progressBarRangeInfo=ProgressBarRangeInfo.Indeterminate },contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke=this.size.minDimension*.05f
            val inset=stroke/2
            val arc=Size(this.size.width-stroke,this.size.height-stroke)
            drawArc(color.copy(alpha=.18f),0f,360f,false,Offset(inset,inset),arc,style=Stroke(stroke))
            drawArc(color,angle-90f,117f,false,Offset(inset,inset),arc,style=Stroke(stroke,cap=StrokeCap.Round))
        }
        Image(painterResource(R.drawable.ic_mark),null,Modifier.height((size*.48f).dp))
    }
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
    val opacity=transition?.animateFloat(.45f,.9f,infiniteRepeatable(tween(850),RepeatMode.Reverse),label="Skeleton pulse")?.value ?: .7f
    Box(Modifier.fillMaxWidth(width).height(height.dp).alpha(opacity)
        .background(MaterialTheme.colorScheme.surfaceVariant,MaterialTheme.shapes.extraSmall))
}
@Composable fun DataSkeleton(rows: Int=3) {
    Column(Modifier.fillMaxWidth().semantics { contentDescription="Loading data" },verticalArrangement=Arrangement.spacedBy(16.dp)) {
        repeat(rows) { Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceVariant,MaterialTheme.shapes.small))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) { SkeletonLine(.7f); SkeletonLine(.4f,10) }
        } }
    }
}
@Composable fun border() = BorderStroke(1.dp,MaterialTheme.colorScheme.outline)
/** Vault-style card: flat, thin border, no shadow. */
@Composable fun Panel(modifier: Modifier=Modifier, padding: Int=16, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface,border=border()) {
        Column(Modifier.fillMaxWidth().padding(padding.dp),verticalArrangement=Arrangement.spacedBy(14.dp),content=content)
    }
}
@Composable fun SectionLabel(text: String, trailing: @Composable (() -> Unit)?=null) {
    Row(Modifier.fillMaxWidth().heightIn(min=24.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(text.uppercase(),Modifier.weight(1f),style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.4.sp),color=MaterialTheme.colorScheme.onSurfaceVariant)
        trailing?.invoke()
    }
}
@Composable fun Section(title: String?=null, trailing: @Composable (() -> Unit)?=null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if(title!=null) SectionLabel(title,trailing)
        Panel(content=content)
    }
}
@Composable fun IconTile(icon: ImageVector, tint: Color=MaterialTheme.colorScheme.primary, size: Int=40) {
    Surface(Modifier.size(size.dp),shape=MaterialTheme.shapes.small,color=MaterialTheme.colorScheme.surfaceVariant,border=border()) {
        Box(contentAlignment=Alignment.Center) { Icon(icon,null,Modifier.size((size*.5f).dp),tint=tint) }
    }
}
@Composable fun SquareButton(icon: ImageVector, label: String, enabled: Boolean=true, loading: Boolean=false, onClick: () -> Unit) {
    Surface(onClick=onClick,enabled=enabled&&!loading,modifier=Modifier.size(44.dp),shape=MaterialTheme.shapes.small,
        color=MaterialTheme.colorScheme.surface,border=border()) {
        Box(contentAlignment=Alignment.Center) {
            if(loading) FourDots(label="$label in progress",modifier=Modifier.scale(.7f))
            else Icon(icon,label,Modifier.size(20.dp),tint=if(enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable fun PageHeader(icon: ImageVector, title: String, subtitle: String, onBack: (() -> Unit)?=null, actions: @Composable RowScope.() -> Unit={}) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        if(onBack!=null) SquareButton(Icons.AutoMirrored.Outlined.ArrowBack,"Back",onClick=onBack) else IconTile(icon,size=44)
        Column(Modifier.weight(1f)) {
            Text(title,style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        actions()
    }
}
@Composable fun ListRow(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(horizontal=14.dp,vertical=12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        IconTile(icon,size=38)
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(title,style=MaterialTheme.typography.titleSmall)
            Text(description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun ListGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface,border=border()) { Column(content=content) }
}
@Composable fun RowDivider() { HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant) }
@Composable fun ActionButton(text: String, model: AppModel, operation: Operation, enabled: Boolean=true,
    secondary: Boolean=false, danger: Boolean=false, icon: ImageVector?=null, onClick: () -> Unit) {
    val loading=UiState.loading(model.activeOperation,operation)
    val content: @Composable RowScope.() -> Unit = {
        Box(contentAlignment=Alignment.Center) {
            Row(Modifier.alpha(if(loading) 0f else 1f).then(if(loading) Modifier.clearAndSetSemantics {} else Modifier),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                if(icon!=null) Icon(icon,null,Modifier.size(18.dp))
                Text(text)
            }
            if(loading) FourDots(label="$text in progress")
        }
    }
    val modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)
    val shape=MaterialTheme.shapes.small
    if(secondary || danger) OutlinedButton(onClick,modifier,enabled=enabled&&!model.busy,shape=shape,
        border=BorderStroke(1.dp,if(danger) MaterialTheme.colorScheme.error.copy(alpha=.6f) else MaterialTheme.colorScheme.outline),
        colors=ButtonDefaults.outlinedButtonColors(contentColor=if(danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary),content=content)
    else Button(onClick,modifier,enabled=enabled&&!model.busy,shape=shape,content=content)
}
@Composable fun Field(label: String,value: String,change: (String)->Unit,secret: Boolean=false,decimal: Boolean=false,enabled: Boolean=true,
    placeholder: String="",trailing: @Composable (() -> Unit)?=null) {
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(value,onValueChange=change,modifier=Modifier.fillMaxWidth().semantics { contentDescription=label },singleLine=true,enabled=enabled,
            shape=MaterialTheme.shapes.small,trailingIcon=trailing,
            placeholder=if(placeholder.isNotBlank()) ({ Text(placeholder,color=MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.6f)) }) else null,
            colors=OutlinedTextFieldDefaults.colors(unfocusedBorderColor=MaterialTheme.colorScheme.outline,
                unfocusedContainerColor=MaterialTheme.colorScheme.background,focusedContainerColor=MaterialTheme.colorScheme.background,
                disabledContainerColor=MaterialTheme.colorScheme.background),
            visualTransformation=if(secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions=KeyboardOptions(keyboardType=if(secret) KeyboardType.Password else if(decimal) KeyboardType.Decimal else KeyboardType.Text))
    }
}
@Composable fun InfoButton(title: String,text: String) {
    var open by remember { mutableStateOf(false) }
    SquareButton(Icons.Outlined.Info,"About $title",onClick={open=true})
    if(open) PocketDialog(Icons.Outlined.Info,title,text,"Got it",onConfirm={open=false},onDismiss={open=false})
}
@Composable fun PocketDialog(icon: ImageVector,title: String,text: String,confirm: String,onConfirm: ()->Unit,onDismiss: ()->Unit,
    dismiss: String?=null,danger: Boolean=false) {
    AlertDialog(onDismissRequest=onDismiss,containerColor=MaterialTheme.colorScheme.surfaceContainerHigh,shape=MaterialTheme.shapes.large,
        icon={Icon(icon,null,tint=if(danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)},
        title={Text(title,style=MaterialTheme.typography.titleLarge)},
        text={Text(text,Modifier.verticalScroll(rememberScrollState()),color=MaterialTheme.colorScheme.onSurfaceVariant)},
        confirmButton={TextButton(onClick=onConfirm) { Text(confirm,color=if(danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }},
        dismissButton=if(dismiss!=null) ({ TextButton(onClick=onDismiss) { Text(dismiss,color=MaterialTheme.colorScheme.onSurfaceVariant) } }) else null)
}
@Composable fun EmptyState(icon: ImageVector,title: String) {
    Column(Modifier.fillMaxWidth().padding(vertical=28.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
        IconTile(icon,tint=MaterialTheme.colorScheme.onSurfaceVariant,size=48)
        Text(title,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun DetailRow(label: String,value: String) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        Text(label,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium.copy(fontWeight=FontWeight.SemiBold),
            textAlign=androidx.compose.ui.text.style.TextAlign.End)
    }
}
@Composable fun Badge(text: String,color: Color) {
    Surface(color=color.copy(alpha=.12f),shape=MaterialTheme.shapes.extraSmall,border=BorderStroke(1.dp,color.copy(alpha=.3f))) {
        Text(text,Modifier.padding(horizontal=8.dp,vertical=3.dp),color=color,style=MaterialTheme.typography.labelSmall)
    }
}
@Composable fun StatusBadge(status: String) {
    val color=when(UiState.paymentKind(status)) {
        FeedbackKind.SUCCESS -> Positive
        FeedbackKind.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Badge(if(status=="INITIAL") "Processing" else status.lowercase().replaceFirstChar { it.uppercase() },color)
}
@Composable fun Money(text: String,large: Boolean=false) {
    Text(text,style=if(large) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleSmall,maxLines=1)
}
