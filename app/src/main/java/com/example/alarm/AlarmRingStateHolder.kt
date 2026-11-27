package com.example.alarm

import com.example.model.ActiveAlarmRingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AlarmRingStateHolder {
    private val _ringState = MutableStateFlow(ActiveAlarmRingState())
    val ringState: StateFlow<ActiveAlarmRingState> = _ringState.asStateFlow()

    fun update(state: ActiveAlarmRingState) {
        _ringState.value = state
    }

    fun clear() {
        _ringState.value = ActiveAlarmRingState(isRinging = false)
    }
}
