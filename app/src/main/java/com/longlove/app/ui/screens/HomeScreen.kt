package com.longlove.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.text.format.DateUtils
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.longlove.app.model.Moment
import com.longlove.app.model.UserProfile
import com.longlove.app.ui.LongLoveUiState
import com.longlove.app.ui.theme.ChampagneGold
import com.longlove.app.ui.theme.CoralAccent
import com.longlove.app.ui.theme.GlassBorder
import com.longlove.app.ui.theme.GlassBorderStrong
import com.longlove.app.ui.theme.LongLoveLogoMark
import com.longlove.app.ui.theme.MintLive
import com.longlove.app.ui.theme.NeonBackdrop
import com.longlove.app.ui.theme.RoseCoralGradientBrush
import com.longlove.app.ui.theme.RosePrimary
import com.longlove.app.ui.theme.SurfaceElevatedGlass
import com.longlove.app.ui.theme.SurfaceGlass
import com.longlove.app.ui.theme.TextMuted
import com.longlove.app.ui.theme.TextPrimary
import com.longlove.app.ui.theme.TextSecondary
import com.longlove.app.ui.theme.animatedRoseBorder
import com.longlove.app.ui.theme.velvetTextFieldColors
import java.io.File

@Composable
fun HomeScreen(
    uiState: LongLoveUiState,
    onSendMoment: (Uri, String, () -> Unit) -> Unit,
    onConnectCode: (String) -> Unit,
    onRemoveFriend: (UserProfile) -> Unit,
    onUpdateProfile: (String, Uri?, Boolean, () -> Unit) -> Unit,
    onPinWidget: () -> Unit,
    onRefreshWidget: () -> Unit,
    onSetMomentOnWidget: (Moment) -> Unit,
    onSignOut: () -> Unit,
    onClearMessages: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showFriendsSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var caption by remember { mutableStateOf("") }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashEnabled by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            capturedUri = uri
        }
    }

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        val message = uiState.errorMessage ?: uiState.statusMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            onClearMessages()
        }
    }

    NeonBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    TopHeaderBar(
                        profile = uiState.profile,
                        friendCount = uiState.friends.size,
                        inviteCode = uiState.profile?.inviteCode.orEmpty(),
                        onFriendsClick = { showFriendsSheet = true },
                        onPinWidget = onPinWidget,
                        onRefreshWidget = onRefreshWidget,
                        onProfileClick = { showProfileSheet = true }
                    )
                }

                item {
                    if (capturedUri != null) {
                        CapturedPhotoComposer(
                            photoUri = capturedUri!!,
                            caption = caption,
                            friendCount = uiState.friends.size,
                            isSending = uiState.isSending,
                            onCaptionChange = { caption = it.take(80) },
                            onRetake = {
                                capturedUri = null
                                caption = ""
                            },
                            onSend = {
                                onSendMoment(capturedUri!!, caption) {
                                    capturedUri = null
                                    caption = ""
                                }
                            }
                        )
                    } else {
                        CameraSnapCard(
                            hasCameraPermission = hasCameraPermission,
                            lensFacing = lensFacing,
                            flashEnabled = flashEnabled,
                            friendCount = uiState.friends.size,
                            onRequestCamera = {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            onToggleCamera = {
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else {
                                    CameraSelector.LENS_FACING_BACK
                                }
                            },
                            onToggleFlash = { flashEnabled = !flashEnabled },
                            onOpenGallery = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPhotoCaptured = { uri -> capturedUri = uri },
                            onOpenCircle = { showFriendsSheet = true }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Recent Moments",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            if (uiState.moments.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(SurfaceElevatedGlass)
                                        .border(1.dp, GlassBorder, RoundedCornerShape(50))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${uiState.moments.size}",
                                        color = CoralAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Tap card to pin",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }
                }

                if (uiState.moments.isEmpty()) {
                    item {
                        EmptyMomentsCard(
                            friendCount = uiState.friends.size,
                            onPairClick = { showFriendsSheet = true }
                        )
                    }
                } else {
                    items(uiState.moments, key = { it.id }) { moment ->
                        MomentHistoryCard(
                            moment = moment,
                            isMine = moment.senderId == uiState.profile?.uid,
                            onShowOnWidget = { onSetMomentOnWidget(moment) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }

    if (showFriendsSheet) {
        FriendsSheet(
            profile = uiState.profile,
            friends = uiState.friends,
            isPairingBusy = uiState.isPairingBusy,
            removingFriendId = uiState.removingFriendId,
            onConnectCode = onConnectCode,
            onRemoveFriend = onRemoveFriend,
            onDismiss = { showFriendsSheet = false }
        )
    }
    if (showProfileSheet) {
        ProfileSheet(
            profile = uiState.profile,
            isSaving = uiState.isProfileBusy,
            onSave = onUpdateProfile,
            onSignOut = {
                showProfileSheet = false
                onSignOut()
            },
            onDismiss = { if (!uiState.isProfileBusy) showProfileSheet = false }
        )
    }
}

@Composable
private fun TopHeaderBar(
    profile: UserProfile?,
    friendCount: Int,
    inviteCode: String,
    onFriendsClick: () -> Unit,
    onPinWidget: () -> Unit,
    onRefreshWidget: () -> Unit,
    onProfileClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(SurfaceGlass)
            .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            LongLoveLogoMark(size = 36.dp, cornerRadius = 11.dp)

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceElevatedGlass)
                    .border(1.dp, GlassBorderStrong, RoundedCornerShape(50))
                    .clickable(onClick = onFriendsClick)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (friendCount > 0) MintLive else CoralAccent)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = "Circle",
                    tint = TextPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = buildString {
                        append(if (friendCount == 0) "Pair" else "$friendCount")
                        if (inviteCode.isNotBlank()) append(" • $inviteCode")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HeaderIconPill(
                icon = Icons.AutoMirrored.Rounded.AddToHomeScreen,
                contentDescription = "Add Home Screen Widget",
                tint = ChampagneGold,
                onClick = onPinWidget
            )
            HeaderIconPill(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Sync Widget",
                tint = TextPrimary,
                onClick = onRefreshWidget
            )
            HeaderProfilePill(profile = profile, onClick = onProfileClick)
        }
    }
}

@Composable
private fun HeaderProfilePill(profile: UserProfile?, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(SurfaceElevatedGlass)
            .border(1.dp, GlassBorder, CircleShape)
    ) {
        val model = remember(profile?.profilePhotoUrl) {
            profileImageModel(profile?.profilePhotoUrl.orEmpty())
        }
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = "Open profile",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = "Open profile",
                tint = TextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private fun profileImageModel(photoUrl: String): Any? {
    if (photoUrl.isBlank()) return null
    return if (photoUrl.startsWith("data:image/") && photoUrl.contains("base64,")) {
        runCatching {
            Base64.decode(photoUrl.substringAfter("base64,"), Base64.DEFAULT)
        }.getOrNull()
    } else {
        photoUrl
    }
}

@Composable
private fun HeaderIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(SurfaceElevatedGlass)
            .border(1.dp, GlassBorder, CircleShape)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun CameraSnapCard(
    hasCameraPermission: Boolean,
    lensFacing: Int,
    flashEnabled: Boolean,
    friendCount: Int,
    onRequestCamera: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleFlash: () -> Unit,
    onOpenGallery: () -> Unit,
    onPhotoCaptured: (Uri) -> Unit,
    onOpenCircle: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraReady by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    LaunchedEffect(flashEnabled) {
        imageCapture.flashMode = if (flashEnabled) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(34.dp))
                .background(SurfaceGlass)
                .animatedRoseBorder(cornerRadius = 34.dp, strokeWidth = 1.6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                val previewView = remember { PreviewView(context) }

                DisposableEffect(lifecycleOwner, lensFacing) {
                    var disposed = false
                    cameraReady = false
                    cameraError = null
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    val executor = ContextCompat.getMainExecutor(context)
                    val listener = Runnable {
                        if (disposed) return@Runnable
                        runCatching {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().apply {
                                surfaceProvider = previewView.surfaceProvider
                            }
                            val selector = CameraSelector.Builder()
                                .requireLensFacing(lensFacing)
                                .build()

                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                imageCapture
                            )
                            cameraReady = true
                        }.onFailure {
                            cameraError = "Camera unavailable. Try switching cameras or choose a photo from your gallery."
                        }
                    }
                    cameraProviderFuture.addListener(listener, executor)

                    onDispose {
                        disposed = true
                        cameraReady = false
                        runCatching {
                            if (cameraProviderFuture.isDone) {
                                cameraProviderFuture.get().unbindAll()
                            }
                        }
                    }
                }

                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                // Top viewfinder overlay controls
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleFlash,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0x8C080610))
                            .border(1.dp, GlassBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (flashEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = "Toggle flash",
                            tint = if (flashEnabled) ChampagneGold else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x8C080610))
                            .border(1.dp, GlassBorder, RoundedCornerShape(50))
                            .clickable(onClick = onOpenCircle)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (friendCount > 0) MintLive else RosePrimary)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (friendCount > 0) "LIVE • $friendCount IN CIRCLE" else "TAP TO PAIR CIRCLE",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(SurfaceElevatedGlass)
                            .border(1.dp, GlassBorderStrong, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = CoralAccent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "Snap live moments",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Allow camera access to capture and send photos straight to your partner's home screen.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRequestCamera,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(RoseCoralGradientBrush)
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                        ) {
                            Text("Enable Camera", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Camera controls row (Gallery | Shutter | Flip)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onOpenGallery,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(SurfaceElevatedGlass)
                    .border(1.dp, GlassBorderStrong, CircleShape)
            ) {
                Icon(
                    Icons.Rounded.PhotoLibrary,
                    contentDescription = "Pick from gallery",
                    tint = ChampagneGold,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(82.dp)
                    .clip(CircleShape)
                    .border(3.5.dp, RoseCoralGradientBrush, CircleShape)
                    .padding(7.dp)
                    .clip(CircleShape)
                    .background(if (hasCameraPermission) Color.White else SurfaceElevatedGlass)
                    .clickable(enabled = hasCameraPermission && cameraReady) {
                        val file = File(context.cacheDir, "snap_${System.currentTimeMillis()}.jpg")
                        val options = ImageCapture.OutputFileOptions.Builder(file).build()
                        imageCapture.takePicture(
                            options,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    onPhotoCaptured(Uri.fromFile(file))
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    file.delete()
                                    cameraError = "Could not capture the photo. Please try again."
                                }
                            }
                        )
                    }
            )

            IconButton(
                onClick = onToggleCamera,
                enabled = hasCameraPermission,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(SurfaceElevatedGlass)
                    .border(1.dp, GlassBorderStrong, CircleShape)
            ) {
                Icon(
                    Icons.Rounded.Cameraswitch,
                    contentDescription = "Switch camera",
                    tint = CoralAccent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        cameraError?.let { message ->
            Text(text = message, color = TextSecondary, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun CapturedPhotoComposer(
    photoUri: Uri,
    caption: String,
    friendCount: Int,
    isSending: Boolean,
    onCaptionChange: (String) -> Unit,
    onRetake: () -> Unit,
    onSend: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(34.dp))
                .background(SurfaceGlass)
                .animatedRoseBorder(cornerRadius = 34.dp, strokeWidth = 1.6.dp)
        ) {
            AsyncImage(
                model = photoUri,
                contentDescription = "Captured photo preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            IconButton(
                onClick = onRetake,
                enabled = !isSending,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x99080610))
                    .border(1.dp, GlassBorder, CircleShape)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Retake", tint = Color.White)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x99080610))
                    .border(1.dp, GlassBorder, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (friendCount > 0) "To $friendCount in circle" else "Ready to save",
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        OutlinedTextField(
            value = caption,
            onValueChange = onCaptionChange,
            placeholder = { Text("Add a sweet note...") },
            singleLine = true,
            enabled = !isSending,
            colors = velvetTextFieldColors(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onRetake,
                enabled = !isSending,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text("Retake", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onSend,
                enabled = !isSending,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(2f)
                    .height(52.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(RoseCoralGradientBrush),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Send Live",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMomentsCard(
    friendCount: Int,
    onPairClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
        shape = RoundedCornerShape(26.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GlassBorder, RoundedCornerShape(26.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SurfaceElevatedGlass)
                    .border(1.dp, GlassBorderStrong, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = RosePrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = "No moments yet",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = if (friendCount == 0) {
                    "Pair with your partner or close friends using your 6-character code, then snap your first live photo."
                } else {
                    "Snap a photo above to send it straight to your circle's home screen widget."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            if (friendCount == 0) {
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = onPairClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(RoseCoralGradientBrush)
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Open Circle & Invite Code",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MomentHistoryCard(
    moment: Moment,
    isMine: Boolean,
    onShowOnWidget: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GlassBorderStrong, RoundedCornerShape(28.dp))
            .clickable(onClick = onShowOnWidget)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.05f)
        ) {
            val imageModel: Any = remember(moment.imageUrl) {
                if (moment.imageUrl.startsWith("data:image/") && moment.imageUrl.contains("base64,")) {
                    runCatching {
                        Base64.decode(moment.imageUrl.substringAfter("base64,"), Base64.DEFAULT)
                    }.getOrDefault(byteArrayOf())
                } else {
                    moment.imageUrl
                }
            }
            AsyncImage(
                model = imageModel,
                contentDescription = "Moment from ${moment.senderName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Bottom gradient scrim for legible captions
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xDC07060C))
                        )
                    )
            )

            // Floating frosted metadata footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val senderDisplay = if (isMine) "You" else moment.senderName.ifBlank { "Partner" }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(RoseCoralGradientBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = senderDisplay.firstOrNull()?.uppercase() ?: "L",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = senderDisplay,
                                color = if (isMine) CoralAccent else ChampagneGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "• ${
                                    DateUtils.getRelativeTimeSpanString(
                                        moment.createdAt,
                                        System.currentTimeMillis(),
                                        DateUtils.MINUTE_IN_MILLIS
                                    )
                                }",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        if (moment.caption.isNotBlank()) {
                            Text(
                                text = moment.caption,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x99151221))
                        .border(1.dp, GlassBorderStrong, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = "Pin to widget",
                        tint = ChampagneGold,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Pin",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
