package org.ghumighumi.app

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal data class ChatTurn(val id: Long, val question: String, val decision: ChatRouter.Decision, val flagged: Boolean = false)

/** Questions and answers remain in memory; feedback storage contains only a count. */
internal class ChatViewModel : ViewModel() {
    private val _turns = MutableStateFlow<List<ChatTurn>>(emptyList())
    val turns = _turns.asStateFlow()
    private var nextId = 0L

    fun send(question: String) {
        val text = question.trim()
        if (text.isEmpty()) return
        val turn = ChatTurn(nextId++, text, ChatRouter.decide(text))
        _turns.update { it + turn }
    }

    fun flag(id: Long, record: () -> Unit) {
        if (_turns.value.none { it.id == id && !it.flagged }) return
        _turns.update { turns -> turns.map { if (it.id == id) it.copy(flagged = true) else it } }
        record()
    }
}
