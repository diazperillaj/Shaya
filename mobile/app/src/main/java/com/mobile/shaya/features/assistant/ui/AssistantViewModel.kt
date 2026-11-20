package com.mobile.shaya.features.assistant.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.features.assistant.data.AssistantRepository
import com.mobile.shaya.features.assistant.data.dto.ChatEvent
import com.mobile.shaya.features.assistant.data.dto.ConversationDto
import com.mobile.shaya.features.assistant.domain.ChatMessage
import com.mobile.shaya.features.assistant.domain.ToolStep
import com.mobile.shaya.features.assistant.domain.mapHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ThreadState(
    val conversationId: Int? = null,
    val title: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val loading: Boolean = false,
    val streaming: Boolean = false,
    /** Hilo leído de la copia guardada (sin conexión) */
    val notice: String? = null,
)

/** ≈ `useChat`: conversaciones, hilo activo y el turno en curso. */
class AssistantViewModel(private val repository: AssistantRepository) : ViewModel() {

    private val listLoader = Loader(viewModelScope, repository.conversations)
    val conversations: StateFlow<DataState<List<ConversationDto>>> = listLoader.state

    private val _thread = MutableStateFlow(ThreadState())
    val thread = _thread.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    private var turn: Job? = null
    private var keySeq = 0
    private fun nextKey() = "t${++keySeq}"

    fun refresh() = listLoader.refresh()
    fun consumeMessage() = _message.update { null }

    fun newConversation() {
        turn?.cancel()
        _thread.value = ThreadState()
    }

    /** Abre una conversación: primero la copia guardada, luego la del servidor */
    fun select(conversation: ConversationDto) {
        turn?.cancel()
        _thread.value = ThreadState(conversation.id, conversation.title, loading = true)
        val query = repository.conversation(conversation.id)
        viewModelScope.launch {
            val result = query.refresh()
            val cached = query.data.first()?.data
            _thread.update { t ->
                if (t.conversationId != conversation.id) return@update t
                t.copy(
                    messages = cached?.let { mapHistory(it.messages) } ?: t.messages,
                    loading = false,
                    notice = (result as? ApiResult.Failure)?.let {
                        if (cached != null) "Sin conexión: conversación guardada"
                        else if (it.error.offline) "Sin conexión: esta conversación no está guardada en el celular"
                        else it.error.message
                    },
                )
            }
        }
    }

    fun delete(conversation: ConversationDto) = viewModelScope.launch {
        when (val r = repository.delete(conversation.id)) {
            is ApiResult.Success -> {
                if (_thread.value.conversationId == conversation.id) newConversation()
                listLoader.refresh()
            }
            is ApiResult.Failure -> _message.update { r.error.message }
        }
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _thread.value.streaming) return
        _thread.update {
            it.copy(
                streaming = true,
                notice = null,
                messages = it.messages + ChatMessage(nextKey(), fromUser = true, text = clean) +
                    ChatMessage(nextKey(), fromUser = false, text = "", streaming = true),
            )
        }
        turn = viewModelScope.launch {
            try {
                // Primera pregunta sin conversación: se crea aquí mismo
                val id = _thread.value.conversationId ?: when (val created = repository.create()) {
                    is ApiResult.Success -> created.data.id.also { id -> _thread.update { it.copy(conversationId = id) } }
                    is ApiResult.Failure -> return@launch patchLast { it.copy(streaming = false, error = created.error.message) }
                }
                repository.send(id, clean).collect { event ->
                    when (event) {
                        // El paso anterior termina cuando arranca el siguiente
                        is ChatEvent.Status -> patchLast { m -> m.finishSteps().let { it.copy(steps = it.steps + ToolStep(event.tool, event.label, false)) } }
                        is ChatEvent.TextDelta -> patchLast { it.finishSteps().copy(text = it.text + event.text) }
                        ChatEvent.Done -> patchLast { it.finishSteps().copy(streaming = false) }
                        is ChatEvent.Error -> patchLast { it.finishSteps().copy(streaming = false, error = event.detail) }
                    }
                }
                // El título lo genera el servicio en el primer turno; el hilo queda guardado para releerlo sin señal
                listLoader.refresh()
                repository.conversation(id).refresh()
            } catch (e: CancellationException) {
                patchLast { it.finishSteps().copy(streaming = false, stopped = true) }
                throw e
            } finally {
                _thread.update { it.copy(streaming = false) }
                turn = null
            }
        }
    }

    /** «Detener»: corta la conexión; el servidor guarda lo que alcanzó a responder */
    fun stop() {
        turn?.cancel()
    }

    private fun patchLast(transform: (ChatMessage) -> ChatMessage) = _thread.update { t ->
        val last = t.messages.lastOrNull() ?: return@update t
        t.copy(messages = t.messages.dropLast(1) + transform(last))
    }
}
