package com.novix.browser

import android.content.Context
import org.json.JSONObject
import android.util.Base64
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
            if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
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
            saveSession(context, result, email)
            return "Signed in as $email"
        }
        if (signUp) return "Account created. Check your email to confirm it, then sign in."
        throw IllegalStateException("No session was returned. Check your email confirmation.")
    }

    private fun saveSession(context: Context, result: JSONObject, email: String) {
        val expiresIn = result.optLong("expires_in", 3600L)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("access_token", result.optString("access_token"))
            .putString("refresh_token", result.optString("refresh_token"))
            .putString("email", email)
            .putLong("expires_at", System.currentTimeMillis() + expiresIn * 1000L - 60000L)
            .apply()
    }

    fun token(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val access = prefs.getString("access_token", null)
        if (access.isNullOrBlank()) return null
        if (prefs.getLong("expires_at", Long.MAX_VALUE) > System.currentTimeMillis()) return access
        val refresh = prefs.getString("refresh_token", null) ?: return null
        return runCatching {
            val result = request("/auth/v1/token?grant_type=refresh_token", "POST",
                JSONObject().put("refresh_token", refresh))
            saveSession(context, result, prefs.getString("email", "").orEmpty())
            result.optString("access_token").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun email(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("email", "").orEmpty()

    fun oauthUrl(provider: String): String {
        require(provider == "google" || provider == "apple") { "Unsupported sign-in provider." }
        return "$BASE/auth/v1/authorize?provider=$provider&redirect_to=" +
            URLEncoder.encode("novix://auth/callback", "UTF-8")
    }

    fun completeOAuth(context: Context, callback: android.net.Uri): String {
        val params = android.net.Uri.parse("https://novix.local/?${callback.fragment.orEmpty()}")
        val error = params.getQueryParameter("error_description") ?: params.getQueryParameter("error")
        if (!error.isNullOrBlank()) throw IllegalStateException(error.replace('+', ' '))
        val access = params.getQueryParameter("access_token")
            ?: throw IllegalStateException("The sign-in provider did not return an access token.")
        val refresh = params.getQueryParameter("refresh_token").orEmpty()
        val expires = params.getQueryParameter("expires_in")?.toLongOrNull() ?: 3600L
        val email = runCatching {
            val payload = access.split(".").getOrNull(1) ?: ""
            val decoded = Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            JSONObject(String(decoded, Charsets.UTF_8)).optString("email")
        }.getOrDefault("")
        val session = JSONObject().put("access_token", access)
            .put("refresh_token", refresh).put("expires_in", expires)
        saveSession(context, session, email)
        return email
    }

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
