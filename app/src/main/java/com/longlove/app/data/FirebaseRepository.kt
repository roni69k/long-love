package com.longlove.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.longlove.app.model.Moment
import com.longlove.app.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random

object FirebaseRepository {

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val CODE_LENGTH = 6
    private const val MAX_UPLOAD_DIMENSION = 720
    private const val MAX_FIRESTORE_IMAGE_BYTES = 360 * 1024
    private val profileMutex = Mutex()

    fun isConfigured(context: Context): Boolean {
        return FirebaseApp.getApps(context).isNotEmpty()
    }

    private fun auth(): FirebaseAuth = FirebaseAuth.getInstance()
    private fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    fun currentUser(context: Context): FirebaseUser? {
        if (!isConfigured(context)) return null
        return auth().currentUser
    }

    fun observeAuthUser(context: Context): Flow<FirebaseUser?> {
        if (!isConfigured(context)) return flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                trySend(firebaseAuth.currentUser)
            }
            auth().addAuthStateListener(listener)
            trySend(auth().currentUser)
            awaitClose { auth().removeAuthStateListener(listener) }
        }
    }

    suspend fun signUp(
        email: String,
        password: String,
        displayName: String
    ): UserProfile {
        val cleanName = displayName.trim().ifBlank { "Lovebird" }
        val result = auth().createUserWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: error("Account creation failed.")
        user.updateProfile(
            UserProfileChangeRequest.Builder()
                .setDisplayName(cleanName)
                .build()
        ).await()
        val profile = ensureUserProfile(user, cleanName)
        syncFcmToken()
        return profile
    }

    suspend fun signIn(email: String, password: String): UserProfile {
        val result = auth().signInWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: error("Sign in failed.")
        val profile = ensureUserProfile(user, user.displayName ?: "Lovebird")
        syncFcmToken()
        return profile
    }

    @SuppressLint("DiscouragedApi")
    fun getGoogleWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) return null
        return context.getString(resId).trim().takeIf { it.isNotBlank() }
    }

    suspend fun signInWithGoogle(idToken: String): UserProfile {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val result = auth().signInWithCredential(credential).await()
        val user = result.user ?: error("Google sign-in failed.")
        val fallbackName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Lovebird"
        val profile = ensureUserProfile(user, fallbackName)
        syncFcmToken()
        return profile
    }

    suspend fun sendPasswordReset(email: String) {
        auth().sendPasswordResetEmail(email.trim()).await()
    }

    fun signOut(context: Context) {
        if (isConfigured(context)) {
            auth().signOut()
        }
    }

    suspend fun ensureUserProfile(user: FirebaseUser, fallbackName: String): UserProfile =
        profileMutex.withLock {
            val userRef = firestore().collection("users").document(user.uid)
            val snap = userRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java)
                if (existing != null && existing.inviteCode.isNotBlank()) {
                    return@withLock existing.copy(uid = user.uid)
                }
            }

            val code = generateUniqueInviteCode()
            val now = System.currentTimeMillis()
            val profile = UserProfile(
                uid = user.uid,
                displayName = user.displayName?.takeIf { it.isNotBlank() } ?: fallbackName,
                email = user.email.orEmpty(),
                inviteCode = code,
                friendIds = emptyList(),
                fcmTokens = emptyList(),
                createdAt = now
            )

            val batch = firestore().batch()
            batch.set(userRef, profile)
            batch.set(
                firestore().collection("inviteCodes").document(code),
                mapOf("uid" to user.uid, "createdAt" to now)
            )
            batch.commit().await()
            profile
        }

    private suspend fun generateUniqueInviteCode(): String {
        repeat(8) {
            val candidate = buildString(CODE_LENGTH) {
                repeat(CODE_LENGTH) {
                    append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)])
                }
            }
            val exists = firestore().collection("inviteCodes").document(candidate).get().await().exists()
            if (!exists) return candidate
        }
        return UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
    }

    fun observeUserProfile(context: Context, uid: String): Flow<UserProfile?> {
        if (!isConfigured(context) || uid.isBlank()) return flowOf(null)
        return callbackFlow {
            val registration = firestore().collection("users").document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    runCatching {
                        snapshot?.toObject(UserProfile::class.java)?.copy(uid = uid)
                    }.onSuccess { trySend(it) }.onFailure { close(it) }
                }
            awaitClose { registration.remove() }
        }
    }

    suspend fun fetchFriends(friendIds: List<String>): List<UserProfile> {
        if (friendIds.isEmpty()) return emptyList()
        return friendIds.distinct().mapNotNull { id ->
            val doc = firestore().collection("users").document(id).get().await()
            doc.toObject(UserProfile::class.java)?.copy(uid = doc.id)
        }
    }

    suspend fun connectByInviteCode(currentUid: String, rawCode: String): UserProfile {
        val code = rawCode.trim().uppercase()
        require(code.length >= 4) { "Please enter a valid invite code." }

        val codeDoc = firestore().collection("inviteCodes").document(code).get().await()
        val targetUid = codeDoc.getString("uid")
            ?: error("No user found with invite code $code.")
        require(targetUid != currentUid) { "That is your own invite code." }

        val targetDoc = firestore().collection("users").document(targetUid).get().await()
        val targetProfile = targetDoc.toObject(UserProfile::class.java)?.copy(uid = targetUid)
            ?: error("Friend profile could not be loaded.")

        val batch = firestore().batch()
        batch.update(
            firestore().collection("users").document(currentUid),
            "friendIds",
            FieldValue.arrayUnion(targetUid)
        )
        batch.update(
            firestore().collection("users").document(targetUid),
            "friendIds",
            FieldValue.arrayUnion(currentUid)
        )
        batch.commit().await()
        return targetProfile
    }

    suspend fun syncFcmToken() {
        val user = auth().currentUser ?: return
        runCatching {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isNotBlank()) {
                saveFcmToken(user.uid, token)
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun saveFcmToken(uid: String, token: String) {
        if (uid.isBlank() || token.isBlank()) return
        firestore().collection("users").document(uid)
            .update("fcmTokens", FieldValue.arrayUnion(token))
            .await()
    }

    fun observeMoments(context: Context, uid: String): Flow<List<Moment>> {
        if (!isConfigured(context) || uid.isBlank()) return flowOf(emptyList())
        return callbackFlow {
            val registration = firestore().collection("moments")
                .whereArrayContains("participantIds", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    runCatching {
                        snapshot.documents
                            .mapNotNull { doc -> doc.toObject(Moment::class.java)?.copy(id = doc.id) }
                            .sortedByDescending { it.createdAt }
                            .take(30)
                    }.onSuccess { trySend(it) }.onFailure { close(it) }
                }
            awaitClose { registration.remove() }
        }
    }

    suspend fun fetchLatestMomentForWidget(context: Context): Moment? {
        if (!isConfigured(context)) return null
        val uid = auth().currentUser?.uid ?: return null
        val snapshot = firestore().collection("moments")
            .whereArrayContains("participantIds", uid)
            .get()
            .await()

        val moments = snapshot.documents
            .mapNotNull { doc -> doc.toObject(Moment::class.java)?.copy(id = doc.id) }
            .sortedByDescending { it.createdAt }
        return moments.firstOrNull { it.senderId != uid } ?: moments.firstOrNull()
    }

    suspend fun sendMoment(
        context: Context,
        imageUri: Uri,
        caption: String,
        profile: UserProfile
    ): Moment {
        val jpegBytes = prepareCompressedJpeg(context, imageUri)
        val momentId = UUID.randomUUID().toString()
        val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val imageDataUrl = "data:image/jpeg;base64,$encoded"

        val recipients = profile.friendIds.distinct().filter { it != profile.uid }
        val participants = (recipients + profile.uid).distinct()
        val moment = Moment(
            id = momentId,
            senderId = profile.uid,
            senderName = profile.displayName.ifBlank { "Someone" },
            recipientIds = recipients,
            participantIds = participants,
            imageUrl = imageDataUrl,
            caption = caption.trim().take(80),
            createdAt = System.currentTimeMillis()
        )

        firestore().collection("moments").document(momentId).set(moment).await()
        return moment
    }

    private suspend fun prepareCompressedJpeg(context: Context, uri: Uri): ByteArray =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val orientation = resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            val maxSide = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > MAX_UPLOAD_DIMENSION * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: error("Could not read selected image.")

            val oriented = applyExifOrientation(decoded, orientation)
            if (oriented !== decoded) decoded.recycle()

            val scaled = scaleDownIfNeeded(oriented, MAX_UPLOAD_DIMENSION)
            if (scaled !== oriented) oriented.recycle()

            val out = ByteArrayOutputStream()
            for (quality in listOf(80, 68, 56, 44)) {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (out.size() <= MAX_FIRESTORE_IMAGE_BYTES) break
            }
            scaled.recycle()
            out.toByteArray()
        }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }
}

