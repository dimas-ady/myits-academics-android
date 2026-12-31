package id.its.mia.feature.transcript

import androidx.work.ListenableWorker
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.network.SessionCoordinator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private class FakeTranscriptSyncer(
    private val block: suspend () -> Result<List<GradeChange>>,
) : TranscriptSyncer {
    override suspend fun syncAndDiff(): Result<List<GradeChange>> = block()
}

private class FakeGradeNotifier : GradeNotifier {
    val shownChanges = mutableListOf<List<GradeChange>>()
    override fun ensureChannel() = Unit
    override fun showGradeChanges(changes: List<GradeChange>) {
        shownChanges.add(changes)
    }
}

private class WorkerFakeSyncMetadataDao : SyncMetadataDao {
    private val map = MutableStateFlow<Map<String, SyncMetadataEntity>>(emptyMap())
    override fun observe(featureKey: String): Flow<SyncMetadataEntity?> = map.map { it[featureKey] }
    override suspend fun get(featureKey: String): SyncMetadataEntity? = map.value[featureKey]
    override suspend fun upsert(metadata: SyncMetadataEntity) {
        map.value = map.value + (metadata.featureKey to metadata)
    }
}

class GradeCheckWorkerTest {

    @Test
    fun execute_whenNewGradesFound_postsLocalNotificationAndReturnsSuccess() = runTest {
        val coordinator = SessionCoordinator().apply { markActive() }
        val notifier = FakeGradeNotifier()
        val syncDao = WorkerFakeSyncMetadataDao()
        val change = GradeChange(idMk = "MK1", idSmt = "20251", namaMk = "Algoritma", oldGrade = "B", newGrade = "A")

        val result = GradeCheckRunner.run(
            transcriptSyncer = FakeTranscriptSyncer { Result.success(listOf(change)) },
            sessionCoordinator = coordinator,
            syncMetadataDao = syncDao,
            notifier = notifier,
        )

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(1, notifier.shownChanges.size)
        assertEquals("A", notifier.shownChanges.single().single().newGrade)
    }

    @Test
    fun execute_whenSessionExpired_marksMetadataExpiredAndSendsZeroNotifications() = runTest {
        val coordinator = SessionCoordinator().apply { markActive() }
        val notifier = FakeGradeNotifier()
        val syncDao = WorkerFakeSyncMetadataDao()

        val result = GradeCheckRunner.run(
            transcriptSyncer = FakeTranscriptSyncer {
                coordinator.markExpired()
                Result.failure(IOException("401"))
            },
            sessionCoordinator = coordinator,
            syncMetadataDao = syncDao,
            notifier = notifier,
        )

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(notifier.shownChanges.isEmpty())
        assertEquals("EXPIRED", syncDao.get(TranscriptRepository.FEATURE_KEY)?.sessionStatus)
    }

    @Test
    fun execute_whenNetworkTransientError_returnsRetry() = runTest {
        val coordinator = SessionCoordinator().apply { markActive() }
        val notifier = FakeGradeNotifier()
        val syncDao = WorkerFakeSyncMetadataDao()

        val result = GradeCheckRunner.run(
            transcriptSyncer = FakeTranscriptSyncer { Result.failure(IOException("timeout")) },
            sessionCoordinator = coordinator,
            syncMetadataDao = syncDao,
            notifier = notifier,
        )

        assertEquals(ListenableWorker.Result.retry(), result)
        assertTrue(notifier.shownChanges.isEmpty())
    }
}
