package id.its.mia.feature.transcript

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.network.SessionCoordinator
import id.its.mia.core.network.SessionState

object GradeCheckRunner {
    suspend fun run(
        transcriptSyncer: TranscriptSyncer,
        sessionCoordinator: SessionCoordinator,
        syncMetadataDao: SyncMetadataDao,
        notifier: GradeNotifier,
    ): ListenableWorker.Result {
        val result = transcriptSyncer.syncAndDiff()
        if (sessionCoordinator.sessionState.value == SessionState.EXPIRED) {
            val prev = syncMetadataDao.get(TranscriptRepository.FEATURE_KEY)
            syncMetadataDao.upsert(
                SyncMetadataEntity(
                    featureKey = TranscriptRepository.FEATURE_KEY,
                    lastSyncedAt = prev?.lastSyncedAt ?: System.currentTimeMillis(),
                    sessionStatus = "EXPIRED",
                ),
            )
            return ListenableWorker.Result.success()
        }

        return result.fold(
            onSuccess = { changes ->
                if (changes.isNotEmpty()) {
                    notifier.showGradeChanges(changes)
                }
                ListenableWorker.Result.success()
            },
            onFailure = {
                ListenableWorker.Result.retry()
            },
        )
    }
}

@HiltWorker
class GradeCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val transcriptRepository: TranscriptRepository,
    private val sessionCoordinator: SessionCoordinator,
    private val syncMetadataDao: SyncMetadataDao,
    private val notificationHelper: GradeNotificationHelper,
) : CoroutineWorker(appContext, workerParams) {

    // OkHttp-only background worker: never instantiate WebView here.
    override suspend fun doWork(): Result = GradeCheckRunner.run(
        transcriptSyncer = transcriptRepository,
        sessionCoordinator = sessionCoordinator,
        syncMetadataDao = syncMetadataDao,
        notifier = notificationHelper,
    )
}
