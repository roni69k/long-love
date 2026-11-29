package com.longlove.app.ui.screens

import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.longlove.app.model.UserProfile
import com.longlove.app.ui.theme.CoralAccent
import com.longlove.app.ui.theme.GlassBorderStrong
import com.longlove.app.ui.theme.RoseCoralGradientBrush
import com.longlove.app.ui.theme.TextPrimary
import com.longlove.app.ui.theme.TextSecondary
import com.longlove.app.ui.theme.velvetTextFieldColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    profile: UserProfile?,
    isSaving: Boolean,
    onSave: (String, Uri?, Boolean, () -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var displayName by remember(profile?.uid) {
        mutableStateOf(profile?.displayName.orEmpty())
    }
    var selectedPhoto by remember(profile?.uid) { mutableStateOf<Uri?>(null) }
    var removePhoto by remember(profile?.uid) { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedPhoto = uri
            removePhoto = false
        }
    }

    val storedPhoto = profile?.profilePhotoUrl.orEmpty()
    val photoModel = remember(selectedPhoto, storedPhoto, removePhoto) {
        when {
            selectedPhoto != null -> selectedPhoto
            removePhoto || storedPhoto.isBlank() -> null
            storedPhoto.startsWith("data:image/") && storedPhoto.contains("base64,") -> {
                runCatching {
                    Base64.decode(storedPhoto.substringAfter("base64,"), Base64.DEFAULT)
                }.getOrNull()
            }
            else -> storedPhoto
        }
    }
    val cleanName = displayName.trim()
    val changed = cleanName != profile?.displayName.orEmpty() || selectedPhoto != null || removePhoto

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = Color(0xF50E0C17)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Your Profile",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary
            )
            Text(
                text = "Your name and photo appear in your friends' circles.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .background(RoseCoralGradientBrush)
                    .border(2.dp, GlassBorderStrong, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (photoModel != null) {
                    AsyncImage(
                        model = photoModel,
                        contentDescription = "Profile picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(112.dp).clip(CircleShape)
                    )
                } else {
                    Text(
                        text = cleanName.firstOrNull()?.uppercase() ?: "L",
                        color = Color.White,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isSaving
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Change photo")
                }
                if (photoModel != null) {
                    TextButton(
                        onClick = {
                            selectedPhoto = null
                            removePhoto = true
                        },
                        enabled = !isSaving
                    ) {
                        Text("Remove", color = CoralAccent)
                    }
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(40) },
                label = { Text("Display name") },
                singleLine = true,
                enabled = !isSaving,
                colors = velvetTextFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (!profile?.email.isNullOrBlank()) {
                Text(
                    text = profile.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Button(
                onClick = {
                    onSave(cleanName, selectedPhoto, removePhoto, onDismiss)
                },
                enabled = !isSaving && changed && cleanName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(RoseCoralGradientBrush),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text("Save profile", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Sign out")
            }
        }
    }
}
