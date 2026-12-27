package com.novix.browser

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private val Night = Color(0xFF090A10)
private val Panel = Color(0xFF141622)
private val Accent = Color(0xFF8A5CFF)
private val Muted = Color(0xFF9A9CAD)

class MainActivity : ComponentActivity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            loadUrl("https://www.google.com")
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Night,
                    surface = Panel,
                    primary = Accent,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                NovixBrowser(
                    browser = browser,
                    onExit = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NovixBrowser(browser: WebView, onExit: () -> Unit) {
    var address by remember { mutableStateOf("https://www.google.com") }
    var pageTitle by remember { mutableStateOf("NOVIX") }
    var assistantOpen by remember { mutableStateOf(false) }
    var tabCount by remember { mutableIntStateOf(1) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    fun navigate() {
        val raw = address.trim()
        if (raw.isBlank()) return
        val target = when {
            raw.startsWith("https://") || raw.startsWith("http://") -> raw
            raw.contains(".") && !raw.contains(" ") -> "https://$raw"
            else -> "https://www.google.com/search?q=" + java.net.URLEncoder.encode(raw, "UTF-8")
        }
        address = target
        browser.loadUrl(target)
        keyboard?.hide()
    }

    BackHandler(enabled = assistantOpen || browser.canGoBack()) {
        if (assistantOpen) assistantOpen = false else browser.goBack()
    }

    Column(
        Modifier.fillMaxSize().background(Night)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // NOVIX brand mark is the Home control.
            IconButton(
                onClick = {
                    address = "https://www.google.com"
                    browser.loadUrl(address)
                },
                modifier = Modifier.size(42.dp)
            ) {
                NovixMark(Modifier.size(30.dp))
            }

            Row(
                Modifier.weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Panel)
                    .border(1.dp, Color(0xFF292B3B), RoundedCornerShape(15.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = Muted)
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { navigate() }),
                    decorationBox = { inner ->
                        if (address.isEmpty()) {
                            Text("Search or enter address", color = Muted, fontSize = 14.sp)
                        }
                        inner()
                    }
                )
            }

            // The Assistant stays directly beside the + button.
            IconButton(
                onClick = { assistantOpen = true },
                modifier = Modifier.size(38.dp)
            ) {
                Text("👾", fontSize = 22.sp)
            }
            IconButton(
                onClick = { tabCount += 1 },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "New tab", tint = Color.White)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (browser.canGoBack()) browser.goBack() }, enabled = browser.canGoBack()) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = if (browser.canGoBack()) Color.White else Muted)
            }
            IconButton(onClick = { if (browser.canGoForward()) browser.goForward() }, enabled = browser.canGoForward()) {
                Icon(Icons.Default.ArrowForward, contentDescription = "Forward", tint = if (browser.canGoForward()) Color.White else Muted)
            }
            IconButton(onClick = { browser.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            Text("$tabCount tab" + if (tabCount == 1) "" else "s", color = Muted, fontSize = 12.sp)
        }

        AndroidView(
            factory = { browser },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }

    if (assistantOpen) {
        ModalBottomSheet(
            onDismissRequest = { assistantOpen = false },
            containerColor = Panel,
            contentColor = Color.White
        ) {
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
                Text(
                    "Your browser assistant is ready to be connected. Add a secure API service to enable live AI replies.",
                    color = Muted,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "API keys should be kept on a secure server, not inside the APK.",
                    color = Color(0xFFFFD18A),
                    style = MaterialTheme.typography.bodySmall
                )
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
            colors = listOf(Color(0xFF9B63FF), Color(0xFF477BFF), Color(0xFF42D8E8)),
            start = Offset(0f, h),
            end = Offset(w, 0f)
        )
        // Ribbon-like N mark, matching the NOVIX purple-to-cyan identity.
        val path = Path().apply {
            moveTo(w * .18f, h * .82f)
            lineTo(w * .18f, h * .20f)
            quadraticTo(w * .18f, h * .10f, w * .29f, h * .18f)
            lineTo(w * .72f, h * .70f)
            lineTo(w * .72f, h * .28f)
            quadraticTo(w * .72f, h * .13f, w * .84f, h * .18f)
            lineTo(w * .84f, h * .82f)
            quadraticTo(w * .84f, h * .94f, w * .72f, h * .84f)
            lineTo(w * .29f, h * .32f)
            lineTo(w * .29f, h * .72f)
            quadraticTo(w * .29f, h * .91f, w * .18f, h * .82f)
            close()
        }
        drawPath(path, brush = gradient)
    }
}
