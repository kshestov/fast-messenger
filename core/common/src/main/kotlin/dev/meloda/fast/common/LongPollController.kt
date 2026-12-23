package dev.meloda.fast.common

import dev.meloda.fast.common.model.LongPollState
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface LongPollController {
    val currentState: StateFlow<LongPollState>
    val stateToApply: StateFlow<LongPollState>

    /**
     * Fires when long poll has started over from a fresh server position, so events that came
     * while it was stopped were never delivered: screens must reload what they show.
     */
    val resyncRequests: SharedFlow<Unit>

    fun updateCurrentState(newState: LongPollState)
    fun setStateToApply(newState: LongPollState)

    /** Called by the service each time it gets a new server position. */
    fun onPollingStarted()
}

class LongPollControllerImpl : LongPollController {

    override val currentState = MutableStateFlow<LongPollState>(LongPollState.Stopped)
    override val stateToApply = MutableStateFlow<LongPollState>(LongPollState.Stopped)

    override val resyncRequests = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /** The first start of the process needs no resync: screens load their data themselves. */
    private var hasPolledBefore = false

    override fun updateCurrentState(newState: LongPollState) {
        currentState.value = newState
    }

    override fun setStateToApply(newState: LongPollState) {
        stateToApply.value = newState
    }

    override fun onPollingStarted() {
        if (hasPolledBefore) resyncRequests.tryEmit(Unit)
        hasPolledBefore = true
    }
}
