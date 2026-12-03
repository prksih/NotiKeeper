package priv.d2611.notikeeper

import android.content.pm.PackageManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import priv.d2611.notikeeper.model.NotificationData

class NotificationAdapter(
    private val selectedNotificationKeys: MutableSet<String>
) : RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder>() {

    private val notifications = mutableListOf<NotificationData>()

    class NotificationViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {

        val card: View = itemView.findViewById(R.id.notificationCard)
        val appIcon: ImageView = itemView.findViewById(R.id.appIcon)
        val appName: TextView = itemView.findViewById(R.id.appName)
        val title: TextView = itemView.findViewById(R.id.notificationTitle)
        val content: TextView = itemView.findViewById(R.id.notificationContent)
        val checkBox: CheckBox =
            itemView.findViewById(R.id.notificationCheckBox)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): NotificationViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)

        return NotificationViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: NotificationViewHolder,
        position: Int
    ) {
        val notification = notifications[position]
        val context = holder.itemView.context
        val isSelected = selectedNotificationKeys.contains(notification.key)

        // 앱 이름
        holder.appName.text = getAppName(
            context.packageManager,
            notification.packageName
        )

        // 알림 제목 및 내용
        holder.title.text = notification.title ?: "(제목 없음)"
        holder.content.text = notification.content ?: ""

        // 원본 앱 아이콘
        val bitmap = NotificationManagerHelper.getAppIconBitmap(
            context,
            notification.packageName
        )

        if (bitmap != null) {
            holder.appIcon.setImageBitmap(bitmap)
        } else {
            holder.appIcon.setImageResource(
                android.R.drawable.sym_def_app_icon
            )
        }

        // 기존 선택 상태 복원
        holder.checkBox.setOnCheckedChangeListener(null)
        holder.checkBox.isChecked = isSelected
        updateCardBackground(holder.card, isSelected)

        // 체크박스 선택 상태 변경
        holder.checkBox.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                selectedNotificationKeys.add(notification.key)
            } else {
                selectedNotificationKeys.remove(notification.key)
            }

            updateCardBackground(holder.card, checked)
        }

        // 카드 전체를 눌러도 선택 상태 변경
        holder.card.setOnClickListener {
            holder.checkBox.isChecked = !holder.checkBox.isChecked
        }
    }

    override fun getItemCount(): Int = notifications.size

    // 알림 목록 갱신
    fun submitNotifications(newNotifications: List<NotificationData>) {
        notifications.clear()
        notifications.addAll(newNotifications)
        notifyDataSetChanged()
    }

    // 카드 선택 상태에 따른 배경 변경
    private fun updateCardBackground(
        card: View,
        selected: Boolean
    ) {
        card.setBackgroundResource(
            if (selected) {
                R.drawable.bg_notification_card_selected
            } else {
                R.drawable.bg_notification_card
            }
        )
    }

    // 패키지명으로 앱 이름 조회
    private fun getAppName(
        packageManager: PackageManager,
        packageName: String
    ): String {
        return try {
            val applicationInfo =
                packageManager.getApplicationInfo(packageName, 0)

            packageManager.getApplicationLabel(applicationInfo).toString()

        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}