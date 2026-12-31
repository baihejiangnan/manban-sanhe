package com.manbansanhe.app.presentation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

enum class FeedbackTone { INFO, SUCCESS, WARNING, DANGER }

data class GlobalToastPayload(
    val id: Long,
    val message: String,
    val tone: FeedbackTone = FeedbackTone.INFO,
    val durationMs: Long = 2200L,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val secondaryActionLabel: String? = null,
    val onSecondaryAction: (() -> Unit)? = null,
)

data class GlobalAlertPayload(
    val id: Long,
    val title: String,
    val message: String,
    val tone: FeedbackTone = FeedbackTone.SUCCESS,
    val confirmLabel: String = "知道了",
    val onDismiss: (() -> Unit)? = null,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

data class GlobalConfirmPayload(
    val id: Long,
    val title: String,
    val message: String,
    val confirmLabel: String = "确认",
    val cancelLabel: String = "取消",
    val dangerous: Boolean = false,
    val onConfirm: () -> Unit,
    val onCancel: (() -> Unit)? = null,
)

data class GlobalFeedbackState(
    val toast: GlobalToastPayload? = null,
    val alert: GlobalAlertPayload? = null,
    val confirm: GlobalConfirmPayload? = null,
)

object GlobalFeedbackBus {
    private val idGen = AtomicLong(1L)
    private val _state = MutableStateFlow(GlobalFeedbackState())
    val state: StateFlow<GlobalFeedbackState> = _state.asStateFlow()

    private val _toastBottomLiftDp = MutableStateFlow(86)
    val toastBottomLiftDp: StateFlow<Int> = _toastBottomLiftDp.asStateFlow()

    fun setToastBottomLiftDp(dp: Int) {
        _toastBottomLiftDp.value = dp.coerceIn(12, 140)
    }

    private fun nextId(): Long = idGen.getAndIncrement()

    fun toast(
        message: String,
        tone: FeedbackTone = FeedbackTone.INFO,
        durationMs: Long = 2200L,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        secondaryActionLabel: String? = null,
        onSecondaryAction: (() -> Unit)? = null,
    ) {
        if (message.isBlank()) return
        val payload = GlobalToastPayload(
            id = nextId(),
            message = message,
            tone = tone,
            durationMs = durationMs,
            actionLabel = actionLabel,
            onAction = onAction,
            secondaryActionLabel = secondaryActionLabel,
            onSecondaryAction = onSecondaryAction,
        )
        _state.update { it.copy(toast = payload) }
    }

    fun triggerToastAction(id: Long? = null) {
        val triggered: GlobalToastPayload? = synchronized(this) {
            val current = _state.value.toast
            if (current == null || (id != null && current.id != id)) {
                null
            } else {
                _state.value = _state.value.copy(toast = null)
                current
            }
        }
        triggered?.onAction?.invoke()
    }

    fun triggerToastSecondaryAction(id: Long? = null) {
        val triggered: GlobalToastPayload? = synchronized(this) {
            val current = _state.value.toast
            if (current == null || (id != null && current.id != id)) {
                null
            } else {
                _state.value = _state.value.copy(toast = null)
                current
            }
        }
        triggered?.onSecondaryAction?.invoke()
    }

    fun dismissToast(id: Long? = null) {
        _state.update { current ->
            val toast = current.toast ?: return@update current
            if (id == null || toast.id == id) current.copy(toast = null) else current
        }
    }

    fun alert(
        title: String,
        message: String,
        tone: FeedbackTone = FeedbackTone.SUCCESS,
        confirmLabel: String = "知道了",
        onDismiss: (() -> Unit)? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        val payload = GlobalAlertPayload(
            id = nextId(),
            title = title,
            message = message,
            tone = tone,
            confirmLabel = confirmLabel,
            onDismiss = onDismiss,
            actionLabel = actionLabel,
            onAction = onAction,
        )
        _state.update { it.copy(alert = payload) }
    }

    fun triggerAlertAction(id: Long? = null) {
        val triggered: GlobalAlertPayload? = synchronized(this) {
            val current = _state.value.alert
            if (current == null || (id != null && current.id != id)) {
                null
            } else {
                _state.value = _state.value.copy(alert = null)
                current
            }
        }
        triggered?.onAction?.invoke()
    }

    fun dismissAlert(id: Long? = null) {
        val dismissed: GlobalAlertPayload? = synchronized(this) {
            val current = _state.value.alert
            if (current == null || (id != null && current.id != id)) {
                null
            } else {
                _state.value = _state.value.copy(alert = null)
                current
            }
        }
        dismissed?.onDismiss?.invoke()
    }

    fun confirm(
        title: String,
        message: String,
        confirmLabel: String = "确认",
        cancelLabel: String = "取消",
        dangerous: Boolean = false,
        onConfirm: () -> Unit,
        onCancel: (() -> Unit)? = null,
    ) {
        val payload = GlobalConfirmPayload(
            id = nextId(),
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            cancelLabel = cancelLabel,
            dangerous = dangerous,
            onConfirm = onConfirm,
            onCancel = onCancel,
        )
        _state.update { it.copy(confirm = payload) }
    }

    fun resolveConfirm(confirmed: Boolean) {
        val resolved = synchronized(this) {
            val current = _state.value.confirm
            if (current == null) {
                null
            } else {
                _state.value = _state.value.copy(confirm = null)
                current
            }
        }
        if (resolved == null) return
        if (confirmed) {
            resolved.onConfirm.invoke()
        } else {
            resolved.onCancel?.invoke()
        }
    }

    fun resetForTest() {
        synchronized(this) {
            _state.value = GlobalFeedbackState()
        }
    }
}
