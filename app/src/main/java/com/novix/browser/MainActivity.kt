package com.novix.browser

import android.annotation.SuppressLint
import android.os.Bundle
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            setBackgroundColor(android.graphics.Color.rgb(8, 9, 16))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                settings.forceDark = WebSettings.FORCE_DARK_ON
            }
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url?.contains("google.") == true) {
                        val rebrand = """
                            (function() {
                              const id = 'novix-rebrand-style';
                              let style = document.getElementById(id);
                              if (!style) {
                                style = document.createElement('style');
                                style.id = id;
                                document.head.appendChild(style);
                              }
                              style.textContent = `
                                html, body, #main, #cnt, #rcnt, #search, #center_col, #rhs,
                                #appbar, #top_nav, #hdtb, #islmp, .sfbg, .sfbgg {
                                  background: #080910 !important; color: #f5f4ff !important;
                                  border-color: #29283d !important;
                                }
                                body, #main { color-scheme: dark !important; }
                                a, a:visited, h3 { color: #9c83ff !important; }
                                input, textarea, [role="combobox"], [role="search"] input {
                                  background: #171625 !important; color: #fff !important;
                                  border: 1px solid #55418b !important; border-radius: 14px !important;
                                }
                                button, [role="button"] {
                                  background: #211b38 !important; color: #eeeaff !important;
                                  border-color: #5945a0 !important; border-radius: 12px !important;
                                }
                                #logo, #hplogo, img[alt*="Google"], img[alt*="google"],
                                svg[aria-label*="Google"], [title="Google"] {
                                  visibility: hidden !important; opacity: 0 !important;
                                }
                                #novix-google-brand {
                                  display:flex; align-items:center; gap:12px;
                                  padding:14px 18px; margin:8px 0 12px;
                                  color:#fff; font:700 21px Arial,sans-serif; letter-spacing:4px;
                                  background:#080910; border-bottom:1px solid #29283d;
                                }
                                #novix-google-brand svg { width:34px;height:34px;flex:none; }
                                `;
                              if (!document.getElementById('novix-google-brand')) {
                                const brand = document.createElement('div');
                                brand.id = 'novix-google-brand';
                                brand.innerHTML = '<svg viewBox="0 0 100 100" aria-label="NOVIX"><defs><linearGradient id="ng" x1="0" y1="1" x2="1" y2="0"><stop stop-color="#B36BFF"/><stop offset=".48" stop-color="#477BFF"/><stop offset="1" stop-color="#42D8E8"/></linearGradient></defs><path fill="url(#ng)" d="M16 82V22Q16 8 30 18L70 70V28Q70 10 84 18V80Q84 94 70 84L30 32V72Q30 91 16 82Z"/></svg><span>NOVIX</span>';
                                const target = document.querySelector('#searchform') || document.querySelector('#main') || document.body;
                                target.parentNode.insertBefore(brand, target);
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
                NovixBrowser(browser = browser)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NovixBrowser(browser: WebView) {
    var query by remember { mutableStateOf("") }
    var pageAddress by remember { mutableStateOf("") }
    var isHome by remember { mutableStateOf(true) }
    var assistantOpen by remember { mutableStateOf(false) }
    var tabCount by remember { mutableIntStateOf(1) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    fun search(rawInput: String) {
        val raw = rawInput.trim()
        if (raw.isBlank()) return
        val target = when {
            raw.startsWith("https://") || raw.startsWith("http://") -> raw
            raw.contains(".") && !raw.contains(" ") -> "https://$raw"
            else -> "https://www.google.com/search?q=" + java.net.URLEncoder.encode(raw, "UTF-8")
        }
        pageAddress = target
        query = target
        isHome = false
        browser.loadUrl(target)
        keyboard?.hide()
    }

    BackHandler(enabled = assistantOpen || (!isHome && browser.canGoBack()) || !isHome) {
        when {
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
            IconButton(onClick = { assistantOpen = true }, modifier = Modifier.size(38.dp)) {
                Text("👾", fontSize = 22.sp)
            }
            IconButton(onClick = { tabCount++ }, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Add, contentDescription = "New tab", tint = Color.White)
            }
        }

        if (isHome) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    NovixMark(Modifier.size(100.dp))
                    Text(
                        "NOVIX",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 5.sp,
                        color = Color.White
                    )
                    Text("Explore the web your way.", color = Muted, fontSize = 14.sp)
                    Row(
                        Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp))
                            .background(Panel).border(
                                1.dp,
                                Brush.horizontalGradient(listOf(Accent, Blue, Cyan)),
                                RoundedCornerShape(18.dp)
                            ).padding(horizontal = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search", tint = Accent)
                        Spacer(Modifier.width(10.dp))
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { search(query) }),
                            decorationBox = { inner ->
                                if (query.isEmpty()) Text("Search the web", color = Muted, fontSize = 15.sp)
                                inner()
                            }
                        )
                        IconButton(onClick = { search(query) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Search, contentDescription = "Go", tint = Cyan)
                        }
                    }
                    Text("Powered by Google Search", color = Muted.copy(alpha = .7f), fontSize = 11.sp)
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
                Spacer(Modifier.weight(1f))
                Text("$tabCount tab" + if (tabCount == 1) "" else "s", color = Muted, fontSize = 12.sp)
            }
            AndroidView(factory = { browser }, modifier = Modifier.weight(1f).fillMaxWidth())
        }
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
