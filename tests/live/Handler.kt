package android.os
object Looper{ fun getMainLooper()=0 }
class Handler(dummy:Int){
 fun post(callback:()->Unit)=callback()
 fun removeCallbacksAndMessages(any:Any?){}
}
