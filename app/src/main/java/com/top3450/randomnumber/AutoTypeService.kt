package com.top3450.randomnumber

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.security.SecureRandom

/**
 * บริการช่วยเหลือ (Accessibility) + แผงลอย:
 * สุ่มเลขแล้วยิงลงช่องกรอกที่กำลังโฟกัสในแอพอื่น ทั้งแบบกดครั้งเดียวและวนอัตโนมัติ
 */
class AutoTypeService : AccessibilityService() {

    private var panel: View? = null
    private var wm: WindowManager? = null
    private lateinit var lp: WindowManager.LayoutParams
    private val h = Handler(Looper.getMainLooper())
    private val rnd = SecureRandom()

    private var len = 6
    private var auto = false
    private var spd = 1
    private var enter = true
    private val speeds = listOf("เร็ว" to 700L, "กลาง" to 1500L, "ช้า" to 3000L)

    private var btnAuto: Button? = null
    private var lblLen: TextView? = null
    private var lblSpd: Button? = null
    private var btnEnter: Button? = null

    private val ticker = object : Runnable {
        override fun run() {
            typeOnce(false)
            if (auto) h.postDelayed(this, speeds[spd].second)
        }
    }

    override fun onServiceConnected() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showPanel()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        auto = false; h.removeCallbacks(ticker); removePanel()
        return super.onUnbind(intent)
    }

    // ---- สุ่มและยิงลงช่อง ----
    private fun number(): String {
        val sb = StringBuilder(len)
        repeat(len) { sb.append(rnd.nextInt(10)) }
        return sb.toString()
    }

    private fun focusedEditable(): AccessibilityNodeInfo? {
        val node = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        return if (node != null && node.isEditable) node else null
    }

    private fun typeOnce(quiet: Boolean) {
        val node = focusedEditable()
        if (node == null) {
            if (!quiet) toast("แตะช่องกรอกในแอพที่ต้องการก่อน")
            return
        }
        val args = Bundle()
        args.putCharSequence(
            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, number()
        )
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

        // กด Enter หลังใส่เลข (ส่ง/ไปช่องถัดไป) แล้วรอบต่อไปจะทำกับช่องที่โฟกัสใหม่
        if (enter && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            h.postDelayed({
                val n = focusedEditable() ?: return@postDelayed
                n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            }, 150)
        }
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    // ---- แผงลอย ----
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showPanel() {
        if (panel != null) return
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#D42B1C"))
                setStroke(dp(2), Color.parseColor("#FFD60A"))
            }
        }

        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val title = TextView(this).apply {
            text = "สุ่มกรอก"; setTextColor(Color.WHITE); textSize = 16f
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val close = Button(this).apply {
            text = "ปิด"; textSize = 12f; setOnClickListener { stopService() }
        }
        head.addView(title); head.addView(close)

        // จำนวนหลัก
        val rowLen = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val minus = smallBtn("−") { setLen(len - 1) }
        lblLen = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 18f; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val plus = smallBtn("+") { setLen(len + 1) }
        rowLen.addView(minus); rowLen.addView(lblLen); rowLen.addView(plus)

        // ความเร็ว
        lblSpd = Button(this).apply {
            textSize = 13f
            setOnClickListener { spd = (spd + 1) % speeds.size; refresh() }
        }

        // กด Enter หลังกรอก
        btnEnter = Button(this).apply {
            textSize = 13f
            setOnClickListener { enter = !enter; refresh() }
        }

        // ปุ่มกรอก
        val rowAct = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val once = Button(this).apply {
            text = "กรอกเลข"; textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { typeOnce(false) }
        }
        btnAuto = Button(this).apply {
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { toggleAuto() }
        }
        rowAct.addView(once); rowAct.addView(btnAuto)

        val hint = TextView(this).apply {
            text = "แตะช่องในแอพอื่นก่อน แล้วกดปุ่ม"
            setTextColor(Color.parseColor("#FFD9D3")); textSize = 11f
        }

        root.addView(head); root.addView(rowLen); root.addView(lblSpd); root.addView(btnEnter); root.addView(rowAct); root.addView(hint)

        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1)
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

        lp = WindowManager.LayoutParams(
            dp(210), WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(12); y = dp(160) }

        enableDrag(title)
        panel = root
        wm?.addView(root, lp)
        refresh()
    }

    private fun smallBtn(t: String, f: () -> Unit) = Button(this).apply {
        text = t; textSize = 18f; setOnClickListener { f() }
        layoutParams = LinearLayout.LayoutParams(dp(48), -2)
    }

    private fun enableDrag(handle: View) {
        var sx = 0; var sy = 0; var px = 0; var py = 0
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; px = e.rawX.toInt(); py = e.rawY.toInt(); true }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = sx + (e.rawX.toInt() - px); lp.y = sy + (e.rawY.toInt() - py)
                    wm?.updateViewLayout(panel, lp); true
                }
                else -> false
            }
        }
    }

    private fun setLen(v: Int) { len = v.coerceIn(1, 40); refresh() }

    private fun toggleAuto() {
        auto = !auto
        h.removeCallbacks(ticker)
        if (auto) h.post(ticker)
        refresh()
    }

    private fun refresh() {
        lblLen?.text = "$len หลัก"
        lblSpd?.text = "ความเร็ว: ${speeds[spd].first}"
        btnEnter?.text = if (enter) "กด Enter หลังกรอก: เปิด" else "กด Enter หลังกรอก: ปิด"
        btnAuto?.text = if (auto) "■ หยุด" else "▶ อัตโนมัติ"
    }

    private fun stopService() {
        auto = false; h.removeCallbacks(ticker); removePanel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) disableSelf()
    }

    private fun removePanel() {
        panel?.let { runCatching { wm?.removeView(it) } }
        panel = null
    }
}
