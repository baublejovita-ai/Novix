package com.novix.browser

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object SupabaseApi {
    const val BASE = "https://iiarticgmkgjlinkbeiw.supabase.co"
    private const val KEY = "sb_publishable_bC236SyEfQtxAZWh2xzHvg_myr_P3Lk"
    private const val PREFS = "novix_supabase_session"

    private fun request(path: String, method: String, body: JSONObject? = null, token: String? = null): JSONObject {
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("apikey", KEY)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer " + (token ?: KEY))
            if (body != null) doOutput = true
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val result = if (text.isBlank()) JSONObject() else JSONObject(text)
            if (connection.responseCode !in 200..299) {
                val message = result.optString("msg").ifBlank {
                    result.optString("message").ifBlank { result.optString("error_description").ifBlank { "Request failed (" + connection.responseCode + ")" } }
                }
                throw IllegalStateException(message)
            }
            return result
        } finally {
            connection.disconnect()
        }
    }

    fun authenticate(context: Context, email: String, password: String, signUp: Boolean): String {
        val path = if (signUp) "/auth/v1/signup" else "/auth/v1/token?grant_type=password"
        val result = request(path, "POST", JSONObject().put("email", email).put("password", password))
        val token = result.optString("access_token")
        if (token.isNotBlank()) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("access_token", token).putString("email", email).apply()
            return "Signed in as $email"
        }
        if (signUp) return "Account created. Check your email to confirm it, then sign in."
        throw IllegalStateException("No session was returned. Check your email confirmation.")
    }

    fun token(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("access_token", null)

    fun email(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("email", "").orEmpty()

    fun signOut(context: Context) {
        val token = token(context)
        if (!token.isNullOrBlank()) runCatching { request("/auth/v1/logout", "POST", JSONObject(), token) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun publish(context: Context, title: String, description: String, slug: String, html: String): String {
        val token = token(context) ?: throw IllegalStateException("Sign in to NOVIX before publishing.")
        val payload = JSONObject().put("title", title).put("description", description)
            .put("slug", slug).put("html", html)
        val result = request("/functions/v1/wevix?action=publish", "POST", payload, token)
        return result.optString("url").ifBlank { throw IllegalStateException("The server did not return a website URL.") }
    }

    fun searchUrl(query: String): String =
        "$BASE/functions/v1/wevix?action=search&q=" + URLEncoder.encode(query, "UTF-8")
}
