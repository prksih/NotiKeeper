package priv.d2611.notikeeper

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val model: NotificationsViewModel by viewModels()
    private lateinit var list: RecyclerView
    private lateinit var emptyText: TextView
    private lateinit var topFade: View
    private lateinit var rows: NotificationAdapter

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) NotificationManagerHelper.showPersistentNotification(this)
        else toast("알림을 보관하려면 알림 발행 권한이 필요합니다.")
    }

    private val archivePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            NotificationManagerHelper.showPersistentNotification(this)
            archive()
        } else {
            toast("보관하려면 알림 발행 권한이 필요합니다.")
        }
    }

    private val hasListenerAccess: Boolean
        get() = packageName in NotificationManagerCompat.getEnabledListenerPackages(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        applyInsets()

        list = findViewById(R.id.notificationList)
        emptyText = findViewById(R.id.emptyText)
        topFade = findViewById(R.id.listTopFade)
        rows = NotificationAdapter(model::toggle)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = rows
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = updateFade()
        })
        findViewById<Button>(R.id.refreshButton).setOnClickListener { refresh() }
        findViewById<Button>(R.id.saveButton).setOnClickListener { archive() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(model.listenerState, model.selection, ::Pair).collect { (state, selected) ->
                    render(state, selected)
                }
            }
        }

        if (savedInstanceState == null && NotificationManagerHelper.needsRuntimePermission(this)) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        NotificationManagerHelper.showPersistentNotification(this)
        model.refresh()
        renderListenerMessage(model.listenerState.value)
    }

    private fun applyInsets() {
        val main = findViewById<View>(R.id.main)
        val left = main.paddingLeft
        val top = main.paddingTop
        val right = main.paddingRight
        val bottom = main.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(main) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(left, top + bars.top, right, bottom + bars.bottom)
            insets
        }
    }

    private fun render(state: ListenerState, selected: Set<String>) {
        val notifications = (state as? ListenerState.Connected)?.notifications.orEmpty()
        rows.submitList(notifications.map { NotificationRow(it, it.key in selected) })
        list.isVisible = notifications.isNotEmpty()
        emptyText.isVisible = notifications.isEmpty()
        renderListenerMessage(state)
        updateFade()
    }

    private fun renderListenerMessage(state: ListenerState) {
        val needsAccess = state == ListenerState.Disconnected && !hasListenerAccess
        emptyText.text = when (state) {
            ListenerState.Disconnected -> if (needsAccess) "탭하여 알림 접근 허용" else "알림 서비스에 연결하는 중입니다."
            ListenerState.Unavailable -> "알림을 읽을 수 없습니다. 새로고침해 주세요."
            is ListenerState.Connected -> "현재 활성 알림이 없습니다."
        }
        emptyText.setOnClickListener(if (needsAccess) View.OnClickListener { openAccessSettings() } else null)
        emptyText.isClickable = needsAccess
    }

    private fun updateFade() {
        topFade.isVisible = list.isVisible && list.canScrollVertically(-1)
    }

    private fun refresh() {
        if (model.listenerState.value == ListenerState.Disconnected) {
            if (!hasListenerAccess) {
                openAccessSettings()
                return
            }
            NotificationListenerService.requestRebind(ComponentName(this, NotificationCaptureService::class.java))
        }
        model.refresh()
    }

    private fun openAccessSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun archive() {
        if (model.selection.value.isNotEmpty() && NotificationManagerHelper.needsRuntimePermission(this) &&
            shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            archivePermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        when (val result = model.archive { NotificationManagerHelper.saveNotification(this, it) }) {
            ArchiveResult.NothingSelected -> toast("보관할 알림을 선택해주세요.")
            ArchiveResult.ListenerUnavailable -> toast("알림 서비스에 연결한 뒤 다시 시도해주세요.")
            is ArchiveResult.Completed -> showArchiveResult(result)
        }
    }

    private fun showArchiveResult(result: ArchiveResult.Completed) {
        val counts = result.outcomes.values.groupingBy { it }.eachCount()
        val saved = counts[ArchiveStatus.POSTED] ?: 0
        val missing = counts[ArchiveStatus.MISSING] ?: 0
        val blocked = counts[ArchiveStatus.BLOCKED] ?: 0
        val failed = counts[ArchiveStatus.FAILED] ?: 0
        val message = buildList {
            if (saved > 0) add("${saved}개 보관 완료")
            if (missing > 0) add("${missing}개는 이미 사라졌습니다")
            if (blocked > 0) add("${blocked}개는 알림 권한 또는 채널 설정으로 보관할 수 없습니다")
            if (failed > 0) add("${failed}개 발행 실패")
        }.joinToString("\n")

        if (blocked > 0) {
            AlertDialog.Builder(this)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("알림 설정") { _, _ ->
                    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                }
                .show()
            return
        }
        toast(message)
        if (failed == 0) finish()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
