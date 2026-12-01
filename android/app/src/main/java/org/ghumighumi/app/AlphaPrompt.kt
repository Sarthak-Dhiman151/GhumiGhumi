package org.ghumighumi.app

/** Small bounded history; the native runtime applies the selected GGUF's chat template. */
internal object AlphaPrompt {
    fun build(question: String, history: List<ChatTurn>): String {
        val recent = history.filter { it.modelName != null && it.stage == AlphaStage.COMPLETE }
            .takeLast(2).joinToString("\n") {
                "Earlier question: ${it.question.take(240)}\nEarlier reply: ${it.generated.take(240)}"
            }
        return buildString {
            append("You are an experimental offline assistant. Answer briefly in the user's language. ")
            append("You have no verified local sources or current information; do not pretend otherwise.\n")
            if (recent.isNotEmpty()) append("Recent conversation:\n$recent\n")
            append("User question: ").append(question.take(2000))
        }
    }
}
