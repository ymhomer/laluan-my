package com.laluan.my

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SheetHeader(title:String,closeText:String,backText:String,onClose:()->Unit,
                         back:(()->Unit)?=null,expand: (() -> Unit)?=null,expanded:Boolean=false,
                         expandText:String="Resize panel") {
    Row(Modifier.fillMaxWidth().padding(start=if(back==null)20.dp else 6.dp,end=6.dp),
        verticalAlignment=Alignment.CenterVertically) {
        if(back!=null) IconButton(onClick=back){ Icon(Icons.Default.ArrowBack,backText) }
        Text(title,Modifier.weight(1f),fontSize=22.sp,lineHeight=27.sp,fontWeight=FontWeight.SemiBold,
            maxLines=2,overflow=TextOverflow.Ellipsis)
        if(expand!=null) IconButton(onClick=expand){
            Icon(if(expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,expandText)
        }
        IconButton(onClick=onClose){ Icon(Icons.Default.Close,closeText) }
    }
}

@Composable
internal fun BoxScope.LaluanSheet(title:String, tr:(String)->String, close:()->Unit, back:(()->Unit)?=null,
    expanded:Boolean=false, resize:((Boolean)->Unit)?=null, right:Boolean=false, full:Boolean=false,
    compact:Boolean=false, content:@Composable ColumnScope.()->Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val wide=maxWidth>=520.dp && maxWidth>maxHeight
        val edge=if(wide) if(right) Alignment.CenterEnd else Alignment.CenterStart else Alignment.BottomCenter
        val height=when{
            wide || maxHeight<380.dp -> 1f
            full -> .94f
            expanded -> .8f
            compact -> .57f
            else -> .5f
        }
        val shape=if(wide) RoundedCornerShape(24.dp) else RoundedCornerShape(topStart=28.dp,topEnd=28.dp)
        val latestClose by rememberUpdatedState(close)
        val latestResize by rememberUpdatedState(resize)
        Surface(Modifier.align(edge).fillMaxWidth(if(wide) .56f else 1f).fillMaxHeight(height),
            shape=shape,shadowElevation=6.dp,color=MaterialTheme.colorScheme.surfaceContainerLow) {
            Column {
                Box(Modifier.fillMaxWidth().height(if(wide)12.dp else 22.dp).pointerInput(expanded){
                    var drag=0f
                    detectVerticalDragGestures(onDragStart={drag=0f},onDragEnd={
                        if(drag>24.dp.toPx()){
                            if(expanded && latestResize!=null) latestResize?.invoke(false) else latestClose()
                        }else if(drag< -24.dp.toPx()) latestResize?.invoke(true)
                    }){c,y->c.consume();drag+=y}
                },contentAlignment=Alignment.Center){
                    Box(Modifier.size(44.dp,4.dp).background(MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(4.dp)))
                }
                SheetHeader(title,tr("Close"),tr("Back"),close,back,
                    if(resize!=null && !wide && !full) ({resize(!expanded)}) else null,expanded,tr("Resize panel"))
                Box(Modifier.weight(1f).fillMaxWidth()){
                    Column(Modifier.fillMaxSize(),content=content)
                }
            }
        }
    }
}

@Composable
internal fun ActionGroup(content:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface){
        Column(content=content)
    }
}

@Composable
internal fun SectionTitle(label:String) {
    Text(label,style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary,
        modifier=Modifier.padding(start=4.dp,top=6.dp,bottom=2.dp))
}

@Composable
internal fun ActionRow(icon:ImageVector,label:String,detail:String="",enabled:Boolean=true,
                       chosen:Boolean=false, action:()->Unit){
    ListItem(modifier=Modifier.fillMaxWidth().heightIn(min=56.dp).clickable(enabled=enabled,onClick=action),
        leadingContent={Icon(icon,null,tint=if(enabled)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)},
        headlineContent={Text(label,fontWeight=FontWeight.Medium,color=if(enabled)MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)},
        supportingContent=if(detail.isBlank())null else {{Text(detail,maxLines=3,overflow=TextOverflow.Ellipsis)}},
        trailingContent={Icon(if(chosen)Icons.Default.Check else Icons.Default.KeyboardArrowRight,null)},
        colors=ListItemDefaults.colors(containerColor=if(chosen)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface))
}

@Composable
internal fun ToggleRow(label:String,value:Boolean,set:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).clickable{set(!value)}.padding(horizontal=14.dp),
        verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f).padding(end=8.dp))
        Switch(value,onCheckedChange=set)
    }
}
