package com.laluan.my

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val installed get()="v${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}"

@Composable
internal fun AboutContent(updates:AppUpdates,tr:(String)->String,go:(String)->Unit,link:(String)->Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Image(painterResource(R.drawable.app_icon),null,Modifier.size(72.dp))
        Spacer(Modifier.height(12.dp))
        Text("Laluan MY",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
        Text(installed+" · "+updates.patches.active.title,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    ActionGroup {
        ActionRow(Icons.Default.Refresh,tr("App updates"),if(updates.badge || updates.patches.pending!=null)tr("Update available") else tr("Check for updates")){go("App updates")}
        ActionRow(Icons.AutoMirrored.Filled.List,tr("What's new"),tr("Release history")){go("What's new")}
    }
    SectionTitle(tr("Maps & navigation"))
    ActionGroup {
        ActionRow(Icons.Default.Place,tr("Map attribution"),"OpenStreetMap · OpenMapTiles · OpenFreeMap"){go("Map attribution")}
        ActionRow(Icons.Default.Info,tr("Navigation services")){go("Navigation services")}
    }
    SectionTitle(tr("Privacy & legal"))
    ActionGroup {
        ActionRow(Icons.Default.Lock,tr("Privacy & data")){go("Privacy & data")}
        ActionRow(Icons.AutoMirrored.Filled.List,tr("Open-source licences")){go("Open-source licences")}
        ActionRow(Icons.Default.Info,tr("Terms & disclaimer")){go("Terms & disclaimer")}
    }
    SectionTitle(tr("Project"))
    ActionGroup {
        ActionRow(Icons.Default.Share,"GitHub",REPO){link(WEB)}
        ActionRow(Icons.Default.Edit,tr("Report an issue")){link("$WEB/issues/new")}
        ActionRow(Icons.Default.Person,tr("Credits")){go("Credits")}
    }
    Box(Modifier.fillMaxWidth().padding(12.dp),contentAlignment=Alignment.Center){
        Text(tr("Made in Malaysia")+" · © 2026 Alan Tan",style=MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun ProductDetails(page:String,tr:(String)->String,link:(String)->Unit) {
    val context=LocalContext.current
    when(page){
        "Map attribution"->ActionGroup{
            ActionRow(Icons.Default.Place,"© OpenStreetMap contributors",tr("Map data")+" · ODbL 1.0"){link("https://www.openstreetmap.org/copyright")}
            ActionRow(Icons.AutoMirrored.Filled.List,"© OpenMapTiles",tr("Vector tile schema")+" · CC BY 4.0"){link("https://openmaptiles.org/docs/terminology/attribution/")}
            ActionRow(Icons.Default.Place,"OpenFreeMap",tr("Map tiles")){link("https://openfreemap.org/")}
            ActionRow(Icons.Default.Info,"MapLibre Native","BSD-2-Clause"){link("https://maplibre.org/")}
        }
        "Navigation services"->ActionGroup{
            ActionRow(Icons.Default.Place,"OSRM",tr("Routing")){link("https://project-osrm.org/")}
            ActionRow(Icons.Default.Search,"Photon",tr("Search")){link("https://github.com/komoot/photon")}
            ActionRow(Icons.AutoMirrored.Filled.List,"Overpass API",tr("Nearby facilities")){link("https://overpass-api.de/")}
            ActionRow(Icons.Default.Place,"Open Location Code","Plus Codes"){link("https://github.com/google/open-location-code")}
            Text("Android Text-to-Speech · "+tr("Voice language"),Modifier.padding(16.dp))
        }
        "Terms & disclaimer"->{
            Text(tr("Guidance is an estimate. Follow road signs and local rules."))
            Text(tr("Coverage and availability depend on third-party services."))
        }
        "Credits"->{
            SectionTitle(tr("Creator & maintainer"))
            Text("Alan Tan")
            Text(tr("Independent, non-profit open-source project"))
            SectionTitle(tr("AI-assisted development"))
            Text("ChatGPT · OpenAI Codex")
            SectionTitle(tr("Built with"))
            Text("Kotlin 2.2.21 · Jetpack Compose · Material 3 Expressive · MapLibre Native 13.8.0")
        }
        "Open-source licences"->{
            listOf("NOTICE" to tr("Credits"),"LICENSE" to "Laluan MY · Apache 2.0",
                "licenses/MapLibre-Native-LICENSE.txt" to "MapLibre Native · BSD-2-Clause").forEach{(path,title)->
                var expanded by remember(path){mutableStateOf(false)}
                ActionGroup{
                    ActionRow(Icons.AutoMirrored.Filled.List,title){expanded=!expanded}
                    if(expanded)Text(remember(path){context.assets.open(path).bufferedReader().use{it.readText()}},
                        Modifier.padding(16.dp),style=MaterialTheme.typography.bodySmall)
                }
            }
            ActionGroup{
                ActionRow(Icons.Default.Info,"Kotlin · AndroidX","Apache 2.0"){link("https://www.apache.org/licenses/LICENSE-2.0")}
            }
        }
        "What's new"->{
            val history by produceState<List<String>>(emptyList()){
                value=withContext(Dispatchers.IO){
                    context.assets.open("CHANGELOG.md").bufferedReader().use{it.readText()}
                        .split(Regex("(?m)^## ")).drop(1)
                }
            }
            var opened by remember{mutableIntStateOf(0)}
            history.forEachIndexed{index,section->
                val header=section.substringBefore('\n')
                val title=header.substringBefore(" — ")
                val date=header.substringAfter(" — ","")
                val expanded=index==opened
                ActionGroup{
                    ListItem(headlineContent={Text("v$title",fontWeight=FontWeight.Bold)},
                        supportingContent={Text(if(index==0) tr("Installed")+" · "+date else date)},
                        trailingContent={Icon(if(expanded)Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,null)},
                        modifier=Modifier.clickable{opened=if(expanded)-1 else index})
                    if(expanded)Column(Modifier.padding(start=16.dp,end=16.dp,bottom=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        section.substringAfter('\n',"").lineSequence().filter{it.isNotBlank()}.forEach{line->
                            if(line.startsWith("### "))SectionTitle(tr(line.drop(4)))
                            else Text(line.replaceFirst(Regex("^- "),"• "),style=MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SoftwareContent(updates:AppUpdates,tr:(String)->String,allowed:()->Boolean,history:()->Unit){
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    val enabled=allowed()
    val r=updates.release
    fun mb(bytes:Long)=String.format(Locale.ROOT,"%.1f MB",bytes/1048576.0)
    SectionTitle(tr("Installed"))
    Text(installed,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
    if(!enabled)Text(tr("Finish navigation to update"))
    else if(updates.status.isNotBlank())Text(tr(updates.status),color=MaterialTheme.colorScheme.primary)
    if(updates.lastCheck>0)Text(tr("Last checked")+" · "+DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(updates.lastCheck)),style=MaterialTheme.typography.bodySmall)
    if(updates.busy && !updates.downloading)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(r!=null){
        ActionGroup{
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                Text("v${r.name} · Build ${r.build}",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                Text(r.date+" · "+mb(r.size))
                if(updates.downloading || updates.bytes>0 && !updates.ready){
                    LinearProgressIndicator(progress={(updates.bytes.toFloat()/r.size).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                    Text(mb(updates.bytes)+" / "+mb(r.size)+if(updates.downloading)" · "+mb(updates.speed)+"/s" else "")
                }
                if(updates.downloading)OutlinedButton(onClick=updates::pause){Text(tr("Pause"))}
                else Button(modifier=Modifier.fillMaxWidth(),enabled=enabled && !updates.busy,onClick={
                    if(updates.ready)scope.launch{updates.install(context,allowed)}
                    else if(allowed())updates.download()
                }){
                    Text(tr(when{updates.ready->"Install";updates.bytes>0->"Resume download";else->"Download update"}))
                }
                if(!updates.busy){
                    TextButton(onClick={updates.dismiss(false)}){Text(tr("Remind me later"))}
                    TextButton(onClick={updates.dismiss(true)}){Text(tr("Skip this version"))}
                }
                if(r.notes.isNotBlank()){
                    SectionTitle(tr("What's new"))
                    Text(r.notes,style=MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    OutlinedButton(enabled=enabled && !updates.busy,onClick=updates::check,modifier=Modifier.fillMaxWidth()){
        Text(tr("Check for updates"))
    }
    ActionGroup{
        ToggleRow(tr("Automatic update checks"),updates.automatic,updates::auto)
        if(updates.automatic)ToggleRow(tr("Auto-download on Wi-Fi"),updates.wifiAuto,updates::wifi)
        ActionRow(Icons.AutoMirrored.Filled.List,tr("Release history")){history()}
    }
}
