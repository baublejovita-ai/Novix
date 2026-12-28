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
    private const val APP_REDIRECT = "novix://auth/callback"

    private class ApiException(
        val statusCode: Int,
        val errorCode: String?,
        message: String
    ) : IllegalStateException(message)

    private fun friendlyError(code: String?, message: String, status: Int): String {
        return when (code) {
            "email_not_confirmed" -> "Your email is not confirmed yet. Enter the 6-digit code sent to your inbox."
            "invalid_credentials" -> "Email or password is incorrect. If you just created the account, confirm your email first."
            "over_email_send_rate_limit" -> "Too many confirmation emails were requested. Please wait for Supabase’s email limit to reset before trying again."
            "user_already_exists", "email_exists" -> "An account with this email already exists. Choose Sign in instead."
            "weak_password" -> "Choose a stronger password with at least 6 characters."
            "signup_disabled" -> "Account creation is currently disabled in Supabase."
            else -> message.ifBlank { "Supabase request failed ($status)." }
        }
    }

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
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val result = runCatching { if (responseText.isBlank()) JSONObject() else JSONObject(responseText) }
                .getOrElse { JSONObject().put("message", responseText.take(500)) }
            if (status !in 200..299) {
                val codeValue = result.optString("code").ifBlank { result.optString("error_code") }
                val code = codeValue.takeIf { it.isNotBlank() }
                val message = result.optString("msg").ifBlank {
                    result.optString("message").ifBlank { result.optString("error_description").ifBlank { result.optString("error") } }
                }
                throw ApiException(status, code, friendlyError(code, message, status))
            }
            return result
        } finally {
            connection.disconnect()
        }
    }

    fun authenticate(context: Context, email: String, password: String, signUp: Boolean): String {
        require(email.contains("@")) { "Enter a valid email address." }
        require(password.length >= 6) { "Password must contain at least 6 characters." }
        val redirect = URLEncoder.encode(APP_REDIRECT, "UTF-8")
        val path = if (signUp) "/auth/v1/signup?redirect_to=$redirect" else "/auth/v1/token?grant_type=password"
        val result = request(path, "POST", JSONObject().put("email", email).put("password", password))
        val token = result.optString("access_token")
        if (token.isNotBlank()) {
            saveSession(context, result, email)
            return "Signed in as $email"
        }
        if (signUp) return "Account created. Check your inbox for a 6-digit Wevix confirmation code."
        throw IllegalStateException("Supabase did not return a sign-in session. Confirm your email and try again.")
    }

    fun verifySignupOtp(context: Context, email: String, code: String): String {
        require(email.contains("@")) { "Enter the email address used to create your account." }
        require(code.matches(Regex("[0-9]{6}"))) { "Enter the 6-digit code from your email." }
        val result = request("/auth/v1/verify", "POST",
            JSONObject().put("type", "signup").put("email", email).put("token", code))
        val user = result.optJSONObject("user")
        val verifiedEmail = user?.optString("email").orEmpty().ifBlank { email }
        val accessToken = result.optString("access_token")
        if (accessToken.isBlank()) throw IllegalStateException("The code was accepted, but Supabase did not return a sign-in session. Try signing in.")
        saveSession(context, result, verifiedEmail)
        return "Email confirmed. You're signed in as $verifiedEmail."
    }

    fun resendSignupConfirmation(email: String): String {
        require(email.contains("@")) { "Enter the email address used to create your account." }
        request("/auth/v1/resend", "POST",
            JSONObject().put("type", "signup").put("email", email))
        return "A new 6-digit code was sent. Check your inbox and spam folder."
    }


    fun sendPasswordRecoveryCode(email: String): String {
        require(email.contains("@")) { "Enter the email address on your account." }
        request("/auth/v1/recover", "POST", JSONObject().put("email", email))
        return "If an account exists for this email, a password-reset code has been sent. Check your inbox and spam folder."
    }

    fun verifyPasswordRecoveryCode(context: Context, email: String, code: String): String {
        require(email.contains("@")) { "Enter the email address on your account." }
        require(code.matches(Regex("[0-9]{6}"))) { "Enter the 6-digit recovery code." }
        val result = request("/auth/v1/verify", "POST",
            JSONObject().put("type", "recovery").put("email", email).put("token", code))
        val verifiedEmail = result.optJSONObject("user")?.optString("email").orEmpty().ifBlank { email }
        if (result.optString("access_token").isBlank()) {
            throw IllegalStateException("The code was accepted but no recovery session was returned. Try again.")
        }
        saveSession(context, result, verifiedEmail)
        return "Code verified. Choose a new password."
    }

    fun updateRecoveredPassword(context: Context, newPassword: String): String {
        require(newPassword.length >= 8) { "Use at least 8 characters for your new password." }
        val sessionToken = token(context) ?: throw IllegalStateException("Your recovery session expired. Request a new code.")
        request("/auth/v1/user", "PUT", JSONObject().put("password", newPassword), sessionToken)
        return "Password updated. You can now sign in with your new password."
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
            URLEncoder.encode(APP_REDIRECT, "UTF-8")
    }

    fun completeAuthCallback(context: Context, callback: android.net.Uri): String {
        val error = callback.getQueryParameter("error_description") ?: callback.getQueryParameter("error")
        if (!error.isNullOrBlank()) throw IllegalStateException(error.replace('+', ' '))
        val tokenHash = callback.getQueryParameter("token_hash")
        if (!tokenHash.isNullOrBlank()) {
            val type = callback.getQueryParameter("type").orEmpty()
            require(type in setOf("signup", "email", "magiclink", "recovery", "invite", "email_change")) {
                "Unsupported email confirmation link."
            }
            val result = request("/auth/v1/verify", "POST",
                JSONObject().put("token_hash", tokenHash).put("type", type))
            val user = result.optJSONObject("user")
            val email = user?.optString("email").orEmpty()
            if (result.optString("access_token").isNotBlank()) saveSession(context, result, email)
            return email
        }
        return completeOAuth(context, callback)
    }

    private fun completeOAuth(context: Context, callback: android.net.Uri): String {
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


    data class PublishedSite(
        val title: String,
        val description: String,
        val slug: String,
        val url: String,
        val updatedAt: String
    )

    fun mySites(context: Context): List<PublishedSite> {
        val sessionToken = token(context) ?: throw IllegalStateException("Sign in to view your websites.")
        val result = request("/functions/v1/wevix?action=mine", "GET", token = sessionToken)
        val sites = result.optJSONArray("sites") ?: org.json.JSONArray()
        return buildList {
            for (index in 0 until sites.length()) {
                val site = sites.optJSONObject(index) ?: continue
                add(PublishedSite(
                    title = site.optString("title"),
                    description = site.optString("description"),
                    slug = site.optString("slug"),
                    url = site.optString("url"),
                    updatedAt = site.optString("updated_at")
                ))
            }
        }
    }

    fun searchUrl(query: String): String =
        "$BASE/functions/v1/wevix?action=search&q=" + URLEncoder.encode(query, "UTF-8")
}