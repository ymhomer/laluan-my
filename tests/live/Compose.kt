package androidx.compose.runtime
import kotlin.reflect.KProperty
class State<T>(@Volatile var item:T){
 operator fun getValue(owner:Any?,key:KProperty<*>)=item
 operator fun setValue(owner:Any?,key:KProperty<*>,new:T){item=new}
}
fun <T> mutableStateOf(value:T)=State(value)
fun <K,V> mutableStateMapOf()=java.util.concurrent.ConcurrentHashMap<K,V>()
