package org.ghumighumi.app

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Serialized against downloads. Future model-backed chat must add an unload lease before enabling deletion. */
class ModelRemovalWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        ModelFiles.mutex.withLock {
            val ok = ModelFiles.remove(File(applicationContext.filesDir, "models"), ModelConfig.fromBuild(),
                InferencePolicy.TRAVEL_GENERATION_ENABLED)
            if (ok) Result.success() else Result.failure()
        }
    }
}
