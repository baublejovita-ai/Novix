package com.novix.browser

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.zip.ZipInputStream

private val Bg = Color(0xFF090A12)
private val CardBg = Color(0xFF151624)
private val Violet = Color(0xFF9874FF)
private val Aqua = Color(0xFF52D5DF)
private val Muted = Color(0xFFA6A5B9)
private val Stroke = Color(0xFF2C2D42)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(9, 10, 18)
        window.navigationBarColor = android.graphics.Color.rgb(9, 10, 18)
        setContent { WevixApp() }
    }
}

private enum class Tab { HOME, CREATE, SITES, ACCOUNT }

@Composable
private fun WevixApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(SupabaseApi.email(context)) }
    var emailInput by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signUp by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(Tab.HOME) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var slug by remember { mutableStateOf("") }
    var html by remember { mutableStateOf(defaultSiteHtml("Your next big idea", "A beautiful website, made with Wevix.")) }
    var editHtml by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var liveUrl by remember { mutableStateOf("") }
    var sites by remember { mutableStateOf(emptyList<SupabaseApi.PublishedSite>()) }
    var loaded by remember { mutableStateOf(false) }
    var awaitingConfirmation by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var helpMode by remember { mutableStateOf(false) }
    var recoveryCodeSent by remember { mutableStateOf(false) }
    var recoveryVerified by remember { mutableStateOf(false) }
    var recoveryCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            status = "Importing your website file…"
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { readWebsiteDocument(context, uri) } }
                busy = false
                result.onSuccess { imported -> html = imported; editHtml = true; status = "Website imported. Preview it, then publish." }
                    .onFailure { status = it.message ?: "Could not import that file." }
            }
        }
    }

    fun refreshSites() {
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { SupabaseApi.mySites(context) } }
            result.onSuccess { sites = it; loaded = true }
                .onFailure { status = it.message ?: "Could not load websites."; loaded = true }
        }
    }

    LaunchedEffect(email) { if (email.isNotBlank() && !loaded) refreshSites() }

    MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = CardBg, primary = Violet)) {
        if (email.isBlank()) {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF21183B), Bg, Color(0xFF122334)))).padding(22.dp), contentAlignment = Alignment.Center) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(CardBg).border(1.dp, Stroke, RoundedCornerShape(28.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Brand()
                    if (helpMode) {
                        Text("Need help logging in?", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (recoveryVerified) "Your email is verified. Choose a new password for your Wevix account."
                            else if (recoveryCodeSent) "Enter the 6-digit recovery code sent to $emailInput."
                            else "Enter your account email and we'll send a password-reset code if an account matches.",
                            color = Muted, fontSize = 14.sp, lineHeight = 21.sp
                        )
                        if (!recoveryCodeSent) {
                            Input("Email address", emailInput, { emailInput = it }, "you@example.com")
                            Button(onClick = {
                                busy = true
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) { runCatching { SupabaseApi.sendPasswordRecoveryCode(emailInput.trim()) } }
                                    busy = false
                                    r.onSuccess { status = it; recoveryCodeSent = true }
                                        .onFailure { status = it.message ?: "Could not request a reset code." }
                                }
                            }, enabled = !busy && emailInput.contains("@"), modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                                Text(if (busy) "Sending…" else "Send recovery code")
                            }
                        } else if (!recoveryVerified) {
                            Input("6-digit recovery code", recoveryCode, { recoveryCode = it.filter(Char::isDigit).take(6) }, "123456")
                            Button(onClick = {
                                busy = true
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) { runCatching { SupabaseApi.verifyPasswordRecoveryCode(context, emailInput.trim(), recoveryCode) } }
                                    busy = false
                                    r.onSuccess { status = it; recoveryVerified = true }
                                        .onFailure { status = it.message ?: "That recovery code could not be verified." }
                                }
                            }, enabled = !busy && recoveryCode.length == 6, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                                Text(if (busy) "Checking code…" else "Verify recovery code")
                            }
                            OutlinedButton(onClick = {
                                busy = true
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) { runCatching { SupabaseApi.sendPasswordRecoveryCode(emailInput.trim()) } }
                                    busy = false
                                    r.onSuccess { status = it }.onFailure { status = it.message ?: "Could not resend recovery code." }
                                }
                            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Resend code") }
                        } else {
                            Input("New password", newPassword, { newPassword = it }, "At least 8 characters", true)
                            Button(onClick = {
                                busy = true
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val message = SupabaseApi.updateRecoveredPassword(context, newPassword)
                                            SupabaseApi.signOut(context)
                                            message
                                        }
                                    }
                                    busy = false
                                    r.onSuccess {
                                        helpMode = false
                                        recoveryCodeSent = false
                                        recoveryVerified = false
                                        recoveryCode = ""
                                        newPassword = ""
                                        password = ""
                                        signUp = false
                                        status = it
                                    }.onFailure { status = it.message ?: "Could not update your password." }
                                }
                            }, enabled = !busy && newPassword.length >= 8, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                                Text(if (busy) "Updating…" else "Save new password")
                            }
                        }
                        if (status.isNotBlank()) Text(status, color = Muted, fontSize = 12.sp)
                        TextButton(onClick = {
                            helpMode = false
                            recoveryCodeSent = false
                            recoveryVerified = false
                            recoveryCode = ""
                            newPassword = ""
                            status = ""
                        }, modifier = Modifier.fillMaxWidth()) { Text("Back to sign in", color = Aqua) }
                    } else if (awaitingConfirmation) {
                        Text("Check your inbox", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        Text("We sent a 6-digit code to $emailInput. Enter it below to confirm your account — no browser link needed.", color = Muted, fontSize = 14.sp, lineHeight = 21.sp)
                        Input("6-digit email code", otpCode, { otpCode = it.filter(Char::isDigit).take(6) }, "123456")
                        Button(onClick = {
                            busy = true
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { runCatching { SupabaseApi.verifySignupOtp(context, emailInput.trim(), otpCode) } }
                                busy = false
                                r.onSuccess { message ->
                                    email = SupabaseApi.email(context)
                                    status = message
                                    awaitingConfirmation = false
                                    loaded = false
                                    refreshSites()
                                }.onFailure { status = it.message ?: "That code could not be verified." }
                            }
                        }, enabled = !busy && otpCode.length == 6, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                            Text(if (busy) "Checking code…" else "Verify email")
                        }
                        OutlinedButton(onClick = {
                            busy = true
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { runCatching { SupabaseApi.resendSignupConfirmation(emailInput.trim()) } }
                                busy = false
                                r.onSuccess { status = it }.onFailure { status = it.message ?: "Could not resend code." }
                            }
                        }, enabled = !busy && emailInput.contains("@"), modifier = Modifier.fillMaxWidth()) {
                            Text("Resend 6-digit code")
                        }
                        TextButton(onClick = { awaitingConfirmation = false; signUp = false; otpCode = ""; status = "" }, modifier = Modifier.fillMaxWidth()) { Text("Back to sign in", color = Aqua) }
                        if (status.isNotBlank()) Text(status, color = Muted, fontSize = 12.sp)
                    } else {
                    Text("Make the internet yours.", fontSize = 29.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                    Text("Build, publish, and manage your websites from one workspace.", color = Muted, fontSize = 14.sp, lineHeight = 21.sp)
                    Input("Email address", emailInput, { emailInput = it }, "you@example.com")
                    Input("Password", password, { password = it }, "At least 6 characters", true)
                    Button(onClick = {
                        busy = true
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { runCatching { SupabaseApi.authenticate(context, emailInput.trim(), password, signUp) } }
                            busy = false
                            r.onSuccess {
                                val savedEmail = SupabaseApi.email(context)
                                if (signUp && savedEmail.isBlank()) { awaitingConfirmation = true; status = it }
                                else { email = savedEmail; status = it; loaded = false; refreshSites() }
                            }.onFailure { status = it.message ?: "Account request failed." }
                        }
                    }, enabled = !busy && emailInput.contains("@") && password.length >= 6, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                        Text(if (busy) "Please wait…" else if (signUp) "Create free account" else "Sign in", fontWeight = FontWeight.Bold)
                    }
                    if (!signUp) {
                        TextButton(onClick = { helpMode = true; recoveryCodeSent = false; recoveryVerified = false; recoveryCode = ""; status = "" }, modifier = Modifier.fillMaxWidth()) {
                            Text("Need help logging in?", color = Aqua)
                        }
                    }
                    TextButton(onClick = { signUp = !signUp; status = "" }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (signUp) "Already have an account? Sign in" else "New to Wevix? Create an account", color = Aqua)
                    }
                    if (status.isNotBlank()) Text(status, color = Muted, fontSize = 12.sp)
                    }
                }
            }
        } else {
            Scaffold(containerColor = Bg, bottomBar = {
                NavigationBar(containerColor = Color(0xFF11121E)) {
                    NavigationBarItem(tab == Tab.HOME, { tab = Tab.HOME }, icon = { Icon(Icons.Outlined.Home, null) }, label = { Text("Home") })
                    NavigationBarItem(tab == Tab.CREATE, { tab = Tab.CREATE }, icon = { Icon(Icons.Outlined.Add, null) }, label = { Text("Create") })
                    NavigationBarItem(tab == Tab.SITES, { tab = Tab.SITES; if (!loaded) refreshSites() }, icon = { Icon(Icons.Outlined.Language, null) }, label = { Text("My sites") })
                    NavigationBarItem(tab == Tab.ACCOUNT, { tab = Tab.ACCOUNT }, icon = { Icon(Icons.Outlined.Person, null) }, label = { Text("Account") })
                }
            }) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Brand(compact = true)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { loaded = false; refreshSites() }) { Icon(Icons.Outlined.Refresh, "Refresh", tint = Muted) }
                    }
                    when (tab) {
                        Tab.HOME -> {
                            Text("WELCOME BACK", color = Aqua, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text(email.substringBefore("@"), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF38245E), Color(0xFF1E3155), Color(0xFF17353C)))).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("YOUR NEXT IDEA STARTS HERE", color = Aqua, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                                Text("A website worth\nsharing.", fontSize = 33.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold)
                                Text("Start with a design, make it yours, and publish when you're ready.", color = Color(0xFFD4D2E2), fontSize = 13.sp)
                                Button(onClick = { tab = Tab.CREATE }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Bg), shape = RoundedCornerShape(13.dp)) { Text("Create a website", fontWeight = FontWeight.Bold); Icon(Icons.Outlined.ArrowOutward, null, modifier = Modifier.size(16.dp)) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text("Your workspace", fontSize = 19.sp, fontWeight = FontWeight.Bold); Text("Your latest published projects", color = Muted, fontSize = 12.sp) }
                                TextButton(onClick = { tab = Tab.SITES; if (!loaded) refreshSites() }) { Text("View all", color = Aqua) }
                            }
                            if (sites.isEmpty()) EmptyState("Nothing published yet", "Your websites will appear here after you publish.", "Start building") { tab = Tab.CREATE }
                            else sites.take(3).forEach { SiteRow(it) { openSite(context, it.url) } }
                            Text("START WITH A TEMPLATE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Template("Personal portfolio", "A clean home for your work and ideas.", "01", Color(0xFF30204E)) { title = "My Portfolio"; description = "A little about me, what I create, and what I'm working on."; slug = "my-portfolio"; html = defaultSiteHtml(title, description); tab = Tab.CREATE }
                            Template("Small business", "Showcase your services and how to reach you.", "02", Color(0xFF1D3445)) { title = "My Business"; description = "Welcome. Discover what we do and how we can help."; slug = "my-business"; html = defaultSiteHtml(title, description); tab = Tab.CREATE }
                            Template("Creator page", "Share your projects, links, and updates.", "03", Color(0xFF3A2D24)) { title = "Creator Space"; description = "My latest creations, projects, and links in one place."; slug = "creator-space"; html = defaultSiteHtml(title, description); tab = Tab.CREATE }
                        }
                        Tab.CREATE -> {
                            Text("Create a website", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            Text("Give your new site a name and a place to start.", color = Muted, fontSize = 13.sp)
                            Section("01", "THE BASICS", "Tell people what your website is about.") {
                                Input("Website name", title, { title = it; if (slug.isBlank()) slug = slugify(it) }, "My awesome website")
                                Input("Short description", description, { description = it }, "What is this website about?")
                                Input("Website address name", slug, { slug = slugify(it) }, "my-website")
                                Text("Site ID: ${slug.ifBlank { "your-site" }}", color = Aqua, fontSize = 11.sp)
                            }
                            Section("02", "LIVE DESIGN PREVIEW", "This is the starter layout your visitors will see.") {
                                Preview(title.ifBlank { "Your website title" }, description.ifBlank { "Your description will appear here." })
                                OutlinedButton(onClick = { editHtml = !editHtml }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Outlined.Code, null); Spacer(Modifier.width(7.dp)); Text(if (editHtml) "Hide HTML editor" else "Customize HTML") }
                                if (editHtml) BasicTextField(html, { html = it }, Modifier.fillMaxWidth().heightIn(min = 190.dp, max = 420.dp).clip(RoundedCornerShape(13.dp)).background(Bg).border(1.dp, Stroke, RoundedCornerShape(13.dp)).padding(12.dp), textStyle = androidx.compose.ui.text.TextStyle(color = Color(0xFFE5DFFF), fontSize = 11.sp, lineHeight = 16.sp))
                                OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Outlined.UploadFile, null); Spacer(Modifier.width(8.dp)); Text("Import HTML or ZIP")
                                }
                            }
                            Button(onClick = {
                                busy = true; status = "Publishing your website…"; liveUrl = ""
                                val safeTitle = title.trim(); val safeDescription = description.trim(); val safeSlug = slugify(slug)
                                val pageHtml = if (editHtml) html else defaultSiteHtml(safeTitle, safeDescription.ifBlank { "Welcome to my website." })
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) { runCatching { SupabaseApi.publish(context, safeTitle, safeDescription, safeSlug, pageHtml) } }
                                    busy = false
                                    r.onSuccess { liveUrl = it; status = "Your website is live."; loaded = false; refreshSites() }
                                        .onFailure { status = it.message ?: "Publishing failed." }
                                }
                            }, enabled = !busy && title.isNotBlank() && slug.length >= 3 && (!editHtml || html.isNotBlank()), modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                                Text(if (busy) "Publishing…" else "Publish website", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            if (status.isNotBlank()) Text(status, color = if (liveUrl.isNotBlank()) Aqua else Muted, fontSize = 12.sp)
                            if (liveUrl.isNotBlank()) Section("✓", "PUBLISHED", "Your website is online.") {
                                Text(liveUrl, color = Aqua, fontSize = 11.sp)
                                Button(onClick = { openSite(context, liveUrl) }, modifier = Modifier.fillMaxWidth()) { Text("Open your website"); Icon(Icons.Outlined.ArrowOutward, null) }
                            }
                            Text("Your site is hosted by Wevix. A custom .com domain needs a domain you own and DNS setup.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                        }
                        Tab.SITES -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text("My websites", fontSize = 27.sp, fontWeight = FontWeight.Bold); Text("Everything you've published with Wevix.", color = Muted, fontSize = 12.sp) }
                                IconButton(onClick = { loaded = false; refreshSites() }) { Icon(Icons.Outlined.Refresh, "Refresh", tint = Aqua) }
                            }
                            if (!loaded) { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Violet); Text("Loading your websites…", color = Muted, fontSize = 12.sp) }
                            else if (sites.isEmpty()) EmptyState("Your first website is waiting", "Create a site and it will be saved here automatically.", "Create website") { tab = Tab.CREATE }
                            else sites.forEach { SiteRow(it) { openSite(context, it.url) } }
                            if (status.isNotBlank()) Text(status, color = Muted, fontSize = 12.sp)
                            OutlinedButton(onClick = { tab = Tab.CREATE }, modifier = Modifier.fillMaxWidth()) { Text("Create another website") }
                        }
                        Tab.ACCOUNT -> {
                            Text("Your account", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CardBg).border(1.dp, Stroke, RoundedCornerShape(22.dp)).padding(19.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Outlined.Person, null, tint = Aqua, modifier = Modifier.size(32.dp))
                                Text(email, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Signed in to your private Wevix workspace.", color = Muted, fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = {
                                scope.launch { withContext(Dispatchers.IO) { SupabaseApi.signOut(context) }; email = ""; password = ""; sites = emptyList(); loaded = false }
                            }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Outlined.Logout, null); Spacer(Modifier.width(8.dp)); Text("Sign out") }
                            Text("WEVIX STUDIO · VERSION 1.1", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
                        }
                    }
                    Text("WEVIX · YOUR IDEA. YOUR WEBSITE.", color = Color(0xFF64657B), fontSize = 9.sp, letterSpacing = 1.4.sp)
                }
            }
        }
    }
}

