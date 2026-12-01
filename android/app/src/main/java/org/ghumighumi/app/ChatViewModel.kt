package org.ghumighumi.app

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal data class ChatTurn(
    val id: Long, val question: String, val decision: ChatRouter.Decision, val flagged: Boolean = false,
    val modelName: String? = null, val generated: String = "", val stage: AlphaStage = AlphaStage.IDLE,
    val failure: AlphaFailure? = null,
)

/** Questions and answers stay in memory. Generated text is never treated as verified evidence. */
internal class ChatViewModel : ViewModel() {
    private val _turns = MutableStateFlow<List<ChatTurn>>(emptyList())
    val turns = _turns.asStateFlow()
    private var nextId = 0L
    private val voiceCallbacks = mutableMapOf<Long, (String?) -> Unit>()

    fun send(question: String) {
        val text = question.trim().take(2000)
        if (text.isEmpty()) return
        val turn = ChatTurn(nextId++, text, ChatRouter.decide(text))
        _turns.update { it + turn }
    }

    /** Only non-bypass questions reach the experimental service. */
    fun sendAlpha(question: String, model: CatalogModel, submit: (Long, String, String) -> Boolean,
                  onVoice: ((String?) -> Unit)? = null): Long? {
        val text = question.trim().take(2000)
        if (text.isEmpty() || ChatRouter.decide(text) != ChatRouter.Decision.NO_DATA) return null
        val id = nextId++
        val prompt = AlphaPrompt.build(text, _turns.value)
        _turns.update { it + ChatTurn(id, text, ChatRouter.Decision.NO_DATA, modelName = model.title, stage = AlphaStage.LOADING) }
        if (onVoice != null) voiceCallbacks[id] = onVoice
        if (!submit(id, model.id, prompt)) applyAlpha(AlphaResult(id, AlphaStage.FAILED))
        return id
    }
    fun applyAlpha(result: AlphaResult) {
        val turn = _turns.value.firstOrNull { it.id == result.id && it.modelName != null } ?: return
        if (turn.stage in listOf(AlphaStage.COMPLETE, AlphaStage.CANCELLED, AlphaStage.FAILED)) return
        if (result.stage == AlphaStage.IDLE) return
        _turns.update { rows -> rows.map { if (it.id == result.id) it.copy(stage = result.stage, generated = result.text, failure = result.failure) else it } }
        when (result.stage) {
            AlphaStage.COMPLETE -> voiceCallbacks.remove(result.id)?.invoke(result.text.takeIf { it.isNotBlank() })
            AlphaStage.CANCELLED, AlphaStage.FAILED -> voiceCallbacks.remove(result.id)?.invoke(null)
            else -> Unit
        }
    }
    fun abandonVoice(id: Long) { voiceCallbacks.remove(id) }
    fun connectionLost() {
        _turns.value.filter { it.modelName != null && it.stage in listOf(AlphaStage.LOADING, AlphaStage.GENERATING, AlphaStage.STOPPING) }
            .forEach { applyAlpha(AlphaResult(it.id, AlphaStage.CANCELLED, it.generated)) }
    }
    fun flag(id: Long, record: () -> Unit) {
        if (_turns.value.none { it.id == id && !it.flagged }) return
        _turns.update { turns -> turns.map { if (it.id == id) it.copy(flagged = true) else it } }
        record()
    }
}
