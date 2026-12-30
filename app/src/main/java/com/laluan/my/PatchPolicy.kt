package com.laluan.my

import java.io.File
import java.io.RandomAccessFile
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

internal data class Pack(
    val number:Int=0, val note:String="", val tollMetres:Int=800, val cameraMetres:Int=550,
    val tolerance:Int=12, val previewSeconds:Int=5, val hidden:Set<String> = emptySet(),
    val periods:Boolean=true, val accent:String="ocean", val labels:Map<String,List<String>> = emptyMap(),
    val fees:List<Tariff> = emptyList()
){
    val title get()=if(number==0)"—" else "P"+number.toString().padStart(3,'0')
}
internal data class PatchMeta(val version:Int,val name:String,val hash:String,val bytes:Int,val tag:String)
internal fun digest(data:ByteArray)=MessageDigest.getInstance("SHA-256").digest(data).joinToString(""){"%02x".format(it)}
internal fun fileDigest(file:File):String{
    val md=MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use{f->
        val b=ByteArray(65536)
        while(true){val count=f.read(b);if(count<0)break;md.update(b,0,count)}
    }
    return md.digest().joinToString(""){"%02x".format(it)}
}

internal object PatchPolicy {
    private const val KEY="MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEIEoMwQPkrMPBKYYUMod0wRerEcq0DTHKKI1VULndEv1dl3BnFFtAJDmZd84j9gqERG73jux5aV2nTe18S15Low=="
    fun manifest(raw:ByteArray,sig:ByteArray,tag:String):JSONObject {
        require(raw.size in 1..16384 && sig.size in 64..80)
        val verifier=Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(KEY))))
        verifier.update(raw)
        require(verifier.verify(sig))
        val json=JSONObject(String(raw,Charsets.UTF_8))
        require(json.optLong("schema")==1L && json.optString("app")=="com.laluan.my" && json.optString("tag")==tag)
        return json
    }
    fun patch(j:JSONObject,build:Int,channel:String):PatchMeta? {
        val p=j.optJSONObject("patch")?:return null
        val min=p.optLong("minBuild")
        val max=p.optLong("maxBuild")
        val n=p.optLong("number")
        require(n in 1..999999L && min>0 && max>=min && p.optString("mode")=="cumulative")
        val name="LaluanMY-P"+n.toString().padStart(3,'0')+".lmpatch"
        val hash=p.optString("sha256")
        val size=p.optLong("size")
        require(hash.matches(Regex("[0-9a-f]{64}")) && size in 1..262144L && p.optString("file")==name)
        if(build.toLong() !in min..max || p.optString("track")!=channel)return null
        return PatchMeta(n.toInt(),name,hash,size.toInt(),j.optString("tag"))
    }
    fun decode(meta:PatchMeta,bytes:ByteArray):Pack {
        require(bytes.size==meta.bytes && digest(bytes)==meta.hash)
        val o=JSONObject(String(bytes,Charsets.UTF_8))
        require(o.keys().asSequence().all{it in setOf("number","note","tollMetres","cameraMetres","tolerance","previewSeconds","hidden","periods","accent","labels","fees")})
        fun int(key:String,range:IntRange)=o.optString(key).toInt().also{require(it in range)}
        require(int("number",1..999999)==meta.version)
        val hidden=o.optJSONArray("hidden")?:JSONArray("[]")
        require(hidden.length()<=500)
        val keys=(0 until hidden.length()).map{
            hidden.getJSONObject(it).optString("id").also{v->require(v.matches(Regex("[nr][1-9][0-9]{0,15}")))}
        }.toSet()
        val labels=mutableMapOf<String,List<String>>()
        val strings=o.optJSONObject("labels")?:JSONObject("{}")
        for(key in strings.keys()){
            require(key in setOf("Morning","Afternoon","Night","Local forecast","Along route","Current location","Sources"))
            labels[key]=strings.optString(key).split('|').also{list->require(list.size==5 && list.all{it.isNotBlank() && it.length<=60 && it.none(Char::isISOControl)})}
        }
        val note=o.optString("note")
        require(note.isNotBlank() && note.length<=220 && note.none(Char::isISOControl))
        val accent=o.optString("accent")
        require(accent in setOf("ocean","teal","indigo") && o.optString("periods") in setOf("show","hide"))
        return Pack(meta.version,note,int("tollMetres",300..1500),int("cameraMetres",250..1000),
            int("tolerance",5..15),int("previewSeconds",3..6),keys,o.optString("periods")=="show",accent,labels,
            o.optJSONObject("fees")?.let(::rates).orEmpty())
    }
}

// Reconstruct into a private temporary file. Require normal APK verification before installation.
internal fun rebuild(old:File,delta:File,out:File,size:Long,checkActive:()->Unit){
    require(size in 1..256L*1024*1024)
    RandomAccessFile(delta,"r").use{patch->
        val header=StringBuilder()
        while(true){
            val c=patch.read()
            if(c==10)break
            require(c in 32..126 && header.length<524288)
            header.append(c.toChar())
        }
        val plan=JSONArray(header.toString())
        require(plan.length() in 1..16000)
        val start=patch.filePointer
        var written=0L
        val buffer=ByteArray(65536)
        RandomAccessFile(old,"r").use{base->
            out.outputStream().buffered().use{target->
                for(i in 0 until plan.length()){
                    val op=plan.getJSONArray(i)
                    val file=when(op.optLong(0)){0L->base;1L->patch;else->error("Unknown span")}
                    val offset=op.optLong(1)
                    var left=op.optLong(2)
                    val origin=if(file===patch)start else 0L
                    require(op.length()==3 && left in 1..size-written && offset in 0..file.length()-origin-left)
                    file.seek(origin+offset)
                    written+=left
                    while(left>0){
                        checkActive()
                        val count=minOf(left,buffer.size.toLong()).toInt()
                        file.readFully(buffer,0,count)
                        target.write(buffer,0,count)
                        left-=count
                    }
                }
                require(written==size)
            }
        }
    }
}
