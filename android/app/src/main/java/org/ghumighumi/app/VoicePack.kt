package org.ghumighumi.app

import android.content.Context
import java.io.File

/** Pinned public Hindi model export and sherpa-converted Piper archive; no weights in APK. */
internal object VoicePack {
    const val WORK = "voice-pack-download"
    private const val REV = "a8ffc1367991f55519533c4f83f5bc383a7a35a4"
    data class Asset(val file: String, val url: String, val size: Long, val hash: String)
    val assets = listOf(
        Asset("asr.onnx", "https://huggingface.co/daxpatel235/sherpa-onnx-indicconformer-hi-ctc-int8/resolve/$REV/model.int8.onnx", 137507239L, "00da0b531b40ca5e85047d228be4737d3d2b2a7c3b02cb47b43c74a512a7db3e"),
        Asset("asr-tokens.txt", "https://huggingface.co/daxpatel235/sherpa-onnx-indicconformer-hi-ctc-int8/resolve/$REV/tokens.txt", 2700L, "152e58dc9469feb8f74fb006245616ad7cd91b3f7a5ace72ec53f970db10c981"),
        Asset("piper.tar.bz2", "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-hi_IN-pratham-medium.tar.bz2", 67238438L, "2084d321e1d2752f2b64ed3012ba27751df01a80da46f52920098cdcb7e35648"),
    )
    const val PIPER_ROOT = "vits-piper-hi_IN-pratham-medium"
    val totalBytes = assets.sumOf { it.size }
    fun dir(context: Context) = File(context.filesDir, "voice/indic-hi-piper-v1")
    fun ready(context: Context): Boolean {
        val dir = dir(context)
        return File(dir, "complete").isFile && File(dir, "asr.onnx").length() == assets[0].size &&
            File(dir, "asr-tokens.txt").length() == assets[1].size &&
            File(dir, "$PIPER_ROOT/hi_IN-pratham-medium.onnx").isFile &&
            File(dir, "$PIPER_ROOT/tokens.txt").isFile && File(dir, "$PIPER_ROOT/espeak-ng-data").isDirectory
    }
}
