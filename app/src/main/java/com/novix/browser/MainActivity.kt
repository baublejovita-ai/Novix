package com.novix.browser

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Background = Color(0xFF080910)
private val Surface = Color(0xFF141522)
private val Purple = Color(0xFF9B72FF)
private val Blue = Color(0xFF477BFF)
private val Cyan = Color(0xFF42D8E8)
private val Muted = Color(0xFF9A9CAD)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 9, 16)
        window.navigationBarColor = android.graphics.Color.rgb(8, 9, 16)
        setContent { WevixApp() }
    }
}

@Composable
private fun WevixApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(SupabaseApi.email(context)) }
    var emailInput by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signUp by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var slug by remember { mutableStateOf("") }
    var html by remember { mutableStateOf(defaultSiteHtml("My first Wevix website", "A website made with Wevix.")) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var publishedUrl by remember { mutableStateOf("") }
    var showCode by remember { mutableStateOf(false) }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Background, surface = Surface, primary = Purple,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(Background, Color(0xFF15102B), Color(0xFF090D19)))
            )
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(15.dp))
                            .background(Brush.linearGradient(listOf(Purple, Blue, Cyan))),
                        contentAlignment = Alignment.Center
                    ) { Text("W", fontSize = 29.sp, fontWeight = FontWeight.Black, color = Color.White) }
                    Spacer(Modifier.width(13.dp))
                    Column {
                        Text("WEVIX", fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                        Text("Your ideas. Your website.", color = Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    if (email.isNotBlank()) {
                        TextButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { SupabaseApi.signOut(context) }
                                email = ""
                                status = "Signed out."
                            }
                        }) { Text("Sign out", color = Muted) }
                    }
                }

                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF21183A), Color(0xFF121A31))))
                        .border(1.dp, Color(0xFF4A3A70), RoundedCornerShape(25.dp)).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("MAKE SOMETHING", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("A website that feels like yours.", fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                    Text("Create a site, customize its content, and publish it online. No coding required to start.", color = Muted, fontSize = 14.sp, lineHeight = 21.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FeaturePill("Free builder")
                        FeaturePill("No-code start")
                        FeaturePill("Publish online")
                    }
                }

                if (email.isBlank()) {
                    SectionCard("YOUR WEVIX ACCOUNT", "Sign in to save and publish your websites.") {
                        Field("Email", emailInput, { emailInput = it }, "you@example.com")
                        Field("Password", password, { password = it }, "At least 6 characters", true)
                        Button(
                            enabled = !busy && emailInput.contains("@") && password.length >= 6,
                            onClick = {
                                busy = true
                                status = if (signUp) "Creating your account…" else "Signing in…"
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching { SupabaseApi.authenticate(context, emailInput.trim(), password, signUp) }
                                    }
                                    busy = false
                                    result.onSuccess {
                                        email = SupabaseApi.email(context)
                                        status = it
                                    }.onFailure { status = it.message ?: "Account request failed." }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Purple)
                        ) { Text(if (busy) "Please wait…" else if (signUp) "Create account" else "Sign in") }
                        TextButton(onClick = { signUp = !signUp; status = "" }) {
                            Text(if (signUp) "Already have an account? Sign in" else "New to Wevix? Create a free account", color = Cyan)
                        }
                    }
                } else {
                    Text("SIGNED IN · $email", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                SectionCard("WEBSITE DETAILS", "Choose the name and address for your new site.") {
                    Field("Website name", title, {
                        title = it
                        if (slug.isBlank() || slug == slugify(title.dropLast(1))) slug = slugify(it)
                    }, "My awesome website")
                    Field("Short description", description, { description = it }, "What is your website about?")
                    Field("Your free Wevix address", slug, { slug = slugify(it) }, "your-site")
                    Text("Address preview: www://${slug.ifBlank { "your-site" }}.wevix", color = Cyan, fontSize = 12.sp)
                }

                SectionCard("STARTER DESIGN", "Wevix creates a clean starting page. You can edit the HTML too.") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            html = defaultSiteHtml(title.ifBlank { "My first website" }, description.ifBlank { "Welcome to my website." })
                            status = "Starter design applied."
                        }) { Text("Refresh starter") }
                        OutlinedButton(onClick = { showCode = !showCode }) {
                            Text(if (showCode) "Hide HTML editor" else "Edit HTML")
                        }
                    }
                    if (showCode) {
                        Text("HTML source", color = Muted, fontSize = 12.sp)
                        BasicTextField(
                            value = html,
                            onValueChange = { html = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 190.dp, max = 420.dp)
                                .clip(RoundedCornerShape(14.dp)).background(Color(0xFF090A12))
                                .border(1.dp, Color(0xFF343449), RoundedCornerShape(14.dp)).padding(12.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color(0xFFE7E2FF), fontSize = 12.sp, lineHeight = 17.sp)
                        )
                    }
                    Text("Your website is stored as a real HTML page when you publish.", color = Muted, fontSize = 12.sp)
                }

                Button(
                    enabled = !busy && email.isNotBlank() && title.isNotBlank() && slug.length >= 3 && html.isNotBlank(),
                    onClick = {
                        busy = true
                        status = "Publishing your website…"
                        publishedUrl = ""
                        val safeTitle = title.trim()
                        val safeDescription = description.trim()
                        val safeSlug = slugify(slug)
                        val page = if (showCode) html else defaultSiteHtml(safeTitle, safeDescription.ifBlank { "Welcome to my website." })
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { SupabaseApi.publish(context, safeTitle, safeDescription, safeSlug, page) }
                            }
                            busy = false
                            result.onSuccess {
                                publishedUrl = it
                                status = "Your website has been published!"
                            }.onFailure { status = it.message ?: "Publishing failed." }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Purple)
                ) { Text(if (busy) "Publishing…" else "Publish my website", fontWeight = FontWeight.Bold, fontSize = 16.sp) }

                if (status.isNotBlank()) {
                    Text(status, color = if (publishedUrl.isNotBlank()) Cyan else Muted, fontSize = 13.sp)
                }
                if (publishedUrl.isNotBlank()) {
                    SectionCard("YOUR WEBSITE IS LIVE", "Share this link with anyone.") {
                        Text(publishedUrl, color = Cyan, fontSize = 13.sp)
                        Button(onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(publishedUrl)))
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                            Text("Open published website")
                        }
                    }
                }

                SectionCard("CUSTOM DOMAINS", "Make your site easier to find.") {
                    Text("Wevix is being built around free website creation and publishing. A free Wevix address is the starting point; connecting a custom domain such as .com requires domain ownership and DNS setup. We won't pretend a paid domain is free.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Text("WEVIX · BUILD YOUR OWN CORNER OF THE INTERNET", color = Color(0xFF6F7087), fontSize = 10.sp, letterSpacing = 1.4.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun FeaturePill(label: String) {
    Text(label, color = Color(0xFFD8CEFF), fontSize = 10.sp,
        modifier = Modifier.clip(RoundedCornerShape(30.dp)).background(Color(0xFF30244E)).padding(horizontal = 10.dp, vertical = 7.dp))
}

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp)).background(Surface)
            .border(1.dp, Color(0xFF292A3D), RoundedCornerShape(21.dp)).padding(17.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp)
        Text(subtitle, color = Muted, fontSize = 12.sp)
        content()
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, placeholder: String, secret: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Color(0xFFC9C6D9), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        if (secret) {
            OutlinedTextField(value, onChange, modifier = Modifier.fillMaxWidth(), placeholder = { Text(placeholder) },
                singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF343449)))
        } else {
            OutlinedTextField(value, onChange, modifier = Modifier.fillMaxWidth(), placeholder = { Text(placeholder) },
                singleLine = label != "Short description", minLines = if (label == "Short description") 2 else 1,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF343449)))
        }
    }
}

