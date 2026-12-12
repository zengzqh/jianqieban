package com.clipball.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** 设置页：授权悬浮窗、开关悬浮球、配置 WebDAV */
class MainActivity : Activity() {

    private val INK = Color.rgb(17, 17, 17)
    private val GRAY = Color.rgb(140, 140, 146)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var status: TextView
    private lateinit var permBtn: Button
    private lateinit var toggleBtn: Button
    private lateinit var urlEt: EditText
    private lateinit var userEt: EditText
    private lateinit var passEt: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(fill: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(14).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun text(s: String, sp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = sp
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun button(s: String, filled: Boolean, onClick: () -> Unit) = Button(this).apply {
        text = s
        isAllCaps = false
        textSize = 15f
        stateListAnimator = null
        setTextColor(if (filled) Color.WHITE else INK)
        background = if (filled) rounded(INK) else rounded(Color.WHITE, Color.rgb(220, 220, 224))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(48)
        ).apply { topMargin = dp(10) }
    }

    private fun field(hint: String, value: String, type: Int = InputType.TYPE_CLASS_TEXT) = EditText(this).apply {
        this.hint = hint
        setText(value)
        inputType = type
        textSize = 14f
        setSingleLine()
        setTextColor(INK)
        setHintTextColor(Color.rgb(190, 190, 196))
        background = rounded(Color.rgb(246, 246, 247))
        setPadding(dp(14), 0, dp(14), 0)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(48)
        ).apply { topMargin = dp(10) }
    }

    private fun buildUi() {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(48), dp(24), dp(32))
        }
        col.addView(text("悬浮剪切板", 28f, INK, true))
        col.addView(text("一个悬浮球，随时调出剪切板", 14f, GRAY).apply { setPadding(0, dp(4), 0, dp(28)) })

        // 悬浮球
        col.addView(text("悬浮球", 16f, INK, true))
        status = text("", 13f, GRAY).apply { setPadding(0, dp(6), 0, 0) }
        col.addView(status)
        permBtn = button("授予悬浮窗权限", false) {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }
        col.addView(permBtn)
        toggleBtn = button("开启悬浮球", true) { toggle() }
        col.addView(toggleBtn)

        // WebDAV
        col.addView(text("WebDAV 同步", 16f, INK, true).apply { setPadding(0, dp(32), 0, 0) })
        col.addView(text("收藏会以 clipball-favorites.json 保存到该目录（目录需已存在）", 12f, GRAY).apply {
            setPadding(0, dp(4), 0, 0)
        })
        urlEt = field("https://dav.example.com/dav/clipboard", Store.davUrl, InputType.TYPE_TEXT_VARIATION_URI)
        userEt = field("用户名", Store.davUser)
        passEt = field("密码 / 应用专用密码", Store.davPass, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        col.addView(urlEt)
        col.addView(userEt)
        col.addView(passEt)
        col.addView(button("保存", true) { save(); toast("已保存") })
        col.addView(button("测试：上传收藏", false) { testUpload() })

        col.addView(text(
            "提示：Android 10+ 限制后台读取剪切板。复制内容后，点击悬浮球，面板获得焦点时即会自动记录当前剪切板。",
            12f, GRAY
        ).apply { setPadding(0, dp(28), 0, 0); setLineSpacing(0f, 1.3f) })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.WHITE)
            addView(col)
        })
    }

    private fun save() {
        Store.davUrl = urlEt.text.toString().trim()
        Store.davUser = userEt.text.toString().trim()
        Store.davPass = passEt.text.toString()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun testUpload() {
        save()
        if (!Store.davReady()) { toast("请先填写 WebDAV 地址"); return }
        val body = Store.favoritesJson()
        toast("上传中…")
        Thread {
            val r = WebDav.upload(body)
            runOnUiThread {
                toast(if (r.isSuccess) "上传成功" else "失败：${r.exceptionOrNull()?.message}")
            }
        }.start()
    }

    private fun toggle() {
        if (FloatingService.running) {
            startService(Intent(this, FloatingService::class.java).setAction(FloatingService.ACTION_STOP))
        } else {
            if (!Settings.canDrawOverlays(this)) {
                toast("请先授予悬浮窗权限")
                return
            }
            val i = Intent(this, FloatingService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        }
        handler.postDelayed({ refresh() }, 400)
    }

    private fun refresh() {
        val granted = Settings.canDrawOverlays(this)
        val running = FloatingService.running
        status.text = when {
            !granted -> "● 未授权悬浮窗权限"
            running -> "● 悬浮球运行中"
            else -> "● 已授权，未开启"
        }
        status.setTextColor(if (running) Color.rgb(22, 163, 74) else GRAY)
        permBtn.visibility = if (granted) View.GONE else View.VISIBLE
        toggleBtn.text = if (running) "关闭悬浮球" else "开启悬浮球"
        toggleBtn.gravity = Gravity.CENTER
    }
}
