package android.util
import java.io.*
class AtomicFile(val baseFile:File){
 fun startWrite()=baseFile.outputStream()
 fun finishWrite(out:FileOutputStream)=out.close()
 fun failWrite(out:FileOutputStream)=out.close()
 fun readFully()=baseFile.readBytes()
}
