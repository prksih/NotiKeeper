package priv.d2611.notikeeper

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import priv.d2611.notikeeper.model.NotificationData

class NotificationCaptureService : NotificationListenerService() {
    companion object {
        private const val TAG = "NotiKeeper"

        @Volatile
        var currentNotifications: List<NotificationData> = emptyList()
            private set

        @Volatile
        private var serviceInstance: NotificationCaptureService? = null

        fun isNotificationActiveNow(key: String): Boolean {
            return serviceInstance?.isNotificationActive(key) == true
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshActiveNotifications()
        serviceInstance = this
        Log.d(TAG, "Notification Listener connected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        super.onNotificationPosted(sbn)
        refreshActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)

        if (sbn?.packageName == packageName &&
            sbn.id == NotificationManagerHelper.NOTIFICATION_ID
        ) {
            Log.d(TAG, "NotiKeeper 상시 알림 삭제 감지")
            NotificationManagerHelper.showPersistentNotification(this)
            Log.d(TAG, "상시 알림 재등록 완료")
        }

        refreshActiveNotifications()
    }

    fun refreshActiveNotifications() {
        val notifications = activeNotificationsFromSystem()
        Companion.currentNotifications = notifications
            .filter { it.packageName != packageName }
            .filter {
                !it.notification.extras.getCharSequence("android.title").isNullOrBlank() ||
                        !it.notification.extras.getCharSequence("android.text").isNullOrBlank()
            }
            .map { sbn ->
                val extras = sbn.notification.extras
                NotificationData(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    title = extras.getCharSequence("android.title")?.toString(),
                    content = extras.getCharSequence("android.text")?.toString(),
                    receivedAt = sbn.postTime
                )
            }

        /*

        Log.d(TAG, "========== 활성 알림 목록 ==========")
        Log.d(TAG, "전체 알림 개수: ${activeNotifications.size}")
        currentNotifications.forEachIndexed { index, notification ->
            Log.d(TAG, "---------- 알림 ${index + 1} ----------")
            Log.d(TAG, "Key: ${notification.key}")
            Log.d(TAG, "Package: ${notification.packageName}")
            Log.d(TAG, "Title: ${notification.title}")
            Log.d(TAG, "Content: ${notification.content}")
            Log.d(TAG, "Received At: ${notification.receivedAt}")
        }
        Log.d(TAG, "===================================")

         */
    }

    fun activeNotificationsFromSystem(): Array<StatusBarNotification> {
        return getActiveNotifications() ?: emptyArray()
    }

    fun isNotificationActive(key: String): Boolean {
        return getActiveNotifications().any { notification ->
            notification.key == key
        }
    }
}