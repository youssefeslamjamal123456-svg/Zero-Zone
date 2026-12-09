package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.billing.PlayBillingManager
import com.example.data.FirestoreSocialMultiplayerRepository
import com.example.data.LocalAccountStore
import com.example.data.LocalDevicePlayerRepository
import com.example.data.OfflineSocialMultiplayerRepository
import com.example.data.PlayerRepository
import com.example.data.resolveFirestoreDatabaseId
import com.example.engine3d.GlWorldRenderer
import com.example.ui.GameHudOverlay
import com.example.ui.GameViewModel
import com.example.ui.LobbyScreen
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.resolveWebClientId
import com.example.ui.auth.signOutUser
import com.example.ui.theme.ZoneZeroTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        setContent {
            ZoneZeroTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val hasFirebase = remember(context) {
        FirebaseApp.getApps(context).isNotEmpty() && resolveWebClientId(context) != null
    }
    var localSession by remember { mutableStateOf(LocalAccountStore.getSavedSession(context)) }

    if (!hasFirebase) {
        val session = localSession
        if (session == null) {
            AuthScreen(
                hasFirebase = false,
                onAuthSuccess = {},
                onLocalAuthSuccess = { name, email ->
                    localSession = LocalAccountStore.saveSession(context, name, email)
                }
            )
        } else {
            key(session.userId) {
                ZoneZeroGameHost(
                    currentUserId = session.userId,
                    displayName = session.displayName,
                    useLocalStorage = true,
                    onLocalSignOut = {
                        LocalAccountStore.clearSession(context)
                        localSession = null
                    }
                )
            }
        }
        return
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val session = localSession
    when {
        user != null -> {
            val userName = user.displayName ?: user.email?.substringBefore('@') ?: "Commander"
            val userEmail = user.email ?: ""
            key(user.uid) {
                ZoneZeroGameHost(
                    currentUserId = user.uid,
                    displayName = userName,
                    useLocalStorage = false,
                    onLocalSignOut = null,
                    onSwitchToOffline = {
                        localSession = LocalAccountStore.saveSession(context, userName, userEmail)
                        currentUser = null
                    }
                )
            }
        }
        session != null -> {
            key(session.userId) {
                ZoneZeroGameHost(
                    currentUserId = session.userId,
                    displayName = session.displayName,
                    useLocalStorage = true,
                    onLocalSignOut = {
                        LocalAccountStore.clearSession(context)
                        localSession = null
                    },
                    onSwitchToOffline = null
                )
            }
        }
        else -> {
            AuthScreen(
                hasFirebase = true,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onLocalAuthSuccess = { name, email ->
                    localSession = LocalAccountStore.saveSession(context, name, email)
                }
            )
        }
    }
}

@Composable
private fun ZoneZeroGameHost(
    currentUserId: String,
    displayName: String,
    useLocalStorage: Boolean,
    onLocalSignOut: (() -> Unit)?,
    onSwitchToOffline: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: GameViewModel = viewModel(
        key = "$currentUserId:$useLocalStorage",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val (repository, socialRepository) = if (useLocalStorage) {
                    LocalDevicePlayerRepository(app) to OfflineSocialMultiplayerRepository()
                } else {
                    val databaseId = resolveFirestoreDatabaseId(app)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    PlayerRepository(db) to FirestoreSocialMultiplayerRepository(db)
                }
                GameViewModel(
                    repository = repository,
                    socialRepository = socialRepository,
                    currentUserId = currentUserId,
                    displayName = displayName
                )
            }
        }
    )

    val billingManager = remember(context, viewModel) {
        PlayBillingManager(
            context = context,
            onZzcGranted = { _, amount, _ ->
                viewModel.creditPurchasedZzc(amount, "Google Play")
            },
            onBillingStatusMessage = { msg ->
                viewModel.showBanner(msg)
            }
        )
    }
    DisposableEffect(billingManager) {
        billingManager.startConnection()
        onDispose { billingManager.destroy() }
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedPackId by viewModel.selectedPackId.collectAsStateWithLifecycle()
    val previewSkinId by viewModel.previewSkinId.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val gachaResult by viewModel.gachaResult.collectAsStateWithLifecycle()
    val inMatch by viewModel.inMatch.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
    val isEditingHud by viewModel.isEditingHud.collectAsStateWithLifecycle()
    val coinsAwarded by viewModel.lastCoinsAwarded.collectAsStateWithLifecycle()
    val xpAwarded by viewModel.lastXpAwarded.collectAsStateWithLifecycle()
    val zzcAwarded by viewModel.lastZzcAwarded.collectAsStateWithLifecycle()
    val levelUpTo by viewModel.lastLevelUpTo.collectAsStateWithLifecycle()

    val renderer = remember(viewModel) { GlWorldRenderer(context.applicationContext, viewModel.simulation) }
    var glSurfaceView by remember { mutableStateOf<GLSurfaceView?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, glSurfaceView, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glSurfaceView?.onResume()
                    viewModel.setAppForeground(true)
                }
                Lifecycle.Event.ON_PAUSE -> glSurfaceView?.onPause()
                Lifecycle.Event.ON_STOP -> viewModel.setAppForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(profileState, inMatch, isEditingHud, previewSkinId) {
        val profile = (profileState as? UiState.Success)?.data
        if (profile != null) {
            val st = profile.settingsObj()
            renderer.fpsCap = st.fpsCap
            renderer.graphicsQuality = st.graphicsQuality
            renderer.graphicsStyle = st.graphicsStyle
            renderer.lobbyPreview = viewModel.currentLobbyPreview(profile)
        }
        renderer.isMatchMode = inMatch && !isEditingHud
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glSurfaceView = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        val profile = (profileState as? UiState.Success)?.data
        if ((inMatch || isEditingHud) && profile != null) {
            GameHudOverlay(
                sim = viewModel.simulation,
                profile = profile,
                isEditingHud = isEditingHud,
                isPaused = isPaused,
                coinsAwarded = coinsAwarded,
                xpAwarded = xpAwarded,
                zzcAwarded = zzcAwarded,
                levelUpTo = levelUpTo,
                onPause = { viewModel.pauseMatch() },
                onResume = { viewModel.resumeMatch() },
                onExitToLobby = { viewModel.exitMatchToLobby() },
                onFinishEdit = { viewModel.finishHudEditor() },
                onSaveHudOffset = { id, x, y, s -> viewModel.saveHudOffset(profile, id, x, y, s) },
                onScaleAllHudButtons = { scale, defaults -> viewModel.scaleAllHudButtons(profile, scale, defaults) },
                onMatchFinished = { k, r, w, wep -> viewModel.onMatchFinished(profile, k, r, w, wep) }
            )
        } else {
            LobbyScreen(
                profileState = profileState,
                matchesState = matchesState,
                selectedTab = selectedTab,
                selectedPackId = selectedPackId,
                bannerMessage = bannerMessage,
                gachaResult = gachaResult,
                onSelectTab = { viewModel.selectTab(it) },
                onOpenPack = { viewModel.openPack(it) },
                onPreviewSkin = { viewModel.previewSkin(it) },
                onDismissBanner = { viewModel.clearBanner() },
                onDismissGacha = { viewModel.dismissGachaResult() },
                onSignOut = {
                    viewModel.setAppForeground(false)
                    viewModel.exitMatchToLobby()
                    if (useLocalStorage) {
                        onLocalSignOut?.invoke()
                    } else {
                        signOutUser(credentialManager, scope)
                    }
                },
                onSwitchToOffline = if (!useLocalStorage && onSwitchToOffline != null) {
                    {
                        viewModel.setAppForeground(false)
                        viewModel.exitMatchToLobby()
                        signOutUser(credentialManager, scope)
                        onSwitchToOffline.invoke()
                    }
                } else null,
                viewModel = viewModel,
                billingManager = billingManager
            )
        }
    }
}
