package com.example.livesatopen

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

data class TvChannel(val name:String, val url:String)

class MainActivity : Activity() {
    private lateinit var vlc: LibVLC
    private lateinit var player: MediaPlayer
    private lateinit var video: VLCVideoLayout
    private lateinit var channelList: LinearLayout
    private lateinit var status: TextView
    private lateinit var urlInput: EditText
    private lateinit var nameInput: EditText
    private lateinit var mainPanel: LinearLayout
    private lateinit var satellitePanel: LinearLayout
    private lateinit var snrValue: TextView
    private lateinit var strengthValue: TextView
    private lateinit var berValue: TextView
    private lateinit var lockValue: TextView
    private lateinit var snrBar: ProgressBar
    private lateinit var strengthBar: ProgressBar
    private lateinit var prefs: android.content.SharedPreferences
    private val channels = mutableListOf<TvChannel>()
    private val importCode = 41

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("livesat", MODE_PRIVATE)
        vlc = LibVLC(this, arrayListOf("--network-caching=500", "--rtsp-tcp", "--no-drop-late-frames"))
        player = MediaPlayer(vlc)
        buildUi()
        loadChannels()
        renderChannels()
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(13,18,27))
            setPadding(12,8,12,8)
        }
        page.addView(TextView(this).apply {
            text = "LIVESAT OPEN"
            textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(4,8,4,10)
        })
        val nav = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        nav.addView(btn("مشغل البث") { showPage(false) }, LinearLayout.LayoutParams(0,48,1f))
        nav.addView(btn("معلومات الأقمار والفايندر") { showPage(true) }, LinearLayout.LayoutParams(0,48,1f))
        page.addView(nav)

        mainPanel = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        video = VLCVideoLayout(this).apply { setBackgroundColor(Color.BLACK) }
        mainPanel.addView(video, LinearLayout.LayoutParams(-1,0,1f))
        status = TextView(this).apply {
            text = "جاهز — أدخل رابط RTSP أو أضف قائمة قنوات"
            setTextColor(Color.rgb(120,210,170)); textSize=13f; setPadding(4,8,4,8)
        }
        mainPanel.addView(status)
        urlInput = edit("rtsp:// أو http:// رابط البث")
        mainPanel.addView(urlInput)
        val controls = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        controls.addView(btn("تشغيل") { play(urlInput.text.toString().trim()) }, LinearLayout.LayoutParams(0,48,1f))
        controls.addView(btn("إيقاف") { player.stop(); status.text="تم إيقاف البث" }, LinearLayout.LayoutParams(0,48,1f))
        controls.addView(btn("استيراد M3U") { importM3u() }, LinearLayout.LayoutParams(0,48,1f))
        mainPanel.addView(controls)
        mainPanel.addView(TextView(this).apply {
            text="إضافة قناة إلى القائمة"; setTextColor(Color.WHITE); textSize=15f; setPadding(0,10,0,4)
        })
        val addRow = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        nameInput = edit("اسم القناة")
        addRow.addView(nameInput, LinearLayout.LayoutParams(0,48,1f))
        addRow.addView(btn("حفظ القناة") {
            val n=nameInput.text.toString().ifBlank { "قناة جديدة" }
            val u=urlInput.text.toString().trim()
            if (u.isNotBlank()) { channels.add(TvChannel(n,u)); saveChannels(); renderChannels(); nameInput.text.clear() }
            else status.text="أدخل رابط البث أولاً"
        })
        mainPanel.addView(addRow)
        mainPanel.addView(TextView(this).apply {
            text="القنوات المحفوظة"; setTextColor(Color.WHITE); textSize=15f; setPadding(0,8,0,4)
        })
        val scroll = ScrollView(this)
        channelList = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        scroll.addView(channelList)
        mainPanel.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        page.addView(mainPanel, LinearLayout.LayoutParams(-1,0,1f))

        satellitePanel = buildSatellitePanel()
        page.addView(satellitePanel, LinearLayout.LayoutParams(-1,0,1f))
        satellitePanel.visibility = View.GONE
        setContentView(page)
        player.attachViews(video, null, false, false)
    }

    private fun buildSatellitePanel(): LinearLayout {
        val panel=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(4,8,4,4)
        }
        panel.addView(TextView(this).apply {
            text="SATELLITE FINDER  •  معلومات القمر والتردد"
            textSize=17f; setTextColor(Color.WHITE); setPadding(2,6,2,10)
        })
        val scroller=ScrollView(this)
        val content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        content.addView(sectionTitle("إعدادات القمر والـ LNB"))
        val satRow=horizontalFields(
            edit("القمر / الموقع مثل 13.0E"),
            edit("نوع LNB مثل Universal")
        )
        content.addView(satRow)
        content.addView(horizontalFields(edit("منفذ DiSEqC 1.0"),edit("الموتور / USALS")))
        content.addView(sectionTitle("بيانات التردد Transponder"))
        content.addView(horizontalFields(edit("التردد MHz"),edit("الاستقطاب H / V")))
        content.addView(horizontalFields(edit("Symbol Rate"),edit("FEC / Auto")))
        content.addView(horizontalFields(edit("DVB-S / DVB-S2"),edit("Modulation / Auto")))
        content.addView(btn("حفظ بيانات التردد") {
            Toast.makeText(this,"واجهة إدخال التردد جاهزة — ربط الموالف مطلوب للبحث الفعلي",Toast.LENGTH_LONG).show()
        })
        content.addView(sectionTitle("فايندر قياس الإشارة المتقدم"))
        val card=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(12,12,12,12)
            setBackgroundColor(Color.rgb(25,34,48))
        }
        lockValue=metricLine("حالة القفل", "غير متصل بالموالف")
        snrValue=metricLine("SNR", "-- dB")
        strengthValue=metricLine("قوة الإشارة", "-- dBm / %")
        berValue=metricLine("BER", "--")
        card.addView(lockValue); card.addView(snrValue)
        snrBar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply { max=150; progress=0 }
        card.addView(snrBar,LinearLayout.LayoutParams(-1,16))
        card.addView(strengthValue)
        strengthBar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply { max=100; progress=0 }
        card.addView(strengthBar,LinearLayout.LayoutParams(-1,16))
        card.addView(berValue)
        card.addView(TextView(this).apply {
            text="تنبيه: هذه القراءات لا تُقاس من الهاتف نفسه. ستظهر قيم SNR وBER والقفل الحقيقية بعد ربط التطبيق بموالف/رسيفر يدعم واجهة بيانات."
            textSize=12f; setTextColor(Color.rgb(255,190,110)); setPadding(0,12,0,4)
        })
        content.addView(card)
        content.addView(sectionTitle("أدوات توجيه الطبق"))
        content.addView(horizontalFields(
            btn("تصفير القمة") { Toast.makeText(this,"يتطلب قراءة حية من الموالف",Toast.LENGTH_SHORT).show() },
            btn("بدء البحث") { Toast.makeText(this,"البحث الحقيقي يحتاج اتصالاً بالموالف",Toast.LENGTH_SHORT).show() }
        ))
        content.addView(TextView(this).apply {
            text="يعرض الفايندر لاحقاً: SNR بالديسيبل، قوة الإشارة، BER، حالة LOCK، جودة الإشارة، ومؤشر تغيّر القراءة لحظياً."
            textSize=12f; setTextColor(Color.LTGRAY); setPadding(2,10,2,12)
        })
        scroller.addView(content)
        panel.addView(scroller,LinearLayout.LayoutParams(-1,0,1f))
        return panel
    }

    private fun showPage(satellite:Boolean) {
        mainPanel.visibility=if(satellite) View.GONE else View.VISIBLE
        satellitePanel.visibility=if(satellite) View.VISIBLE else View.GONE
        if (!satellite && ::player.isInitialized) player.pause()
    }

    private fun edit(hintText:String)=EditText(this).apply {
        hint=hintText; textSize=12f; setSingleLine(true)
        setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
    }
    private fun sectionTitle(s:String)=TextView(this).apply {
        text=s; textSize=15f; setTextColor(Color.rgb(100,190,255)); setPadding(2,12,2,6)
    }
    private fun metricLine(label:String,value:String)=TextView(this).apply {
        text="$label: $value"; textSize=15f; setTextColor(Color.WHITE); setPadding(2,6,2,6)
    }
    private fun horizontalFields(a:View,b:View)=LinearLayout(this).apply {
        orientation=LinearLayout.HORIZONTAL
        addView(a,LinearLayout.LayoutParams(0,48,1f))
        addView(b,LinearLayout.LayoutParams(0,48,1f))
    }
    private fun btn(text:String, action:()->Unit)=Button(this).apply {
        this.text=text; textSize=11f; setOnClickListener { action() }
    }

    // Call this from the future receiver/tuner integration when real measurements arrive.
    // snrDb: measured SNR, strengthPercent: 0..100, ber: measured BER, locked: DVB lock state.
    fun updateSignalMetrics(snrDb:Float, strengthPercent:Int, ber:String, locked:Boolean) {
        runOnUiThread {
            lockValue.text="حالة القفل: ${if(locked) "LOCK ✓" else "NO LOCK"}"
            snrValue.text=String.format(java.util.Locale.US,"SNR: %.1f dB",snrDb)
            strengthValue.text="قوة الإشارة: ${strengthPercent.coerceIn(0,100)}%"
            berValue.text="BER: $ber"
            snrBar.progress=(snrDb.coerceIn(0f,15f)*10).toInt()
            strengthBar.progress=strengthPercent.coerceIn(0,100)
        }
    }

    private fun play(address:String) {
        if (!(address.startsWith("rtsp://") || address.startsWith("http://") ||
                    address.startsWith("https://") || address.startsWith("udp://") ||
                    address.startsWith("rtp://"))) {
            status.text="رابط غير صالح: استخدم RTSP / HTTP / UDP"; return
        }
        try {
            val media=Media(vlc, Uri.parse(address))
            media.setHWDecoderEnabled(true, false)
            media.addOption(":network-caching=500")
            player.media=media
            media.release()
            player.play()
            status.text="جارٍ الاتصال: $address"
        } catch (e:Exception) { status.text="تعذر تشغيل الرابط: ${e.message}" }
    }

    private fun importM3u() {
        val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type="*/*"
        }
        startActivityForResult(i, importCode)
    }

    @Deprecated("Legacy result API kept for broad device compatibility")
    override fun onActivityResult(requestCode:Int, resultCode:Int, data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==importCode && resultCode==RESULT_OK) {
            val uri=data?.data ?: return
            try {
                val text=contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                var pendingName="قناة"
                text.lines().forEach { line ->
                    val s=line.trim()
                    if(s.startsWith("#EXTINF",true)) pendingName=s.substringAfter(",", "قناة").trim()
                    else if(s.isNotBlank() && !s.startsWith("#") &&
                        (s.startsWith("http") || s.startsWith("rtsp") || s.startsWith("udp") || s.startsWith("rtp"))) {
                        channels.add(TvChannel(pendingName,s)); pendingName="قناة"
                    }
                }
                saveChannels(); renderChannels(); status.text="تم استيراد ${channels.size} قناة"
            } catch(e:Exception) { status.text="فشل استيراد القائمة: ${e.message}" }
        }
    }

    private fun renderChannels() {
        channelList.removeAllViews()
        channels.forEachIndexed { index, c ->
            val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
            val play=TextView(this).apply {
                text="${index+1}.  ${c.name}"; textSize=14f; setTextColor(Color.WHITE); setPadding(8,12,8,12)
                setOnClickListener { urlInput.setText(c.url); play(c.url) }
            }
            row.addView(play,LinearLayout.LayoutParams(0,-2,1f))
            row.addView(btn("حذف") { channels.removeAt(index); saveChannels(); renderChannels() })
            channelList.addView(row)
            channelList.addView(View(this).apply { setBackgroundColor(Color.DKGRAY) },LinearLayout.LayoutParams(-1,1))
        }
    }

    private fun saveChannels() {
        val data=channels.joinToString("\n") {
            "${android.util.Base64.encodeToString(it.name.toByteArray(),android.util.Base64.NO_WRAP)}|${android.util.Base64.encodeToString(it.url.toByteArray(),android.util.Base64.NO_WRAP)}"
        }
        prefs.edit().putString("channels",data).apply()
    }
    private fun loadChannels() {
        prefs.getString("channels","").orEmpty().lines().filter { it.contains("|") }.forEach {
            try {
                val p=it.split("|",limit=2)
                channels.add(TvChannel(String(android.util.Base64.decode(p[0],0)),String(android.util.Base64.decode(p[1],0))))
            } catch(_:Exception) {}
        }
    }
    override fun onStop() { super.onStop(); if (::player.isInitialized) player.pause() }
    override fun onDestroy() {
        if (::player.isInitialized) { player.stop(); player.detachViews(); player.release() }
        if (::vlc.isInitialized) vlc.release()
        super.onDestroy()
    }
}
