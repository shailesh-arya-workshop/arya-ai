package com.shailesh.aryaai.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class AryaEvent {
    data class StateChanged(val state: AgentState) : AryaEvent()
    data class Toast(val message: String, val isError: Boolean = false) : AryaEvent()
    data class NavigateTo(val route: String) : AryaEvent()
    data class SpeakText(val text: String, val language: SupportedLanguage) : AryaEvent()
    data object EmergencyStopTriggered : AryaEvent()
    data class BankingBlockTriggered(val packageName: String, val reason: String) : AryaEvent()
}

class AryaEventBus {
    private val _events = MutableSharedFlow<AryaEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<AryaEvent> = _events.asSharedFlow()

    fun emit(event: AryaEvent): Boolean = _events.tryEmit(event)
}
