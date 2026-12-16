package cn.campuslife.assistant.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams as RowParams
import android.widget.TextView
import androidx.core.view.isGone
import androidx.core.view.isVisible
import cn.campuslife.assistant.R
import cn.campuslife.assistant.home.HomeSchedulePreview
import cn.campuslife.assistant.home.ToolboxTool

/** View-only home components. The rest of the app keeps its existing theme. */
internal object HomeViews {
    const val navy = 0xFF18334F.toInt()
    const val mint = 0xFFDFF3EA.toInt()
    const val paper = 0xFFF7F8F6.toInt()
    const val muted = 0xFF586573.toInt()
    private const val accent = 0xFF55C9A5.toInt()
    private const val green = 0xFF22694F.toInt()
    private const val mist = 0xFFE9F7EF.toInt()

    fun shortScreen(c:Context)=c.resources.configuration.run { screenHeightDp<=815 && screenWidthDp<480 }

    fun surface(view:View, radius:Int) = with(view) {
        background=Ui.shape(context,Color.WHITE,radius).apply { setStroke(1,0x1018334F) }
        foreground=RippleDrawable(ColorStateList.valueOf(0x1818334F),null,Ui.shape(context,Color.WHITE,radius))
        elevation=resources.displayMetrics.density*0.9f
        clipToOutline=true
        isFocusable=true
        isClickable=true
    }

    fun icon(c:Context,name:String,color:Int=navy,badge:Boolean=false) = ImageView(c).apply {
        setImageDrawable(ToolGlyph(context,name,color))
        importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
        if(badge) {
            val inset=Ui.dp(c,8)
            setPadding(inset,inset,inset,inset)
            background=Ui.shape(c,mist,12)
        }
    }

    fun heading(c:Context,title:String) = heading(c,Ui.text(c,title,17f,navy,true))

    fun heading(c:Context,label:TextView) = Ui.row(c).apply {
        addView(View(c).apply { background=Ui.shape(c,accent,2) },
            RowParams(Ui.dp(c,4),Ui.dp(c,16)).apply { marginEnd=Ui.dp(c,10) })
        addView(label)
    }

    fun shortcut(c:Context,glyph:String,id:String,title:String,action:()->Unit) = Ui.column(c).apply {
        surface(this,19)
        gravity=Gravity.CENTER
        val short=shortScreen(c)
        minimumHeight=Ui.dp(c,if(short) 78 else 90)
        tag="shortcut_$id";contentDescription=title
        val y=Ui.dp(c,if(short) 8 else 11)
        setPadding(Ui.dp(c,3),y,Ui.dp(c,3),y)
        val size=Ui.dp(c,if(short) 37 else 40)
        addView(icon(c,glyph,badge=true),RowParams(size,size))
        addView(Ui.space(c,if(short) 5 else 7))
        val width=c.resources.configuration.screenWidthDp
        val font=if(width<356) 13f else 14f
        val cellWidth=Ui.dp(c,minOf(width,560)-(if(width<360) 24 else 32)-16)/3
        addView(Ui.text(c,title,font,navy).apply {
            gravity=Gravity.CENTER
            // Split at a word boundary on all three cards, never leave just “码” on a line.
            if(paint.measureText("拼多多身份码")>cellWidth-Ui.dp(c,7)) {
                val split=if(title.startsWith("拼多多")) 3 else 2
                if(title.length>split) text=StringBuilder(title).insert(split,'\n')
            }
        })
        setOnClickListener { action() }
    }

