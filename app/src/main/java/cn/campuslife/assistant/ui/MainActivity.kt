package cn.campuslife.assistant.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams as RowParams
import java.time.LocalDateTime
import java.time.ZoneId
import cn.campuslife.assistant.express.*
import cn.campuslife.assistant.home.*
import cn.campuslife.assistant.schedule.*
import cn.campuslife.assistant.update.*
import android.os.Handler
import android.os.Looper
import java.lang.ref.WeakReference

class MainActivity : Activity() {
    private lateinit var toolsBody: LinearLayout
    private lateinit var updateSlot: LinearLayout
    private var homeLayout: HomeLayout?=null
    private var layoutError=false
    private var savingLayout=false
    private val syncPrefs by lazy { getSharedPreferences(DailySyncPreferences.NAME,MODE_PRIVATE) }
    private val syncRefresh=Runnable { loadNextLesson() }
    private val syncListener=android.content.SharedPreferences.OnSharedPreferenceChangeListener { _,key ->
        if(resumed && (key=="success" || key=="result" || key=="enabled")) {
            toolsBody.removeCallbacks(syncRefresh)
            toolsBody.post(syncRefresh)
        }
    }
    private var layoutTicket=0
    private var updateTicket=0
    private var availableUpdate: UpdatePackage?=null
    private lateinit var lessonCard: HomeCourseCard
    private lateinit var poemHeader: LinearLayout
    private var lessonTicket=0
    private var resumed=false
    private var shownData:ScheduleData?=null
    private var autoState: DailySyncState?=null
    private var lastCheck: SchoolCheckRecord?=null
    private val minuteTick=Runnable { if(resumed) renderLesson() }
    private var syncNeedsLogin=false
    private lateinit var poemText: android.widget.TextView
    private lateinit var poemCredit: android.widget.TextView
    private var poemDialog: android.app.Dialog?=null
    private var poemBusy=false
    private fun dp(d:Int)=Ui.dp(this,d)
    private val widthDp get()=resources.configuration.screenWidthDp
    private val shortScreen get()=HomeViews.shortScreen(this)
    private val inset get()=if(widthDp<360) 12 else 16

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(cn.campuslife.assistant.R.style.AppTheme)
        super.onCreate(savedInstanceState)
        val root=Ui.page(this)
        root.setBackgroundColor(HomeViews.paper)
        window.statusBarColor=HomeViews.paper
        root.gravity=Gravity.CENTER_HORIZONTAL
        val columnWidth=if(widthDp>560) dp(560) else -1
        updateSlot=Ui.column(this).apply {
            visibility=View.GONE
            setPadding(dp(inset),dp(6),dp(inset),0)
        }
        root.addView(updateSlot,RowParams(columnWidth,-2))
        val content=Ui.column(this).apply {
            setPadding(dp(inset),dp(if(shortScreen) 4 else 12),dp(inset),dp(if(shortScreen) 12 else 24))
        }
        val scroll=Ui.scroll(this,content).apply { isVerticalScrollBarEnabled=false;tag="home_scroll" }
        root.addView(scroll,RowParams(columnWidth,0,1f))
        addMasthead(content)
        lessonCard=HomeCourseCard(this).apply {
            setOnClickListener { ToolNavigation.open(this@MainActivity,"schedule") }
        }
        content.addView(lessonCard,RowParams(-1,-2))
        content.addView(Ui.space(this,if(shortScreen) 14 else 21))
        content.addView(HomeViews.heading(this,"快递服务"))
        content.addView(Ui.space(this,if(shortScreen) 8 else 12))
        content.addView(expressRow())
        content.addView(Ui.space(this,if(shortScreen) 3 else 11))
        toolsBody=Ui.column(this).apply {tag="home_tools"}
        content.addView(toolsBody)
        root.addView(Ui.bottomNavigation(this,"home"))
        renderTools()
    }

    private fun addMasthead(content:LinearLayout) {
        val title=Ui.row(this)
        title.addView(Ui.text(this,"校伴",30f,HomeViews.navy,true).apply {
            tag="brand_name";letterSpacing=.02f;setPadding(dp(3),0,0,0)
        },RowParams(0,-2,1f))
        title.addView(Ui.iconButton(this,"home_settings","设置") { settings() }.apply {
            tag="home_settings"
        },RowParams(dp(48),dp(48)))
        content.addView(title)
        poemHeader=Ui.column(this).apply {
            tag="home_poem";visibility=View.GONE
            setPadding(dp(4),0,dp(5),0)
        }
        val poem=Ui.column(this).apply {
            tag="home_poem_content";isClickable=true;isFocusable=true;minimumHeight=dp(if(shortScreen) 42 else 48)
            setPadding(0,dp(3),0,dp(2))
            setOnClickListener { loadPoem(true) }
            setOnLongClickListener { showPoem();true }
            androidx.core.view.ViewCompat.replaceAccessibilityAction(this,
                androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK,
                "换一句",null)
        }
        val current=cn.campuslife.assistant.poetry.PoemSession.peek()
        poemText=Ui.text(this,current?.text.orEmpty(),14.5f,HomeViews.muted).apply {
            tag="home_poem_text"
            letterSpacing=.04f
        }
        poemCredit=Ui.text(this,current?.credit.orEmpty(),10.5f,HomeViews.muted).apply {
            tag="home_poem_credit";gravity=Gravity.END;textAlignment=View.TEXT_ALIGNMENT_VIEW_END
        }
        val verse=Ui.row(this)
        verse.addView(poemText,RowParams(0,-2,1f))
        verse.addView(HomeViews.icon(this,"sync",HomeViews.muted).apply { tag="home_change_poem" },
            RowParams(dp(15),dp(15)).apply { marginStart=dp(8);marginEnd=dp(11) })
        poem.addView(verse)
        poem.addView(poemCredit,RowParams(-1,-2).apply { topMargin=dp(3) })
        poemHeader.addView(poem)
        content.addView(poemHeader)
        content.addView(Ui.space(this,if(shortScreen) 5 else 9))
    }

    private fun expressRow():LinearLayout {
        val quick=Ui.row(this)
        val launcher=ExpressLauncher(this,ExpressConfiguration(ExpressPreferences(this)))
        val icons=mapOf("pdd_packages" to "package","pdd_code" to "qr","douyin_orders" to "bag")
        ExpressCatalog.entries.forEachIndexed { index,entry ->
            val tile=HomeViews.shortcut(this,icons.getValue(entry.id),entry.id,entry.title) {
                val result=launcher.launch(entry.id)
                if(result.candidate==null || result.candidate.kind==RouteKind.APP_HOME) AlertDialog.Builder(this)
                    .setTitle(if(result.candidate==null) "未能打开" else "已回退到应用首页").setMessage(result.message)
                    .setPositiveButton("知道了",null).setNeutralButton("入口设置") { _,_->open(ExpressActivity::class.java) }.show()
            }
            quick.addView(tile,RowParams(0,-1,1f).apply { if(index>0) marginStart=dp(8) })
        }
        return quick
    }

    private var dailyWarmPosted=false
    override fun onStart() {
        super.onStart()
        if(!dailyWarmPosted) {
            dailyWarmPosted=true
            val owner=WeakReference(this);val app=applicationContext
            window.decorView.postDelayed({
                owner.get()?.takeIf {!it.isFinishing && !it.isDestroyed && it.hasWindowFocus()}?.let {
                    cn.campuslife.assistant.daily.Daily60Runtime.warm(app)
                }
            },1500)
        }
    }
    override fun onResume() {
        super.onResume()
        if(::toolsBody.isInitialized) {
            resumed=true
            val show=getSharedPreferences("home_layout_v1",MODE_PRIVATE).getBoolean("show_poem",true)
            poemHeader.visibility=if(show) View.VISIBLE else View.GONE
            if(show) loadPoem()
            syncPrefs.registerOnSharedPreferenceChangeListener(syncListener)
            reloadLayout();loadNextLesson();DailySchoolSync.onForeground(this)
            checkUpdate()
        }
    }
    override fun onPause() {
        resumed=false;lessonTicket++
        toolsBody.removeCallbacks(minuteTick)
        syncPrefs.unregisterOnSharedPreferenceChangeListener(syncListener)
        toolsBody.removeCallbacks(syncRefresh)
        super.onPause()
    }
    override fun onDestroy() { updateTicket++;lessonTicket++;poemDialog?.dismiss();super.onDestroy() }
    private fun checkUpdate() {
        val ticket=++updateTicket
        val reference=WeakReference(this)
        val app=applicationContext
        UpdateRuntime.worker.execute {
            val result=runCatching {
                val repository=UpdateRepository(app)
                UpdateRuntime.startup.check({ repository.check(manual=false) },repository::savedResult)
            }
            Handler(Looper.getMainLooper()).post {
                reference.get()?.takeIf { !it.isDestroyed && it.updateTicket==ticket }?.let { activity ->
                    val update=result.getOrNull()?.takeIf { it.offer }?.update
                    if (activity.availableUpdate!=update) {
                        activity.availableUpdate=update
                        activity.renderUpdateBanner()
                    }
                }
            }
        }
    }
    private fun reloadLayout() {
        val ticket=++layoutTicket
        HomeLayoutRepository(this).load { result -> if(!isDestroyed && ticket==layoutTicket) {
            val previous=homeLayout;val wasError=layoutError
            result.fold({ homeLayout=it;layoutError=false },{ layoutError=true;homeLayout=null })
            if (previous!=homeLayout || wasError!=layoutError) renderTools()
        } }
    }
    private fun loadNextLesson() {
        val ticket=++lessonTicket;val app=applicationContext;val reference=WeakReference(this)
        homePreviewIo.execute {
            val snapshot=runCatching {
                val sync=DailySyncPreferences(app).read()
                sync to SchoolCheckHistory.latest(sync,SchoolCheckHistoryStore(app).read())
            }.getOrNull()
            val data=runCatching { ScheduleStore(app).load() }.getOrNull()
            Handler(Looper.getMainLooper()).post {
                reference.get()?.takeIf { it.resumed && !it.isDestroyed && it.lessonTicket==ticket }?.let {
                    it.autoState=snapshot?.first
                    it.lastCheck=snapshot?.second
                    it.shownData=data
                    it.renderLesson()
                }
            }
        }
    }

    private fun renderLesson() {
        toolsBody.removeCallbacks(minuteTick)
        toolsBody.postDelayed(minuteTick,60000L-System.currentTimeMillis()%60000L)
        val now=LocalDateTime.now()
        val check=HomeSchedulePreview.check(autoState,lastCheck,now.toLocalDate(),ZoneId.systemDefault())
        if(syncNeedsLogin!=check.needsLogin) {
            syncNeedsLogin=check.needsLogin
            renderTools()
        }
        lessonCard.show(HomeSchedulePreview.card(shownData,now),check)
    }

    private fun renderUpdateBanner() {
        updateSlot.removeAllViews()
        val update=availableUpdate
        updateSlot.visibility=if(update==null) View.GONE else View.VISIBLE
        if(update!=null) {
            updateSlot.addView(Ui.button(this,"发现新版本 ${update.versionName} · 查看更新",primary=true) {
                UpdatePrompts.show(this,update,{
                    val reference=WeakReference(this)
                    val app=applicationContext
                    UpdateRuntime.worker.execute {
                        val saved=runCatching { UpdateRepository(app).ignore(update) }.isSuccess
                        Handler(Looper.getMainLooper()).post { reference.get()?.takeIf { !it.isDestroyed }?.let { activity ->
                            if(saved && activity.availableUpdate?.versionCode==update.versionCode) {
                                activity.availableUpdate=null
                                activity.renderUpdateBanner()
                            } else if(!saved) Ui.toast(activity,"选择未能保存，请稍后再试")
                        } }
                    }
                },{ startActivity(Intent(this,UpdateActivity::class.java).putExtra("manual",false)) })
            }.apply { tag="app_update_banner" },LinearLayout.LayoutParams(-1,-2))
        }
    }

    private fun renderTools() {
        toolsBody.removeAllViews()
        val state=homeLayout ?: HomeLayout.defaults()
        if(syncNeedsLogin) {
            toolsBody.addView(Ui.textButton(this,"课表自动检查已暂停 · 重新登录") {
                startActivity(Intent(this,cn.campuslife.assistant.schedule.DailySyncSettingsActivity::class.java))
            }.apply {tag="school_sync_login_needed"},LinearLayout.LayoutParams(-1,-2))
            toolsBody.addView(Ui.space(this,8))
        }
        val heading=HomeViews.heading(this,"常用工具")
        val ids=state.visible()
        val actions=Ui.row(this)
        fun action(label:String,key:String,click:()->Unit) = Ui.textButton(this,label,click).apply {
            textSize=12f;setTextColor(HomeViews.muted)
            tag=key
            minimumWidth=dp(48)
        }
        actions.addView(action("编辑","home_manage") {
            startActivity(Intent(this,ToolManagementActivity::class.java).putExtra("manage",true))
        })
        actions.addView(View(this).apply { setBackgroundColor(Ui.line) },RowParams(dp(1),dp(12)))
        actions.addView(action("全部工具","home_all_tools") { open(ToolManagementActivity::class.java) }.apply {
            setCompoundDrawablesRelative(null,null,ToolGlyph(context,"next",HomeViews.muted).apply {
                setBounds(0,0,Ui.dp(context,13),Ui.dp(context,13))
            },null)
            setPadding(dp(10),0,dp(1),0)
        })
        val split=widthDp<290*resources.configuration.fontScale
        val bar=if(split) Ui.column(this) else Ui.row(this)
        bar.addView(heading,if(split) RowParams(-1,-2) else RowParams(0,-2,1f))
        bar.addView(actions,RowParams(-2,-2).apply { if(split) gravity=Gravity.END })
        toolsBody.addView(bar)
        if(!shortScreen) toolsBody.addView(Ui.space(this,3))
        if(layoutError) {
            toolsBody.addView(Ui.text(this,"首页设置读取失败，临时显示默认布局；原设置未更改。",13f,Ui.muted).apply { tag="home_layout_error" })
            toolsBody.addView(Ui.button(this,"重试读取") { reloadLayout() })
        } else if(homeLayout==null) return
        if(ids.isEmpty()) toolsBody.addView(Ui.text(this,"点编辑，添加常用工具",14f,Ui.muted))
        val drag=ToolDrag { source,target ->
            if(savingLayout || layoutError) false else {
                savingLayout=true
                val ticket=++layoutTicket
                HomeLayoutRepository(this).update({ it.moveTo(source,target,visibleOnly=true) }) { result ->
                    if(!isDestroyed) {
                        savingLayout=false
                        result.fold({ if(ticket==layoutTicket) {homeLayout=it;renderTools()} },
                            { Ui.toast(this,"排序未保存，原顺序未更改") })
                    }
                }
                true
            }
        }
        val cell=(minOf(widthDp,560)-2*inset-10)/2
        val stacked=cell < (if(widthDp<390) 64 else 75)+78*resources.configuration.fontScale
        ids.chunked(2).forEach { pair ->
            val row=Ui.row(this)
            pair.forEachIndexed { i,id ->
                val tool=ToolCatalog.tools.single { it.id==id }
                val tile=HomeViews.tool(this,tool,stacked) { ToolNavigation.open(this,id) }
                if(!layoutError) drag.bind(tile,id)
                row.addView(tile,RowParams(0,-1,1f).apply { if(i!=0) marginStart=dp(10) })
            }
            if(pair.size==1) row.addView(View(this),RowParams(0,-1,1f).apply {marginStart=dp(10)})
            toolsBody.addView(row)
            if(pair.last()!=ids.last()) toolsBody.addView(Ui.space(this,if(shortScreen) 8 else 10))
        }
    }

    private fun loadPoem(next:Boolean=false) {
        if(poemBusy)return
        poemBusy=true
        val app=applicationContext;val reference=WeakReference(this)
        homePreviewIo.execute {
            val result=runCatching {if(next)cn.campuslife.assistant.poetry.PoemSession.next(app) else cn.campuslife.assistant.poetry.PoemSession.current(app)}
            Handler(Looper.getMainLooper()).post {reference.get()?.takeIf {!it.isDestroyed}?.let {activity->
                activity.poemBusy=false
                result.onSuccess {poem->
                    activity.poemText.text=poem.text;activity.poemCredit.text=poem.credit
                    activity.poemDialog?.takeIf {it.isShowing}?.window?.decorView?.let {sheet->
                        sheet.findViewWithTag<android.widget.TextView>("poem_sheet_text")?.text=poem.text
                        sheet.findViewWithTag<android.widget.TextView>("poem_sheet_credit")?.text=poem.credit
                    }
                }
                    .onFailure {if(next) Ui.toast(activity,"暂时无法换句，请重试")}
            }}
        }
    }
    private fun showPoem() {
        val current=cn.campuslife.assistant.poetry.PoemSession.peek() ?: return
        poemDialog?.dismiss()
        poemDialog=Ui.bottomSheet(this,"诗词") {body,_->
            val text=Ui.text(this,current.text,18f).apply {tag="poem_sheet_text";setLineSpacing(Ui.dp(context,6).toFloat(),1f)}
            val credit=Ui.text(this,current.credit,12f,Ui.muted).apply {tag="poem_sheet_credit";gravity=Gravity.END}
            body.addView(text);body.addView(Ui.space(this,10));body.addView(credit,LinearLayout.LayoutParams(-1,-2));body.addView(Ui.space(this,20))
            val buttons=Ui.row(this)
            buttons.addView(Ui.button(this,"复制") {
                (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("诗句",text.text.toString()+"\n"+credit.text))
                Ui.toast(this,"已复制")
            }.apply {tag="poem_copy"},LinearLayout.LayoutParams(0,-2,1f).apply {marginEnd=Ui.dp(this@MainActivity,10)})
            buttons.addView(Ui.button(this,"换一句",true) {loadPoem(true)}.apply {tag="poem_next"},LinearLayout.LayoutParams(0,-2,1f))
            body.addView(buttons)
        }
    }
    private fun open(type: Class<out Activity>) { startActivity(Intent(this,type)) }
    companion object { private val homePreviewIo=java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it,"home-schedule-preview") } }
    private fun settings() { MainNavigation.navigate(this,"home","settings") }
}