private fun slugify(value: String): String = value.lowercase()
    .replace(Regex("[^a-z0-9]+"), "-").trim('-').take(50)

private fun defaultSiteHtml(title: String, description: String): String {
    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&#39;")
    return """<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(title)}</title><style>
*{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;padding:24px;background:radial-gradient(circle at 20% 10%,#302050,transparent 45%),#090a13;color:#f7f5ff;font-family:Inter,Arial,sans-serif}
main{width:min(760px,100%);padding:clamp(28px,7vw,64px);border:1px solid #494064;border-radius:28px;background:#151426eF;box-shadow:0 24px 90px #0008}
small{color:#55d5e5;letter-spacing:3px;font-weight:700}h1{font-size:clamp(38px,8vw,72px);line-height:1.04;margin:22px 0;background:linear-gradient(90deg,#c18bff,#6f9aff,#55dce7);color:transparent;background-clip:text}
p{font-size:18px;line-height:1.7;color:#c7c4d7}footer{margin-top:42px;color:#77758d;font-size:12px;letter-spacing:2px}
</style></head><body><main><small>MADE WITH WEVIX</small><h1>${esc(title)}</h1><p>${esc(description)}</p><footer>YOUR IDEA. YOUR WEBSITE.</footer></main></body></html>"""
}
