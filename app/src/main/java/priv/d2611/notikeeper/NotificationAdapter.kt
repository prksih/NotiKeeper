package priv.d2611.notikeeper

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class NotificationAdapter(
    private val onToggle: (String) -> Unit
) : ListAdapter<NotificationRow, NotificationAdapter.Holder>(Diff) {

    init {
        stateRestorationPolicy = StateRestorationPolicy.PREVENT_WHEN_EMPTY
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val card: View = view.findViewById(R.id.notificationCard)
        val appIcon: ImageView = view.findViewById(R.id.appIcon)
        val appName: TextView = view.findViewById(R.id.appName)
        val title: TextView = view.findViewById(R.id.notificationTitle)
        val content: TextView = view.findViewById(R.id.notificationContent)
        val checkBox: CheckBox = view.findViewById(R.id.notificationCheckBox)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_notification, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        val data = row.notification
        val context = holder.itemView.context
        holder.appName.text = NotificationManagerHelper.getAppName(context, data.packageName)
        holder.title.text = data.title ?: "(제목 없음)"
        holder.content.text = data.content.orEmpty()
        val icon = NotificationManagerHelper.getAppIconBitmap(context, data.packageName)
        if (icon == null) holder.appIcon.setImageResource(android.R.drawable.sym_def_app_icon)
        else holder.appIcon.setImageBitmap(icon)

        holder.checkBox.isChecked = row.selected
        holder.card.setBackgroundResource(
            if (row.selected) R.drawable.bg_notification_card_selected else R.drawable.bg_notification_card
        )
        holder.checkBox.setOnClickListener {
            holder.checkBox.isChecked = row.selected
            onToggle(data.key)
        }
        holder.card.setOnClickListener { onToggle(data.key) }
    }

    private object Diff : DiffUtil.ItemCallback<NotificationRow>() {
        override fun areItemsTheSame(oldItem: NotificationRow, newItem: NotificationRow): Boolean =
            oldItem.notification.key == newItem.notification.key

        override fun areContentsTheSame(oldItem: NotificationRow, newItem: NotificationRow): Boolean =
            oldItem == newItem
    }
}
