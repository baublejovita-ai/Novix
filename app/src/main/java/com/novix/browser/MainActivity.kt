package com.novix.browser

import android.annotation.SuppressLint
import android.os.Bundle
import android.net.Uri
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream
import android.os.Build
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private val Night = Color(0xFF080910)
private val Panel = Color(0xFF141522)
private val Accent = Color(0xFF8A5CFF)
private val Blue = Color(0xFF477BFF)
private val Cyan = Color(0xFF42D8E8)
private val Muted = Color(0xFF9A9CAD)

class MainActivity : ComponentActivity() {
    private var oauthCallback: ((String) -> Unit)? = null
    private var pendingOAuthResult: String? = null

    private fun handleOAuthIntent(intent: Intent?) {
        val callback = intent?.data ?: return
        if (callback.scheme == "novix" && callback.host == "auth" && callback.path == "/callback") {
            val message = runCatching { SupabaseApi.completeAuthCallback(this, callback) }
                .fold({ it }, { "ERROR: " + (it.message ?: "Sign-in failed.") })
            val listener = oauthCallback
            if (listener != null) listener(message) else pendingOAuthResult = message
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 9, 16)
        window.navigationBarColor = android.graphics.Color.rgb(8, 9, 16)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = 0
        val browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            setBackgroundColor(android.graphics.Color.rgb(8, 9, 16))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                settings.forceDark = WebSettings.FORCE_DARK_ON
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                    val destination = request?.url ?: return false
                    val host = destination.host.orEmpty().lowercase()
                    val guest = getSharedPreferences("novix_access", android.content.Context.MODE_PRIVATE).getBoolean("guest_mode", false)
                    val restricted = listOf("youtube.com", "youtu.be", "netflix.com", "roblox.com", "wikipedia.org", "y8.com", "duckmath.org", "duckmath.com")
                    if (guest && restricted.any { host == it || host.endsWith(".$it") }) {
                        val html = "<html><body style='margin:0;background:#080910;color:white;font-family:Arial;display:grid;place-items:center;min-height:100vh;text-align:center'><main><h1 style='color:#a98aff'>Unavailable</h1><p>Log in to unlock this website.</p><p>Guest access is limited.</p></main></body></html>"
                        view?.loadDataWithBaseURL("https://novix.local/unavailable", html, "text/html", "UTF-8", null)
                        return true
                    }
                    return false
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url?.contains("google.") == true) {
                        val rebrand = """
                            (function() {
                              const css = `
                                :root { color-scheme: dark !important; }
                                html, body, #main, #cnt, #rcnt, #search, #center_col, #rhs,
                                #appbar, #top_nav, #hdtb, .sfbg, .sfbgg {
                                  background: #080910 !important; color: #f5f4ff !important;
                                }
                                body { color-scheme: dark !important; }
                                a, a:visited { color: #a98aff !important; }
                                h3 { color: #c5b5ff !important; }
                                input, textarea, [role="combobox"], [role="search"] input {
                                  background: #11121c !important; color: #fff !important;
                                  border: 1px solid #343449 !important; border-radius: 14px !important;
                                }
                                button, [role="button"], input[type="button"], input[type="submit"] {
                                  background: #080910 !important; color: #fff !important;
                                  border: 1px solid #3b3b50 !important; border-radius: 12px !important;
                                }
                                #rso .MjjYud, #rso .g, #rso .tF2Cxc {
                                  background: #11121c !important; border: 1px solid #242538 !important;
                                  border-radius: 16px !important; padding: 14px !important;
                                  margin: 0 0 12px !important; color: #f5f4ff !important;
                                }
                                #rso .VwiC3b, #rso .aCOpRe, #rso .s, #rso .st,
                                #rso [data-sncf="1"] {
                                  color: rgba(235,233,248,.58) !important;
                                }
                                #rso cite, #rso .qLRx3b { color: #8d91a8 !important; }
                                [data-attrid*="calculator"], .tyYmIf, .jlkklc, .lWzCpb {
                                  background: #080910 !important; color: #fff !important;
                                  border-color: #343449 !important;
                                }
                                [data-attrid*="calculator"] button, .tyYmIf button,
                                .jlkklc button, .lWzCpb button {
                                  background: #171824 !important; color: #fff !important;
                                  border: 1px solid #343449 !important; border-radius: 10px !important;
                                }
                                [data-attrid*="calculator"] input, .tyYmIf input,
                                .jlkklc input, .lWzCpb input {
                                  background: #080910 !important; color: #fff !important;
                                }
                                #logo, #hplogo, img[alt*="Google"], img[alt*="google"],
                                svg[aria-label*="Google"], [title="Google"] {
                                  visibility: hidden !important; width: 0 !important;
                                }
                                #novix-google-brand {
                                  display:flex; align-items:center; gap:10px;
                                  padding:12px 16px; margin:4px 0 10px;
                                  color:#fff; font:700 18px Arial,sans-serif; letter-spacing:3px;
                                  background:#080910; border-bottom:1px solid #242538;
                                }
                                #novix-google-brand svg { width:30px;height:30px;flex:none; }
                              `;
                              // Apply once per page load. Avoid observing our own style mutations:
                              // a MutationObserver here can repeatedly rewrite the style element
                              // and lock up Google results while the user is searching.
                              if (!document.getElementById('novix-nightskin')) {
                                const style = document.createElement('style');
                                style.id = 'novix-nightskin';
                                style.textContent = css;
                                (document.head || document.documentElement).appendChild(style);
                              }
                              if (!document.getElementById('novix-google-brand')) {
                                const brand = document.createElement('div');
                                brand.id = 'novix-google-brand';
                                brand.innerHTML = '<svg viewBox="0 0 100 100"><defs><linearGradient id="ng" x1="0" y1="1" x2="1" y2="0"><stop stop-color="#B36BFF"/><stop offset=".48" stop-color="#477BFF"/><stop offset="1" stop-color="#42D8E8"/></linearGradient></defs><path fill="url(#ng)" d="M16 82V22Q16 8 30 18L70 70V28Q70 10 84 18V80Q84 94 70 84L30 32V72Q30 91 16 82Z"/></svg><span>NOVIX SEARCH</span>';
                                const target = document.querySelector('#searchform') || document.querySelector('#main') || document.body;
                                if (target && target.parentNode) target.parentNode.insertBefore(brand, target);
                              }
                            })();
                        """.trimIndent()
                        view?.evaluateJavascript(rebrand, null)
                    }
                }
            }
            webChromeClient = WebChromeClient()
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Night, surface = Panel, primary = Accent,
                onBackground = Color.White, onSurface = Color.White
            )) {
                NovixBrowser(browser = browser, registerOAuthCallback = { callback ->
                    oauthCallback = callback
                    pendingOAuthResult?.let { callback(it); pendingOAuthResult = null }
                })
            }
        }
        window.decorView.post { handleOAuthIntent(intent) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NovixBrowser(browser: WebView, registerOAuthCallback: (((String) -> Unit) -> Unit)) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var pageAddress by remember { mutableStateOf("") }
    var isHome by remember { mutableStateOf(true) }
    var assistantOpen by remember { mutableStateOf(false) }
    var wevixOpen by remember { mutableStateOf(false) }
    var wevixPublishInfo by remember { mutableStateOf(false) }
    var websiteName by remember { mutableStateOf("") }
    var websiteDescription by remember { mutableStateOf("") }
    var websiteDomainType by remember { mutableStateOf(".wevix") }
    var customDomain by remember { mutableStateOf("") }
    var authEmail by remember { mutableStateOf("") }
    var authPassword by remember { mutableStateOf("") }
    var authStatus by remember { mutableStateOf("") }
    var authBusy by remember { mutableStateOf(false) }
    var signedInEmail by remember { mutableStateOf(SupabaseApi.email(context)) }
    val accessPrefs = remember { context.getSharedPreferences("novix_access", android.content.Context.MODE_PRIVATE) }
    var guestMode by remember { mutableStateOf(accessPrefs.getBoolean("guest_mode", false)) }
    var accessNotice by remember { mutableStateOf("") }
    SideEffect {
        registerOAuthCallback { result ->
            if (result.startsWith("ERROR: ")) authStatus = result.removePrefix("ERROR: ")
            else {
                signedInEmail = SupabaseApi.email(context)
                guestMode = false
                accessPrefs.edit().putBoolean("guest_mode", false).apply()
                authStatus = "Signed in as " + signedInEmail
            }
        }
    }
    val scope = rememberCoroutineScope()
    val launchOAuth: (String) -> Unit = { provider ->
        try {
            val oauthIntent = Intent(Intent.ACTION_VIEW, Uri.parse(SupabaseApi.oauthUrl(provider)))
            context.startActivity(oauthIntent)
            authStatus = "Opening ${if (provider == "google") "Google" else "Apple"} sign-in…"
        } catch (e: Exception) {
            authStatus = e.message ?: "Could not open sign-in. Please try again."
        }
    }
    var importStatus by remember { mutableStateOf("") }
    val websiteFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val importRoot = File(context.cacheDir, "wevix-import").apply {
                    deleteRecursively()
                    mkdirs()
                }
                val mime = context.contentResolver.getType(uri).orEmpty()
                val isZip = mime.contains("zip") || mime == "application/octet-stream"
                var importedHtml: File? = null
                if (isZip) {
                    var totalBytes = 0L
                    ZipInputStream(context.contentResolver.openInputStream(uri) ?: error("Cannot open ZIP")).use { zip ->
                        var entry = zip.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val out = File(importRoot, entry.name)
                                val base = importRoot.canonicalPath + File.separator
                                require(out.canonicalPath.startsWith(base)) { "Invalid ZIP path" }
                                out.parentFile?.mkdirs()
                                FileOutputStream(out).use { output ->
                                    val buffer = ByteArray(8192)
                                    while (true) {
                                        val count = zip.read(buffer)
                                        if (count <= 0) break
                                        totalBytes += count
                                        require(totalBytes <= 20L * 1024L * 1024L) { "ZIP is larger than 20 MB when extracted" }
                                        output.write(buffer, 0, count)
                                    }
                                }
                                if (out.extension.equals("html", true) &&
                                    (importedHtml == null || out.name.equals("index.html", true))) {
                                    importedHtml = out
                                }
                            }
                            zip.closeEntry()
                            entry = zip.nextEntry
                        }
                    }
                } else {
                    val out = File(importRoot, "index.html")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(out).use { output -> input.copyTo(output) }
                    } ?: error("Cannot read selected file")
                    require(out.length() <= 5L * 1024L * 1024L) { "HTML file is larger than 5 MB" }
                    importedHtml = out
                }
                val html = importedHtml ?: error("No HTML file found in the selected ZIP")
                browser.settings.allowFileAccess = true
                browser.loadUrl(android.net.Uri.fromFile(html).toString())
                pageAddress = "wevix://imported/${html.name}"
                query = html.name
                isHome = false
                importStatus = "Imported: ${html.name}"
                wevixOpen = false
            } catch (e: Exception) {
                importStatus = "Import failed: ${e.message ?: "Could not read file"}"
            }
        }
    }
    var tabCount by remember { mutableIntStateOf(1) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    if (signedInEmail.isBlank() && !guestMode) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    listOf(Color(0xFF090A13), Color(0xFF15102B), Color(0xFF090D19))
                )
            )
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Brush.radialGradient(listOf(Color(0x558A5CFF), Color.Transparent)), radius = size.width * .72f, center = Offset(size.width * .92f, size.height * .08f))
                drawCircle(Brush.radialGradient(listOf(Color(0x33477BFF), Color.Transparent)), radius = size.width * .65f, center = Offset(size.width * .02f, size.height * .82f))
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.size(94.dp).clip(RoundedCornerShape(29.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFB36BFF), Blue, Cyan)))
                        .border(1.dp, Color.White.copy(alpha = .24f), RoundedCornerShape(29.dp)),
                    contentAlignment = Alignment.Center
                ) { NovixMark(Modifier.size(58.dp)) }
                Spacer(Modifier.height(19.dp))
                Text("NOVIX", color = Color.White, fontSize = 31.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp)
                Spacer(Modifier.height(6.dp))
                Text("A better way to explore.", color = Color(0xFFB8B5C9), fontSize = 14.sp)
                Spacer(Modifier.height(28.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(Color(0xE8171826))
                        .border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(28.dp))
                        .padding(21.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    Text("YOUR WORLD, ONE TAP AWAY", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Text("Unlock the full NOVIX experience", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
                    Text("Sign in to sync your experience, use NOVIX Assistant and create with Wevix.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(2.dp))
                    Button(
                        enabled = !authBusy, onClick = { launchOAuth("google") },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF171722), disabledContainerColor = Color(0xFF292A36), disabledContentColor = Muted)
                    ) { Text("Continue with Google", fontWeight = FontWeight.SemiBold) }
                    OutlinedButton(
                        enabled = !authBusy, onClick = { launchOAuth("apple") },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .22f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White, disabledContentColor = Muted)
                    ) { Text("Continue with Apple", fontWeight = FontWeight.SemiBold) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Divider(Modifier.weight(1f), color = Color.White.copy(alpha = .10f))
                        Text("  OR EMAIL  ", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Divider(Modifier.weight(1f), color = Color.White.copy(alpha = .10f))
                    }
                    OutlinedTextField(
                        value = authEmail, onValueChange = { authEmail = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text("Email address") }, singleLine = true, shape = RoundedCornerShape(15.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent, unfocusedBorderColor = Color(0xFF39394B),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedLabelColor = Cyan, unfocusedLabelColor = Muted,
                            cursorColor = Cyan
                        )
                    )
                    OutlinedTextField(
                        value = authPassword, onValueChange = { authPassword = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password") }, singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        shape = RoundedCornerShape(15.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent, unfocusedBorderColor = Color(0xFF39394B),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedLabelColor = Cyan, unfocusedLabelColor = Muted,
                            cursorColor = Cyan
                        )
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            enabled = !authBusy && authEmail.contains("@") && authPassword.length >= 6,
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, disabledContainerColor = Color(0xFF39324E)),
                            onClick = {
                                authBusy = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { runCatching { SupabaseApi.authenticate(context, authEmail.trim(), authPassword, false) } }
                                    authBusy = false
                                    authStatus = result.getOrElse { it.message ?: "Sign in failed." }
                                    if (result.isSuccess && SupabaseApi.token(context) != null) {
                                        signedInEmail = SupabaseApi.email(context).ifBlank { authEmail.trim() }
                                        guestMode = false
                                        accessPrefs.edit().putBoolean("guest_mode", false).apply()
                                    }
                                }
                            }
                        ) { Text(if (authBusy) "Please wait…" else "Sign in", fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            enabled = !authBusy && authEmail.contains("@") && authPassword.length >= 6,
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = RoundedCornerShape(15.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Accent.copy(alpha = .65f)),
                            onClick = {
                                authBusy = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { runCatching { SupabaseApi.authenticate(context, authEmail.trim(), authPassword, true) } }
                                    authBusy = false
                                    authStatus = result.getOrElse { it.message ?: "Account creation failed." }
                                    if (result.isSuccess && SupabaseApi.token(context) != null) {
                                        signedInEmail = SupabaseApi.email(context).ifBlank { authEmail.trim() }
                                        guestMode = false
                                        accessPrefs.edit().putBoolean("guest_mode", false).apply()
                                    }
                                }
                            }
                        ) { Text("Create account", fontWeight = FontWeight.SemiBold) }
                    }
                    if (authStatus.isNotBlank()) {
                        Text(authStatus, color = if (authStatus.startsWith("Signed in")) Cyan else Color(0xFFFFC58A), fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    if (authStatus.startsWith("Account created.", ignoreCase = true) || authStatus.contains("not confirmed", ignoreCase = true)) {
                        TextButton(enabled = !authBusy, onClick = {
                            authBusy = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { runCatching { SupabaseApi.resendSignupConfirmation(authEmail.trim()) } }
                                authBusy = false
                                authStatus = result.getOrElse { it.message ?: "Could not resend confirmation email." }
                            }
                        }) { Text(if (authBusy) "Sending…" else "Resend confirmation email", color = Cyan) }
                    }
                    TextButton(
                        onClick = {
                            guestMode = true
                            accessPrefs.edit().putBoolean("guest_mode", true).apply()
                            authStatus = ""
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("Continue as Guest  →", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    Text("Guest mode has limited access. You can sign in later.", color = Muted, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(20.dp))
                Text("PRIVATE BY DESIGN  •  POWERED BY NOVIX", color = Color(0xFF686A80), fontSize = 9.sp, letterSpacing = 1.2.sp)
            }
        }
        return
    }

    fun search(rawInput: String) {
        val raw = rawInput.trim()
        if (raw.isBlank()) return
        val target = when {
            raw.startsWith("www://", ignoreCase = true) -> { val address = raw.substringAfter("://").trimEnd('/'); if (address.endsWith(".wevix", true)) SupabaseApi.BASE + "/functions/v1/wevix?action=site&slug=" + java.net.URLEncoder.encode(address.substringBeforeLast(".wevix"), "UTF-8") else "https://" + address }
            raw.startsWith("https://") || raw.startsWith("http://") -> raw
            raw.contains(".") && !raw.contains(" ") -> "https://$raw"
            else -> SupabaseApi.searchUrl(raw)
        }
        val restrictedHosts = listOf("youtube.com", "youtu.be", "netflix.com", "roblox.com", "wikipedia.org", "y8.com", "duckmath.org", "duckmath.com")
        val host = runCatching { Uri.parse(target).host.orEmpty().lowercase() }.getOrDefault("")
        if (guestMode && restrictedHosts.any { host == it || host.endsWith(".$it") }) {
            val blocked = "<html><body style='margin:0;background:#080910;color:white;font-family:Arial;display:grid;place-items:center;min-height:100vh;text-align:center'><main><h1 style='color:#a98aff'>Unavailable</h1><p>Log in to unlock this website.</p><p>Guest access is limited.</p></main></body></html>"
            browser.loadDataWithBaseURL("https://novix.local/unavailable", blocked, "text/html", "UTF-8", null)
            pageAddress = "NOVIX · Unavailable"
            query = pageAddress
            isHome = false
            keyboard?.hide()
            return
        }
        if (guestMode && raw.startsWith("www://", ignoreCase = true) && raw.endsWith(".wevix", true)) {
            accessNotice = "Wevix is unavailable in Guest mode. Sign in to unlock it."
            return
        }
        pageAddress = if (raw.startsWith("www://", ignoreCase = true)) raw else target
        query = pageAddress
        isHome = false
        browser.loadUrl(target)
        keyboard?.hide()
    }

    BackHandler(enabled = assistantOpen || wevixOpen || wevixPublishInfo || (!isHome && browser.canGoBack()) || !isHome) {
        when {
            wevixPublishInfo -> wevixPublishInfo = false
            wevixOpen -> wevixOpen = false
            assistantOpen -> assistantOpen = false
            browser.canGoBack() -> browser.goBack()
            else -> { isHome = true; query = "" }
        }
    }

    Column(Modifier.fillMaxSize().background(Night)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            IconButton(onClick = { isHome = true; query = ""; pageAddress = "" }, modifier = Modifier.size(42.dp)) {
                NovixMark(Modifier.size(31.dp))
            }
            Row(
                Modifier.weight(1f).height(43.dp).clip(RoundedCornerShape(15.dp))
                    .background(Panel).border(1.dp, Color(0xFF303044), RoundedCornerShape(15.dp))
                    .clickable { if (isHome) { /* focus handled by home field */ } }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = Muted)
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { search(query) }),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("Search with NOVIX", color = Muted, fontSize = 14.sp)
                        inner()
                    }
                )
            }
            IconButton(onClick = { if (guestMode) accessNotice = "NOVIX Assistant is unavailable in Guest mode. Log in to unlock AI." else assistantOpen = true }, modifier = Modifier.size(38.dp)) {
                Text("👾", fontSize = 22.sp)
            }
            TextButton(onClick = { if (guestMode) accessNotice = "Wevix is unavailable in Guest mode. Log in to unlock website creation and publishing." else wevixOpen = true }) {
                Text("Wevix", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            if (guestMode) {
                TextButton(onClick = {
                    guestMode = false
                    accessPrefs.edit().putBoolean("guest_mode", false).apply()
                    authStatus = ""
                }) { Text("Sign in", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
            IconButton(onClick = { tabCount++ }, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Add, contentDescription = "New tab", tint = Color.White)
            }
        }

        if (isHome) {
            Box(Modifier.weight(1f).fillMaxWidth().background(
                Brush.verticalGradient(listOf(Color(0xFF0B0C16), Night, Color(0xFF0A101C)))
            )) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Brush.radialGradient(listOf(Color(0x338A5CFF), Color.Transparent)), radius = size.width * .78f, center = Offset(size.width * .9f, size.height * .12f))
                    drawCircle(Brush.radialGradient(listOf(Color(0x22477BFF), Color.Transparent)), radius = size.width * .7f, center = Offset(size.width * .05f, size.height * .8f))
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (guestMode) "WELCOME, GUEST" else "WELCOME BACK", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                            Text("Explore without limits.", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Accent, Blue, Cyan)))
                                .border(1.dp, Color.White.copy(alpha = .25f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) { NovixMark(Modifier.size(26.dp)) }
                    }
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF282044), Color(0xFF171D36), Color(0xFF102536))))
                            .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(28.dp))
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(13.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("NOVIX", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.4.sp)
                            Spacer(Modifier.weight(1f))
                            Text("BROWSER", color = Color.White.copy(alpha = .6f), fontSize = 9.sp, letterSpacing = 1.5.sp)
                        }
                        Text("The web,\nreimagined.", color = Color.White, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Search, discover and build your own corner of the internet.", color = Color(0xFFC5C4D8), fontSize = 13.sp, lineHeight = 19.sp)
                        Row(
                            Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(17.dp))
                                .background(Color(0xFF0D0E19).copy(alpha = .92f))
                                .border(1.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(17.dp))
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = Cyan)
                            Spacer(Modifier.width(10.dp))
                            BasicTextField(
                                value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { search(query) }),
                                decorationBox = { inner ->
                                    if (query.isEmpty()) Text("Search or enter a website", color = Color(0xFF85879C), fontSize = 14.sp)
                                    inner()
                                }
                            )
                            IconButton(onClick = { search(query) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.ArrowForward, contentDescription = "Go", tint = Color.White)
                            }
                        }
                        Text("POWERED BY NOVIX SEARCH", color = Color.White.copy(alpha = .48f), fontSize = 9.sp, letterSpacing = 1.2.sp)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Your shortcuts", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("QUICK ACCESS", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("YouTube" to "▶", "Wikipedia" to "W", "Roblox" to "R").forEach { item ->
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF171824))
                                    .border(1.dp, Color.White.copy(alpha = .08f), RoundedCornerShape(18.dp))
                                    .clickable { search(item.first) }.padding(vertical = 17.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(item.second, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text(item.first, color = Color(0xFFD8D7E5), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF151622)).border(1.dp, Color.White.copy(alpha = .08f), RoundedCornerShape(20.dp))
                                .clickable { if (guestMode) accessNotice = "NOVIX Assistant is unavailable in Guest mode. Sign in to unlock AI." else assistantOpen = true }
                                .padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("👾", fontSize = 22.sp)
                            Text("NOVIX Assistant", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Your AI companion", color = Muted, fontSize = 10.sp)
                        }
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF151622)).border(1.dp, Color.White.copy(alpha = .08f), RoundedCornerShape(20.dp))
                                .clickable { if (guestMode) accessNotice = "Wevix is unavailable in Guest mode. Sign in to unlock website creation." else wevixOpen = true }
                                .padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("✦", color = Cyan, fontSize = 23.sp)
                            Text("Wevix Studio", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Create a website", color = Muted, fontSize = 10.sp)
                        }
                    }
                    if (guestMode) {
                        Text("GUEST MODE  ·  Some websites and features are locked", color = Color(0xFFFFD18A), fontSize = 10.sp, letterSpacing = .5.sp)
                    } else {
                        Text("SIGNED IN  ·  ${signedInEmail}", color = Color(0xFF7F8197), fontSize = 10.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (browser.canGoBack()) browser.goBack() else { isHome = true; query = "" } }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                IconButton(onClick = { if (browser.canGoForward()) browser.goForward() }) {
                    Icon(Icons.Default.ArrowForward, contentDescription = "Forward", tint = Muted)
                }
                IconButton(onClick = { browser.reload() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = Color.White)
                }
                if (pageAddress.startsWith("www://", ignoreCase = true)) {
                    IconButton(onClick = {
                        val externalAddress = pageAddress.substringAfter("://").trimStart('/')
                        val externalSlug = externalAddress.substringBeforeLast(".wevix", "")
                        val externalUrl = if (externalAddress.endsWith(".wevix", true) && externalSlug.isNotBlank()) {
                            SupabaseApi.BASE + "/functions/v1/wevix?action=site&slug=" + java.net.URLEncoder.encode(externalSlug, "UTF-8")
                        } else {
                            "https://" + externalAddress
                        }
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)))
                        }
                    }) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = "Open Wevix site in another browser", tint = Cyan)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("$tabCount tab" + if (tabCount == 1) "" else "s", color = Muted, fontSize = 12.sp)
            }
            AndroidView(factory = { browser }, modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }

    if (wevixOpen) {
        ModalBottomSheet(
            onDismissRequest = { wevixOpen = false },
            containerColor = Panel,
            contentColor = Color.White
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(listOf(Accent, Blue, Cyan))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("W", color = Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp)
                    }
                    Spacer(Modifier.width(11.dp))
                    Column {
                        Text("Wevix Website Maker", style = MaterialTheme.typography.titleLarge)
                        Text("Build with AI or import your own site", color = Muted, fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = websiteName,
                    onValueChange = { websiteName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Website name") },
                    placeholder = { Text("My awesome website") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent, unfocusedBorderColor = Color(0xFF414052),
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White
                    )
                )
                OutlinedTextField(
                    value = websiteDescription,
                    onValueChange = { websiteDescription = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("What is your website about?") },
                    placeholder = { Text("Describe what visitors will see…") },
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent, unfocusedBorderColor = Color(0xFF414052),
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White
                    )
                )
                OutlinedButton(
                    onClick = {
                        if (signedInEmail.isBlank()) {
                            authStatus = "Sign in or create a NOVIX account before using Wevix."
                        } else {
                            websiteFilePicker.launch(arrayOf("text/html", "application/zip", "application/x-zip-compressed", "application/octet-stream"))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)
                ) {
                    Text("Upload HTML or ZIP")
                }
                Text("Import an .html file or a .zip containing your website. ZIP imports look for index.html and keep included assets.", color = Muted, fontSize = 11.sp)
                Text("GLM website generation is not live yet: it needs a secure server connection and an API key. The key must not be stored in the app.", color = Color(0xFFFFD18A), fontSize = 11.sp)
                if (importStatus.isNotBlank()) Text(importStatus, color = if (importStatus.startsWith("Import failed")) Color(0xFFFF9A9A) else Cyan, fontSize = 12.sp)
                Text("Choose your address", color = Muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(".com", ".org", ".wevix", "Custom").forEach { suffix ->
                        FilterChip(
                            selected = websiteDomainType == suffix,
                            onClick = { websiteDomainType = suffix },
                            label = { Text(suffix) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF34265A),
                                selectedLabelColor = Color.White,
                                labelColor = Muted
                            )
                        )
                    }
                }
                if (websiteDomainType == "Custom") {
                    OutlinedTextField(
                        value = customDomain,
                        onValueChange = { customDomain = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Your own domain") },
                        placeholder = { Text("example.com") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent, unfocusedBorderColor = Color(0xFF414052),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White
                        )
                    )
                }
                Text(
                    "Only websites created with Wevix use the www:// address style inside NOVIX. Other websites keep their normal addresses. Published Wevix sites open on the public Wevix hosting address in NOVIX and in other browsers.",
                    color = Muted, fontSize = 12.sp
                )
                Button(
                    onClick = {
                        if (signedInEmail.isBlank()) {
                            authStatus = "Sign in or create a NOVIX account before using Wevix."
                            return@Button
                        }
                        val title = websiteName.trim().ifBlank { "My Wevix Website" }
                        val description = websiteDescription.trim().ifBlank { "Welcome to my website." }
                        val slug = title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "my-site" }
                        val domain = if (websiteDomainType == "Custom") customDomain.trim().ifBlank { "your-domain.com" }
                                     else "$slug$websiteDomainType"
                        fun esc(value: String) = value.replace("&", "&amp;").replace("<", "&lt;")
                            .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
                        val html = """
                            <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
                            <title>${esc(title)}</title><style>
                            *{box-sizing:border-box}body{margin:0;min-height:100vh;background:#080910;color:#f7f5ff;font-family:Arial,sans-serif;display:grid;place-items:center;padding:24px}
                            main{max-width:760px;text-align:center;padding:48px 28px;border:1px solid #393052;border-radius:26px;background:linear-gradient(145deg,#171426,#101321);box-shadow:0 20px 80px #0008}
                            h1{font-size:clamp(34px,8vw,64px);margin:0 0 18px;background:linear-gradient(90deg,#b36bff,#477bff,#42d8e8);color:transparent;background-clip:text}
                            p{font-size:18px;line-height:1.7;color:#c5c2d6}.domain{margin-top:32px;color:#8f82b9;font-size:12px;letter-spacing:2px}
                            </style></head><body><main><h1>${esc(title)}</h1><p>${esc(description)}</p><div class="domain">${esc(domain)} · BUILT WITH WEVIX</div></main></body></html>
                        """.trimIndent()
                        browser.loadDataWithBaseURL("https://wevix.local/", html, "text/html", "UTF-8", null)
                        pageAddress = "www://$domain"
                        query = pageAddress
                        isHome = false
                        wevixOpen = false
                        keyboard?.hide()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) {
                    Text("Create website preview")
                }

                if (signedInEmail.isNotBlank()) {
                    Text("Signed in as " + signedInEmail, color = Cyan, fontSize = 12.sp)
                    TextButton(onClick = {
                        scope.launch { withContext(Dispatchers.IO) { SupabaseApi.signOut(context) } }
                        signedInEmail = ""
                        guestMode = false
                        accessPrefs.edit().putBoolean("guest_mode", false).apply()
                        wevixOpen = false
                    }) { Text("Sign out", color = Muted) }
                } else {
                    Text("Sign in to publish websites. Guest mode cannot use Wevix.", color = Muted, fontSize = 12.sp)
                }
                Button(enabled = !authBusy && signedInEmail.isNotBlank() && websiteName.isNotBlank(), onClick = {
                    val title = websiteName.trim()
                    val description = websiteDescription.trim().ifBlank { "Welcome to my website." }
                    val slugRaw = title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "my-site" }
                    val slug = if (slugRaw.length < 3) "my-" + slugRaw + "-site" else slugRaw.take(50).trim('-')
                    fun esc(v: String) = v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
                    val html = "<!doctype html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>" + esc(title) + "</title><style>body{margin:0;min-height:100vh;background:#080910;color:#f7f5ff;font-family:Arial;display:grid;place-items:center;padding:24px}main{max-width:760px;text-align:center;padding:48px 28px;border:1px solid #393052;border-radius:26px;background:#171426}h1{font-size:clamp(34px,8vw,64px);background:linear-gradient(90deg,#b36bff,#477bff,#42d8e8);color:transparent;background-clip:text}p{font-size:18px;line-height:1.7;color:#c5c2d6}</style></head><body><main><h1>" + esc(title) + "</h1><p>" + esc(description) + "</p></main></body></html>"
                    authBusy = true
                    authStatus = "Publishing..."
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching { SupabaseApi.publish(context, title, description, slug, html) } }
                        authBusy = false
                        result.onSuccess { url ->
                            pageAddress = "www://" + slug + ".wevix"
                            query = pageAddress
                            isHome = false
                            browser.loadUrl(url)
                            wevixOpen = false
                        }.onFailure { authStatus = it.message ?: "Publishing failed." }
                    }
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                    Text(if (authBusy) "Please wait..." else "Publish website")
                }
            }
        }
    }

    if (accessNotice.isNotBlank()) {
        AlertDialog(onDismissRequest = { accessNotice = "" }, containerColor = Panel,
            title = { Text("Unavailable in Guest mode") },
            text = { Text(accessNotice) },
            confirmButton = { TextButton(onClick = { accessNotice = "" }) { Text("OK", color = Cyan) } }
        )
    }

    if (wevixPublishInfo) {
        AlertDialog(
            onDismissRequest = { wevixPublishInfo = false },
            containerColor = Panel,
            title = { Text("Public publishing needs hosting") },
            text = { Text("Wevix can preview imported or generated HTML inside NOVIX, but it cannot publish a public website yet. To make a site reachable from other apps and browsers, NOVIX needs a hosting service, a secure publishing connection, and a real registered domain. Search engines and other apps may discover it later; publishing does not automatically add it to every app.") },
            confirmButton = {
                TextButton(onClick = { wevixPublishInfo = false }) { Text("Got it", color = Cyan) }
            }
        )
    }

    if (assistantOpen) {
        ModalBottomSheet(onDismissRequest = { assistantOpen = false }, containerColor = Panel, contentColor = Color.White) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("👾", fontSize = 26.sp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("NOVIX Assistant", style = MaterialTheme.typography.titleLarge)
                        Text("Powered by GLM-5.4", color = Muted, fontSize = 12.sp)
                    }
                }
                Text("Your browser assistant is ready to be connected. Add a secure API service to enable live AI replies.", color = Muted)
                Text("API keys should be kept on a secure server, not inside the APK.", color = Color(0xFFFFD18A), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun NovixMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val gradient = Brush.linearGradient(
            colors = listOf(Color(0xFFB36BFF), Accent, Blue, Cyan),
            start = Offset(0f, h),
            end = Offset(w, 0f)
        )
        val path = Path().apply {
            moveTo(w * .16f, h * .82f)
            lineTo(w * .16f, h * .22f)
            quadraticTo(w * .16f, h * .08f, w * .30f, h * .18f)
            lineTo(w * .70f, h * .70f)
            lineTo(w * .70f, h * .28f)
            quadraticTo(w * .70f, h * .10f, w * .84f, h * .18f)
            lineTo(w * .84f, h * .80f)
            quadraticTo(w * .84f, h * .94f, w * .70f, h * .84f)
            lineTo(w * .30f, h * .32f)
            lineTo(w * .30f, h * .72f)
            quadraticTo(w * .30f, h * .91f, w * .16f, h * .82f)
            close()
        }
        drawPath(path, brush = gradient)
    }
}
