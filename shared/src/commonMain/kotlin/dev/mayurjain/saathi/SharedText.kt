package dev.mayurjain.saathi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Text shared into the app from another app (Android share sheet). Opens a new chat with it ready to send. */
object SharedText {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending.asStateFlow()

    fun offer(text: String) {
        _pending.value = text
    }

    fun consume(): String? = _pending.value.also { _pending.value = null }
}
