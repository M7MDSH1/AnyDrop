package com.anydrop.app.ui.statuses

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anydrop.app.R
import com.anydrop.app.data.repository.StatusRepository
import com.anydrop.app.data.repository.WhatsAppStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** "WhatsApp statuses" (Deck): the watched statuses, read again each time the screen comes back. */
@HiltViewModel
class StatusesViewModel @Inject constructor(private val repository: StatusRepository) : ViewModel() {

    sealed interface State {
        data object Loading : State
        /** No folder AnyDrop may read: the user picks WhatsApp's. */
        data object NoFolder : State
        data class Ready(val statuses: List<WhatsAppStatus>) : State
    }

    private val _state = MutableStateFlow<State>(State.Loading)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    val pickerStart: Uri get() = repository.pickerStart

    private var reading: Job? = null
    /** Statuses being saved: a second tap doesn't save twice. */
    private val saving = mutableSetOf<String>()

    fun reload() {
        // The latest read wins (one after a save sees it saved).
        reading?.cancel()
        reading = viewModelScope.launch {
            val statuses = withContext(Dispatchers.IO) { repository.statuses() }
            _state.value = if (statuses == null) State.NoFolder else State.Ready(statuses)
        }
    }

    fun onPicked(tree: Uri?) {
        tree ?: return
        viewModelScope.launch {
            if (!withContext(Dispatchers.IO) { repository.usePicked(tree) }) _messages.send(R.string.statuses_wrong_folder)
            reload()
        }
    }

    fun save(status: WhatsAppStatus) {
        if (status.saved || !saving.add(status.name)) return
        viewModelScope.launch {
            val saved = repository.save(status)
            // A saved one stays guarded: the grid shows its check only once the list is read again.
            if (!saved) saving.remove(status.name)
            _messages.send(if (saved) R.string.status_saved else R.string.status_save_failed)
            reload()
        }
    }
}
