package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.LocalAccountStore
import com.example.ui.theme.AmberGold
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalTeal
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun resolveWebClientId(context: Context): String? = try {
    context.applicationContext.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
} catch (_: Exception) {
    null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onUnauthenticated()
        return
    }
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val activityContext = context.findActivity() ?: context
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authRes = withTimeoutOrNull(8000L) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
                withContext(Dispatchers.Main) {
                    if (authRes?.user != null || Firebase.auth.currentUser != null) {
                        onAuthSuccess()
                    } else {
                        onUnauthenticated()
                    }
                }
            } else {
                withContext(Dispatchers.Main) { onUnauthenticated() }
            }
        } catch (_: Exception) {
            withContext(Dispatchers.Main) { onUnauthenticated() }
        }
    }
}

private fun formatArabicAuthError(e: Exception): String {
    val raw = e.localizedMessage ?: e.message ?: ""
    val upper = raw.uppercase()
    return when {
        e is NoCredentialException || upper.contains("NO CREDENTIAL") || upper.contains("NOCREDENTIAL") ->
            "لا يوجد حساب Google مسجل على الجهاز — يمكنك اللعب مباشرة من البطاقة المجاورة."
        upper.contains("28444") || upper.contains("DEVELOPER_ERROR") || upper.contains("DEVELOPER CONSOLE") ->
            "تعذر التحقق من بصمة التطبيق مع Google — اضغط (دخول محلي) أو (دخول كضيف) بالبطاقة المجاورة للبدء فوراً."
        upper.contains("NETWORK") || upper.contains("TIMEOUT") ->
            "تعذر الاتصال بخدمات Google حالياً — تأكد من الشبكة أو اضغط (دخول كضيف) بالبطاقة المجاورة."
        else -> "تعذر تسجيل الدخول بجوجل (${raw.take(80).ifBlank { "تحقق من حساب Google على الجهاز" }}). يمكنك الدخول فوراً بالبطاقة المجاورة."
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onAuthError("ملف ربط السيرفر غير موجود — اضغط (دخول محلي) أو (دخول كضيف) بالبطاقة المجاورة.")
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onAuthError("معرف تسجيل الدخول غير مكتمل — اضغط (دخول محلي) أو (دخول كضيف) بالبطاقة المجاورة.")
        return
    }
    val activityContext = context.findActivity()
    if (activityContext == null) {
        onAuthError("تعذر فتح نافذة تسجيل الدخول على هذه الشاشة.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val credResult = credentialManager.getCredential(activityContext, request).credential
            if (credResult is CustomCredential && credResult.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credResult.data).idToken
                val signedIn = withTimeoutOrNull(14000L) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
                withContext(Dispatchers.Main) {
                    if (signedIn?.user != null || Firebase.auth.currentUser != null) {
                        onAuthSuccess()
                    } else {
                        onAuthError("انتهت مهلة المصادقة مع الخادم — يمكنك الدخول محلياً بالبطاقة المجاورة الآن.")
                    }
                }
            } else {
                withContext(Dispatchers.Main) { onAuthError("نوع بيانات اعتماد غير متوقع — جرب الدخول المحلي.") }
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            withContext(Dispatchers.Main) { onAuthCancelled() }
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            withContext(Dispatchers.Main) { onAuthError(formatArabicAuthError(e)) }
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    hasFirebase: Boolean = true,
    onAuthSuccess: () -> Unit,
    onLocalAuthSuccess: (displayName: String, email: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val lastCreds = remember(context) { LocalAccountStore.getLastEnteredCredentials(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var playerName by remember { mutableStateOf(lastCreds.first) }
    var gmailInput by remember { mutableStateOf(lastCreds.second) }

    LaunchedEffect(hasFirebase) {
        if (!hasFirebase) return@LaunchedEffect
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { onAuthSuccess() },
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalBg)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_strike_zone_cover_1796821873204),
            contentDescription = "صورة غلاف لعبة Strike Zone Mobile",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xB8090E08),
                            Color(0x88090E08),
                            Color(0xD8090E08)
                        )
                    )
                )
        )

        // PUBG-style Season Badge Top-End
        Surface(
            color = Color(0xCC0D140C),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(12.dp)
                .border(1.dp, AmberGold.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("BATTLE ROYALE 3D", color = AmberGold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Text("•", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
                Text("SEASON 01", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            val isLandscapeWide = maxWidth >= 560.dp

            val googleCard: @Composable (Modifier) -> Unit = { mod ->
                Surface(
                    color = Color(0xE0111810),
                    shape = RoundedCornerShape(18.dp),
                    modifier = mod.border(1.5.dp, AmberGold.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "STRIKE ZONE MOBILE • منطقة الاشتباك",
                            style = MaterialTheme.typography.titleLarge,
                            color = AmberGold,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "معركة الباتل رويال الواقعية — اهبط بالمظلة، اجمع الأسلحة والسكوبات، وقُد المدرعات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FeaturePill(Icons.Default.SportsEsports, "49 سلاح", Modifier.weight(1f))
                            FeaturePill(Icons.Default.MilitaryTech, "11 بدلة", Modifier.weight(1f))
                            FeaturePill(Icons.Default.CloudDone, if (hasFirebase) "أونلاين" else "محلي", Modifier.weight(1f))
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                color = Color(0x55B71C1C),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, TacticalCrimson.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = errorMessage ?: "",
                                    color = Color(0xFFFFD5D5),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (hasFirebase) {
                            Button(
                                onClick = {
                                    errorMessage = null
                                    isLoading = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isLoading = false
                                            onAuthSuccess()
                                        },
                                        onAuthError = { msg ->
                                            isLoading = false
                                            errorMessage = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            isLoading = false
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberGold,
                                    contentColor = Color(0xFF14120A)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("google_sign_in_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color(0xFF14120A),
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("جاري تسجيل الدخول...", fontWeight = FontWeight.ExtraBold)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Login,
                                        contentDescription = "تسجيل الدخول بحساب Google",
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("تسجيل الدخول بحساب Google", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }

            val quickPlayCard: @Composable (Modifier) -> Unit = { mod ->
                Surface(
                    color = Color(0xDC101914),
                    shape = RoundedCornerShape(18.dp),
                    modifier = mod.border(1.2.dp, TacticalTeal.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Text(
                            text = if (hasFirebase) "⚡ دخول سريع (بدون جوجل)" else "🎮 دخول القائد",
                            style = MaterialTheme.typography.titleMedium,
                            color = TacticalTeal,
                            fontWeight = FontWeight.ExtraBold
                        )

                        OutlinedTextField(
                            value = playerName,
                            onValueChange = {
                                playerName = it
                                errorMessage = null
                            },
                            label = { Text("اسم القائد") },
                            placeholder = { Text("مثال: القائد_يوسف") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = AmberGold) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = AmberGold,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                                focusedLabelColor = AmberGold,
                                unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("commander_name_input")
                        )

                        OutlinedTextField(
                            value = gmailInput,
                            onValueChange = {
                                gmailInput = it
                                errorMessage = null
                            },
                            label = { Text("بريد Gmail لحفظ التقدم محلياً (اختياري)") },
                            placeholder = { Text("example@gmail.com") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = TacticalTeal) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = TacticalTeal,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                                focusedLabelColor = TacticalTeal,
                                unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("commander_email_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    val cleanEmail = gmailInput.trim()
                                    val cleanName = playerName.trim()
                                    if (cleanEmail.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                                        errorMessage = "يرجى إدخال بريد Gmail صحيح أو تركه فارغاً للدخول كضيف"
                                        return@Button
                                    }
                                    val finalName = cleanName.ifEmpty {
                                        cleanEmail.substringBefore('@').ifEmpty { "القائد" }
                                    }
                                    onLocalAuthSuccess(finalName, cleanEmail)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hasFirebase) TacticalTeal else AmberGold,
                                    contentColor = Color(0xFF0E1410)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("gmail_local_login_button")
                            ) {
                                Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("دخول محلي", fontWeight = FontWeight.ExtraBold)
                            }

                            OutlinedButton(
                                onClick = {
                                    val guestName = playerName.trim().ifEmpty { "القائد" }
                                    onLocalAuthSuccess(guestName, "")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .testTag("guest_login_button")
                            ) {
                                Text("دخول كضيف", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (isLandscapeWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 920.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    googleCard(Modifier.weight(1.05f))
                    quickPlayCard(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    googleCard(Modifier.fillMaxWidth())
                    quickPlayCard(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun FeaturePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x7722311E))
            .padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = TacticalTeal, modifier = Modifier.size(14.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
    }
}
