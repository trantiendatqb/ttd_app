package vn.com.trantiendat.portal.data.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import vn.com.trantiendat.portal.data.model.SyncResponse
import vn.com.trantiendat.portal.data.repository.PortalRepository

class SyncEngine(
    private val repository: PortalRepository,
    private val scope: CoroutineScope,
    private val intervalMs: Long = 5000L
) {
    private val _syncState = MutableStateFlow(SyncResponse())
    val syncState: StateFlow<SyncResponse> = _syncState

    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                repository.sync().onSuccess { resp ->
                    _syncState.value = resp
                }
                delay(intervalMs)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
