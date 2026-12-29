// JVM-only subset for fixture tests. Android provides org.json on the device.
package org.json

import groovy.json.JsonSlurper
import groovy.json.JsonOutput

class JSONObject(private val o:Map<*,*>){
    constructor(raw:String):this(JsonSlurper().parseText(raw) as Map<*,*>)
    fun optJSONObject(key:String)=(o[key] as? Map<*,*>)?.let(::JSONObject)
    fun optJSONArray(key:String)=(o[key] as? List<*>)?.let(::JSONArray)
    fun optDouble(key:String)=o[key]?.toString()?.toDoubleOrNull()?:Double.NaN
    fun optLong(key:String)=(o[key] as? Number)?.toLong()?:0L
    fun optString(key:String)=o[key]?.toString()?:""
    fun keys()=o.keys.map{it.toString()}.iterator()
}
class JSONArray(private val a:List<*>){
    constructor(raw:String):this(JsonSlurper().parseText(raw) as List<*>)
    fun length()=a.size
    fun optJSONObject(i:Int)=(a.getOrNull(i) as? Map<*,*>)?.let(::JSONObject)
    fun getJSONObject(i:Int)=optJSONObject(i)!!
    fun getJSONArray(i:Int)=JSONArray(a[i] as List<*>)
    fun optLong(i:Int)=(a.getOrNull(i) as? Number)?.toLong()?:0L
    fun getDouble(i:Int)=(a[i] as Number).toDouble()
    fun optDouble(i:Int)=(a.getOrNull(i) as? Number)?.toDouble()?:Double.NaN
    override fun toString()=JsonOutput.toJson(a)
}
