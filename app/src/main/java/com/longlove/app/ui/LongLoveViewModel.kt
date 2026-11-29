package com.longlove.app.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.longlove.app.data.FirebaseRepository
import com.longlove.app.model.Moment
import com.longlove.app.model.UserProfile
import com.longlove.app.sync.WidgetStorage
import com.longlove.app.sync.WidgetUpdater
import com.longlove.app.widget.LongLoveWidgetReceiver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LongLoveUiState(
    val isFirebaseConfigured: Boolean = true,
    val isSignedIn: Boolean = false,
    val isAuthBusy: Boolean = false,
    val isGoogleBusy: Boolean = false,
    val isSending: Boolean = false,
    val isPairingBusy: Boolean = false,
    val removingFriendId: String? = null,
    val isProfileBusy: Boolean = false,
    val profile: UserProfile? = null,
    val friends: List<UserProfile> = emptyList(),
    val moments: List<Moment> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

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

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeAuthAndData() {
        viewModelScope.launch {
            FirebaseRepository.observeAuthUser(appContext)
                .distinctUntilChangedBy { it?.uid }
                .collectLatest { user ->
                    _uiState.update {
                        it.copy(isSignedIn = user != null, profile = null,
                            friends = emptyList(), moments = emptyList())
                    }
                    if (user == null) {
                        WidgetStorage.clear(appContext)
                        runCatching { WidgetUpdater.redraw(appContext) }
                            .onFailure(::reportSyncFailure)
                        return@collectLatest
                    }
                    // Every task below belongs to this login and is cancelled
                    // before the next account starts loading data.
                    coroutineScope {
                        launch {
                            runCatching {
                                val fallback = user.displayName?.takeIf { it.isNotBlank() }
                                    ?: user.email?.substringBefore("@") ?: "Lovebird"
                                FirebaseRepository.ensureUserProfile(user, fallback)
                                FirebaseRepository.syncFcmToken()
                            }.onFailure(::reportSyncFailure)
                        }
                        launch {
                            FirebaseRepository.observeUserProfile(appContext, user.uid)
                                .catch { reportSyncFailure(it) }
                                .collectLatest { profile ->
                                    _uiState.update { it.copy(profile = profile) }
                                }
                        }
                        launch {
                            _uiState
                                .map { it.profile?.friendIds.orEmpty() }
                                .distinctUntilChanged()
                                .flatMapLatest {
                                    FirebaseRepository.observeFriends(appContext, user.uid, it)
                                }
                                .catch { reportSyncFailure(it) }
                                .collectLatest { friends ->
                                    _uiState.update { it.copy(friends = friends) }
                                }
                        }
                        launch {
                            FirebaseRepository.observeMoments(appContext, user.uid)
                                .catch { reportSyncFailure(it) }
                                .collectLatest { moments ->
                                    _uiState.update { it.copy(moments = moments) }
                                    val target = moments.firstOrNull { it.senderId != user.uid }
                                        ?: moments.firstOrNull()
                                    if (target != null) {
                                        runCatching { WidgetUpdater.updateFromMoment(appContext, target) }
                                            .onFailure(::reportSyncFailure)
                                    }
                                }
                        }
                    }
                }
        }
    }

    private fun reportSyncFailure(error: Throwable) {
        if (error is CancellationException) throw error
        _uiState.update {
            it.copy(errorMessage = error.localizedMessage ?: "Could not sync your account. Please try again.")
        }
    }

    fun signIn(email: String, password: String) {
        if (!FirebaseRepository.isConfigured(appContext)) {
            _uiState.update {
                it.copy(errorMessage = "Cloud service is not linked in this build yet. Add app/google-services.json and rebuild.")
            }
            return
        }
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your email and password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, errorMessage = null, statusMessage = null) }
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
        if (!FirebaseRepository.isConfigured(appContext)) {
            _uiState.update {
                it.copy(errorMessage = "Cloud service is not linked in this build yet. Add app/google-services.json and rebuild.")
            }
            return
        }
        if (email.isBlank() || password.length < 6) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid email and password (at least 6 characters).")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, errorMessage = null, statusMessage = null) }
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

    fun signInWithGoogle(activityContext: Context) {
        if (!FirebaseRepository.isConfigured(appContext)) {
            _uiState.update {
                it.copy(errorMessage = "Cloud service is not linked in this build yet. Add app/google-services.json and rebuild.")
            }
            return
        }
        val webClientId = FirebaseRepository.getGoogleWebClientId(appContext)
        if (webClientId.isNullOrBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Google Sign-In needs to be enabled in Firebase Console with your app's SHA-1 and updated google-services.json.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isGoogleBusy = true, errorMessage = null, statusMessage = null) }
            try {
                val credentialManager = CredentialManager.create(activityContext)
                val googleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleOption)
                    .build()

                val result = credentialManager.getCredential(
                    context = activityContext,
                    request = request
                )

                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    FirebaseRepository.signInWithGoogle(googleCredential.idToken)
                    _uiState.update { it.copy(isGoogleBusy = false) }
                } else {
                    _uiState.update {
                        it.copy(
                            isGoogleBusy = false,
                            errorMessage = "Unsupported credential returned by Google."
                        )
                    }
                }
            } catch (_: GetCredentialCancellationException) {
                _uiState.update { it.copy(isGoogleBusy = false) }
            } catch (_: NoCredentialException) {
                _uiState.update {
                    it.copy(
                        isGoogleBusy = false,
                        errorMessage = "No Google account found on this device."
                    )
                }
            } catch (err: GetCredentialException) {
                _uiState.update {
                    it.copy(
                        isGoogleBusy = false,
                        errorMessage = err.localizedMessage ?: "Google sign-in failed."
                    )
                }
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        isGoogleBusy = false,
                        errorMessage = err.localizedMessage ?: "Google sign-in failed."
                    )
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (!FirebaseRepository.isConfigured(appContext)) {
            _uiState.update {
                it.copy(errorMessage = "Cloud service is not linked in this build yet. Add app/google-services.json and rebuild.")
            }
            return
        }
        if (email.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your email address first to reset your password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, errorMessage = null, statusMessage = null) }
            runCatching {
                FirebaseRepository.sendPasswordReset(email)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isAuthBusy = false,
                        statusMessage = "Password reset link sent to ${email.trim()}."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAuthBusy = false,
                        errorMessage = err.localizedMessage ?: "Could not send reset email."
                    )
                }
            }
        }
    }

    fun signOut() {
        FirebaseRepository.signOut(appContext)
        viewModelScope.launch {
            runCatching {
                CredentialManager.create(appContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        }
        WidgetStorage.clear(appContext)
        viewModelScope.launch {
            runCatching { WidgetUpdater.redraw(appContext) }.onFailure(::reportSyncFailure)
        }
        _uiState.update {
            it.copy(
                isSignedIn = false,
                profile = null,
                friends = emptyList(),
                moments = emptyList(),
                statusMessage = null,
                errorMessage = null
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

    fun removeFriend(friend: UserProfile) {
        val current = _uiState.value
        val uid = current.profile?.uid ?: return
        if (friend.uid.isBlank() || current.removingFriendId != null) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    removingFriendId = friend.uid,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            runCatching {
                FirebaseRepository.unfriend(uid, friend.uid)
            }.onSuccess {
                _uiState.update { state ->
                    state.copy(
                        removingFriendId = null,
                        profile = state.profile?.copy(
                            friendIds = state.profile.friendIds.filterNot { it == friend.uid }
                        ),
                        friends = state.friends.filterNot { it.uid == friend.uid },
                        statusMessage = "Removed ${friend.displayName.ifBlank { "friend" }} from your circle."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        removingFriendId = null,
                        errorMessage = error.localizedMessage ?: "Could not remove this friend."
                    )
                }
            }
        }
    }

    fun updateProfile(
        displayName: String,
        photoUri: Uri?,
        removePhoto: Boolean,
        onSaved: () -> Unit
    ) {
        val uid = _uiState.value.profile?.uid ?: return
        if (_uiState.value.isProfileBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isProfileBusy = true, errorMessage = null, statusMessage = null)
            }
            runCatching {
                FirebaseRepository.updateProfile(
                    context = appContext,
                    uid = uid,
                    displayName = displayName,
                    photoUri = photoUri,
                    removePhoto = removePhoto
                )
            }.onSuccess { savedProfile ->
                _uiState.update {
                    it.copy(
                        isProfileBusy = false,
                        profile = savedProfile,
                        statusMessage = "Profile updated."
                    )
                }
                onSaved()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isProfileBusy = false,
                        errorMessage = error.localizedMessage ?: "Could not update your profile."
                    )
                }
            }
        }
    }

    fun sendMoment(imageUri: Uri, caption: String, onSent: () -> Unit) {
        val current = _uiState.value
        val profile = current.profile ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, errorMessage = null, statusMessage = null) }
            runCatching {
                FirebaseRepository.sendMoment(appContext, imageUri, caption, profile)
            }.onSuccess {
                val targetLabel = if (profile.friendIds.isEmpty()) {
                    "Saved! Add a friend in your circle so it shows on their widget."
                } else {
                    "Sent live to ${profile.friendIds.size} friend(s)!"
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
                WidgetUpdater.updateFromMoment(appContext, moment, allowOlder = true)
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Home screen widget updated!") }
            }.onFailure(::reportSyncFailure)
        }
    }

    fun refreshWidget() {
        viewModelScope.launch {
            runCatching {
                WidgetUpdater.refreshFromRemote(appContext)
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Widget synced over internet.") }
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
