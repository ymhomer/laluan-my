package com.laluan.my

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

internal enum class PumpRate(val column:String,val grade:String,val scheme:String=""){
    PETROL("ron95","RON95"),BUDI95("ron95_budi95","RON95","BUDI95"),SKPS("ron95_skps","RON95","SKPS"),
    PREMIUM("ron97","RON97"),DIESEL("diesel","Diesel"),EAST("diesel_eastmsia","Diesel"),
    BUDI_DIESEL("diesel_budi","Diesel","BUDI Diesel"),SKDS("diesel_skds","Diesel","SKDS");
    fun base(east:Boolean)=when(grade){"RON95"->PETROL;"RON97"->PREMIUM;else->if(east)EAST else DIESEL}
}

internal data class FuelWeek(val date:LocalDate,val sen:Map<PumpRate,Int>){
    val lastDay:LocalDate get()=date.plusDays(6)
    fun valid(today:LocalDate)=today in date..lastDay
}

// The file includes weekly differences, historical gaps and occasionally pre-announced rates.
// Read by column name. Do not treat empty values, zero or change_weekly as pump prices.
internal fun fuelWeeks(csv:String,today:LocalDate):List<FuelWeek>{
    val lines=csv.lineSequence().iterator()
    fun fields(line:String)=line.split(',').map{it.trim().removeSurrounding("\"")}
    val header=fields(lines.next().removePrefix("\uFEFF"))
    require(header.distinct().size==header.size && header.containsAll(listOf("series_type","date","ron95","ron97","diesel")))
    val rows=mutableMapOf<LocalDate,FuelWeek>()
    for(line in lines){
        if(line.isBlank())continue
        val cells=fields(line)
        if(cells.getOrNull(header.indexOf("series_type"))!="level")continue
        val date=LocalDate.parse(cells[header.indexOf("date")])
        if(date>today || date<today.minusDays(70))continue
        require(cells.size==header.size)
        val rates=mutableMapOf<PumpRate,Int>()
        for(rate in PumpRate.entries){
            val v=cells.getOrNull(header.indexOf(rate.column))?.takeIf{it.isNotEmpty()}?:continue
            if(!v.matches(Regex("[0-9]{1,2}([.][0-9]{1,2})?")))continue
            val price=BigDecimal(v).movePointRight(2).intValueExact()
            if(price in 1..9999)rates[rate]=price
        }
        require(rates.isNotEmpty())
        val row=FuelWeek(date,rates)
        require(rows.put(date,row)?.let{it==row}!=false)
    }
    return rows.values.sortedByDescending{it.date}.take(8).also{require(it.firstOrNull()?.valid(today)==true)}
}

internal fun weekChange(rows:List<FuelWeek>,rate:PumpRate):Int?{
    val now=rows.firstOrNull()?:return null
    val prior=rows.firstOrNull{it.date==now.date.minusDays(7)}?:return null
    return (now.sen[rate]?:return null)-(prior.sen[rate]?:return null)
}

internal fun decimalEntry(input:String,maximum:Int,zero:Boolean=false):BigDecimal?{
    val token=input.trim().replace(',','.')
    if(!token.matches(Regex("[0-9]{1,6}([.][0-9]{1,3})?")))return null
    return token.toBigDecimal().takeIf{it<=maximum.toBigDecimal() && (zero || it.signum()>0)}
}

internal data class FillEstimate(val litres:BigDecimal,val cost:BigDecimal,val saving:BigDecimal?)
internal fun fillEstimate(amount:BigDecimal,budget:Boolean,sen:Int,retail:Int?):FillEstimate{
    require(amount.signum()>0 && sen>0)
    val price=BigDecimal.valueOf(sen.toLong(),2)
    val litres=if(budget)amount.divide(price,10,RoundingMode.HALF_UP) else amount
    return FillEstimate(litres,if(budget)amount else litres*price,
        retail?.takeIf{it>sen}?.let{litres*BigDecimal.valueOf((it-sen).toLong(),2)})
}
internal fun tripLitres(km:BigDecimal,per100:BigDecimal)=(km*per100).movePointLeft(2)
internal fun BigDecimal.moneyText()="RM "+setScale(2,RoundingMode.HALF_UP).toPlainString()
internal fun Int.priceText()=BigDecimal.valueOf(toLong(),2).moneyText()
