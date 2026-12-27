package com.laluan.my

import android.os.LocaleList
import java.util.Locale

internal object Language {
    val names=linkedMapOf("en" to "English","ms" to "Bahasa Melayu","zh-Hans" to "简体中文","zh-Hant" to "繁體中文","ta" to "தமிழ்")
    fun code(locale:Locale):String?=when(locale.language){
        "en","ms","ta"->locale.language
        "zh"->if(locale.script=="Hant" || locale.script.isEmpty() && locale.country in setOf("TW","HK","MO"))"zh-Hant" else "zh-Hans"
        else->null
    }
    fun resolve(locales:LocaleList):String=(0 until locales.size()).firstNotNullOfOrNull{code(locales[it])}?:"en"
    private val labels=LABELS.lineSequence().associate{line->
        val columns=line.split('|')
        columns.first() to columns.drop(1)
    }
    private val indices=names.keys.drop(1).withIndex().associate{it.value to it.index}
    fun text(code:String,key:String):String=indices[code]?.let{labels[key]?.get(it)}?:key

    private val distance=Regex("In ([0-9]+) metres, (.+)")
    private val exit=Regex("Take exit ([0-9]+) at the roundabout")
    private val actions=listOf("Take the exit","Take the ramp","Head","Merge","Keep","Continue","Turn")
    fun instruction(code:String,key:String):String{
        if(code=="en")return key
        distance.matchEntire(key)?.let{match->
            val prefix=text(code,"In # metres,").replace("#",match.groupValues[1])
            return prefix+" "+instruction(code,match.groupValues[2])
        }
        val action=key.substringBefore(" onto ")
        val translated=exit.matchEntire(action)?.let{
            text(code,"Take exit # at the roundabout").replace("#",it.groupValues[1])
        } ?: text(code,action).takeIf{it!=action} ?: run{
            val prefix=actions.firstOrNull{action.startsWith("$it ")}?:return key
            val suffix=action.removePrefix("$prefix ")
            if(suffix !in labels)return key
            text(code,prefix)+" "+text(code,suffix)
        }
        val road=key.substringAfter(" onto ","")
        return if(road.isEmpty())translated else "$translated ${text(code,"onto")} $road"
    }

