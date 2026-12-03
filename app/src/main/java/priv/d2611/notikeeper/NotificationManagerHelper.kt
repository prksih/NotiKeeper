
package priv.d2611.notikeeper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.Manifest
import android.util.Log
import androidx.core.content.ContextCompat
import priv.d2611.notikeeper.model.NotificationData

object NotificationManagerHelper {

    private const val CHANNEL_ID = "notikeeper_service"
    const val NOTIFICATION_ID = 1001
    fun needsRuntimePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED

    // 활성 알림 목록 표시
    fun showPersistentNotification(context: Context) {
        try {
            postEntry(context)
        } catch (failure: RuntimeException) {
            Log.w("NotiKeeper", "Could not post entry notification", failure)
        }
    }

    private fun postEntry(context: Context) {
        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        // Android 8.0 이상: 알림 채널 생성
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NotiKeeper 상시 알림",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "보관할 알림을 선택하기 위한 상시 알림"
            }

            manager.createNotificationChannel(channel)
        }

        if (needsRuntimePermission(context) || !manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE ||
            manager.activeNotifications.any { it.id == NOTIFICATION_ID && it.tag == null }
        ) return

        // 알림을 탭하면 MainActivity 실행
        val intent = Intent(context, MainActivity::class.java)

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_save)
            .setContentTitle("NotiKeeper")
            .setContentText("보관할 알림을 선택하려면 탭하세요.")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    private const val SAVED_CHANNEL_ID = "notikeeper_saved"
    private const val SAVED_NOTIFICATION_ID = 2001
    //지정 알림 저장 (띄우기)
    fun saveNotification(context: Context, data: NotificationData): ArchiveStatus = try {
        postSaved(context, data)
    } catch (failure: SecurityException) {
        ArchiveStatus.BLOCKED
    } catch (failure: RuntimeException) {
        Log.w("NotiKeeper", "Could not post saved notification", failure)
        ArchiveStatus.FAILED
    }

    private fun postSaved(
        context: Context,
        data: NotificationData
    ): ArchiveStatus {
        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                SAVED_CHANNEL_ID,
                "보관한 알림",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "사용자가 NotiKeeper에 보관한 알림"
            }

            manager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java)

        val pendingIntent = PendingIntent.getActivity(
            context,
            SAVED_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (needsRuntimePermission(context) || !manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(SAVED_CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return ArchiveStatus.BLOCKED

        val title = data.title ?: "(제목 없음)"
        val content = data.content ?: "(내용 없음)"

        val notification = Notification.Builder(context, SAVED_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_save)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(
                Notification.BigTextStyle().bigText(content)
            )
            .setSubText(getAppName(context, data.packageName))
            .setContentIntent(pendingIntent)
            .setLargeIcon(
                getAppIconBitmap(
                    context,
                    data.packageName
                )
            )
            .setAutoCancel(true)
            .build()

        // 원본 알림의 key를 tag로 사용해 알림별로 구분
        manager.notify(data.key, SAVED_NOTIFICATION_ID, notification)
        return ArchiveStatus.POSTED
    }
    // 패키지명으로 실제 앱 이름 가져오기
    fun getAppName(context: Context, packageName: String): String {
        return try {
            val applicationInfo = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(applicationInfo).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    fun getAppIconBitmap(
        context: Context,
        packageName: String
    ): Bitmap? {
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val width = drawable.intrinsicWidth.coerceAtLeast(1)
            val height = drawable.intrinsicHeight.coerceAtLeast(1)

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap

        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }
}
