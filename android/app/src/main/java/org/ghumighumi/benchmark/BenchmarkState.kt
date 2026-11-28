// Hold benchmark state outside the UI so activity recreation does not restart it.
package org.ghumighumi.benchmark

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class Stage { IDLE, RUNNING, COMPLETE, ERROR }
internal data class Result(
    val stage: Stage = Stage.IDLE,
    val answer: String = "",
    val firstMs: Double = 0.0,
    val tokensPerSecond: Double = 0.0,
    val tokenCount: Int = 0,
    val peakPssKb: Long = 0,
)
internal object BenchmarkState {
    val state = MutableStateFlow(Result())
}
internal class BenchmarkViewModel : ViewModel() {
    val result = BenchmarkState.state.asStateFlow()
}
