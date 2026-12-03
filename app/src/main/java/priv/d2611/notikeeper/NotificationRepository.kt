package priv.d2611.notikeeper

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import priv.d2611.notikeeper.model.NotificationData

sealed interface ListenerState {
    data object Disconnected : ListenerState
    data object Unavailable : ListenerState
    data class Connected(val notifications: List<NotificationData>) : ListenerState
}

enum class ArchiveStatus { POSTED, MISSING, BLOCKED, FAILED }

sealed interface ArchiveResult {
    data object NothingSelected : ArchiveResult
    data object ListenerUnavailable : ArchiveResult
    data class Completed(val outcomes: Map<String, ArchiveStatus>) : ArchiveResult
}

/** The listener callbacks and UI use this repository on the main thread. */
object NotificationRepository {
    class Session(val readActive: () -> List<NotificationData>?)

    private var session: Session? = null
    private val mutableState = MutableStateFlow<ListenerState>(ListenerState.Disconnected)
    val state = mutableState.asStateFlow()

    fun connect(session: Session) {
        this.session = session
        refresh()
    }

    fun disconnect(session: Session) {
        if (this.session !== session) return
        this.session = null
        mutableState.value = ListenerState.Disconnected
    }

    fun refreshFrom(session: Session) {
        if (this.session === session) refresh()
    }

    fun refresh(): List<NotificationData>? {
        val current = session ?: return null
        val notifications = current.readActive()?.toList()
        mutableState.value = if (notifications == null) ListenerState.Unavailable
        else ListenerState.Connected(notifications)
        return notifications
    }

    fun archive(keys: Set<String>, publish: (NotificationData) -> ArchiveStatus): ArchiveResult {
        if (keys.isEmpty()) return ArchiveResult.NothingSelected
        val active = refresh()?.associateBy { it.key } ?: return ArchiveResult.ListenerUnavailable
        return ArchiveResult.Completed(keys.associateWith { key ->
            active[key]?.let(publish) ?: ArchiveStatus.MISSING
        })
    }
}