    fun tool(c:Context,tool:ToolboxTool,stacked:Boolean,action:()->Unit) = LinearLayout(c).apply {
        surface(this,18)
        orientation=if(stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        gravity=if(stacked) Gravity.CENTER else Gravity.CENTER_VERTICAL
        tag="home_tool_${tool.id}";contentDescription=tool.title+"，"+tool.subtitle
        val compact=c.resources.configuration.screenWidthDp<390
        val inset=Ui.dp(c,if(compact) 10 else 13)
        val short=shortScreen(c)
        val y=Ui.dp(c,if(short) 9 else 12)
        setPadding(inset,y,inset,y)
        minimumHeight=Ui.dp(c,if(short) 63 else 74)
        val size=Ui.dp(c,if(compact) 36 else 39)
        addView(icon(c,tool.glyph,if(tool.id=="sync" || tool.id=="planner") green else navy,true),
            RowParams(size,size).apply {
                if(stacked) bottomMargin=Ui.dp(c,6) else marginEnd=Ui.dp(c,if(compact) 8 else 10)
            })
        val labels=Ui.column(c)
        val align=if(stacked) Gravity.CENTER else Gravity.START
        labels.addView(Ui.text(c,tool.title,15f,navy,true).apply { gravity=align })
        labels.addView(Ui.space(c,4))
        labels.addView(Ui.text(c,tool.subtitle,if(compact) 11f else 11.5f,muted).apply { gravity=align })
        addView(labels,if(stacked) RowParams(-1,-2) else RowParams(0,-2,1f))
        setOnClickListener { action() }
    }
}

/** Illustration is a vector layer behind the content, pinned to the bottom right. */
internal class HomeCourseCard(c:Context):FrameLayout(c) {
    private fun dp(value:Int)=Ui.dp(context,value)
    private val short=HomeViews.shortScreen(c)
    private val compact=resources.configuration.screenWidthDp<360 || resources.configuration.fontScale>1.2f
    private val body=Ui.column(c)
    private val art=ImageView(c).apply {
        importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
        setImageResource(R.drawable.home_courtyard)
        scaleType=ImageView.ScaleType.FIT_END
    }
    private val label=Ui.text(c,"今日课表",16f,HomeViews.navy,true)
    private val heading=HomeViews.heading(c,label)
    private val status=Ui.text(c,"",11.5f,HomeViews.muted)
    private val name=Ui.text(c,"",22f,HomeViews.navy,true)
    private val clock=detail("clock")
    private val room=detail("pin")
    private val countdown=Ui.text(c,"",12f,0xFF22694F.toInt())
    private val timing=Ui.row(c)
    private val top=Ui.row(c)
    private var bound:Pair<HomeSchedulePreview.Card,HomeSchedulePreview.Check>?=null

    init {
        tag="home_next_lesson"
        HomeViews.surface(this,22)
        addView(art,LayoutParams(-1,-1))
        val inset=dp(if(compact) 15 else 19)
        body.setPadding(inset,dp(if(short) 12 else 16),inset,dp(if(short) 12 else 17))
        addView(body,LayoutParams(-1,-2))
        top.addView(heading,RowParams(0,-2,1f))
        status.tag="home_check_status"
        status.setPadding(dp(9),dp(5),dp(9),dp(5))
        status.compoundDrawablePadding=dp(4)
        top.addView(status)
        body.addView(top)
        name.tag="home_course_title"
        body.addView(name,RowParams(-1,-2).apply { topMargin=dp(if(short) 7 else 12) })
        timing.addView(clock,RowParams(-2,-2))
        timing.addView(countdown,RowParams(-2,-2).apply { marginStart=dp(9) })
        body.addView(timing,RowParams(-1,-2).apply { topMargin=dp(if(short) 6 else 9) })
        body.addView(room,RowParams(-1,-2).apply { topMargin=dp(if(short) 4 else 6) })
        val link=Ui.row(c).apply {
            tag="home_schedule_link"
            gravity=Gravity.CENTER
            background=Ui.shape(c,HomeViews.navy,24)
            val y=dp(if(short) 7 else 8)
            setPadding(dp(17),y,dp(12),y)
            addView(Ui.text(c,"查看课表",14f,Color.WHITE,true))
            addView(HomeViews.icon(c,"next",Color.WHITE),RowParams(dp(14),dp(14)).apply { marginStart=dp(5) })
        }
        body.addView(link,RowParams(-2,-2).apply { topMargin=dp(if(short) 12 else 17) })
        show(HomeSchedulePreview.Card("今日课表","正在读取课表…"),HomeSchedulePreview.Check(""))
        // The entire card, including the visual button, is one accessible target.
        body.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        minimumHeight=dp(if(short) 158 else 174)
    }

