package priv.d2611.notikeeper

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import priv.d2611.notikeeper.model.NotificationData

class NotificationCaptureService : NotificationListenerService() {
    private var session: NotificationRepository.Session? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        val connected = NotificationRepository.Session(::readActive)
        session = connected
        NotificationRepository.connect(connected)
    }

    override fun onListenerDisconnected() {
        disconnect()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != packageName) refresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn?.packageName == packageName) {
            if (session != null && sbn.tag == null && sbn.id == NotificationManagerHelper.NOTIFICATION_ID) {
                NotificationManagerHelper.showPersistentNotification(this)
            }
            return
        }
        refresh()
    }

    private fun disconnect() {
        session?.let(NotificationRepository::disconnect)
        session = null
    }

    private fun refresh() {
        session?.let(NotificationRepository::refreshFrom)
    }

    private fun readActive(): List<NotificationData>? = try {
        activeNotifications?.mapNotNull(::readNotification)
    } catch (failure: RuntimeException) {
        Log.w("NotiKeeper", "Could not read active notifications", failure)
        null
    }

    private fun readNotification(notification: StatusBarNotification): NotificationData? {
        if (notification.packageName == packageName) return null
        return try {
            val extras = notification.notification.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val content = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            if (title.isNullOrBlank() && content.isNullOrBlank()) return null
            NotificationData(notification.key, notification.packageName, title, content, notification.postTime)
        } catch (failure: RuntimeException) {
            Log.w("NotiKeeper", "Could not read a notification", failure)
            null
        }
    }
}
