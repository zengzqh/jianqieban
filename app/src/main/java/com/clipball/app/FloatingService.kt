package com.clipball.app

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/**
 * 悬浮球 + 剪切板面板。
 *
 * Android 10+ 限制后台应用读取剪切板，只有"拥有输入焦点"的应用才能读取。
 * 所以点击悬浮球时，面板使用一个可获取焦点的悬浮窗口，获得焦点的瞬间读取当前剪切板内容。
 */
class FloatingService : Service() {

    companion object {
        @Volatile
        var running = false
        const val ACTION_STOP = "com.clipball.app.STOP"
        private const val CHANNEL = "clipball"

        private val INK = Color.rgb(17, 17, 17)
        private val GRAY = Color.rgb(140, 140, 146)
        private val SOFT = Color.rgb(246, 246, 247)
        private val AMBER = Color.rgb(245, 158, 11)
    }

    private lateinit var wm: WindowManager
    private lateinit var cm: ClipboardManager
    private val ui = Handler(Looper.getMainLooper())

    private var ball: View? = null
    private var panel: View? = null
    private var listBox: LinearLayout? = null
    private var tabHist: TextView? = null
    private var tabFav: TextView? = null
    private var tab = 0
    private var lastText: String? = null

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (readClip()) render()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        startAsForeground()
        try {
            addBall()
        } catch (e: Exception) {
            Toast.makeText(this, "无法显示悬浮球：请先授予悬浮窗权限", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        cm.addPrimaryClipChangedListener(clipListener)
        running = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        try { cm.removePrimaryClipChangedListener(clipListener) } catch (_: Exception) {}
        hidePanel()
        ball?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        ball = null
        super.onDestroy()
    }

    // ------------------------------------------------------------------ 前台通知
    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "悬浮球", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val stopPi = PendingIntent.getService(
            this, 0, Intent(this, FloatingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL)
        else Notification.Builder(this)
        @Suppress("DEPRECATION")
        val n = b.setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("悬浮剪切板运行中")
            .setContentText("点击悬浮球查看剪切板")
            .setContentIntent(openPi)
            .setOngoing(true)
            .addAction(0, "关闭悬浮球", stopPi)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    // ------------------------------------------------------------------ 工具
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun overlayType() =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun label(text: String, sp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = sp
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // ------------------------------------------------------------------ 悬浮球
    private fun addBall() {
        val size = dp(48)
        val v = FrameLayout(this)
        v.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(235, 17, 17, 17))
        }
        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(240, 255, 255, 255))
            }
        }
        v.addView(dot, FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER))

        val lp = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = dp(220)
        }

        val slop = ViewConfiguration.get(this).scaledTouchSlop
        v.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0
            var sy = 0
            var tx = 0f
            var ty = 0f
            var moved = false
            override fun onTouch(view: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY; moved = false
                        view.alpha = 1f
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - tx
                        val dy = e.rawY - ty
                        if (abs(dx) > slop || abs(dy) > slop) moved = true
                        if (moved) {
                            lp.x = (sx + dx).toInt()
                            lp.y = (sy + dy).toInt()
                            wm.updateViewLayout(view, lp)
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) showPanel() else snapToEdge(view, lp, size)
                    }
                }
                return true
            }
        })
        wm.addView(v, lp)
        ball = v
        snapToEdge(v, lp, size)
    }

    private fun snapToEdge(view: View, lp: WindowManager.LayoutParams, size: Int) {
        val w = resources.displayMetrics.widthPixels
        val target = if (lp.x + size / 2 < w / 2) 0 else w - size
        ValueAnimator.ofInt(lp.x, target).apply {
            duration = 180
            addUpdateListener {
                lp.x = it.animatedValue as Int
                if (view.isAttachedToWindow) wm.updateViewLayout(view, lp)
            }
            start()
        }
        view.alpha = 0.8f
    }

    // ------------------------------------------------------------------ 剪切板读取
    /** 读取当前剪切板，有新内容并写入返回 true */
    private fun readClip(): Boolean {
        try {
            val clip = cm.primaryClip ?: return false
            if (clip.itemCount == 0) return false
            val t = clip.getItemAt(0).coerceToText(this)?.toString()
            if (!t.isNullOrBlank() && t != lastText) {
                lastText = t
                Store.add(t)
                return true
            }
        } catch (_: Exception) {
        }
        return false
    }

    // ------------------------------------------------------------------ 面板
    private fun showPanel() {
        if (panel != null) return
        val dm = resources.displayMetrics

        val root = object : FrameLayout(this) {
            override fun dispatchKeyEvent(e: KeyEvent): Boolean {
                if (e.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (e.action == KeyEvent.ACTION_UP) hidePanel()
                    return true
                }
                return super.dispatchKeyEvent(e)
            }
        }
        root.setBackgroundColor(Color.argb(110, 0, 0, 0))
        root.setOnClickListener { hidePanel() }
        root.isFocusableInTouchMode = true

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, dp(22))
            setPadding(dp(16), dp(14), dp(16), dp(8))
            isClickable = true
        }
        root.addView(
            card,
            FrameLayout.LayoutParams((dm.widthPixels * 0.9).toInt(), (dm.heightPixels * 0.68).toInt(), Gravity.CENTER)
        )

        // 顶部：标签 + 关闭
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        tabHist = label("历史", 18f, INK, true).apply {
            setOnClickListener { tab = 0; render() }
            setPadding(0, dp(4), dp(18), dp(4))
        }
        tabFav = label("收藏", 18f, GRAY, true).apply {
            setOnClickListener { tab = 1; render() }
            setPadding(0, dp(4), dp(18), dp(4))
        }
        header.addView(tabHist)
        header.addView(tabFav)
        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        header.addView(label("✕", 18f, GRAY).apply {
            setPadding(dp(10), dp(4), dp(4), dp(4))
            setOnClickListener { hidePanel() }
        })
        card.addView(header)

        // 列表
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(listBox)
        }
        card.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(10) }
        )

        // 底部操作
        val footer = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        footer.addView(label("清空历史", 13f, GRAY).apply {
            setPadding(0, dp(10), dp(14), dp(10))
            setOnClickListener { Store.clearHistory(); render() }
        })
        footer.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(label("云端恢复", 13f, INK).apply {
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setOnClickListener { restore() }
        })
        footer.addView(label("上传收藏", 13f, Color.WHITE, true).apply {
            background = rounded(INK, dp(16))
            setPadding(dp(16), dp(7), dp(16), dp(7))
            setOnClickListener { upload() }
        })
        card.addView(footer)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, // 可获取焦点 => 允许读取剪切板
            PixelFormat.TRANSLUCENT
        )
        wm.addView(root, lp)
        panel = root
        ball?.visibility = View.GONE
        root.requestFocus()

        render()
        root.viewTreeObserver.addOnWindowFocusChangeListener { has ->
            if (has && readClip()) render()
        }
        ui.postDelayed({ if (panel != null && readClip()) render() }, 250)
    }

    private fun hidePanel() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
        listBox = null
        tabHist = null
        tabFav = null
        ball?.visibility = View.VISIBLE
    }

    private fun render() {
        val box = listBox ?: return
        box.removeAllViews()
        tabHist?.setTextColor(if (tab == 0) INK else GRAY)
        tabFav?.setTextColor(if (tab == 1) INK else GRAY)

        val data = if (tab == 0) Store.items.toList() else Store.favorites()
        if (data.isEmpty()) {
            box.addView(
                label(
                    if (tab == 0) "暂无记录\n复制内容后点击悬浮球即可看到" else "还没有收藏\n点击记录右侧的 ☆ 进行收藏",
                    13f, GRAY
                ).apply {
                    gravity = Gravity.CENTER
                    setLineSpacing(0f, 1.3f)
                    setPadding(0, dp(60), 0, 0)
                },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            )
            return
        }
        data.forEach { box.addView(row(it)) }
    }

    private fun row(item: ClipItem): View {
        val r = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(SOFT, dp(14))
            setPadding(dp(14), dp(6), dp(4), dp(6))
            setOnClickListener { copy(item.text) }
        }
        r.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }

        val t = label(item.text.trim(), 14f, INK).apply {
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(6), 0, dp(6))
        }
        r.addView(t, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        r.addView(label(if (item.fav) "★" else "☆", 20f, if (item.fav) AMBER else GRAY).apply {
            setPadding(dp(10), dp(8), dp(8), dp(8))
            setOnClickListener { Store.toggleFav(item.id); render() }
        })
        r.addView(label("×", 20f, GRAY).apply {
            setPadding(dp(8), dp(8), dp(12), dp(8))
            setOnClickListener { Store.delete(item.id); render() }
        })
        return r
    }

    private fun copy(text: String) {
        lastText = text
        cm.setPrimaryClip(ClipData.newPlainText("clip", text))
        toast("已复制")
        hidePanel()
    }

    // ------------------------------------------------------------------ WebDAV
    private fun upload() {
        if (!Store.davReady()) { toast("请先在应用内设置 WebDAV"); return }
        val favs = Store.favorites().size
        if (favs == 0) { toast("还没有收藏内容"); return }
        val body = Store.favoritesJson()
        toast("上传中…")
        Thread {
            val r = WebDav.upload(body)
            ui.post {
                toast(if (r.isSuccess) "已上传 $favs 条收藏" else "上传失败：${r.exceptionOrNull()?.message}")
            }
        }.start()
    }

    private fun restore() {
        if (!Store.davReady()) { toast("请先在应用内设置 WebDAV"); return }
        toast("下载中…")
        Thread {
            val r = WebDav.download()
            ui.post {
                r.onSuccess { json ->
                    try {
                        val n = Store.importFavorites(json)
                        toast("已恢复，新增 $n 条收藏")
                        tab = 1
                        render()
                    } catch (e: Exception) {
                        toast("文件格式不正确")
                    }
                }.onFailure { toast("恢复失败：${it.message}") }
            }
        }.start()
    }
}