@Composable
private fun Brand(compact: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(if (compact) 40.dp else 48.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Violet, Color(0xFF5A82FF), Aqua))), contentAlignment = Alignment.Center) {
            Text("W", fontSize = if (compact) 24.sp else 29.sp, fontWeight = FontWeight.Black)
        }
        Column {
            Text("WEVIX", fontSize = if (compact) 20.sp else 23.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Text("WEBSITE STUDIO", color = Muted, fontSize = 9.sp, letterSpacing = 1.6.sp)
        }
    }
}

@Composable
private fun Section(number: String, heading: String, subtitle: String, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp)).background(CardBg).border(1.dp, Stroke, RoundedCornerShape(21.dp)).padding(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF30254D)), contentAlignment = Alignment.Center) { Text(number, color = Aqua, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(10.dp)); Text(heading, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }
        Text(subtitle, color = Muted, fontSize = 12.sp)
        body()
    }
}

@Composable
private fun Input(label: String, value: String, onChange: (String) -> Unit, placeholder: String, secret: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = Color(0xFFC9C6D9), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(value, onChange, modifier = Modifier.fillMaxWidth(), placeholder = { Text(placeholder, fontSize = 13.sp, color = Color(0xFF77788F)) }, singleLine = label != "Short description", minLines = if (label == "Short description") 2 else 1, visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None, shape = RoundedCornerShape(13.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Violet, unfocusedBorderColor = Stroke, focusedContainerColor = Color(0xFF10111C), unfocusedContainerColor = Color(0xFF10111C)))
    }
}

