package com.example.ui.auth

import android.annotation.SuppressLint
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

@SuppressLint("DiscouragedApi")
fun resolveWebClientId(context: Context): String? {
    val appCtx = context.applicationContext
    val resId = appCtx.resources.getIdentifier("default_web_client_id", "string", appCtx.packageName)
    return if (resId != 0) appCtx.getString(resId).takeIf { it.isNotBlank() } else null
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
            val cred = withTimeoutOrNull(3500L) {
                credentialManager.getCredential(activityContext, request).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authRes = withTimeoutOrNull(7000L) {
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
        upper.contains("28444") || upper.contains("DEVELOPER_ERROR") || upper.contains("DEVELOPER CONSOLE") ->
            "تعذر التحقق من بصمة التطبيق (SHA-1). لو حمّلت APK من GitHub، ارفع ملف debug.keystore.base64 أو استخدم الدخول المحلي بالأسفل."
        upper.contains("NO CREDENTIAL") || upper.contains("NOCREDENTIAL") ->
            "لا يوجد حساب Google مسجل أو جاهز على الجهاز. أضف حساب Google في إعدادات الهاتف أو ادخل محلياً بالأسفل."
        upper.contains("NETWORK") || upper.contains("TIMEOUT") ->
            "تعذر الاتصال بالإنترنت أو بخدمات Google Play. تأكد من الشبكة أو العب أوفلاين بالأسفل."
        else -> "فشل تسجيل الدخول بجوجل: ${raw.ifBlank { "تحقق من اتصال الإنترنت وخدمات Google Play" }}"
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
        onAuthError("ملف ربط السيرفر غير موجود في هذه النسخة — يمكنك الدخول محلياً بالأسفل.")
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onAuthError("معرف تسجيل الدخول غير مكتمل في هذه النسخة — يمكنك الدخول محلياً بالأسفل.")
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
            val credResult = withTimeoutOrNull(14000L) {
                credentialManager.getCredential(activityContext, request).credential
            }
            if (credResult == null) {
                withContext(Dispatchers.Main) {
                    onAuthError("انتهت مهلة نافذة Google — تأكد من الإنترنت أو ادخل باسمك مباشرة بالأسفل.")
                }
                return@launch
            }
            if (credResult is CustomCredential && credResult.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credResult.data).idToken
                val signedIn = withTimeoutOrNull(12000L) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
                withContext(Dispatchers.Main) {
                    if (signedIn?.user != null || Firebase.auth.currentUser != null) {
                        onAuthSuccess()
                    } else {
                        onAuthError("تعذر إكمال المصادقة مع الخادم (انتهت المهلة) — ادخل بالأسفل الآن.")
                    }
                }
            } else {
                withContext(Dispatchers.Main) { onAuthError("نوع بيانات اعتماد غير متوقع") }
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            withContext(Dispatchers.Main) { onAuthCancelled() }
        } catch (primaryEx: Exception) {
            Log.w("Auth", "Primary GetSignInWithGoogleOption failed, trying GetGoogleIdOption fallback", primaryEx)
            try {
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                val fallbackCred = withTimeoutOrNull(12000L) {
                    credentialManager.getCredential(activityContext, fallbackRequest).credential
                }
                if (fallbackCred is CustomCredential && fallbackCred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(fallbackCred.data).idToken
                    val signedIn = withTimeoutOrNull(12000L) {
                        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    }
                    withContext(Dispatchers.Main) {
                        if (signedIn?.user != null || Firebase.auth.currentUser != null) {
                            onAuthSuccess()
                        } else {
                            onAuthError("انتهت مهلة الاتصال بالسيرفر — يمكنك اللعب مباشرة بالاسم بالأسفل.")
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) { onAuthError(formatArabicAuthError(primaryEx)) }
                }
            } catch (cancelEx: GetCredentialCancellationException) {
                Log.w("Auth", "Fallback Google Sign-In cancelled: ${cancelEx.message}", cancelEx)
                withContext(Dispatchers.Main) { onAuthCancelled() }
            } catch (fallbackEx: Exception) {
                Log.e("Auth", "Google Sign-In failed", fallbackEx)
                withContext(Dispatchers.Main) { onAuthError(formatArabicAuthError(primaryEx)) }
            }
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
    var showLocalFallback by remember { mutableStateOf(true) }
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
            contentDescription = "صورة غلاف لعبة Strike Zone",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xF00B100A),
                            Color(0xC00B100A),
                            Color(0x450B100A)
                        )
                    )
                )
        )

        // PUBG-style Season / Build Tag on Top-End
        Surface(
            color = Color(0xAA0D140C),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(16.dp)
                .border(1.dp, AmberGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "BATTLE ROYALE 3D",
                    color = AmberGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "•",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp
                )
                Text(
                    text = "SEASON 01",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Surface(
                color = Color(0xDC111910),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .border(1.5.dp, AmberGold.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "STRIKE ZONE • منطقة الاشتباك",
                        style = MaterialTheme.typography.headlineSmall,
                        color = AmberGold,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "معركة الباتل رويال الواقعية — اهبط بالمظلة، جهز أسلحتك وسكوبك، قد السيارات، وكن آخر الناجين.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.92f)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FeaturePill(Icons.Default.SportsEsports, "49 سلاح وسكوب", Modifier.weight(1f))
                        FeaturePill(Icons.Default.MilitaryTech, "11 بدلة ورويال", Modifier.weight(1f))
                        FeaturePill(Icons.Default.CloudDone, if (hasFirebase) "حفظ سحابي" else "حفظ تلقائي", Modifier.weight(1f))
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage ?: "",
                            color = TacticalCrimson,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (hasFirebase) {
                        Spacer(modifier = Modifier.height(2.dp))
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
                                        showLocalFallback = true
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
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color(0xFF14120A),
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "جاري تسجيل الدخول...",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Login,
                                    contentDescription = "تسجيل الدخول بحساب Google",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "تسجيل الدخول بحساب Google / Gmail",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        if (!showLocalFallback) {
                            OutlinedButton(
                                onClick = { showLocalFallback = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                                    .testTag("toggle_offline_login_button")
                            ) {
                                Text("أو دخول محلي / أوفلاين بدون جوجل", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (!hasFirebase || showLocalFallback) {
                        OutlinedTextField(
                            value = playerName,
                            onValueChange = {
                                playerName = it
                                errorMessage = null
                            },
                            label = { Text("اسم القائد في المعركة") },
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
                            shape = RoundedCornerShape(12.dp),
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
                            label = { Text("بريد Gmail لحفظ ملفك محلياً (اختياري)") },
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
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("commander_email_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                    contentColor = Color(0xFF14120A)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(50.dp)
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
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .testTag("guest_login_button")
                            ) {
                                Text("دخول كضيف", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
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
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x7722311E))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = TacticalTeal, modifier = Modifier.size(15.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
    }
}
