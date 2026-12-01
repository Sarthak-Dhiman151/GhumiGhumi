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
            val model = ModelCatalog.find(inputData.getString(ModelCatalog.INPUT_ID))
            // Null supports removal work already queued by an older app version.
            val oldWork = inputData.getString(ModelCatalog.INPUT_ID) == null
            if (model == null && !oldWork) return@withLock Result.failure()
            val ok = ModelFiles.remove(File(applicationContext.filesDir, "models"), model?.config ?: ModelConfig.fromBuild(),
                InferencePolicy.TRAVEL_GENERATION_ENABLED)
            if (model != null && !ModelFiles.installed(File(applicationContext.filesDir, "models"), model.config).exists()) {
                ModelSelection.clearIfSelected(applicationContext, model.id)
            }
            if (ok) Result.success() else Result.failure()
        }
    }
}
