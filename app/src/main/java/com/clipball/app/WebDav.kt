package com.clipball.app

import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL

/** 极简 WebDAV 客户端：PUT 上传 / GET 下载收藏 JSON（Basic 认证） */
object WebDav {
    private const val FILE = "clipball-favorites.json"

    private fun open(method: String): HttpURLConnection {
        val base = Store.davUrl.trim().trimEnd('/')
        val c = URL("$base/$FILE").openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        if (Store.davUser.isNotEmpty()) {
            val token = Base64.encodeToString(
                "${Store.davUser}:${Store.davPass}".toByteArray(Charsets.UTF_8), Base64.NO_WRAP
            )
            c.setRequestProperty("Authorization", "Basic $token")
        }
        return c
    }

    private fun explain(code: Int): String = when (code) {
        401, 403 -> "HTTP $code 账号或密码错误 / 无权限"
        404 -> "HTTP 404 云端还没有文件"
        409 -> "HTTP 409 目录不存在，请先在网盘中创建该文件夹"
        else -> "HTTP $code"
    }

    fun upload(body: String): Result<Unit> = runCatching {
        val c = open("PUT")
        try {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            if (code !in 200..299) error(explain(code))
        } finally {
            c.disconnect()
        }
    }

    fun download(): Result<String> = runCatching {
        val c = open("GET")
        try {
            val code = c.responseCode
            if (code !in 200..299) error(explain(code))
            c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