    private const val LABELS="""Language|Bahasa|语言|語言|மொழி
Voice language|Bahasa suara|语音语言|語音語言|குரல் மொழி
System default|Ikut sistem|跟随系统|跟隨系統|சாதன மொழி
Offline voice unavailable|Suara luar talian tiada|离线语音不可用|離線語音無法使用|இணையமில்லா குரல் இல்லை
Settings|Tetapan|设置|設定|அமைப்புகள்
Where to?|Ke mana?|去哪儿？|去哪裡？|எங்கே செல்லலாம்?
Home|Rumah|家|住家|வீடு
Work|Pejabat|公司|公司|வேலை
Fuel|Petrol|加油站|油站|எரிபொருள்
EV charging|Pengecas EV|充电站|充電站|மின்னேற்றம்
Parking|Parkir|停车场|停車場|நிறுத்தம்
Food|Makanan|餐饮|餐飲|உணவு
Nearby|Berdekatan|附近|附近|அருகில்
Nearby facilities|Kemudahan berdekatan|附近设施|附近設施|அருகிலுள்ள வசதிகள்
Nearby first|Terdekat dahulu|距离优先|距離優先|அருகிலுள்ளவை முதலில்
Best match|Padanan terbaik|最佳匹配|最佳配對|சிறந்த பொருத்தம்
View on map|Lihat pada peta|在地图上查看|在地圖上查看|வரைபடத்தில் காண்க
List|Senarai|列表|清單|பட்டியல்
Route|Laluan|路线|路線|வழி
Change route|Ubah laluan|更改路线|變更路線|வழியை மாற்று
Add stop|Tambah hentian|添加途经点|新增停靠點|நிறுத்தம் சேர்
Change destination|Tukar destinasi|更改目的地|更換目的地|இலக்கை மாற்று
Next destination|Destinasi seterusnya|下一个目的地|下一個目的地|அடுத்த இலக்கு
Keep remaining stops|Kekalkan baki hentian|保留剩余途经点|保留剩餘停靠點|மீதமுள்ள நிறுத்தங்களை வை
Route unchanged. Try again.|Laluan kekal. Cuba lagi.|路线未更改，请重试。|路線未變更，請重試。|வழி மாறவில்லை. மீண்டும் முயற்சிக்கவும்.
Stop already in the trip|Hentian sudah ada|已添加此途经点|已新增此停靠點|நிறுத்தம் ஏற்கனவே உள்ளது
Maximum five stops|Maksimum lima hentian|最多五个途经点|最多五個停靠點|அதிகபட்சம் ஐந்து நிறுத்தங்கள்
Choose location on map|Pilih lokasi pada peta|在地图上选点|在地圖上選點|வரைபடத்தில் இடத்தைத் தேர்ந்தெடு
Long press the map · Cancel|Tekan lama peta · Batal|长按地图 · 取消|長按地圖 · 取消|வரைபடத்தை அழுத்திப் பிடி · ரத்து
Selected map point|Titik pada peta|地图选点|地圖選點|தேர்ந்தெடுத்த இடம்
Search unavailable|Carian tidak tersedia|搜索不可用|搜尋無法使用|தேடல் கிடைக்கவில்லை
Cancel|Batal|取消|取消|ரத்து
Close|Tutup|关闭|關閉|மூடு
Back|Kembali|返回|返回|பின்
Save|Simpan|保存|儲存|சேமி
Delete|Padam|删除|刪除|நீக்கு
Remove|Buang|移除|移除|அகற்று
Rename|Namakan semula|重命名|重新命名|பெயர் மாற்று
Refresh|Muat semula|刷新|重新整理|புதுப்பி
Retry|Cuba lagi|重试|重試|மீண்டும் முயற்சி
Retry route|Cuba laluan semula|重新规划路线|重新規劃路線|மீண்டும் வழி தேடு
Retry search|Cari semula|重新搜索|重新搜尋|மீண்டும் தேடு
Recent|Terkini|最近|最近|சமீபத்தியவை
Favorites|Kegemaran|收藏|我的最愛|விருப்பங்கள்
Trip history|Sejarah perjalanan|行程记录|行程記錄|பயண வரலாறு
Trip information|Maklumat perjalanan|行程信息|行程資訊|பயண விவரம்
Trip complete|Perjalanan selesai|行程完成|行程完成|பயணம் முடிந்தது
Ended early|Tamat awal|提前结束|提前結束|முன்கூட்டியே முடிந்தது
End early|Tamatkan awal|提前结束|提前結束|முன்கூட்டியே முடி
Started|Mula|开始|開始|தொடக்கம்
Ended|Tamat|结束|結束|முடிவு
Trip time|Tempoh|行程用时|行程時間|பயண நேரம்
Tracked|Jarak direkod|记录距离|記錄距離|பதிவான தூரம்
Start navigation|Mula navigasi|开始导航|開始導航|வழிகாட்டலைத் தொடங்கு
End navigation|Tamatkan navigasi|结束导航|結束導航|வழிகாட்டலை முடி
Arrived|Tiba|已到达|已抵達|வந்தடைந்தீர்கள்
Arriving|Hampir tiba|即将到达|即將抵達|நெருங்குகிறீர்கள்
Mark arrived|Tandakan tiba|标记已到达|標記已抵達|வந்ததாகக் குறி
Undo arrival|Batalkan ketibaan|撤销到达标记|撤銷抵達標記|வருகையை நீக்கு
Find parking|Cari parkir|找停车场|找停車場|நிறுத்தம் தேடு
Route back|Laluan kembali|返回目的地|返回目的地|திரும்பிச் செல்லவும்
Navigate|Navigasi|导航|導航|வழிகாட்டு
Continue|Teruskan|继续|繼續|தொடரவும்
Skip|Langkau|跳过|略過|தவிர்
Resume|Sambung|继续行程|繼續行程|தொடரவும்
Resume trip|Sambung perjalanan|继续行程|繼續行程|பயணத்தைத் தொடரவும்
Pause|Jeda|暂停|暫停|இடைநிறுத்து
Paused|Dijeda|已暂停|已暫停|இடைநிறுத்தப்பட்டது
Preview|Pratonton|预览|預覽|முன்னோட்டம்
Along route|Sepanjang laluan|沿途|沿途|வழியில்
Nearest|Terdekat|最近|最近|அருகிலுள்ளது
About|Perihal|关于|關於|பற்றி
Appearance|Paparan|外观|外觀|தோற்றம்
Auto|Auto|自动|自動|தானாக
Day|Siang|白天|白天|பகல்
Night|Malam|夜晚|夜晚|இரவு
Auto-start navigation|Mula navigasi automatik|自动开始导航|自動開始導航|தானியங்கி வழிகாட்டல்
Voice guidance|Panduan suara|语音导航|語音導航|குரல் வழிகாட்டல்
Voice volume|Kelantangan suara|语音音量|語音音量|குரல் அளவு
Navigation audio|Audio navigasi|导航音频|導航音訊|வழிகாட்டல் ஒலி
Avoid tolls|Elak tol|避开收费路段|避開收費路段|சுங்கம் தவிர்
Avoid highways|Elak lebuh raya|避开高速公路|避開高速公路|நெடுஞ்சாலை தவிர்
Reduce media volume|Perlahankan media|降低媒体音量|降低媒體音量|ஊடக ஒலியைக் குறை
Pause media|Jeda media|暂停媒体|暫停媒體|ஊடகத்தை நிறுத்து
Mix audio|Campur audio|混合音频|混合音訊|ஒலியைக் கலக்கு
Mute guidance|Senyapkan panduan|静音导航|導航靜音|வழிகாட்டல் ஒலியை நிறுத்து
Call status|Status panggilan|通话状态|通話狀態|அழைப்பு நிலை
Components & updates|Komponen dan kemas kini|组件和更新|元件與更新|கூறுகள் மற்றும் புதுப்பிப்புகள்
No live traffic|Tiada trafik langsung|无实时路况|無即時路況|நேரடி போக்குவரத்து இல்லை
Route steps|Langkah laluan|路线步骤|路線步驟|வழிப் படிகள்
Upcoming turns|Selekoh seterusnya|前方转弯|前方轉彎|அடுத்த திருப்பங்கள்
Replay voice guidance|Ulang panduan suara|重播语音导航|重播語音導航|குரல் வழிகாட்டலை மீண்டும் கேள்
Exact address|Alamat tepat|准确地址|完整地址|சரியான முகவரி
Adjust pin|Laras pin|调整标记|調整標記|குறியை மாற்று
Choose on map|Pilih pada peta|在地图上选择|在地圖上選擇|வரைபடத்தில் தேர்வு
Location|Lokasi|位置|位置|இடம்
Shared destination|Destinasi dikongsi|共享目的地|分享的目的地|பகிரப்பட்ட இலக்கு
Shared route|Laluan dikongsi|共享路线|分享的路線|பகிரப்பட்ட வழி
From current location|Dari lokasi semasa|从当前位置|從目前位置|தற்போதைய இடத்திலிருந்து
Use shared start|Guna titik mula dikongsi|使用共享起点|使用分享的起點|பகிரப்பட்ட தொடக்கத்தைப் பயன்படுத்து
Traffic|Trafik|路况|路況|போக்குவரத்து
Live Cam|Kamera|摄像头|攝影機|கேமரா
Traffic info|Maklumat trafik|路况信息|路況資訊|போக்குவரத்துத் தகவல்
Highway cameras|Kamera lebuh raya|高速公路摄像头|高速公路攝影機|நெடுஞ்சாலை கேமராக்கள்
Rest & service areas|Kawasan rehat dan rawat|休息区|休息站|ஓய்விடங்கள்
Roadside assistance|Bantuan tepi jalan|道路救援|道路救援|சாலையோர உதவி
Waiting for precise GPS|Menunggu GPS tepat|等待精确定位|等待精確定位|துல்லியமான GPS க்காக காத்திருக்கிறது
Waiting for guidance|Menunggu panduan|等待导航|等待導航|வழிகாட்டலுக்காகக் காத்திருக்கிறது
Location unavailable|Lokasi tidak tersedia|无法定位|無法定位|இடம் கிடைக்கவில்லை
Confirming road position|Mengesahkan kedudukan|正在确认道路位置|正在確認道路位置|சாலை இடத்தை உறுதிசெய்கிறது
Off route|Tersasar|偏离路线|偏離路線|வழி தவறியது
Finding the planned road|Mencari jalan|正在查找规划道路|正在尋找規劃道路|சாலையைத் தேடுகிறது
Finding a route|Mencari laluan|正在规划路线|正在規劃路線|வழியைத் தேடுகிறது
Route service unavailable · retry|Laluan tidak tersedia · cuba lagi|路线服务不可用 · 重试|路線服務無法使用 · 重試|வழி சேவை இல்லை · மீண்டும் முயல்க
Guidance paused|Panduan dijeda|导航已暂停|導航已暫停|வழிகாட்டல் இடைநிறுத்தப்பட்டது
Road|Jalan|道路|道路|சாலை
Routing|Laluan|规划路线|規劃路線|வழி தேடல்
Network|Rangkaian|网络|網路|பிணையம்
Route ready|Laluan sedia|路线已就绪|路線已就緒|வழி தயார்
Ready to continue|Sedia untuk teruskan|可以继续|可以繼續|தொடரத் தயார்
Arrived at stop|Tiba di hentian|已到达途经点|已抵達停靠點|நிறுத்தத்தை அடைந்தீர்கள்
Now|Sekarang|现在|現在|இப்போது
Destination|Destinasi|目的地|目的地|இலக்கு
Ahead|Di hadapan|前方|前方|முன்னால்
Behind|Di belakang|后方|後方|பின்னால்
Left|Di kiri|左侧|左側|இடது
Right|Di kanan|右侧|右側|வலது
Recalculating route|Mengira semula laluan|正在重新规划路线|正在重新規劃路線|வழி மீண்டும் கணக்கிடப்படுகிறது
You are near your destination|Anda hampir tiba|即将到达目的地|即將抵達目的地|இலக்கை நெருங்குகிறீர்கள்
Arrived at your stop|Anda tiba di hentian|已到达途经点|已抵達停靠點|நிறுத்தத்தை அடைந்தீர்கள்
Arrive at destination|Tiba di destinasi|到达目的地|抵達目的地|இலக்கை அடையுங்கள்
Turn left|Belok kiri|左转|左轉|இடதுபுறம் திரும்பவும்
Turn right|Belok kanan|右转|右轉|வலதுபுறம் திரும்பவும்
Turn sharply left|Belok tajam ke kiri|向左急转|向左急轉|கூர்மையாக இடதுபுறம் திரும்பவும்
Turn sharply right|Belok tajam ke kanan|向右急转|向右急轉|கூர்மையாக வலதுபுறம் திரும்பவும்
Bear left|Serong ke kiri|向左前方行驶|向左前方行駛|சற்று இடதுபுறம் செல்லவும்
Bear right|Serong ke kanan|向右前方行驶|向右前方行駛|சற்று வலதுபுறம் செல்லவும்
Continue straight|Teruskan lurus|直行|直行|நேராகச் செல்லவும்
Make a U-turn|Buat pusingan U|掉头|迴轉|திரும்பிச் செல்லவும்
Enter the roundabout|Masuk bulatan|进入环岛|進入圓環|சுற்றுவட்டத்திற்குள் நுழையவும்
Exit the roundabout|Keluar dari bulatan|驶出环岛|駛出圓環|சுற்றுவட்டத்திலிருந்து வெளியேறவும்
Take exit # at the roundabout|Ambil susur keluar # di bulatan|从环岛第 # 个出口驶出|從圓環第 # 個出口駛出|சுற்றுவட்டத்தில் # ஆவது வெளியேறும் வழியைத் தேர்ந்தெடுக்கவும்
In # metres,|Dalam # meter,|# 米后，|# 公尺後，|# மீட்டரில்,
onto|ke|进入|進入|வழியாக
Head|Hala|朝|朝|நோக்கிச் செல்லவும்
Merge|Masuk ke laluan|汇入|匯入|இணையவும்
Keep|Kekal|保持|保持|தொடரவும்
Take the exit|Ambil susur keluar|驶出出口|駛出出口|வெளியேறும் வழியைப் பயன்படுத்தவும்
Take the ramp|Masuk susur|驶入匝道|駛入匝道|இணைப்புச் சாலையைப் பயன்படுத்தவும்
Turn|Belok|转向|轉向|திரும்பவும்
left|kiri|左侧|左側|இடது
right|kanan|右侧|右側|வலது
slight left|serong kiri|左前方|左前方|சற்று இடது
slight right|serong kanan|右前方|右前方|சற்று வலது
sharp left|tajam ke kiri|急左转|急左轉|கூர்மையான இடது
sharp right|tajam ke kanan|急右转|急右轉|கூர்மையான வலது
straight|lurus|直行|直行|நேராக
ahead|di hadapan|前方|前方|முன்னால்
uturn|pusingan U|掉头|迴轉|திரும்பவும்
Have you arrived?|Sudah tiba?|已到达？|已抵達？|வந்துவிட்டீர்களா?
I’ve arrived|Saya sudah tiba|我已到达|我已抵達|வந்துவிட்டேன்
Tap to return to guidance|Ketik untuk kembali|点击返回导航|點按返回導航|வழிகாட்டலுக்குத் திரும்பத் தொடவும்
Laluan MY navigation|Navigasi Laluan MY|Laluan MY 导航|Laluan MY 導航|Laluan MY வழிகாட்டல்"""
}
