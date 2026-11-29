package com.longlove.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.longlove.app.ui.LongLoveViewModel
import com.longlove.app.ui.screens.AuthScreen
import com.longlove.app.ui.screens.HomeScreen
import com.longlove.app.ui.theme.LongLoveTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LongLoveViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Optional notification alert permission */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
        requestNotificationPermissionIfNeeded()

        setContent {
            LongLoveTheme {
                val uiState by viewModel.uiState.collectAsState()
                if (!uiState.isSignedIn) {
                    AuthScreen(
                        isFirebaseConfigured = uiState.isFirebaseConfigured,
                        isBusy = uiState.isAuthBusy,
                        errorMessage = uiState.errorMessage,
                        onSignIn = viewModel::signIn,
                        onSignUp = viewModel::signUp,
                        onEnterDemoMode = viewModel::enterDemoMode
                    )
                } else {
                    HomeScreen(
                        uiState = uiState,
                        onSendMoment = viewModel::sendMoment,
                        onConnectCode = viewModel::connectWithCode,
                        onPinWidget = { viewModel.requestPinWidget(this) },
                        onRefreshWidget = viewModel::refreshWidget,
                        onSetMomentOnWidget = viewModel::setMomentOnWidget,
                        onSignOut = viewModel::signOut,
                        onClearMessages = viewModel::clearMessages
                    )
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