    private fun detail(glyph:String)=Ui.text(context,"",14f,HomeViews.muted).apply {
        val icon=ToolGlyph(context,glyph,HomeViews.muted)
        icon.setBounds(0,0,Ui.dp(context,16),Ui.dp(context,16))
        setCompoundDrawablesRelative(icon,null,null,null)
        compoundDrawablePadding=Ui.dp(context,8)
    }

    fun show(card:HomeSchedulePreview.Card,check:HomeSchedulePreview.Check) {
        if(bound==(card to check)) return
        bound=card to check
        label.text=card.heading
        name.text=card.title
        status.visibility=if(check.label.isBlank()) GONE else VISIBLE
        status.text=check.label
        status.setTextColor(if(check.confirmed) 0xFF22694F.toInt() else HomeViews.muted)
        status.background=Ui.shape(context,if(check.confirmed) HomeViews.mint else 0xFFF1F5F3.toInt(),16)
        val checkIcon=if(check.confirmed) ToolGlyph(context,"verified",0xFF268562.toInt()).apply {
            setBounds(0,0,Ui.dp(context,14),Ui.dp(context,14))
        } else null
        status.setCompoundDrawablesRelative(checkIcon,null,null,null)
        fun TextView.bind(value:String) {
            text=value
            visibility=if(value.isEmpty()) GONE else VISIBLE
        }
        clock.bind(card.time);room.bind(card.room);countdown.bind(card.countdown)
        name.setPadding(0,if(card.time.isEmpty())dp(5) else 0,0,0)
        timing.visibility=clock.visibility
        contentDescription=listOf(card.heading,check.label,card.title,card.time,card.room,card.countdown,"查看课表")
            .filter(String::isNotBlank).joinToString("，")
    }

    override fun onLayout(changed:Boolean,left:Int,top:Int,right:Int,bottom:Int) {
        super.onLayout(changed,left,top,right,bottom)
        // Leave a little air between the branch and the status on the shorter empty card.
        val scale=if(timing.isGone) .86f else 1f
        art.pivotX=art.width.toFloat();art.pivotY=art.height.toFloat()
        art.scaleX=scale;art.scaleY=scale
    }

    override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int) {
        val inner=MeasureSpec.getSize(widthMeasureSpec)-body.paddingLeft-body.paddingRight
        // A long name, accessibility fonts or split screen may need the whole line.
        fun TextView.required()=paint.measureText(text.toString())+compoundPaddingLeft+compoundPaddingRight
        val stackHeader=label.required()+status.required()+dp(24)>inner
        if(stackHeader!=(top.orientation==LinearLayout.VERTICAL)) {
            top.orientation=if(stackHeader) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            (heading.layoutParams as RowParams).apply {
                width=if(stackHeader) -1 else 0
                weight=if(stackHeader) 0f else 1f
            }
            (status.layoutParams as RowParams).topMargin=if(stackHeader) dp(6) else 0
        }
        // Keep the whole period range together at large system font sizes.
        val unwrapped=bound?.first?.time.orEmpty()
        val clockText=if(clock.paint.measureText(unwrapped)+clock.compoundPaddingLeft>inner)
            unwrapped.replace("  ·  ","\n") else unwrapped
        if(clock.text.toString()!=clockText) clock.text=clockText
        val timeWidth=clock.required()+if(countdown.isVisible) countdown.required()+dp(10) else 0f
        val narrow=timeWidth>inner
        if(narrow!=(timing.orientation==LinearLayout.VERTICAL)) {
            timing.orientation=if(narrow) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            countdown.layoutParams=(countdown.layoutParams as RowParams).apply {
                topMargin=if(narrow) dp(4) else 0
                marginStart=if(narrow) 0 else dp(9)
            }
        }
        art.alpha=if(room.required()>inner*.62f || name.required()>inner*.76f || timeWidth>inner*.85f) 0.45f else 1f
        super.onMeasure(widthMeasureSpec,heightMeasureSpec)
    }
}
