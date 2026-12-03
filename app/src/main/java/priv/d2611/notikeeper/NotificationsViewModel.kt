package priv.d2611.notikeeper

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import priv.d2611.notikeeper.model.NotificationData

data class NotificationRow(val notification: NotificationData, val selected: Boolean)

class NotificationsViewModel : ViewModel() {
    private val repository = NotificationRepository
    val listenerState: StateFlow<ListenerState> = repository.state
    private val mutableSelection = MutableStateFlow<Set<String>>(emptySet())
    val selection = mutableSelection.asStateFlow()

    fun refresh() {
        repository.refresh()
    }

    fun toggle(key: String) {
        val selected = mutableSelection.value
        mutableSelection.value = if (key in selected) selected - key else selected + key
    }

    fun archive(publish: (NotificationData) -> ArchiveStatus): ArchiveResult {
        val result = repository.archive(mutableSelection.value, publish)
        if (result is ArchiveResult.Completed) {
            mutableSelection.value = mutableSelection.value - result.outcomes.filterValues {
                it == ArchiveStatus.POSTED || it == ArchiveStatus.MISSING
            }.keys
        }
        return result
    }
}
