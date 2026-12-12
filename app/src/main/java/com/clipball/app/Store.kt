package com.clipball.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class ClipItem(val id: Long, val text: String, val fav: Boolean, val time: Long)

/** 本地存储：剪切板历史 + 收藏 + WebDAV 配置（SharedPreferences + JSON） */
object Store {
    private const val MAX_HISTORY = 200

    private var sp: SharedPreferences? = null
    val items = mutableListOf<ClipItem>()
    private var seq = 1L

    fun init(ctx: Context) {
        if (sp != null) return
        sp = ctx.applicationContext.getSharedPreferences("clipball", Context.MODE_PRIVATE)
        load()
    }

    // ---------- WebDAV 配置 ----------
    var davUrl: String
        get() = sp?.getString("davUrl", "") ?: ""
        set(v) { sp?.edit()?.putString("davUrl", v)?.apply() }
    var davUser: String
        get() = sp?.getString("davUser", "") ?: ""
        set(v) { sp?.edit()?.putString("davUser", v)?.apply() }
    var davPass: String
        get() = sp?.getString("davPass", "") ?: ""
        set(v) { sp?.edit()?.putString("davPass", v)?.apply() }

    fun davReady() = davUrl.isNotBlank()

    // ---------- 数据操作 ----------
    private fun load() {
        items.clear()
        try {
            val arr = JSONArray(sp?.getString("items", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optLong("id", seq)
                items.add(ClipItem(id, o.getString("text"), o.optBoolean("fav"), o.optLong("time")))
                if (id >= seq) seq = id + 1
            }
        } catch (_: Exception) {
        }
    }

    private fun save() {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("id", it.id).put("text", it.text).put("fav", it.fav).put("time", it.time))
        }
        sp?.edit()?.putString("items", arr.toString())?.apply()
    }

    fun add(text: String) {
        if (text.isBlank()) return
        val old = items.indexOfFirst { it.text == text }
        val fav = if (old >= 0) items.removeAt(old).fav else false
        items.add(0, ClipItem(seq++, text, fav, System.currentTimeMillis()))
        while (items.count { !it.fav } > MAX_HISTORY) {
            items.removeAt(items.indexOfLast { !it.fav })
        }
        save()
    }

    fun toggleFav(id: Long) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) {
            items[i] = items[i].copy(fav = !items[i].fav)
            save()
        }
    }

    fun delete(id: Long) {
        items.removeAll { it.id == id }
        save()
    }

    fun clearHistory() {
        items.removeAll { !it.fav }
        save()
    }

    fun favorites() = items.filter { it.fav }

    // ---------- 收藏 <-> JSON（用于 WebDAV） ----------
    fun favoritesJson(): String {
        val arr = JSONArray()
        favorites().forEach { arr.put(JSONObject().put("text", it.text).put("time", it.time)) }
        return JSONObject()
            .put("app", "ClipBall")
            .put("exportedAt", System.currentTimeMillis())
            .put("favorites", arr)
            .toString(2)
    }

    /** 合并云端收藏，返回新增条数 */
    fun importFavorites(json: String): Int {
        var added = 0
        val arr = JSONObject(json).getJSONArray("favorites")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val text = o.getString("text")
            val idx = items.indexOfFirst { it.text == text }
            if (idx >= 0) {
                if (!items[idx].fav) items[idx] = items[idx].copy(fav = true)
            } else {
                items.add(ClipItem(seq++, text, true, o.optLong("time", System.currentTimeMillis())))
                added++
            }
        }
        items.sortByDescending { it.time }
        save()
        return added
    }
}
