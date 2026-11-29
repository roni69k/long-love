package com.longlove.app.ui.screens

import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.longlove.app.model.UserProfile
import com.longlove.app.ui.theme.ChampagneGold
import com.longlove.app.ui.theme.CoralAccent
import com.longlove.app.ui.theme.GlassBorderStrong
import com.longlove.app.ui.theme.LiquidGlassIconButton
import com.longlove.app.ui.theme.MintLive
import com.longlove.app.ui.theme.RoseCoralGradientBrush
import com.longlove.app.ui.theme.RosePrimary
import com.longlove.app.ui.theme.TextMuted
import com.longlove.app.ui.theme.TextPrimary
import com.longlove.app.ui.theme.TextSecondary
import com.longlove.app.ui.theme.VioletGlow
import com.longlove.app.ui.theme.liquidGlass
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
    val openPhotoPicker = {
        photoPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val storedPhoto = profile?.profilePhotoUrl.orEmpty()
    val photoModel = remember(selectedPhoto, storedPhoto, removePhoto) {
        profilePhotoModel(selectedPhoto, storedPhoto, removePhoto)
    }
    val cleanName = displayName.trim()
    val changed = cleanName != profile?.displayName.orEmpty() || selectedPhoto != null || removePhoto
    val canSave = !isSaving && changed && cleanName.isNotBlank()
    val email = profile?.email.orEmpty()

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = Color(0xFA090711),
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 48.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0x55FFFFFF), Color.White, Color(0x55FFFFFF))
                        )
                    )
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Your Profile",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary
                    )
                    Text(
                        text = "The identity your circle sees",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (changed) {
                    Row(
                        modifier = Modifier
                            .liquidGlass(RoundedCornerShape(50), ChampagneGold, elevation = 5.dp)
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(ChampagneGold))
                        Text(
                            "UNSAVED",
                            color = ChampagneGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(RoundedCornerShape(30.dp), RosePrimary, elevation = 18.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(modifier = Modifier.size(96.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .liquidGlass(CircleShape, RosePrimary, elevation = 18.dp)
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(RoseCoralGradientBrush)
                                .border(1.dp, GlassBorderStrong, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (photoModel != null) {
                                AsyncImage(
                                    model = photoModel,
                                    contentDescription = "Profile picture",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = cleanName.firstOrNull()?.uppercase() ?: "L",
                                    color = Color.White,
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.PhotoCamera,
                            contentDescription = "Change profile picture",
                            onClick = openPhotoPicker,
                            modifier = Modifier.align(Alignment.BottomEnd),
                            tint = Color.White,
                            accent = CoralAccent,
                            size = 34.dp,
                            iconSize = 17.dp,
                            enabled = !isSaving
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "LONGLOVE IDENTITY",
                            color = CoralAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = cleanName.ifBlank { "Lovebird" },
                            color = TextPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (email.isNotBlank()) {
                            Text(
                                text = email,
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassActionChip(
                        text = "Choose photo",
                        icon = Icons.Rounded.PhotoCamera,
                        onClick = openPhotoPicker,
                        modifier = Modifier.weight(1f),
                        accent = RosePrimary,
                        enabled = !isSaving
                    )
                    if (photoModel != null) {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove profile picture",
                            onClick = {
                                selectedPhoto = null
                                removePhoto = true
                            },
                            tint = CoralAccent,
                            accent = CoralAccent,
                            size = 48.dp,
                            iconSize = 21.dp,
                            enabled = !isSaving
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(RoundedCornerShape(26.dp), VioletGlow, elevation = 10.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .liquidGlass(CircleShape, VioletGlow, elevation = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            "DISPLAY IDENTITY",
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            "Used on moments and in your friends' circles",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(40) },
                    label = { Text("Display name") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Person, contentDescription = null)
                    },
                    supportingText = {
                        Text("${displayName.length}/40", modifier = Modifier.fillMaxWidth())
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    colors = velvetTextFieldColors(),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (email.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(RoundedCornerShape(18.dp), ChampagneGold, elevation = 4.dp)
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Email,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SIGNED IN AS", color = TextMuted, fontSize = 9.sp, letterSpacing = 0.8.sp)
                            Text(
                                email,
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(Modifier.size(7.dp).clip(CircleShape).background(MintLive))
                    }
                }
            }

            GradientSaveButton(
                isSaving = isSaving,
                enabled = canSave,
                onClick = { onSave(cleanName, selectedPhoto, removePhoto, onDismiss) }
            )

            GlassActionChip(
                text = "Sign out of LongLove",
                icon = Icons.AutoMirrored.Rounded.Logout,
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth(),
                accent = CoralAccent,
                enabled = !isSaving
            )

            Text(
                text = "Your profile photo is compressed before it is securely synced.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun GlassActionChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color,
    enabled: Boolean
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .liquidGlass(RoundedCornerShape(18.dp), accent, elevation = 8.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun GradientSaveButton(
    isSaving: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .alpha(if (enabled || isSaving) 1f else 0.38f)
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(21.dp),
                ambientColor = RosePrimary.copy(alpha = 0.45f),
                spotColor = CoralAccent.copy(alpha = 0.55f)
            )
            .clip(RoundedCornerShape(21.dp))
            .background(RoseCoralGradientBrush)
            .border(
                1.2.dp,
                Brush.verticalGradient(listOf(Color(0xCCFFFFFF), Color(0x30FFFFFF))),
                RoundedCornerShape(21.dp)
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 5.dp)
                .size(width = 140.dp, height = 1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.8f), Color.Transparent)
                    )
                )
        )
        if (isSaving) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.2.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White)
                Text("Save profile", color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

private fun profilePhotoModel(selectedPhoto: Uri?, storedPhoto: String, removePhoto: Boolean): Any? {
    return when {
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
