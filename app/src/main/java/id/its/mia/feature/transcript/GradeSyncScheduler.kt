package id.its.mia.feature.transcript

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import id.its.mia.feature.auth.WorkCanceller
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GradeSyncScheduler @Inject constructor(
    private val workManager: WorkManager,
) : WorkCanceller {

    fun schedule(intervalMinutes: Long = DEFAULT_INTERVAL_MINUTES) {
        val safeMinutes = intervalMinutes.coerceAtLeast(MIN_INTERVAL_MINUTES)
        val request = PeriodicWorkRequestBuilder<GradeCheckWorker>(safeMinutes, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    override fun cancelAllBackgroundSync() {
        workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    companion object {
        const val UNIQUE_WORK_NAME = "mia_grade_check"
        const val MIN_INTERVAL_MINUTES = 15L
        const val DEFAULT_INTERVAL_MINUTES = 30L
    }
}

@Module
@InstallIn(SingletonComponent::class)
object WorkManagerModule {
    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager =
        WorkManager.getInstance(context)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TranscriptWorkModule {
    @Binds
    @Singleton
    abstract fun bindWorkCanceller(impl: GradeSyncScheduler): WorkCanceller

    @Binds
    @Singleton
    abstract fun bindGradeNotifier(impl: GradeNotificationHelper): GradeNotifier

    @Binds
    @Singleton
    abstract fun bindTranscriptSyncer(impl: TranscriptRepository): TranscriptSyncer
}
