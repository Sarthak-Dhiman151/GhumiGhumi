// Validate native benchmark output and calculate post-first-token throughput.
package org.ghumighumi.benchmark

internal fun parseBenchmark(output: String, peakPssKb: Long): Result {
    val parts = output.split('\n', limit = 2)
    require(parts.size == 2 && parts[1].isNotBlank() && peakPssKb >= 0)
    val metrics = parts[0].split('\t')
    require(metrics.size == 3)
    val firstMs = metrics[0].toDouble()
    val decodeMs = metrics[1].toDouble()
    val tokens = metrics[2].toInt()
    require(firstMs.isFinite() && firstMs >= 0 && decodeMs.isFinite() && decodeMs > 0)
    require(tokens in 2..120)
    val speed = (tokens - 1) * 1000.0 / decodeMs
    require(speed.isFinite())
    return Result(Stage.COMPLETE, parts[1], firstMs, speed, tokens, peakPssKb)
}
