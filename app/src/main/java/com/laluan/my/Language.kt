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
    private val labels=sequenceOf(HUB_LABELS,CORE_LABELS,EXTRA_LABELS).flatMap{it.lineSequence()}.associate{line->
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

    // Keep each UTF-8 constant below the JVM class file limit.
    private const val HUB_LABELS="""Drive Hub|Hab pemanduan|驾驶中心|駕駛中心|ஓட்டுநர் மையம்
Weather|Cuaca|天气|天氣|வானிலை
Water levels|Paras air|水位|水位|நீர்மட்டம்
Route alerts|Amaran laluan|路线提醒|路線提醒|வழி எச்சரிக்கைகள்
SOS|SOS|SOS|SOS|SOS
Tools|Alat|工具|工具|கருவிகள்
Fuel prices|Harga bahan api|油价|油價|எரிபொருள் விலை
Retail price|Harga runcit|普通零售价|一般零售價|சில்லறை விலை
Current prices unavailable|Harga semasa tidak tersedia|暂无本期油价|暫無本期油價|தற்போதைய விலை கிடைக்கவில்லை
Weekly change|Perubahan mingguan|较上周|較上週|வார மாற்றம்
Unchanged|Kekal|持平|持平|மாற்றமில்லை
Weekly price reminder|Peringatan harga mingguan|每周油价变动提醒|每週油價變動提醒|வார விலை மாற்ற அறிவிப்பு
Price history|Sejarah harga|历史油价|歷史油價|விலை வரலாறு
Find nearby stations|Cari stesen berdekatan|查找附近油站|尋找附近油站|அருகிலுள்ள நிலையங்கள்
Check eligibility|Semak kelayakan|查询资格|查詢資格|தகுதியைச் சரிபார்
Weekly rates, not station quotes.|Harga mingguan, bukan harga khusus stesen.|每周公布价，非单站报价。|每週公布價，非單站報價。|வார விலை. நிலையத்தின் தனிப்பட்ட விலை அல்ல.
Subsidies require eligibility and quota. Neither is checked here.|Subsidi tertakluk pada kelayakan dan kuota. Kedua-duanya tidak disemak di sini.|补贴须符合资格且有剩余额度，本应用未核实两者。|補貼須符合資格且有剩餘額度，本應用未核實兩者。|மானியத்துக்குத் தகுதியும் ஒதுக்கீடும் தேவை. இங்கு அவை சரிபார்க்கப்படவில்லை.
Sabah, Sarawak & Labuan|Sabah, Sarawak & Labuan|沙巴、砂拉越和纳闽|沙巴、砂拉越和納閩|சபா, சரவாக் மற்றும் லாபுவான்
Save fuel preferences|Simpan pilihan bahan api|保存燃油偏好|儲存燃油偏好|எரிபொருள் விருப்பத்தைச் சேமி
Fuel calculator|Kalkulator bahan api|加油计算器|加油計算機|எரிபொருள் கணிப்பான்
Trip cost|Kos perjalanan|行程费用|行程費用|பயணச் செலவு
Enter budget in RM|Masukkan bajet dalam RM|按金额输入（RM）|按金額輸入（RM）|பட்ஜெட்டை RM இல் உள்ளிடு
Litres|Liter|升|公升|லிட்டர்
Check your numbers|Semak nilai yang diisi|请检查输入的数值|請檢查輸入的數值|எண்களைச் சரிபார்க்கவும்
Potential savings|Anggaran penjimatan|预计节省|預計節省|சாத்தியமான சேமிப்பு
Estimated fuel|Anggaran bahan api|预计燃油|預計燃油|எரிபொருள் மதிப்பீடு
Distance|Jarak|距离|距離|தூரம்
Consumption|Penggunaan bahan api|平均油耗|平均油耗|எரிபொருள் பயன்பாடு
Known tolls (optional)|Tol diketahui (pilihan)|已知过路费（选填）|已知過路費（選填）|தெரிந்த சுங்கம் (விருப்பம்)
Including entered tolls|Termasuk tol yang diisi|含已输入的过路费|含已輸入的過路費|உள்ளிட்ட சுங்கம் உட்பட
Tolls excluded|Tidak termasuk tol|未含过路费|未含過路費|சுங்கம் சேர்க்கப்படவில்லை
No current reminders|Tiada peringatan semasa|暂无提醒|暫無提醒|தற்போது நினைவூட்டல்கள் இல்லை
Reference rates only|Kadar rujukan sahaja|仅供参考，未确认本次收费|僅供參考，未確認本次收費|குறிப்புக்கான கட்டணங்கள் மட்டும்"""
    private const val CORE_LABELS="""Language|Bahasa|语言|語言|மொழி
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
Laluan MY navigation|Navigasi Laluan MY|Laluan MY 导航|Laluan MY 導航|Laluan MY வழிகாட்டல்
Back to map|Kembali ke peta|返回地图|返回地圖|வரைபடத்திற்குத் திரும்பு
Could not restore trip|Perjalanan tidak dapat dipulihkan|无法恢复行程|無法恢復行程|பயணத்தை மீட்டெடுக்க முடியவில்லை
Your saved trip has not been cleared.|Perjalanan tersimpan anda belum dipadamkan.|已保留您保存的行程。|已保留您儲存的行程。|உங்கள் சேமித்த பயணம் நீக்கப்படவில்லை.
Restoring trip|Memulihkan perjalanan|正在恢复行程|正在恢復行程|பயணம் மீட்டெடுக்கப்படுகிறது
Trip backup unavailable|Perjalanan gagal disandarkan|行程备份失败|行程備份失敗|பயணத்தைச் சேமிக்க முடியவில்லை
Discard unfinished trip?|Buang perjalanan yang belum tamat?|删除未完成的行程？|刪除未完成的行程？|முடியாத பயணத்தை நீக்கவா?
Follow app language|Ikut bahasa aplikasi|跟随应用语言|跟隨應用程式語言|செயலியின் மொழியைப் பயன்படுத்து
Test voice|Uji suara|试听语音|試聽語音|குரலைச் சோதிக்கவும்
Voice preview unavailable|Pratonton suara tidak tersedia|无法试听语音|無法試聽語音|குரல் மாதிரி கிடைக்கவில்லை
Route again|Rancang semula|再次规划路线|再次規劃路線|மீண்டும் வழி தேடு
Search trips|Cari perjalanan|搜索行程|搜尋行程|பயணங்களைத் தேடு
Export GPX|Eksport GPX|导出 GPX|匯出 GPX|GPX ஏற்றுமதி
GPX saved|GPX disimpan|已保存 GPX|已儲存 GPX|GPX சேமிக்கப்பட்டது
Could not export trip|Gagal mengeksport perjalanan|无法导出行程|無法匯出行程|பயணத்தை ஏற்றுமதி செய்ய முடியவில்லை
Clear all|Kosongkan semua|全部清除|全部清除|அனைத்தையும் நீக்கு
Clear|Kosongkan|清除|清除|அழி
Delete all trips?|Padam semua perjalanan?|删除全部行程？|刪除全部行程？|எல்லாப் பயணங்களையும் நீக்கவா?
Delete this trip?|Padam perjalanan ini?|删除此行程？|刪除此行程？|இப்பயணத்தை நீக்கவா?
Saved on this device · Last 100 trips|Disimpan pada peranti ini · 100 perjalanan terkini|仅保存在本机 · 最近 100 次行程|僅儲存在本機 · 最近 100 次行程|இந்தச் சாதனத்தில் சேமித்த கடைசி 100 பயணங்கள்
No recorded trips yet.|Belum ada rekod perjalanan.|暂无行程记录|尚無行程紀錄|பயணப் பதிவுகள் இல்லை
No matches|Tiada padanan|没有符合的结果|沒有符合的結果|பொருத்தங்கள் இல்லை
Move stop earlier|Dahulukan hentian|提前停靠|提前停靠|நிறுத்தத்தை முன்னேற்று
Remove stop|Buang hentian|移除停靠点|移除停靠點|நிறுத்தத்தை அகற்று
Updating route|Mengemas kini laluan|正在更新路线|正在更新路線|வழி புதுப்பிக்கப்படுகிறது
Enable precise location to follow a route.|Benarkan lokasi tepat untuk navigasi.|请开启精确定位以开始导航。|請開啟精確定位以開始導航。|வழிகாட்டலுக்குத் துல்லியமான இருப்பிடத்தை அனுமதிக்கவும்.
Share the location from Maps or enter a place name|Kongsi lokasi dari Maps atau masukkan nama tempat|从地图分享位置或输入地点名称|從地圖分享位置或輸入地點名稱|வரைபடத்தில் இருந்து இடத்தைப் பகிரவும் அல்லது இடத்தின் பெயரை உள்ளிடவும்
Could not read trip history.|Gagal membaca sejarah perjalanan.|无法读取行程记录|無法讀取行程紀錄|பயண வரலாற்றைப் படிக்க முடியவில்லை
Could not save trip history.|Gagal menyimpan sejarah perjalanan.|无法保存行程记录|無法儲存行程紀錄|பயண வரலாற்றைச் சேமிக்க முடியவில்லை
Searching mapped places…|Mencari tempat…|正在搜索地图…|正在搜尋地圖…|இடங்களைத் தேடுகிறது…
Best match first|Padanan terbaik dahulu|优先显示最佳匹配|優先顯示最佳符合項目|சிறந்த பொருத்தம் முதலில்
Nearby first · straight-line distance|Terdekat dahulu · jarak garis lurus|附近优先 · 直线距离|附近優先 · 直線距離|அருகில் முதலில் · நேர்கோட்டு தூரம்
Searching nearby…|Mencari di sekitar…|正在搜索附近地点…|正在搜尋附近地點…|அருகில் தேடுகிறது…
Checking road access…|Menyemak akses jalan…|正在检查道路入口…|正在檢查道路入口…|சாலை அணுகலைச் சரிபார்க்கிறது…
Nearest · estimated driving time|Terdekat · anggaran masa memandu|最近 · 预计行驶时间|最近 · 預計行駛時間|அருகில் · மதிப்பிட்ட பயண நேரம்
Along route · estimated detour|Sepanjang laluan · anggaran lencongan|沿途 · 预计绕行时间|沿途 · 預計繞行時間|வழியில் · கூடுதல் நேரம்
Facility services unavailable · retry|Carian kemudahan gagal · cuba lagi|无法搜索设施 · 重试|無法搜尋設施 · 重試|வசதிகளைத் தேட முடியவில்லை · மீண்டும் முயல்க
No fuel stations found · retry|Tiada stesen minyak · cuba lagi|未找到加油站 · 重试|找不到油站 · 重試|பெட்ரோல் நிலையம் காணவில்லை · மீண்டும் முயல்க
No facilities found in available map data|Tiada kemudahan pada peta|地图中未找到设施|地圖中找不到設施|வரைபடத்தில் வசதிகள் இல்லை
GPS unavailable|GPS tidak tersedia|GPS 不可用|GPS 無法使用|GPS கிடைக்கவில்லை
Checking GPS|Menyemak GPS|检查定位中|檢查定位中|GPS சரிபார்க்கப்படுகிறது
Route overview|Gambaran laluan|路线总览|路線總覽|வழிக் கண்ணோட்டம்
Follow driving view|Ikut kenderaan|跟随车辆|跟隨車輛|வாகனத்தைப் பின்தொடர்
Starts after 5 seconds with a fresh, precise GPS fix.|Bermula selepas 5 saat dengan lokasi GPS terkini yang tepat.|获取精确位置后，5 秒后自动开始。|取得精確位置後，5 秒後自動開始。|துல்லியமான GPS கிடைத்த 5 வினாடிகளில் தொடங்கும்.
Routing preferences apply to the next route. Provider support varies.|Pilihan digunakan untuk laluan seterusnya, bergantung pada penyedia.|偏好将在下次规划时生效，视服务商支持而定。|偏好將在下次規劃時生效，視服務商支援而定。|அடுத்த வழிக்கான விருப்பங்கள் சேவை வழங்குநரைப் பொறுத்தவை.
Usual route|Laluan biasa|常用路线|常用路線|வழக்கமான வழி
Fastest|Terpantas|最快|最快|விரைவானது
ATM|ATM|提款机|提款機|ஏடிஎம்
Access unverified|Akses belum disahkan|入口未核实|入口未核實|அணுகல் உறுதியாகவில்லை
Add before destination|Tambah sebelum destinasi|在终点前添加|在終點前新增|இலக்குக்கு முன் சேர்
Alerts only|Amaran sahaja|仅提醒|僅提醒|எச்சரிக்கைகள் மட்டும்
Along-route facilities|Kemudahan sepanjang laluan|沿途设施|沿途設施|வழியிலுள்ள வசதிகள்
Any brand|Semua jenama|所有品牌|所有品牌|எல்லா நிறுவனங்களும்
Apply changes|Gunakan perubahan|应用更改|套用變更|மாற்றங்களைப் பயன்படுத்து
Arrival & trips|Ketibaan dan perjalanan|抵达与行程|抵達與行程|வருகையும் பயணங்களும்
Auto-hide map controls|Sembunyi kawalan peta secara automatik|自动隐藏地图控件|自動隱藏地圖控制項|வரைபடக் கட்டுப்பாடுகளைத் தானாக மறை
Check other routes|Semak laluan lain|查找其他路线|尋找其他路線|வேறு வழிகளைத் தேடு
Compact guidance|Panduan ringkas|精简导航|精簡導航|சுருக்கமான வழிகாட்டல்
Current location|Lokasi semasa|当前位置|目前位置|தற்போதைய இடம்
Display|Paparan|显示|顯示|காட்சி
EV|EV|充电|充電|மின்சாரம்
Effects volume|Kelantangan kesan bunyi|音效音量|音效音量|ஒலி விளைவின் அளவு
Exit|Susur keluar|出口|出口|வெளியேறும் வழி
Fuel brand|Jenama minyak|油站品牌|油站品牌|எரிபொருள் நிறுவனம்
Full guidance|Panduan penuh|完整语音|完整語音|முழு வழிகாட்டல்
GPS recovered|GPS pulih|GPS 已恢复|GPS 已恢復|GPS மீண்டது
Guidance stays active until you end the trip.|Panduan kekal aktif sehingga anda menamatkan perjalanan.|导航将持续至你结束行程。|導航將持續至你結束行程。|நீங்கள் பயணத்தை முடிக்கும் வரை வழிகாட்டல் தொடரும்.
Hold and drag to reorder|Tekan lama dan seret untuk menyusun|长按并拖动排序|長按並拖曳排序|வரிசைப்படுத்த அழுத்திப் பிடித்து இழுக்கவும்
Keep arrival marker|Kekalkan penanda ketibaan|保留抵达标记|保留抵達標記|வருகைக் குறியை வைத்திரு
Left-hand controls in portrait|Kawalan kiri dalam mod potret|竖屏时在左侧显示控件|直向時在左側顯示控制項|செங்குத்துத் திரையில் இடப்புறக் கட்டுப்பாடுகள்
Manage stops|Urus hentian|管理途经点|管理停靠點|நிறுத்தங்களை நிர்வகி
Media playback|Main balik media|媒体播放|媒體播放|ஊடக இயக்கம்
Move stop later|Alih hentian ke bawah|下移途经点|下移停靠點|நிறுத்தத்தைக் கீழே நகர்த்து
Navigation|Navigasi|导航|導航|வழிசெலுத்தல்
Navigation layout|Susun atur navigasi|导航布局|導航版面|வழிசெலுத்தல் அமைப்பு
Near destination|Dekat destinasi|终点附近|終點附近|இலக்குக்கு அருகில்
Near me|Dekat saya|我的附近|我的附近|எனக்கு அருகில்
No alternative routes|Tiada laluan lain|暂无其他路线|暫無其他路線|வேறு வழிகள் இல்லை
No saved places|Tiada tempat disimpan|暂无收藏地点|尚無已儲存的地點|சேமித்த இடங்கள் இல்லை
Online searches and routes send locations to map providers.|Carian dan laluan dalam talian menghantar lokasi kepada penyedia peta.|在线搜索和路线规划会向地图服务商发送位置。|線上搜尋和路線規劃會向地圖服務商傳送位置。|இணையத் தேடல்களும் வழிகளும் வரைபட வழங்குநர்களுக்கு இடங்களை அனுப்பும்.
Options|Pilihan|选项|選項|விருப்பங்கள்
Personal|Peribadi|个人|個人|தனிப்பட்டவை
Pharmacy|Farmasi|药房|藥房|மருந்தகம்
Privacy & data|Privasi dan data|隐私与数据|隱私與資料|தனியுரிமையும் தரவும்
Quick tools|Alat pantas|快捷工具|快捷工具|விரைவுக் கருவிகள்"""
    private const val EXTRA_LABELS="""R&R|R&R|休息站|休息站|ஓய்விடம்
Remove favorite|Buang kegemaran|取消收藏|移除收藏|விருப்பத்திலிருந்து நீக்கு
Reorder|Susun semula|重新排序|重新排序|வரிசையை மாற்று
Replace|Ganti|替换|取代|மாற்று
Replace stop|Ganti hentian|替换途经点|更換停靠點|நிறுத்தத்தை மாற்று
Resize panel|Ubah saiz panel|调整面板大小|調整面板大小|பகுதி அளவை மாற்று
Review route|Semak laluan|预览路线|預覽路線|வழியைச் சரிபார்
Route preferences|Pilihan laluan|路线偏好|路線偏好|வழி விருப்பங்கள்
Save place|Simpan tempat|收藏地点|儲存地點|இடத்தைச் சேமி
Saved places|Tempat disimpan|已收藏地点|已儲存的地點|சேமித்த இடங்கள்
Share|Kongsi|分享|分享|பகிர்
Show arrival shortcut|Papar pintasan ketibaan|显示抵达快捷键|顯示抵達快捷鍵|வருகைக் குறுக்குவழியைக் காட்டு
Show fuel ahead|Papar stesen minyak di hadapan|显示前方油站|顯示前方油站|முன்னுள்ள எரிபொருள் நிலையத்தைக் காட்டு
Silent|Senyap|静音|靜音|அமைதி
Sound effects|Kesan bunyi|提示音|提示音|ஒலி விளைவுகள்
Sound effects are muted|Kesan bunyi disenyapkan|提示音已静音|提示音已靜音|ஒலி விளைவுகள் முடக்கப்பட்டுள்ளன
Stops updated|Hentian dikemas kini|途经点已更新|停靠點已更新|நிறுத்தங்கள் புதுப்பிக்கப்பட்டன
Straight-line distance · access unverified|Jarak lurus · akses belum disahkan|直线距离 · 入口未核实|直線距離 · 入口未核實|நேர்க்கோட்டுத் தொலைவு · அணுகல் உறுதியாகவில்லை
System|Sistem|系统|系統|அமைப்பு
Then|Kemudian|然后前往|接著前往|பின்னர்
Time difference|Perbezaan masa|时间变化|時間變化|நேர வேறுபாடு
Toggle mute|Togol senyap|切换静音|切換靜音|ஒலியை மாற்று
Trip actions|Tindakan perjalanan|行程操作|行程操作|பயணச் செயல்கள்
Trips are saved on this device. GPX exports include precise locations.|Perjalanan disimpan pada peranti ini. Eksport GPX mengandungi lokasi tepat.|行程保存在本机。导出的 GPX 包含精确位置。|行程儲存在本機。匯出的 GPX 包含精確位置。|பயணங்கள் இந்தச் சாதனத்தில் சேமிக்கப்படும். GPX கோப்புகளில் துல்லியமான இடங்கள் உள்ளன.
U-turn required|Perlu pusingan U|需要掉头|需要迴轉|யூ வளைவு தேவை
Undo|Buat asal|撤销|復原|செயல்தவிர்
AI-assisted development|Pembangunan dibantu AI|AI 辅助开发|AI 輔助開發|AI உதவியுடன் உருவாக்கம்
Add after destination|Tambah selepas destinasi|添加到终点之后|加在終點之後|இலக்குக்குப் பிறகு சேர்
After|Selepas|在此站之后|在此站之後|இதற்குப் பிறகு
App updates|Kemas kini aplikasi|应用更新|應用程式更新|செயலி புதுப்பிப்புகள்
Auto-download on Wi-Fi|Muat turun automatik melalui Wi-Fi|使用 Wi-Fi 自动下载|使用 Wi-Fi 自動下載|Wi-Fi வழியாகத் தானாகப் பதிவிறக்கு
Automatic update checks|Semak kemas kini secara automatik|自动检查更新|自動檢查更新|தானாகப் புதுப்பிப்புகளைச் சரிபார்
Built with|Dibina dengan|开发技术|開發技術|பயன்படுத்திய தொழில்நுட்பம்
Check for updates|Semak kemas kini|检查更新|檢查更新|புதுப்பிப்புகளைச் சரிபார்
Checking for updates|Menyemak kemas kini|正在检查更新|正在檢查更新|புதுப்பிப்புகள் சரிபார்க்கப்படுகின்றன
Coverage and availability depend on third-party services.|Liputan dan ketersediaan bergantung pada perkhidmatan pihak ketiga.|覆盖范围与可用性取决于第三方服务。|涵蓋範圍與可用性取決於第三方服務。|சேவைப் பரப்பும் கிடைக்கும் தன்மையும் மூன்றாம் தரப்பைச் சார்ந்தவை.
Creator & maintainer|Pencipta dan penyelenggara|开发与维护|開發與維護|உருவாக்கமும் பராமரிப்பும்
Credits|Penghargaan|鸣谢|製作與致謝|நன்றிகள்
Download interrupted|Muat turun terganggu|下载中断|下載中斷|பதிவிறக்கம் தடைப்பட்டது
Download paused|Muat turun dijeda|下载已暂停|下載已暫停|பதிவிறக்கம் இடைநிறுத்தப்பட்டது
Download update|Muat turun kemas kini|下载更新|下載更新|புதுப்பிப்பைப் பதிவிறக்கு
Downloading|Memuat turun|正在下载|正在下載|பதிவிறக்குகிறது
Finish navigation to update|Tamatkan navigasi untuk mengemas kini|请先结束导航再更新|請先結束導航再更新|புதுப்பிக்க வழிகாட்டலை முடிக்கவும்
Guidance is an estimate. Follow road signs and local rules.|Panduan ialah anggaran. Patuhi papan tanda dan peraturan tempatan.|导航仅供参考。请遵守路标和当地法规。|導航僅供參考。請遵守路標和當地法規。|வழிகாட்டல் ஒரு மதிப்பீடு. சாலை அடையாளங்களையும் உள்ளூர் விதிகளையும் பின்பற்றவும்.
Home, Work and favourites are stored on this device.|Rumah, tempat kerja dan kegemaran disimpan pada peranti ini.|家、工作地点和收藏保存在本机。|家、工作地點和收藏儲存在本機。|வீடு, வேலை மற்றும் பிடித்த இடங்கள் இச்சாதனத்தில் சேமிக்கப்படும்.
Independent, non-profit open-source project|Projek sumber terbuka bebas tanpa keuntungan|独立非营利开源项目|獨立非營利開源專案|சுயாதீன இலாப நோக்கற்ற திறந்த மூலத் திட்டம்
Install|Pasang|安装|安裝|நிறுவு
Installed|Dipasang|已安装|已安裝|நிறுவப்பட்டது
Installer unavailable|Pemasang tidak tersedia|无法打开安装程序|無法開啟安裝程式|நிறுவியைத் திறக்க முடியவில்லை
Last checked|Semakan terakhir|上次检查|上次檢查|கடைசிச் சரிபார்ப்பு
Last place is the destination|Tempat terakhir ialah destinasi|最后一站为终点|最後一站為終點|கடைசி இடமே இலக்கு
Link unavailable|Pautan tidak tersedia|链接不可用|連結無法使用|இணைப்பைத் திறக்க முடியவில்லை
Made in Malaysia|Buatan Malaysia|马来西亚制作|馬來西亞製作|மலேசியாவில் உருவாக்கப்பட்டது
Map attribution|Kredit peta|地图来源与授权|地圖來源與授權|வரைபடத் தரவு ஆதாரங்கள்
Map data|Data peta|地图数据|地圖資料|வரைபடத் தரவு
Map tiles|Jubin peta|地图瓦片|地圖圖磚|வரைபடத் துண்டுகள்
Maps & navigation|Peta dan navigasi|地图与导航|地圖與導航|வரைபடமும் வழிகாட்டலும்
Maps and interface|Peta dan antara muka|地图与界面|地圖與介面|வரைபடமும் இடைமுகமும்
Navigation services|Perkhidmatan navigasi|导航服务|導航服務|வழிகாட்டல் சேவைகள்
Open-source licences|Lesen sumber terbuka|开源许可|開源授權|திறந்த மூல உரிமங்கள்
Privacy & legal|Privasi dan undang-undang|隐私与法律|隱私與法律|தனியுரிமையும் சட்டமும்
Project|Projek|项目|專案|திட்டம்
Ready to install|Sedia dipasang|可安装|可以安裝|நிறுவத் தயார்
Release history|Sejarah keluaran|版本历史|版本歷史|வெளியீட்டு வரலாறு
Remind me later|Ingatkan saya kemudian|稍后提醒|稍後提醒|பிறகு நினைவூட்டு
Reminder in 24 hours|Peringatan dalam 24 jam|24 小时后提醒|24 小時後提醒|24 மணி நேரத்தில் நினைவூட்டல்
Report an issue|Laporkan masalah|报告问题|回報問題|சிக்கலைப் புகாரளி
Resume download|Sambung muat turun|继续下载|繼續下載|பதிவிறக்கத்தைத் தொடரவும்
Search|Cari|搜索|搜尋|தேடு
Skip this version|Langkau versi ini|跳过此版本|略過此版本|இந்தப் பதிப்பைத் தவிர்
Terms & disclaimer|Terma dan penafian|条款与免责声明|條款與免責聲明|விதிகளும் பொறுப்புத் துறப்பும்
Trip updated|Perjalanan dikemas kini|行程已更新|行程已更新|பயணம் புதுப்பிக்கப்பட்டது
Up to date|Versi terkini|已是最新版本|已是最新版本|சமீபத்திய பதிப்பு
Update available|Kemas kini tersedia|发现新版本|發現新版本|புதுப்பிப்பு உள்ளது
Update check failed|Semakan kemas kini gagal|检查更新失败|檢查更新失敗|புதுப்பிப்பைச் சரிபார்க்க முடியவில்லை
Update checks contact GitHub without sending saved places or trip history.|Semakan kemas kini menghubungi GitHub tanpa menghantar tempat tersimpan atau sejarah perjalanan.|检查更新时会连接 GitHub，不会发送收藏或行程历史。|檢查更新時會連接 GitHub，不會傳送收藏或行程紀錄。|புதுப்பிப்பு சோதனை GitHub ஐ அணுகும். சேமித்த இடங்களும் பயண வரலாறும் அனுப்பப்படாது.
Vector tile schema|Skema jubin vektor|矢量瓦片架构|向量圖磚架構|திசையன் வரைபட அமைப்பு
Verification failed|Pengesahan gagal|验证失败|驗證失敗|சரிபார்ப்பு தோல்வி
Verifying update|Mengesahkan kemas kini|正在验证更新|正在驗證更新|புதுப்பிப்பைச் சரிபார்க்கிறது
Version skipped|Versi dilangkau|已跳过此版本|已略過此版本|பதிப்பு தவிர்க்கப்பட்டது
What's new|Perubahan terkini|更新内容|更新內容|புதிய அம்சங்கள்
Allow installation, then tap Install again|Benarkan pemasangan, kemudian ketik Pasang sekali lagi|请允许安装后再次点击安装|請允許安裝後再點選安裝|அனுமதி வழங்கிய பிறகு நிறுவு என்பதை மீண்டும் தட்டவும்
Adaptive tilt|Kecondongan adaptif|自动倾斜|自動傾斜|தானியங்கு சாய்வு
Adaptive zoom|Zum adaptif|自动缩放|自動縮放|தானியங்கு பெரிதாக்கம்
Approximate position|Lokasi anggaran|大致位置|大致位置|தோராயமான இடம்
Auto-start is off|Mula automatik dimatikan|自动启动已关闭|自動啟動已關閉|தானியங்கித் தொடக்கம் முடக்கப்பட்டுள்ளது
Outside commute hours|Di luar waktu perjalanan|不在通勤时段|不在通勤時段|பயண நேரத்திற்கு வெளியே
Commute already handled|Perjalanan ini telah diurus|本次通勤已处理|本次通勤已處理|இந்தப் பயணம் ஏற்கெனவே கையாளப்பட்டது
Another trip is pending|Perjalanan lain belum selesai|还有未完成的行程|還有未完成的行程|மற்றொரு பயணம் நிலுவையில் உள்ளது
Allow precise location|Benarkan lokasi tepat|请允许精确定位|請允許精確定位|துல்லியமான இருப்பிடத்தை அனுமதிக்கவும்
Waiting for a fresh location|Menunggu lokasi terkini|正在等待最新位置|正在等待最新位置|புதிய இருப்பிடத்திற்காகக் காத்திருக்கிறது
Outside the departure area|Di luar kawasan berlepas|不在出发范围内|不在出發範圍內|புறப்படும் பகுதிக்கு வெளியே
Confirm departure|Sahkan perjalanan|请确认出发|請確認出發|புறப்படுவதை உறுதிசெய்யவும்
Preview only|Pratonton sahaja|仅预览|僅預覽|முன்னோட்டம் மட்டும்
Start and wait for GPS|Mula dan tunggu GPS|启动后等待定位|啟動後等待定位|தொடங்கி GPS க்காகக் காத்திரு
Ready to depart|Sedia untuk bertolak|准备出发|準備出發|புறப்படத் தயார்
Retry commute|Cuba semula perjalanan|重试通勤|重試通勤|பயணத்தை மீண்டும் முயலவும்
Usual departure|Waktu bertolak biasa|惯常出发时间|慣常出發時間|வழக்கமான புறப்படும் நேரம்
Later · 10 min|Nanti · 10 min|10 分钟后|10 分鐘後|10 நிமிடம் கழித்து
Within one hour of the set time, the map can start a trip after five seconds. Directions wait for precise GPS.|Dalam sejam sebelum atau selepas waktu yang ditetapkan, perjalanan boleh bermula selepas lima saat. Panduan menunggu GPS tepat.|设定时间前后一小时内，地图可在倒数五秒后启动行程。精确定位后才会指引转向。|設定時間前後一小時內，地圖可在倒數五秒後啟動行程。精確定位後才會指引轉向。|அமைத்த நேரத்திற்கு ஒரு மணி நேரம் முன்னோ பின்னோ, ஐந்து விநாடிகளில் பயணம் தொடங்கலாம். துல்லியமான GPS கிடைத்ததும் வழிகாட்டல் தொடங்கும்.
Update limit reached. Try again later.|Had semakan dicapai. Cuba lagi nanti.|检查次数已达上限，请稍后再试。|檢查次數已達上限，請稍後再試。|புதுப்பிப்புச் சரிபார்ப்பு வரம்பை எட்டியது. பிறகு முயலவும்.
Cannot verify updates. Try again.|Kemas kini tidak dapat disahkan. Cuba lagi.|无法确认更新，请重试。|無法確認更新，請重試。|புதுப்பிப்பைச் சரிபார்க்க முடியவில்லை. மீண்டும் முயலவும்.
Auto-start commute|Mula perjalanan automatik|自动开始通勤|自動開始通勤|தானாகப் பயணத்தைத் தொடங்கு
Check the junction|Perhatikan simpang|留意路口|留意路口|சந்திப்பைக் கவனிக்கவும்
Check this turn|Perhatikan belokan ini|留意此转弯|留意此轉彎|இந்தத் திருப்பத்தைக் கவனிக்கவும்
Choose times over two hours apart|Pilih waktu lebih dua jam berasingan|两次通勤须相隔两小时以上|兩次通勤須相隔兩小時以上|இரண்டு மணி நேரத்திற்கு மேல் இடைவெளி வேண்டும்
Clear turn history|Padam sejarah belokan|清除转弯记录|清除轉彎紀錄|திருப்ப வரலாற்றை அழி
Close turns ahead|Belokan berdekatan di hadapan|前方路口密集|前方路口密集|அடுத்தடுத்து திருப்பங்கள்
Commute home|Balik rumah|下班回家|下班回家|வீட்டுக்குச் செல்ல
Commute to work|Pergi kerja|上班|上班|வேலைக்குச் செல்ல
Find my car|Cari kereta saya|找车|找車|என் காரைக் கண்டுபிடி
Highlight turns|Serlahkan belokan|突出显示转弯|醒目標示轉彎|திருப்பங்களைக் காட்டு
Junction warnings|Amaran simpang|路口提醒|路口提醒|சந்திப்பு எச்சரிக்கைகள்
Last parking|Lokasi parkir terakhir|上次停车位置|上次停車位置|கடைசியாக நிறுத்திய இடம்
Learn repeated detours on this phone|Pelajari lencongan berulang pada telefon ini|在本机学习反复偏航的路口|在本機學習反覆偏航的路口|தொடர் பாதை மாற்றங்களை இச்சாதனத்தில் கற்றுக்கொள்
Level, zone or bay|Tingkat, zon atau petak|楼层、区域或车位|樓層、區域或車位|தளம், பகுதி அல்லது இடம்
No saved parking location|Tiada lokasi parkir disimpan|暂无停车记录|尚無停車紀錄|நிறுத்திய இடம் சேமிக்கப்படவில்லை
Only near Home or Work|Hanya dekat rumah atau tempat kerja|仅在家或公司附近|僅在家或公司附近|வீடு அல்லது வேலைக்கு அருகில் மட்டும்
Open the map within one hour of the set time. Navigation starts after five seconds.|Buka peta dalam satu jam sebelum atau selepas waktu ditetapkan. Navigasi bermula selepas lima saat.|在设定时间前后一小时内打开地图，五秒后自动导航。|在設定時間前後一小時內開啟地圖，五秒後自動導航。|குறித்த நேரத்திற்கு ஒரு மணி நேரம் முன் அல்லது பின் வரைபடத்தைத் திறக்கவும். வழிகாட்டல் ஐந்து நொடிகளில் தொடங்கும்.
Prefer usual routes|Utamakan laluan biasa|优先常用路线|優先常用路線|வழக்கமான பாதையை முன்னுரிமைப்படுத்து
Remember parking after arrival|Simpan lokasi parkir selepas tiba|抵达后记住停车位置|抵達後記住停車位置|வந்ததும் நிறுத்திய இடத்தை நினைவில் கொள்
Remind me after a stop|Ingatkan selepas berhenti|停车再起步时提醒|停車再起步時提醒|நின்று புறப்படும்போது நினைவூட்டு
Set Home and Work in Saved places.|Tetapkan Rumah dan Kerja di Tempat disimpan.|请在已保存地点中设置家和公司。|請在已儲存地點中設定家和公司。|சேமித்த இடங்களில் வீடும் பணியிடமும் அமைக்கவும்.
Show on map|Lihat pada peta|在地图上查看|在地圖上查看|வரைபடத்தில் காட்டு
Skip today|Langkau hari ini|今天跳过|今天略過|இன்று தவிர்
Smart commute|Ulang-alik pintar|智能通勤|智慧通勤|திறன் பயணம்
Smart guidance|Panduan pintar|智能导航|智慧導航|திறன் வழிகாட்டல்
Speed-based prompts|Arahan mengikut kelajuan|按车速播报|依車速播報|வேகத்திற்கு ஏற்ப அறிவிப்புகள்
System reminders|Peringatan sistem|系统提醒|系統提醒|கணினி நினைவூட்டல்கள்
Turn history cleared|Sejarah belokan dipadam|已清除转弯记录|已清除轉彎紀錄|திருப்ப வரலாறு அழிக்கப்பட்டது
U-turn|Pusingan U|掉头|迴轉|யூ திருப்பம்
Roundabout|Bulatan|环岛|交通圈|வட்டச் சந்திப்பு
Straight|Terus|直行|直行|நேராக
Slight left|Kiri sedikit|稍向左|稍向左|சற்று இடது
Slight right|Kanan sedikit|稍向右|稍向右|சற்று வலது
Sharp left|Kiri tajam|向左急转|向左急轉|கூரிய இடது
Sharp right|Kanan tajam|向右急转|向右急轉|கூரிய வலது
Keep left|Kekal kiri|靠左|靠左|இடப்புறம்
Keep right|Kekal kanan|靠右|靠右|வலப்புறம்
Merge left|Masuk kiri|向左汇入|向左匯入|இடப்புறம் இணை
Merge right|Masuk kanan|向右汇入|向右匯入|வலப்புறம் இணை
Exit left|Keluar kiri|左侧出口|左側出口|இடது வெளியேற்றம்
Exit right|Keluar kanan|右侧出口|右側出口|வலது வெளியேற்றம்
Ramp|Susur|匝道|匝道|சாய்வுப்பாதை
Ramp left|Susur kiri|左侧匝道|左側匝道|இடது சாய்வுப்பாதை
Ramp right|Susur kanan|右侧匝道|右側匝道|வலது சாய்வுப்பாதை
Toll|Tol|收费|收費|சுங்கம்
Tolls avoided|Tol dielakkan|已避开收费路段|已避開收費路段|சுங்கம் தவிர்க்கப்பட்டது
Tolls unverified|Tol belum disahkan|收费情况未知|收費情況未知|சுங்கம் உறுதியாகவில்லை
Prefer toll-free routes|Utamakan laluan tanpa tol|优先免收费路线|優先免收費路線|சுங்கமில்லா வழிகளுக்கு முன்னுரிமை
Toll plaza|Plaza tol|收费站|收費站|சுங்கச்சாவடி
Toll road ahead|Jalan bertol di hadapan|前方收费路段|前方收費路段|முன்னால் சுங்கச் சாலை
Toll calculator|Kalkulator tol|通行费计算器|通行費計算器|சுங்கக் கணிப்பான்
Check speed|Semak kelajuan|请注意车速|請注意車速|வேகத்தைக் கவனிக்கவும்
Speed camera|Kamera had laju|测速摄像机|測速照相機|வேகக் கேமரா
Red-light camera|Kamera lampu merah|闯红灯摄像机|闖紅燈照相機|சிவப்பு விளக்கு கேமரா
Speed limit ahead|Had laju di hadapan|前方限速|前方限速|முன்னால் வேக வரம்பு
Road speed limits|Had laju jalan|显示道路限速|顯示道路限速|சாலை வேக வரம்புகள்
Mapped camera reminders|Peringatan kamera pada peta|地图摄像机提醒|地圖攝影機提醒|வரைபடக் கேமரா நினைவூட்டல்கள்
Weather warning|Amaran cuaca|天气警报|天氣警報|வானிலை எச்சரிக்கை
Weather warnings|Amaran cuaca|天气警报|天氣警報|வானிலை எச்சரிக்கைகள்
Weather unavailable|Cuaca tidak tersedia|天气信息暂不可用|天氣資訊暫不可用|வானிலை கிடைக்கவில்லை
No active warnings returned|Tiada amaran aktif diterima|未收到有效警报|未收到有效警報|நடப்பு எச்சரிக்கை கிடைக்கவில்லை
District weather warnings|Amaran cuaca daerah|地区天气警报|地區天氣警報|மாவட்ட வானிலை எச்சரிக்கைகள்
Rest areas ahead|Kawasan rehat di hadapan|前方休息站|前方休息站|முன்னால் ஓய்விடங்கள்
Show nearby parking on arrival|Tunjuk parkir berdekatan apabila tiba|到达时显示附近停车场|抵達時顯示附近停車場|வந்ததும் அருகிலுள்ள வாகன நிறுத்தங்களைக் காட்டு
Learn confirmed parking entrances|Pelajari pintu masuk parkir yang disahkan|学习已确认的停车入口|學習已確認的停車入口|உறுதிசெய்த நுழைவாயில்களை நினைவில் கொள்
Usual parking entrance|Pintu masuk parkir biasa|常用停车入口|常用停車入口|வழக்கமான நுழைவாயில்
Parking history cleared|Sejarah parkir dipadam|停车记录已清除|停車紀錄已清除|நிறுத்த வரலாறு அழிக்கப்பட்டது
Clear parking entrances|Padam pintu masuk parkir|清除停车入口记录|清除停車入口紀錄|நுழைவாயில்களை நீக்கு
Parked here|Diletakkan di sini|已在此停车|已在此停車|இங்கே நிறுத்தப்பட்டது
Parked|Parkir|已停车|已停車|நிறுத்தினேன்
Saved|Disimpan|已保存|已儲存|சேமித்தது
Stop and wait for precise GPS|Berhenti dan tunggu GPS tepat|请停车并等待精确定位|請停車並等待精確定位|நிறுத்தி துல்லிய GPS கிடைக்கும் வரை காத்திருங்கள்
Parking saved|Parkir disimpan|已保存停车位置|已儲存停車位置|நிறுத்துமிடம் சேமிக்கப்பட்டது
Live road information|Maklumat jalan langsung|实时道路信息|即時道路資訊|நேரடி சாலைத் தகவல்
Available parking bays|Petak parkir tersedia|剩余车位|剩餘車位|காலி இடங்கள்
Camera locations|Lokasi kamera|摄像机位置|攝影機位置|கேமரா இடங்கள்
Flood warnings|Amaran banjir|水灾警报|水災警報|வெள்ள எச்சரிக்கைகள்
Road closures|Penutupan jalan|道路封闭|道路封閉|சாலை மூடல்கள்
Parking entrance|Pintu masuk parkir|停车场入口|停車場入口|நிறுத்துமிட நுழைவாயில்
Paid|Berbayar|收费|收費|கட்டணம்
Free|Percuma|免费|免費|இலவசம்
Built-in rates|Kadar terbina dalam|内置费率|內建費率|உள்ளமைந்த கட்டணங்கள்
Fetched just now|Baru diambil|刚刚获取|剛剛取得|இப்போது பெறப்பட்டது
Fetched # min ago|Diambil # min lalu|# 分钟前获取|# 分鐘前取得|# நிமிடங்களுக்கு முன் பெறப்பட்டது
Fetched at|Diambil pada|获取于|取得於|பெற்ற நேரம்
Refresh failed|Gagal memuat semula|刷新失败|重新整理失敗|புதுப்பிக்க முடியவில்லை
Daily range|Julat harian|全天温度|全天溫度|நாள் வெப்ப வரம்பு
Isolated|Satu dua tempat|个别地区|個別地區|ஒரு சில இடங்களில்
Scattered|Beberapa tempat|局部地区|局部地區|சில இடங்களில்
Most areas|Kebanyakan tempat|大部分地区|大部分地區|பெரும்பாலான இடங்களில்
Widespread|Menyeluruh|广泛地区|廣泛地區|பரவலாக
Coastal areas|Kawasan pantai|沿海地区|沿海地區|கடலோரப் பகுதிகள்
Inland areas|Kawasan pedalaman|内陆地区|內陸地區|உள்நாட்டுப் பகுதிகள்
Overcast|Mendung|阴天|陰天|மேகமூட்டம்
Windy|Berangin|有风|有風|காற்று வீசும்
Possible toll|Mungkin bertol|可能收费|可能收費|சுங்கம் இருக்கலாம்
Forecast periods are approximate|Tempoh ramalan adalah anggaran|预报时段为估计值|預報時段為估計值|முன்னறிவிப்பு நேரங்கள் தோராயமானவை
App up to date. Patch check failed.|Aplikasi terkini. Semakan tampalan gagal.|应用已是最新，补丁检查失败。|應用程式已是最新，修補檔檢查失敗。|செயலி புதுப்பிக்கப்பட்டுள்ளது. இணைப்பு சரிபார்ப்பு தோல்வியடைந்தது.
Cached|Dalam cache|已缓存|已快取|சேமித்தது
Clear saved pins|Padam pin tersimpan|清除已存标记|清除已存標記|சேமித்த இடங்களை நீக்கு
Deep search|Carian mendalam|深度搜索|深度搜尋|ஆழ்ந்த தேடல்
District unavailable|Daerah tidak diketahui|无法确定地区|無法確定地區|மாவட்டம் கிடைக்கவில்லை
Estimate missing numbers|Anggar nombor yang tiada|估算缺少的门牌|估算缺少的門牌|விடுபட்ட எண்களை மதிப்பிடு
Estimated address|Alamat anggaran|估算地址|估算地址|மதிப்பிட்ட முகவரி
Flood forecast|Ramalan banjir|水灾预报|水災預報|வெள்ள முன்னறிவிப்பு
House numbers|Nombor rumah|门牌号码|門牌號碼|வீட்டு எண்கள்
Live information|Maklumat semasa|实时信息|即時資訊|நடப்புத் தகவல்
Local forecast|Ramalan setempat|本地预报|本地預報|உள்ளூர் முன்னறிவிப்பு
Mapped road changes|Perubahan jalan pada peta|地图道路变更|地圖道路變更|வரைபடச் சாலை மாற்றங்கள்
Navigation alerts|Amaran navigasi|导航提醒|導航提醒|வழிகாட்டல் எச்சரிக்கைகள்
Outdated|Lapuk|已过期|已過期|காலாவதியானது
Refresh while app is open|Muat semula semasa aplikasi dibuka|应用打开时刷新|應用開啟時重新整理|செயலி திறந்திருக்கையில் புதுப்பி
Remember this address|Ingat alamat ini|记住此地址|記住此地址|இந்த முகவரியை நினைவில் கொள்
Save confirmed pins on this phone|Simpan pin yang disahkan pada telefon ini|在本机保存确认的标记|在本機儲存確認的標記|உறுதியான இடங்களை இங்கே சேமி
Smart search|Carian pintar|智能搜索|智慧搜尋|நுண்ணறிவுத் தேடல்
Sources|Sumber|来源|來源|மூலங்கள்
Street lookup|Carian jalan|街道查询|街道查詢|தெரு தேடல்
Toll rates|Kadar tol|过路费率|過路費率|சுங்கக் கட்டணங்கள்
Unavailable|Tidak tersedia|暂不可用|暫不可用|கிடைக்கவில்லை
User confirmed|Disahkan pengguna|用户已确认|使用者已確認|பயனர் உறுதிப்படுத்தியது
Water level|Paras air|水位|水位|நீர்மட்டம்
Mapped entrance|Pintu masuk pada peta|地图入口|地圖入口|வரைபட நுழைவாயில்
Mapped restriction|Sekatan pada peta|地图通行限制|地圖通行限制|வரைபடக் கட்டுப்பாடு
Roadworks|Kerja jalan|道路施工|道路施工|சாலைப் பணிகள்
Rain forecast|Ramalan hujan|降雨预报|降雨預報|மழை முன்னறிவிப்பு
No rain forecast|Tiada hujan diramal|预计无雨|預計無雨|மழை எதிர்பார்க்கப்படவில்லை
Thunderstorms|Ribut petir|雷暴|雷暴|இடியுடன் மழை
Patch version|Versi tampalan|补丁版本|補丁版本|திருத்தப் பதிப்பு
Patch history|Sejarah tampalan|补丁记录|補丁紀錄|திருத்த வரலாறு
Patch applied|Tampalan digunakan|补丁已生效|補丁已生效|திருத்தம் செயல்பட்டது
Apply patch|Gunakan tampalan|应用补丁|套用補丁|திருத்தத்தைப் பயன்படுத்து
Automatic patches|Tampalan automatik|自动应用补丁|自動套用補丁|தானியங்கி திருத்தங்கள்
Wi-Fi only|Wi-Fi sahaja|仅限 Wi-Fi|僅限 Wi-Fi|வைஃபை மட்டும்
Restore previous settings|Pulihkan tetapan sebelumnya|恢复上一个设置|還原上一份設定|முந்தைய அமைப்புகளை மீட்டமை
Restored previous settings|Tetapan dipulihkan|已恢复上一个设置|已還原上一份設定|அமைப்புகள் மீட்டமைக்கப்பட்டன
Loading|Memuatkan|加载中|載入中|ஏற்றுகிறது
Open externally|Buka di luar aplikasi|在外部浏览器打开|在外部瀏覽器開啟|வெளியில் திற
Morning|Pagi|上午|上午|காலை
Afternoon|Petang|下午|下午|பிற்பகல்
Limited coverage|Liputan terhad|数据不完整|資料不完整|தரவு குறைவு
Forecast unavailable|Ramalan tidak tersedia|暂无天气预报|暫無天氣預報|முன்னறிவிப்பு இல்லை
District estimates only. Water alerts do not confirm flooded roads.|Anggaran daerah sahaja. Amaran paras air tidak mengesahkan banjir di jalan raya.|仅为区域估计。水位警报不能确认道路积水。|僅為區域估計。水位警報無法確認道路積水。|மாவட்ட மதிப்பீடு மட்டும். நீர்மட்ட எச்சரிக்கை சாலையில் வெள்ளத்தை உறுதிப்படுத்தாது.
Trip briefing|Ringkasan sebelum bertolak|出发提醒|出發提醒|பயண அறிவிப்பு
Read briefing aloud|Bacakan ringkasan|语音播报出发提醒|語音播報出發提醒|அறிவிப்பை வாசி
Report incorrect information|Laporkan maklumat salah|报告错误信息|回報錯誤資訊|தவறான தகவலைப் புகாரளி
Only the details below will be shared.|Hanya butiran di bawah akan dikongsi.|仅分享下方内容。|僅分享下方內容。|கீழே உள்ள விவரங்கள் மட்டுமே பகிரப்படும்.
Directions|Panduan arah|路线指引|路線指引|வழிகாட்டல்
Other|Lain-lain|其他|其他|மற்றவை
Waiting for Wi-Fi|Menunggu Wi-Fi|等待 Wi-Fi|等待 Wi-Fi|வைஃபைக்குக் காத்திருக்கிறது"""

}
