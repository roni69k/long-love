package com.longlove.app.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.longlove.app.data.FirebaseRepository
import com.longlove.app.model.Moment
import com.longlove.app.model.UserProfile
import com.longlove.app.sync.WidgetStorage
import com.longlove.app.sync.WidgetUpdater
import com.longlove.app.widget.LongLoveWidgetReceiver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

data class LongLoveUiState(
    val isFirebaseConfigured: Boolean = true,
    val isDemoMode: Boolean = false,
    val isSignedIn: Boolean = false,
    val isAuthBusy: Boolean = false,
    val isSending: Boolean = false,
    val isPairingBusy: Boolean = false,
    val profile: UserProfile? = null,
    val friends: List<UserProfile> = emptyList(),
    val moments: List<Moment> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class LongLoveViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext

    private val _uiState = MutableStateFlow(
        LongLoveUiState(isFirebaseConfigured = FirebaseRepository.isConfigured(appContext))
    )
    val uiState: StateFlow<LongLoveUiState> = _uiState.asStateFlow()

    init {
        if (FirebaseRepository.isConfigured(appContext)) {
            observeAuthAndData()
        }
    }

    private fun observeAuthAndData() {
        val authFlow = FirebaseRepository.observeAuthUser(appContext)

        viewModelScope.launch {
            authFlow.flatMapLatest { user ->
                _uiState.update { it.copy(isSignedIn = user != null, isDemoMode = false) }
                if (user == null) {
                    flowOf(null)
                } else {
                    launch {
                        runCatching {
                            FirebaseRepository.ensureUserProfile(user, user.displayName ?: "Lovebird")
                            FirebaseRepository.syncFcmToken()
                        }
                    }
                    FirebaseRepository.observeUserProfile(appContext, user.uid)
                }
            }.collect { profile ->
                _uiState.update { it.copy(profile = profile) }
                if (profile != null) {
                    loadFriends(profile.friendIds)
                } else {
                    _uiState.update { it.copy(friends = emptyList()) }
                }
            }
        }

        viewModelScope.launch {
            authFlow.flatMapLatest { user ->
                if (user == null) flowOf(emptyList())
                else FirebaseRepository.observeMoments(appContext, user.uid)
            }.collect { moments ->
                _uiState.update { it.copy(moments = moments) }
                val uid = _uiState.value.profile?.uid ?: FirebaseRepository.currentUser(appContext)?.uid
                val widgetTarget = moments.firstOrNull { it.senderId != uid } ?: moments.firstOrNull()
                if (widgetTarget != null) {
                    runCatching { WidgetUpdater.updateFromMoment(appContext, widgetTarget) }
                }
            }
        }
    }

    private fun loadFriends(friendIds: List<String>) {
        viewModelScope.launch {
            val loaded = runCatching { FirebaseRepository.fetchFriends(friendIds) }
                .getOrDefault(emptyList())
            _uiState.update { it.copy(friends = loaded) }
        }
    }

    fun enterDemoMode(displayName: String) {
        val cleanName = displayName.trim().ifBlank { "You" }
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
        val demoProfile = UserProfile(
            uid = "demo_user",
            displayName = cleanName,
            email = "demo@longlove.local",
            inviteCode = code,
            friendIds = emptyList(),
            createdAt = System.currentTimeMillis()
        )
        _uiState.update {
            it.copy(
                isDemoMode = true,
                isSignedIn = true,
                profile = demoProfile,
                friends = emptyList(),
                moments = emptyList(),
                errorMessage = null,
                statusMessage = "Offline Demo Mode active — your code is $code"
            )
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your email and password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, errorMessage = null) }
            runCatching {
                FirebaseRepository.signIn(email, password)
            }.onSuccess {
                _uiState.update { it.copy(isAuthBusy = false) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isAuthBusy = false, errorMessage = err.localizedMessage ?: "Sign in failed.")
                }
            }
        }
    }

    fun signUp(email: String, password: String, displayName: String) {
        if (email.isBlank() || password.length < 6) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid email and password (at least 6 characters).")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, errorMessage = null) }
            runCatching {
                FirebaseRepository.signUp(email, password, displayName)
            }.onSuccess {
                _uiState.update { it.copy(isAuthBusy = false) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isAuthBusy = false, errorMessage = err.localizedMessage ?: "Sign up failed.")
                }
            }
        }
    }

    fun signOut() {
        if (!_uiState.value.isDemoMode) {
            FirebaseRepository.signOut(appContext)
        }
        WidgetStorage.clear(appContext)
        _uiState.update {
            it.copy(
                isDemoMode = false,
                isSignedIn = false,
                profile = null,
                friends = emptyList(),
                moments = emptyList()
            )
        }
    }

    fun connectWithCode(code: String) {
        val current = _uiState.value
        val uid = current.profile?.uid ?: return
        val normalized = code.trim().uppercase()
        if (normalized.length < 4) {
            _uiState.update { it.copy(errorMessage = "Enter a valid invite code.") }
            return
        }

        if (current.isDemoMode) {
            val demoFriend = UserProfile(
                uid = "demo_$normalized",
                displayName = "Partner ($normalized)",
                inviteCode = normalized
            )
            _uiState.update {
                it.copy(
                    friends = (it.friends + demoFriend).distinctBy { f -> f.inviteCode },
                    statusMessage = "Paired locally with $normalized (connect Firebase for multi-phone sync)!"
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isPairingBusy = true, errorMessage = null, statusMessage = null) }
            runCatching {
                FirebaseRepository.connectByInviteCode(uid, normalized)
            }.onSuccess { friend ->
                _uiState.update {
                    it.copy(
                        isPairingBusy = false,
                        statusMessage = "Connected with ${friend.displayName}!"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isPairingBusy = false,
                        errorMessage = err.localizedMessage ?: "Could not connect."
                    )
                }
            }
        }
    }

    fun sendMoment(imageUri: Uri, caption: String, onSent: () -> Unit) {
        val current = _uiState.value
        val profile = current.profile ?: return

        if (current.isDemoMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isSending = true, errorMessage = null) }
                val momentId = UUID.randomUUID().toString()
                val localUri = WidgetStorage.copyUriToDemoFile(appContext, imageUri, momentId)
                if (localUri == null) {
                    _uiState.update { it.copy(isSending = false, errorMessage = "Could not read photo.") }
                    return@launch
                }
                val moment = Moment(
                    id = momentId,
                    senderId = profile.uid,
                    senderName = profile.displayName,
                    recipientIds = current.friends.map { it.uid },
                    participantIds = listOf(profile.uid),
                    imageUrl = localUri.toString(),
                    caption = caption.trim().take(80),
                    createdAt = System.currentTimeMillis()
                )
                runCatching { WidgetUpdater.updateFromMoment(appContext, moment) }
                _uiState.update {
                    it.copy(
                        isSending = false,
                        moments = listOf(moment) + it.moments,
                        statusMessage = "Saved & updated your Home Screen Widget!"
                    )
                }
                onSent()
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, errorMessage = null, statusMessage = null) }
            runCatching {
                FirebaseRepository.sendMoment(appContext, imageUri, caption, profile)
            }.onSuccess {
                val targetLabel = if (profile.friendIds.isEmpty()) {
                    "Saved! Add a friend so they get it on their widget."
                } else {
                    "Sent to ${profile.friendIds.size} friend(s)!"
                }
                _uiState.update { it.copy(isSending = false, statusMessage = targetLabel) }
                onSent()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSending = false,
                        errorMessage = err.localizedMessage ?: "Upload failed."
                    )
                }
            }
        }
    }

    fun setMomentOnWidget(moment: Moment) {
        viewModelScope.launch {
            runCatching {
                WidgetUpdater.updateFromMoment(appContext, moment)
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Home screen widget updated!") }
            }
        }
    }

    fun refreshWidget() {
        viewModelScope.launch {
            if (_uiState.value.isDemoMode) {
                val first = _uiState.value.moments.firstOrNull()
                if (first != null) {
                    runCatching { WidgetUpdater.updateFromMoment(appContext, first) }
                }
                _uiState.update { it.copy(statusMessage = "Widget refreshed.") }
                return@launch
            }
            runCatching {
                WidgetUpdater.refreshFromRemote(appContext)
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Widget synced.") }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Widget refresh failed.")
                }
            }
        }
    }

    fun requestPinWidget(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            _uiState.update {
                it.copy(statusMessage = "Long-press your home screen -> Widgets -> LongLove Photo.")
            }
            return
        }
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) {
            _uiState.update {
                it.copy(statusMessage = "Long-press your home screen -> Widgets -> LongLove Photo.")
            }
            return
        }
        val provider = ComponentName(context, LongLoveWidgetReceiver::class.java)
        val launched = manager.requestPinAppWidget(provider, null, null)
        if (!launched) {
            _uiState.update {
                it.copy(statusMessage = "Long-press your home screen -> Widgets -> LongLove Photo.")
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}
