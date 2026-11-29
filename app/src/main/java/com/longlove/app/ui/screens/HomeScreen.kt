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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.longlove.app.model.Moment
import com.longlove.app.ui.LongLoveUiState
import com.longlove.app.ui.theme.BgDark
import com.longlove.app.ui.theme.GlassBorder
import com.longlove.app.ui.theme.NeonBackdrop
import com.longlove.app.ui.theme.NeonBorderBrush
import com.longlove.app.ui.theme.NeonCyan
import com.longlove.app.ui.theme.NeonGradientBrush
import com.longlove.app.ui.theme.NeonPink
import com.longlove.app.ui.theme.SurfaceElevatedGlass
import com.longlove.app.ui.theme.SurfaceGlass
import com.longlove.app.ui.theme.TextSecondary
import java.io.File

@Composable
fun HomeScreen(
    uiState: LongLoveUiState,
    onSendMoment: (Uri, String, () -> Unit) -> Unit,
    onConnectCode: (String) -> Unit,
    onPinWidget: () -> Unit,
    onRefreshWidget: () -> Unit,
    onSetMomentOnWidget: (Moment) -> Unit,
    onSignOut: () -> Unit,
    onClearMessages: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showFriendsSheet by remember { mutableStateOf(false) }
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
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    TopHeaderBar(
                        friendCount = uiState.friends.size,
                        inviteCode = uiState.profile?.inviteCode.orEmpty(),
                        onFriendsClick = { showFriendsSheet = true },
                        onPinWidget = onPinWidget,
                        onRefreshWidget = onRefreshWidget,
                        onSignOut = onSignOut
                    )
                }

                item {
                    if (capturedUri != null) {
                        CapturedPhotoComposer(
                            photoUri = capturedUri!!,
                            caption = caption,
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
                            onPhotoCaptured = { uri -> capturedUri = uri }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Moments",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap any photo to show on widget",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                if (uiState.moments.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, GlassBorder, RoundedCornerShape(22.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No moments yet",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Snap a photo above or connect with your partner using your invite code.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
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
            }
        }
    }

    if (showFriendsSheet) {
        FriendsSheet(
            profile = uiState.profile,
            friends = uiState.friends,
            isPairingBusy = uiState.isPairingBusy,
            onConnectCode = onConnectCode,
            onDismiss = { showFriendsSheet = false }
        )
    }
}

@Composable
private fun TopHeaderBar(
    friendCount: Int,
    inviteCode: String,
    onFriendsClick: () -> Unit,
    onPinWidget: () -> Unit,
    onRefreshWidget: () -> Unit,
    onSignOut: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(SurfaceElevatedGlass)
                .border(1.dp, NeonBorderBrush, RoundedCornerShape(50))
                .clickable(onClick = onFriendsClick)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Group,
                contentDescription = "Friends",
                tint = NeonCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = buildString {
                    append(if (friendCount == 0) "Add Friend" else "$friendCount Friends")
                    if (inviteCode.isNotBlank()) append(" • $inviteCode")
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPinWidget) {
                Icon(
                    imageVector = Icons.Rounded.AddToHomeScreen,
                    contentDescription = "Add Home Screen Widget",
                    tint = NeonCyan
                )
            }
            IconButton(onClick = onRefreshWidget) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh Widget"
                )
            }
            IconButton(onClick = onSignOut) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = "Sign Out"
                )
            }
        }
    }
}

@Composable
private fun CameraSnapCard(
    hasCameraPermission: Boolean,
    lensFacing: Int,
    flashEnabled: Boolean,
    onRequestCamera: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleFlash: () -> Unit,
    onOpenGallery: () -> Unit,
    onPhotoCaptured: (Uri) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(36.dp))
                .background(SurfaceGlass)
                .border(2.dp, NeonBorderBrush, RoundedCornerShape(36.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                val previewView = remember { PreviewView(context) }

                DisposableEffect(lifecycleOwner, lensFacing) {
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    val executor = ContextCompat.getMainExecutor(context)
                    val listener = Runnable {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().apply {
                            surfaceProvider = previewView.surfaceProvider
                        }
                        val selector = CameraSelector.Builder()
                            .requireLensFacing(lensFacing)
                            .build()

                        runCatching {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                imageCapture
                            )
                        }
                    }
                    cameraProviderFuture.addListener(listener, executor)

                    onDispose {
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

                IconButton(
                    onClick = onToggleFlash,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .clip(CircleShape)
                        .background(Color(0x77090C1C))
                ) {
                    Icon(
                        imageVector = if (flashEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "Toggle flash",
                        tint = if (flashEnabled) NeonCyan else Color.White
                    )
                }
            } else {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Camera permission lets you snap live moments",
                        color = TextSecondary
                    )
                    Button(
                        onClick = onRequestCamera,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(NeonGradientBrush)
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Text("Enable Camera", color = BgDark, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        // Camera controls row (Gallery | Neon Shutter | Flip)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onOpenGallery,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(SurfaceElevatedGlass)
                    .border(1.dp, GlassBorder, CircleShape)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick from gallery", tint = NeonCyan)
            }

            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .border(4.dp, NeonGradientBrush, CircleShape)
                    .padding(7.dp)
                    .clip(CircleShape)
                    .background(if (hasCameraPermission) Color.White else SurfaceElevatedGlass)
                    .clickable(enabled = hasCameraPermission) {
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
                                    // Handled gracefully by keeping camera open
                                }
                            }
                        )
                    }
            )

            IconButton(
                onClick = onToggleCamera,
                enabled = hasCameraPermission,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(SurfaceElevatedGlass)
                    .border(1.dp, GlassBorder, CircleShape)
            ) {
                Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch camera", tint = NeonPink)
            }
        }
    }
}

@Composable
private fun CapturedPhotoComposer(
    photoUri: Uri,
    caption: String,
    isSending: Boolean,
    onCaptionChange: (String) -> Unit,
    onRetake: () -> Unit,
    onSend: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(36.dp))
                .background(SurfaceGlass)
                .border(2.dp, NeonBorderBrush, RoundedCornerShape(36.dp))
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
                    .clip(CircleShape)
                    .background(Color(0x88090C1C))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Retake", tint = Color.White)
            }
        }

        OutlinedTextField(
            value = caption,
            onValueChange = onCaptionChange,
            placeholder = { Text("Add a caption...") },
            singleLine = true,
            enabled = !isSending,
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
                Text("Retake")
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
                        .background(NeonGradientBrush),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            color = BgDark,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = BgDark)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send to Widget", color = BgDark, fontWeight = FontWeight.ExtraBold)
                        }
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
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NeonBorderBrush, RoundedCornerShape(24.dp))
            .clickable(onClick = onShowOnWidget)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.1f)
        ) {
            val imageModel: Any = remember(moment.imageUrl) {
                if (moment.imageUrl.startsWith("data:image/") && moment.imageUrl.contains("base64,")) {
                    Base64.decode(moment.imageUrl.substringAfter("base64,"), Base64.DEFAULT)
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC060711))
                        )
                    )
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isMine) "You" else moment.senderName,
                            color = if (isMine) NeonPink else NeonCyan,
                            fontWeight = FontWeight.Bold
                        )
                        if (moment.caption.isNotBlank()) {
                            Text(
                                text = moment.caption,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            text = DateUtils.getRelativeTimeSpanString(
                                moment.createdAt,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS
                            ).toString(),
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = "Show on widget",
                        tint = NeonCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
