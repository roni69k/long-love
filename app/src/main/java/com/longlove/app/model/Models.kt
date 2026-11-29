package com.longlove.app.model

data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val inviteCode: String = "",
    val profilePhotoUrl: String = "",
    val friendIds: List<String> = emptyList(),
    val fcmTokens: List<String> = emptyList(),
    val createdAt: Long = 0L
)

data class Moment(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val recipientIds: List<String> = emptyList(),
    val participantIds: List<String> = emptyList(),
    val imageUrl: String = "",
    val caption: String = "",
    val createdAt: Long = 0L
)

data class WidgetSnapshot(
    val momentId: String = "",
    val senderName: String = "",
    val caption: String = "",
    val createdAtMillis: Long = 0L,
    val localImagePath: String = ""
) {
    val hasPhoto: Boolean
        get() = momentId.isNotBlank() && localImagePath.isNotBlank()
}

