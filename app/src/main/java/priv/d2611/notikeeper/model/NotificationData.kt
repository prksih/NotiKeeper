package priv.d2611.notikeeper.model

data class NotificationData(
    val key: String,
    val packageName: String,
    val title: String?,
    val content: String?,
    val receivedAt: Long
)