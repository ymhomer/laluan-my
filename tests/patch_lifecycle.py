"""Replay signed assets in the real patch client with in-memory Android substitutes."""
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parents[1]
src = root / "app/src/main/java/com/laluan/my"
cache = Path(os.getenv("GRADLE_USER_HOME", Path.home() / ".gradle"))
lib = Path(os.environ["LALUAN_GRADLE_LIB"]) if os.getenv("LALUAN_GRADLE_LIB") else next(cache.glob("wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib"))
classpath = os.pathsep.join(str(item) for item in [*lib.glob("kotlin-stdlib-*.jar"), *lib.glob("groovy-*.jar")])
directory = root / "build"
directory.mkdir(exist_ok=True)

with TemporaryDirectory(dir=directory) as tmp:
    folder = Path(tmp)
    client = (src / "PatchUpdates.kt").read_text()
    client = client[:client.index("import android.")] + """import kotlin.reflect.KProperty
""" + client[client.index("import java.net.URI"):]
    client = client[:client.index("    var uri=URI")] + """
    return File(root,name).readBytes().also{require(it.size in 1..limit)}
}
""" + client[client.index("internal fun signedRelease"):]
    client = client.replace("import java.net.URI", "import java.io.File")
    (folder / "Client.kt").write_text(client)
    adapter = (root / "tests/fixtures/Adapter.kt").read_text().replace("    fun optJSONObject(key", """    fun optBoolean(key:String,default:Boolean)=o[key] as? Boolean?:default
    fun optJSONObject(key""")
    (folder / "Adapter.kt").write_text(adapter)
    (folder / "Runner.kt").write_text('''package com.laluan.my
import java.io.File
import org.json.JSONArray
import kotlin.reflect.KProperty
object BuildConfig { const val VERSION_CODE=37;const val VERSION_NAME="0.9.3-alpha.2" }
lateinit var root:File
class State<T>(var value:T){
    operator fun getValue(owner:Any?,key:KProperty<*>)=value
    operator fun setValue(owner:Any?,key:KProperty<*>,v:T){value=v}
}
fun <T> mutableStateOf(x:T)=State(x)
class SharedPreferences{
    val data=mutableMapOf<String,Any?>()
    fun getString(key:String,fallback:String?)=data[key] as? String?:fallback
    fun getBoolean(key:String,fallback:Boolean)=data[key] as? Boolean?:fallback
    fun getInt(key:String,fallback:Int)=data[key] as? Int?:fallback
    fun putString(key:String,value:String?){data[key]=value}
    fun putInt(key:String,value:Int){data[key]=value}
    fun putBoolean(key:String,value:Boolean){data[key]=value}
    fun remove(key:String){data.remove(key)}
    fun edit(block:SharedPreferences.()->Unit){block()}
}
fun main(args:Array<String>){
    root=File(args[0])
    val tag=args[1]
    val releases=JSONArray(File(args[2]).readText())
    check(tag in signedTags(releases))
    val prefs=SharedPreferences()
    val client=PatchUpdates(prefs)
    val newest=client.newest(listOf(tag))!!
    client.offer(newest)
    check(client.pending==newest && client.active.number==0)
    val payload=client.download(newest)
    client.apply(payload)
    check(client.active.title=="P001" && client.unseen && client.pending==null)
    check(client.newest(listOf(tag))==null)
    val restored=PatchUpdates(prefs)
    check(restored.active==client.active && restored.history.contains("P001"))
    restored.seen()
    check(!PatchUpdates(prefs).unseen)
    prefs.data["pack.37.backup"]=prefs.data["pack.37.active"]
    prefs.data["pack.37.active"]="broken"
    check(PatchUpdates(prefs).active==client.active)
    prefs.data.remove("pack.37.backup")
    check(PatchUpdates(prefs).active.number==0)
    restored.rollback()
    check(restored.active.number==0 && restored.newest(listOf(tag))==null)
    check(runCatching{restored.apply(payload)}.isFailure)
    println("PASS: "+tag+" catalogue, patch download replay, activation, restart, badge, damaged data, backup, rollback and replay protection")
    if(args.size==5){
        val base=File(args[3])
        val target=File(args[4])
        val d=newest.data.json.optJSONObject("delta")!!
        val patch=File(root,"build36-to-37.delta")
        val result=File(root,"reconstructed.tmp")
        check(fileDigest(base)==d.optString("base") && fileDigest(patch)==d.optString("sha256"))
        try{
            rebuild(base,patch,result,target.length()){}
            check(fileDigest(result)==fileDigest(target) && fileDigest(result)==d.optString("target"))
            println("PASS: Kotlin reconstruction of the signed APK from Build 36 and delta")
        }finally{result.delete()}
    }
}
''')
    jar = directory / "patch-client.jar"
    subprocess.run(["java", "-cp", str(lib / "*"), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
                    "-no-stdlib", "-no-reflect", "-classpath", classpath, "-d", jar,
                    *(src / (n + ".kt") for n in ["RoadPolicy", "RoadData", "LiveData", "RouteProgress", "PatchPolicy", "ReleasePolicy"]),
                    *folder.glob("*.kt")], check=True)
    if len(sys.argv) > 1:
        subprocess.run(["java", "-cp", str(jar) + os.pathsep + classpath, "com.laluan.my.RunnerKt", *sys.argv[1:]], check=True)