@Composable
private fun Preview(title: String, description: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFF292047), Color(0xFF18243B)))).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("MADE WITH WEVIX", color = Aqua, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text(title, fontSize = 27.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
        Text(description, color = Color(0xFFD1CEE0), fontSize = 13.sp, lineHeight = 19.sp)
        Box(Modifier.width(80.dp).height(3.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Violet, Aqua))))
    }
}

@Composable
private fun Template(name: String, detail: String, number: String, tint: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CardBg).border(1.dp, Stroke, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(45.dp).clip(RoundedCornerShape(13.dp)).background(tint), contentAlignment = Alignment.Center) { Text(number, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(name, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(detail, color = Muted, fontSize = 11.sp) }
        Icon(Icons.Outlined.ArrowOutward, null, tint = Aqua)
    }
}

@Composable
private fun SiteRow(site: SupabaseApi.PublishedSite, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(CardBg).border(1.dp, Stroke, RoundedCornerShape(17.dp)).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Language, null, tint = Aqua, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(site.title, fontWeight = FontWeight.Bold, fontSize = 13.sp); Text(site.slug, color = Muted, fontSize = 11.sp) }
        Icon(Icons.Outlined.ArrowOutward, null, tint = Muted)
    }
}

@Composable
private fun EmptyState(title: String, detail: String, action: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardBg).border(1.dp, Stroke, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(Icons.Outlined.Language, null, tint = Aqua, modifier = Modifier.size(30.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(detail, color = Muted, fontSize = 12.sp)
        TextButton(onClick = onClick) { Text(action, color = Aqua) }
    }
}

private fun readWebsiteDocument(context: android.content.Context, uri: Uri): String {
    val resolver = context.contentResolver
    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
    }.orEmpty().lowercase()
    val mime = resolver.getType(uri).orEmpty().lowercase()
    val isZip = name.endsWith(".zip") || mime.contains("zip") || mime == "application/x-zip-compressed"
    val maxBytes = 5 * 1024 * 1024
    fun readLimited(input: java.io.InputStream): String {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) { "Website HTML must be 5 MB or smaller." }
            output.write(buffer, 0, count)
        }
        return output.toString("UTF-8")
    }
    val input = resolver.openInputStream(uri) ?: throw IllegalStateException("Could not open the selected file.")
    input.use { stream ->
        if (!isZip) {
            require(name.endsWith(".html") || name.endsWith(".htm") || mime.contains("html") || mime.startsWith("text/")) { "Choose an .html file or a .zip containing index.html." }
            return readLimited(stream)
        }
        ZipInputStream(stream).use { zip ->
            var firstHtml: String? = null
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name.substringAfterLast('/').lowercase().endsWith(".html")) {
                    val content = readLimited(zip)
                    if (firstHtml == null) firstHtml = content
                    if (entry.name.substringAfterLast('/').equals("index.html", ignoreCase = true)) return content
                }
                zip.closeEntry()
            }
            return firstHtml ?: throw IllegalStateException("No HTML page was found in that ZIP. Add an index.html file and try again.")
        }
    }
}

private fun openSite(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private fun slugify(value: String): String = value.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(50)

private fun defaultSiteHtml(title: String, description: String): String {
    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
    return """<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${esc(title)}</title><style>
*{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;padding:24px;background:radial-gradient(circle at 20% 10%,#302050,transparent 45%),#090a13;color:#f7f5ff;font-family:Inter,Arial,sans-serif}
main{width:min(760px,100%);padding:clamp(28px,7vw,64px);border:1px solid #494064;border-radius:28px;background:#151426ef;box-shadow:0 24px 90px #0008}
small{color:#55d5e5;letter-spacing:3px;font-weight:700}h1{font-size:clamp(38px,8vw,72px);line-height:1.04;margin:22px 0;background:linear-gradient(90deg,#c18bff,#6f9aff,#55dce7);color:transparent;background-clip:text}
p{font-size:18px;line-height:1.7;color:#c7c4d7}footer{margin-top:42px;color:#77758d;font-size:12px;letter-spacing:2px}
</style></head><body><main><small>MADE WITH WEVIX</small><h1>${esc(title)}</h1><p>${esc(description)}</p><footer>YOUR IDEA. YOUR WEBSITE.</footer></main></body></html>"""
}
