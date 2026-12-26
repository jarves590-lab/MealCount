package com.example

import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.MessPreferences
import com.example.data.remote.FirestoreMessRepository
import com.example.domain.AppLanguage
import com.example.ui.MessHisabApp
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.GoogleAuthHelper
import com.example.ui.theme.MessHisabTheme
import com.example.ui.viewmodel.MessViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        requestHighRefreshRate()

        val preferences = MessPreferences(applicationContext)

        setContent {
            MessHisabTheme {
                MessHisabRoot(preferences = preferences)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        requestHighRefreshRate()
    }

    /**
     * Requests 120 Hz (or the highest supported native-resolution display mode up to 120 Hz)
     * so scrolling and Compose animations run smoothly without frame drops.
     */
    private fun requestHighRefreshRate() {
        val displayManager = getSystemService(DisplayManager::class.java) ?: return
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val currentMode = display.mode
        val nativeResModes = display.supportedModes.filter {
            it.physicalWidth == currentMode.physicalWidth &&
                it.physicalHeight == currentMode.physicalHeight
        }
        val preferredMode = nativeResModes
            .filter { it.refreshRate <= 120.5f }
            .maxByOrNull { it.refreshRate }
            ?: nativeResModes.maxByOrNull { it.refreshRate }
            ?: currentMode

        val params = window.attributes
        params.preferredDisplayModeId = preferredMode.modeId
        params.preferredRefreshRate = 120f
        window.attributes = params
    }
}

@Composable
private fun MessHisabRoot(preferences: MessPreferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language by preferences.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            language = language,
            onToggleLanguage = {
                val next = if (language == AppLanguage.ENGLISH) AppLanguage.BANGLA else AppLanguage.ENGLISH
                scope.launch { preferences.setLanguage(next) }
            },
            onSignedIn = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            val firestoreDatabaseId = remember(context) {
                context.getString(R.string.firestore_database_id)
            }
            val repository = remember(user.uid, firestoreDatabaseId) {
                val firestore = FirebaseFirestore.getInstance(firestoreDatabaseId)
                FirestoreMessRepository(db = firestore, preferences = preferences)
            }
            val displayName = remember(user.uid, user.displayName, user.email) {
                (user.displayName ?: user.email?.substringBefore("@") ?: "Roommate")
                    .trim()
                    .ifEmpty { "Roommate" }
            }
            val viewModel: MessViewModel = viewModel(
                key = user.uid,
                factory = MessViewModel.Factory(
                    uid = user.uid,
                    userDisplayName = displayName,
                    userEmail = user.email,
                    repository = repository
                )
            )
            MessHisabApp(
                viewModel = viewModel,
                onSignOut = {
                    scope.launch {
                        GoogleAuthHelper.signOutSafely(context)
                    }
                }
            )
        }
    }
}
