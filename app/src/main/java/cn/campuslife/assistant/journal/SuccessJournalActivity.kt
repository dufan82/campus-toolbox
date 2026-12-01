package cn.campuslife.assistant.journal

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import cn.campuslife.assistant.planner.PlannerActivity
import cn.campuslife.assistant.ui.Ui
import org.json.JSONArray
import org.json.JSONException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class SuccessJournalActivity : Activity() {
    private val store by lazy { JournalStore(this) }
    private val dateFormat = DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.SIMPLIFIED_CHINESE)
    private var selectedDay: LocalDate? = null
    private var renderedToday = LocalDate.MIN
    private var editor: AlertDialog? = null
    private var input: EditText? = null
    private var draftDay: LocalDate? = null
    private var draftIndex = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedDay = savedInstanceState?.getString("selectedDay")?.let(LocalDate::parse)
        render()
        savedInstanceState?.getString("draftDay")?.let {
            showEditor(LocalDate.parse(it), savedInstanceState.getInt("draftIndex", -1),
                savedInstanceState.getString("draftText").orEmpty())
        }
    }

    override fun onResume() {
        super.onResume()
        if (renderedToday != LocalDate.now()) render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("selectedDay", selectedDay?.toString())
        if (editor?.isShowing == true) {
            outState.putString("draftDay", draftDay.toString())
            outState.putInt("draftIndex", draftIndex)
            outState.putString("draftText", input?.text?.toString())
        }
    }

    private fun render() {
        renderedToday = LocalDate.now()
        val day = selectedDay ?: renderedToday
        val entries = store.read(day)
        val page = Ui.page(this)
        page.addView(Ui.header(this, "成功日记"))
        val body = Ui.column(this).apply { setPadding(dp(18), dp(14), dp(18), dp(20)) }
        page.addView(Ui.scroll(this, body), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val dayRow = Ui.row(this).apply { gravity = Gravity.CENTER_VERTICAL }
        dayRow.addView(Ui.text(this, if (selectedDay == null) "今天" else "往日记录", 22f, bold = true),
            LinearLayout.LayoutParams(0, -2, 1f))
        dayRow.addView(if (selectedDay == null) Ui.textButton(this, "往日") { showHistory() }
            else Ui.textButton(this, "回到今天") { selectedDay = null; render() })
        body.addView(dayRow)
        body.addView(Ui.text(this, day.format(dateFormat), 13f, Ui.muted))
        body.addView(Ui.space(this, 16))
        val card = Ui.card(this)
        body.addView(card)
        when {
            entries == null -> card.addView(Ui.text(this, "暂时无法读取这天的记录。", 15f, Ui.muted))
            entries.isEmpty() -> {
                card.addView(Ui.text(this, "今天做成了什么？", 18f, bold = true))
                card.addView(Ui.space(this, 8))
                card.addView(Ui.text(this, "小事也算，比如按时起床、整理笔记、帮了同学。", 14f, Ui.muted))
            }
            else -> entries.forEachIndexed { index, text ->
                if (index > 0) card.addView(android.view.View(this).apply { setBackgroundColor(Ui.line) },
                    LinearLayout.LayoutParams(MATCH_PARENT, dp(1)))
                val row = Ui.row(this).apply {
                    minimumHeight = dp(52)
                    setPadding(0, dp(9), 0, dp(9))
                    val selectable = android.util.TypedValue()
                    theme.resolveAttribute(android.R.attr.selectableItemBackground, selectable, true)
                    if (selectable.resourceId != 0) setBackgroundResource(selectable.resourceId)
                    setOnClickListener { showEditor(day, index, text) }
                }
                val number = Ui.text(this, (index + 1).toString(), 13f, bold = true).apply {
                    gravity = Gravity.CENTER; background = Ui.shape(this@SuccessJournalActivity, Ui.tealTint, 10)
                    importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                row.addView(number, LinearLayout.LayoutParams(dp(32), dp(30)).apply { marginEnd = dp(12) })
                row.addView(Ui.text(this, text, 16f), LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(row)
            }
        }
        if (selectedDay == null && entries != null) {
            body.addView(Ui.space(this, 14))
            body.addView(Ui.button(this, "写一件", primary = true) { showEditor(LocalDate.now(), -1, "") })
        }
        body.addView(Ui.space(this, 10))
        body.addView(Ui.textButton(this, "旧倒数日") {
            startActivity(Intent(this, PlannerActivity::class.java))
        }.apply { setTextColor(Ui.muted) }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
    }

    private fun showHistory() {
        val dates = store.days().filterNot { it == LocalDate.now() }
        val dialog = AlertDialog.Builder(this).setTitle("往日")
        if (dates.isEmpty()) dialog.setMessage("还没有往日记录。")
        else dialog.setItems(dates.map { "${it.format(dateFormat)}  ·  ${store.read(it)?.size ?: 0} 件" }.toTypedArray()) { _, i ->
            selectedDay = dates[i]
            render()
        }
        dialog.setNegativeButton("关闭", null).show()
    }

    private fun showEditor(day: LocalDate, index: Int, text: String) {
        if (editor?.isShowing == true) return
        val field = EditText(this).apply {
            hint = "写下做成的一件小事"
            minLines = 3; maxLines = 7
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            filters = arrayOf(InputFilter.LengthFilter(500))
            setText(text); setSelection(length())
        }
        val frame = Ui.column(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(field) }
        val builder = AlertDialog.Builder(this).setTitle(if (index < 0) "写一件" else "编辑记录")
            .setView(frame).setPositiveButton("保存", null).setNegativeButton("取消", null)
        if (index >= 0) builder.setNeutralButton("删除", null)
        val dialog = builder.create()
        editor = dialog; input = field; draftDay = day; draftIndex = index
        dialog.setOnDismissListener { editor = null; input = null; draftDay = null }
        dialog.setOnShowListener {
            field.requestFocus()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = field.text.toString().trim()
                if (value.isEmpty()) field.error = "请先写点内容"
                else if (store.save(day, index, value)) { dialog.dismiss(); render() }
                else field.error = "保存失败，请重试"
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener {
                AlertDialog.Builder(this).setTitle("删除这条记录？")
                    .setNegativeButton("取消", null).setPositiveButton("确认删除") { _, _ ->
                        if (store.save(day, index, null)) { dialog.dismiss(); render() }
                        else Ui.toast(this, "删除失败，请重试")
                    }.show()
            }
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.show()
    }

    private fun dp(value: Int) = Ui.dp(this, value)
}

private class JournalStore(context: Context) {
    // Separate from the legacy planner. Dates are local calendar dates, not UTC timestamps.
    private val prefs = context.getSharedPreferences("success_journal", Context.MODE_PRIVATE)

    fun read(day: LocalDate): List<String>? {
        val raw = prefs.getString(day.toString(), null) ?: return emptyList()
        return try {
            val json = JSONArray(raw)
            List(json.length()) { json.getString(it) }
        } catch (_: JSONException) {
            null
        }
    }

    fun days(): List<LocalDate> = prefs.all.keys.mapNotNull {
        try { LocalDate.parse(it) } catch (_: java.time.format.DateTimeParseException) { null }
    }.sortedDescending()

    fun save(day: LocalDate, index: Int, value: String?): Boolean {
        val entries = read(day)?.toMutableList() ?: return false
        when {
            index < 0 && value != null -> entries.add(value)
            index !in entries.indices -> return false
            value == null -> entries.removeAt(index)
            else -> entries[index] = value
        }
        val edit = prefs.edit()
        if (entries.isEmpty()) edit.remove(day.toString()) else edit.putString(day.toString(), JSONArray(entries).toString())
        return edit.commit()
    }
}
