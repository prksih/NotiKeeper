package priv.d2611.notikeeper

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var notificationList: RecyclerView
    private lateinit var emptyText: TextView
    private lateinit var refreshButton: Button
    private lateinit var saveButton: Button
    private lateinit var listTopFade: View

    private lateinit var notificationAdapter: NotificationAdapter

    private val selectedNotificationKeys = mutableSetOf<String>()

    // 알림 권한 요청 결과 처리
    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->

            if (isGranted) {
                NotificationManagerHelper
                    .showPersistentNotification(this)
            } else {
                Toast.makeText(
                    this,
                    "알림 권한이 필요합니다.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // 시스템 바 여백 적용
        val mainView = findViewById<android.view.View>(R.id.main)

        val initialPaddingLeft = mainView.paddingLeft
        val initialPaddingTop = mainView.paddingTop
        val initialPaddingRight = mainView.paddingRight
        val initialPaddingBottom = mainView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(mainView) { view, insets ->
            val systemBars =
                insets.getInsets(WindowInsetsCompat.Type.systemBars())

            view.setPadding(
                initialPaddingLeft,
                initialPaddingTop + systemBars.top,
                initialPaddingRight,
                initialPaddingBottom + systemBars.bottom
            )

            insets
        }

        // 화면 요소 연결
        notificationList = findViewById(R.id.notificationList)
        emptyText = findViewById(R.id.emptyText)
        refreshButton = findViewById(R.id.refreshButton)
        saveButton = findViewById(R.id.saveButton)
        listTopFade = findViewById(R.id.listTopFade)

        // RecyclerView 설정
        notificationAdapter = NotificationAdapter(
            selectedNotificationKeys
        )

        notificationList.layoutManager =
            LinearLayoutManager(this)

        notificationList.adapter = notificationAdapter

        notificationList.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                listTopFade.visibility =
                    if (recyclerView.canScrollVertically(-1)) View.VISIBLE
                    else View.GONE
            }
        })

        // 알림 권한 확인
        checkNotificationPermission()

        // 새로고침 버튼
        refreshButton.setOnClickListener {
            loadNotifications()
        }

        // 선택한 알림 보관 버튼
        saveButton.setOnClickListener {
            saveSelectedNotifications()
        }

        // 최초 알림 목록 불러오기
        loadNotifications()
    }

    // 선택한 알림 보관
    private fun saveSelectedNotifications() {

        val selectedNotifications =
            NotificationCaptureService.currentNotifications.filter {
                selectedNotificationKeys.contains(it.key)
            }

        if (selectedNotifications.isEmpty()) {
            Toast.makeText(
                this,
                "보관할 알림을 선택해주세요.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        var savedCount = 0
        var unavailableCount = 0

        selectedNotifications.forEach { notification ->

            // Android 시스템에서 원본 알림의 활성 상태 재확인
            if (
                NotificationCaptureService.isNotificationActiveNow(
                    notification.key
                )
            ) {

                NotificationManagerHelper.saveNotification(
                    this,
                    notification
                )

                savedCount++

            } else {
                unavailableCount++
            }
        }

        val message = when {
            unavailableCount == 0 ->
                "${savedCount}개의 알림을 보관했습니다."

            savedCount == 0 ->
                "선택한 알림이 모두 사라졌습니다."

            else ->
                "${savedCount}개 보관 완료, ${unavailableCount}개는 이미 사라졌습니다."
        }

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show()

        selectedNotificationKeys.clear()
        finish()
    }

    // Android 알림 권한 확인
    private fun checkNotificationPermission() {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            NotificationManagerHelper
                .showPersistentNotification(this)
            return
        }

        val permission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        )

        if (permission == PackageManager.PERMISSION_GRANTED) {
            NotificationManagerHelper
                .showPersistentNotification(this)
        } else {
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    // 활성 알림 목록 갱신
    private fun loadNotifications() {

        val notifications =
            NotificationCaptureService.currentNotifications

        notificationAdapter.submitNotifications(notifications)

        if (notifications.isEmpty()) {
            emptyText.visibility = android.view.View.VISIBLE
            notificationList.visibility = android.view.View.GONE
        } else {
            emptyText.visibility = android.view.View.GONE
            notificationList.visibility = android.view.View.VISIBLE
        }
    }
}