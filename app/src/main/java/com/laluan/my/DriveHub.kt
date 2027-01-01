package com.laluan.my

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.math.RoundingMode
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val FUEL_SOURCE="https://data.gov.my/data-catalogue/fuelprice"
internal const val SUBSIDY_PORTAL="https://www.budimadani.gov.my/"
internal val fuelDate:DateTimeFormatter=DateTimeFormatter.ofPattern("dd MMM yyyy",Locale.ENGLISH)

@Composable internal fun HubGrid(entries:List<String>,tr:(String)->String,open:(String)->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val columns=if(maxWidth<312.dp || LocalDensity.current.fontScale>1.16f)2 else 3
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            entries.chunked(columns).forEach{group->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    group.forEach{key->
                        Surface(onClick={open(key)},modifier=Modifier.weight(1f).fillMaxHeight(),
                            shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface){
                            Column(Modifier.padding(6.dp).heightIn(min=68.dp),horizontalAlignment=Alignment.CenterHorizontally,
                                verticalArrangement=Arrangement.spacedBy(6.dp,Alignment.CenterVertically)){
                                val tint=MaterialTheme.colorScheme.primary
                                when(key){
                                    "Fuel prices","Fuel"->Icon(painterResource(R.drawable.ic_fuel),null,Modifier.size(24.dp),tint=tint)
                                    "Parking"->Icon(painterResource(R.drawable.ic_parking),null,Modifier.size(24.dp),tint=tint)
                                    "Weather","Water levels","Toll rates"->DriveGlyph(when(key){
                                        "Weather"->Advisory.RAIN;"Water levels"->Advisory.WATER;else->Advisory.TOLL
                                    },tint,Modifier.size(24.dp))
                                    else->Icon(when(key){
                                        "Navigation audio"->Icons.Default.Notifications
                                        "Live Cam"->Icons.Default.PlayArrow
                                        "SOS"->Icons.Default.Warning
                                        "R&R"->Icons.Default.Place
                                        else->Icons.Default.Info
                                    },null,Modifier.size(24.dp),tint=if(key=="SOS")MaterialTheme.colorScheme.error else tint)
                                }
                                Text(tr(key),textAlign=TextAlign.Center,style=MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    repeat(columns-group.size){Spacer(Modifier.weight(1f))}
                }
            }
        }
    }
}

@Composable private fun CostEntry(label:String,value:String,set:(String)->Unit){
    OutlinedTextField(value,{if(it.length<=10)set(it)},modifier=Modifier.fillMaxWidth(),
        label={Text(label)},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
}

@Composable internal fun PriceTools(page:String,weeks:List<FuelWeek>,preferred:PumpRate,east:Boolean,
    consumption:String,routeKm:Double,stamp:String,guidance:Boolean,tr:(String)->String,
    save:(PumpRate,Boolean,String)->Unit,open:(String)->Unit,refresh:()->Unit,link:(String)->Unit){
    var region by rememberSaveable(east){mutableStateOf(east)}
    var rate by rememberSaveable(preferred){mutableStateOf(preferred)}
    var efficiency by rememberSaveable(consumption){mutableStateOf(consumption)}
    val trip=page=="Trip cost"
    val prices=page=="Fuel prices"
    val week=weeks.firstOrNull()
    val base=rate.base(region)
    val retail=week?.sen?.get(base)
    val selected=week?.sen?.get(rate)
    val change=weekChange(weeks,rate)
    val current=rate.scheme.ifEmpty{tr("Retail price")}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text("MOF · data.gov.my",style=MaterialTheme.typography.labelLarge)
            Text(stamp,style=MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick=refresh){Icon(Icons.Default.Refresh,tr("Refresh"))}
    }
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        listOf(PumpRate.PETROL,PumpRate.PREMIUM,if(region)PumpRate.EAST else PumpRate.DIESEL).forEach{grade->
            FilterChip(base==grade,{if(base!=grade)rate=grade},label={Text(grade.grade)})
        }
    }
    if(rate.grade=="Diesel"){
        ToggleRow(tr("Sabah, Sarawak & Labuan"),region){
            region=it
            if(rate.scheme.isEmpty())rate=rate.base(it)
        }
    }
    if(week==null){
        Text(tr("Current prices unavailable"),color=MaterialTheme.colorScheme.error)
    }else{
        Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.primaryContainer){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text(rate.grade+" · "+current,style=MaterialTheme.typography.titleMedium)
                Text(selected?.let{it.priceText()+" / L"}?:tr("Unavailable"),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                if(change!=null)Text(tr("Weekly change")+" · "+when{
                    change==0->tr("Unchanged")
                    change>0->"+"+change.priceText()
                    else->"−"+(-change).priceText()
                },style=MaterialTheme.typography.labelMedium)
                Text(week.date.format(fuelDate)+" – "+week.lastDay.format(fuelDate)+" · MYT",style=MaterialTheme.typography.bodySmall)
            }
        }
        ActionGroup{
            PumpRate.entries.filter{it==base || (it.grade==rate.grade && it.scheme.isNotEmpty())}.forEach{r->
                val value=week.sen[r]
                ActionRow(if(rate==r)Icons.Default.Check else Icons.Default.Info,
                    r.scheme.ifEmpty{tr("Retail price")},value?.let{it.priceText()+" / L"}?:tr("Unavailable"),
                    enabled=value!=null && !guidance,chosen=rate==r){rate=r}
            }
        }
        Text(tr("Weekly rates, not station quotes."),style=MaterialTheme.typography.bodySmall)
        if(base!=PumpRate.PREMIUM)Text(tr("Subsidies require eligibility and quota. Neither is checked here."),style=MaterialTheme.typography.bodySmall)
    }
    if(!guidance && !prices && selected!=null){
        var budget by rememberSaveable{mutableStateOf(false)}
        var amount by rememberSaveable(budget){mutableStateOf(if(budget)"50" else "30")}
        var distance by rememberSaveable(routeKm){mutableStateOf(if(routeKm>0)String.format(Locale.ROOT,"%.2f",routeKm) else "")}
        var tolls by rememberSaveable{mutableStateOf("")}
        val per100=decimalEntry(efficiency,100)
        val toll=decimalEntry(tolls,99999,true)
        val units=if(trip){
            CostEntry(tr("Distance")+" (km)",distance){distance=it}
            CostEntry(tr("Consumption")+" (L/100 km)",efficiency){efficiency=it}
            CostEntry(tr("Known tolls (optional)")+" · RM",tolls){tolls=it}
            val km=decimalEntry(distance,100000)
            if(km!=null && per100!=null && (tolls.isBlank() || toll!=null))tripLitres(km,per100) else null
        }else{
            ToggleRow(tr("Enter budget in RM"),budget){budget=it}
            CostEntry(if(budget)"RM" else tr("Litres"),amount){amount=it}
            decimalEntry(amount,99999)
        }
        if(units==null)Text(tr("Check your numbers"),color=MaterialTheme.colorScheme.error)
        else{
            val fill=fillEstimate(units,!trip && budget,selected,retail)
            Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.secondaryContainer){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                    Text(tr("Estimated fuel")+" · "+fill.litres.setScale(2,RoundingMode.HALF_UP)+" L")
                    Text(fill.cost.moneyText(),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                    fill.saving?.let{Text(tr("Potential savings")+" · "+it.moneyText())}
                    if(trip)Text(if(toll!=null)tr("Including entered tolls")+" · "+(fill.cost+toll).moneyText() else tr("Tolls excluded"))
                }
            }
        }
    }
    if(!guidance){
        if(rate!=preferred || east!=region || (trip && efficiency!=consumption)){
            Button(onClick={save(rate,region,efficiency)},enabled=selected!=null && decimalEntry(efficiency,100)!=null,modifier=Modifier.fillMaxWidth()){
                Text(tr("Save fuel preferences"))
            }
        }
        if(prices){
            Button(onClick={open("Fuel")},modifier=Modifier.fillMaxWidth()){Text(tr("Find nearby stations"))}
            SectionTitle(tr("Price history"))
            weeks.forEach{w->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text(w.date.format(fuelDate),Modifier.weight(1f))
                    Text(w.sen[rate]?.priceText()?:"—",fontWeight=FontWeight.Medium)
                }
            }
        }
        TextButton(onClick={link(FUEL_SOURCE)}){Text("data.gov.my · CC BY 4.0")}
        TextButton(onClick={link(SUBSIDY_PORTAL)}){Text("BUDI MADANI · "+tr("Check eligibility"))}
    }
}
