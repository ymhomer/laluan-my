package com.laluan.my
import java.time.LocalDate
fun main(){
    val d=LocalDate.of(2027,1,1)
    val csv="""series_type,date,ron97,ron95,diesel,diesel_eastmsia,ron95_budi95,diesel_budi
level,2026-12-24,3.8,3.41,4,2.2,1.99,2.1
level,2026-12-31,3.7,3.37,4.22,4.20,1.99,2.1
level,2027-01-07,4,4,4,4,2,2
change_weekly,2026-12-31,0,0,0,0,0,0"""
    val rows=fuelWeeks(csv,d)
    val first=rows.first()
    check(first.sen[PumpRate.PETROL]==337 && first.sen[PumpRate.BUDI95]==199)
    check(first.sen[PumpRate.BUDI_DIESEL]==210 && first.sen[PumpRate.SKDS]==null)
    check(first.sen[PumpRate.BUDI_DIESEL.base(true)]==420 && first.sen[PumpRate.DIESEL]==422)
    check(weekChange(rows,PumpRate.PETROL)==-4 && weekChange(rows,PumpRate.SKDS)==null)
    check(first.valid(d.plusDays(5)) && !first.valid(d.plusDays(6)))
    check(fuelWeeks(csv,d.plusDays(6)).first().sen[PumpRate.PETROL]==400)
    check(runCatching{fuelWeeks(csv,d.plusDays(13))}.isFailure)
    check(runCatching{fuelWeeks(csv+"\nlevel,2026-12-31,2,2,2,2,2,2",d)}.isFailure)
    check(fuelWeeks(csv.replace(",1.99,",",0,"),d).first().sen[PumpRate.BUDI95]==null)
    check(listOf("0","-1","1e4","NaN","999999",".").all{decimalEntry(it,100)==null})
    val test=fillEstimate(30.toBigDecimal(),false,199,337)
    check(test.cost.moneyText()=="RM 59.70" && test.saving?.moneyText()=="RM 41.40")
    check(fillEstimate(50.toBigDecimal(),true,199,337).litres.toDouble() in 25.125..25.126)
    val litres=tripLitres(50.toBigDecimal(),decimalEntry("7,5",100)!!)
    check(fillEstimate(litres,false,337,null).cost.moneyText()=="RM 12.64")
    println("PASS: weekly fuel periods, missing schemes, regional diesel, duplicate dates, budget, litres and trip costs")
}
