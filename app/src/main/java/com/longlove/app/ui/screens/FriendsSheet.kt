package com.longlove.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.longlove.app.model.UserProfile
import com.longlove.app.ui.theme.ChampagneGold
import com.longlove.app.ui.theme.CoralAccent
import com.longlove.app.ui.theme.GlassBorder
import com.longlove.app.ui.theme.GlassBorderStrong
import com.longlove.app.ui.theme.MintLive
import com.longlove.app.ui.theme.RoseCoralGradientBrush
import com.longlove.app.ui.theme.SurfaceElevatedGlass
import com.longlove.app.ui.theme.SurfaceGlass
import com.longlove.app.ui.theme.TextPrimary
import com.longlove.app.ui.theme.TextSecondary
import com.longlove.app.ui.theme.animatedRoseBorder
import com.longlove.app.ui.theme.velvetTextFieldColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsSheet(
    profile: UserProfile?,
    friends: List<UserProfile>,
    isPairingBusy: Boolean,
    removingFriendId: String?,
    onConnectCode: (String) -> Unit,
    onRemoveFriend: (UserProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }
    var pendingRemoval by remember { mutableStateOf<UserProfile?>(null) }
    val actionsBusy = isPairingBusy || removingFriendId != null

    ModalBottomSheet(
        onDismissRequest = { if (!actionsBusy) onDismiss() },
        containerColor = Color(0xF50E0C17)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Your Circle",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
                Text(
                    text = "Share your invite code or enter your partner's code to sync live.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            // Personal invite code passcard
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .animatedRoseBorder(cornerRadius = 22.dp, strokeWidth = 1.3.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (copiedNotice) "Copied to clipboard" else "Your invite code",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (copiedNotice) MintLive else TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = profile?.inviteCode?.ifBlank { "------" } ?: "------",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ChampagneGold,
                            letterSpacing = 3.5.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                val code = profile?.inviteCode ?: return@IconButton
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Invite Code", code))
                                copiedNotice = true
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SurfaceElevatedGlass)
                                .border(1.dp, GlassBorderStrong, CircleShape)
                        ) {
                            Icon(
                                imageVector = if (copiedNotice) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = "Copy code",
                                tint = if (copiedNotice) MintLive else ChampagneGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                val code = profile?.inviteCode ?: return@IconButton
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join me on LongLove! Use my invite code: $code"
                                    )
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share invite code"))
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SurfaceElevatedGlass)
                                .border(1.dp, GlassBorderStrong, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share code",
                                tint = CoralAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Connect with friend's / partner's code
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().take(8) },
                    label = { Text("Partner / Friend code") },
                    singleLine = true,
                    colors = velvetTextFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = {
                        onConnectCode(codeInput)
                        codeInput = ""
                    },
                    enabled = !actionsBusy && codeInput.trim().length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(54.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(RoseCoralGradientBrush)
                            .padding(horizontal = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isPairingBusy) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text("Pair", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Connected circle list
            Text(
                text = "Connected (${friends.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary
            )

            if (friends.isEmpty()) {
                Text(
                    text = "Nobody paired yet. Share your code above or enter theirs to start sending live photos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(friends, key = { it.uid }) { friend ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(SurfaceElevatedGlass)
                                .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val name = friend.displayName.ifBlank { "Friend" }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(RoseCoralGradientBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                val avatar = remember(friend.profilePhotoUrl) {
                                    friendProfileImageModel(friend.profilePhotoUrl)
                                }
                                if (avatar != null) {
                                    AsyncImage(
                                        model = avatar,
                                        contentDescription = "$name profile picture",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(40.dp).clip(CircleShape)
                                    )
                                } else {
                                    Text(
                                        text = name.firstOrNull()?.uppercase() ?: "F",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Live home screen widget connected",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            if (removingFriendId == friend.uid) {
                                CircularProgressIndicator(
                                    color = CoralAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                IconButton(
                                    onClick = { pendingRemoval = friend },
                                    enabled = !actionsBusy,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceGlass)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonRemove,
                                        contentDescription = "Remove $name",
                                        tint = CoralAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRemoval?.let { friend ->
        val name = friend.displayName.ifBlank { "this friend" }
        AlertDialog(
            onDismissRequest = { if (!actionsBusy) pendingRemoval = null },
            title = { Text("Remove $name?") },
            text = {
                Text(
                    "You'll be removed from each other's circles and won't receive new moments. " +
                        "Existing moments stay in history, and you can reconnect later."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRemoval = null
                        onRemoveFriend(friend)
                    },
                    enabled = !actionsBusy
                ) {
                    Text("Remove", color = CoralAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRemoval = null },
                    enabled = !actionsBusy
                ) {
                    Text("Cancel")
                }
            },
            containerColor = SurfaceElevatedGlass,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary
        )
    }
}

private fun friendProfileImageModel(photoUrl: String): Any? {
    if (photoUrl.isBlank()) return null
    return if (photoUrl.startsWith("data:image/") && photoUrl.contains("base64,")) {
        runCatching {
            Base64.decode(photoUrl.substringAfter("base64,"), Base64.DEFAULT)
        }.getOrNull()
    } else {
        photoUrl
    }
}
