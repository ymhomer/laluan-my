package android.content
import java.io.File
class Context(val cacheDir:File){
 val applicationContext get()=this
 val assets get()=this
 fun open(name:String)=File("app/src/main/assets",name).inputStream()
}
