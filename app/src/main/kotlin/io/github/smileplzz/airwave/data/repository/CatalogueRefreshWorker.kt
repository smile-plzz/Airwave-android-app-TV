package io.github.smileplzz.airwave.data.repository

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import java.util.concurrent.TimeUnit

@HiltWorker
class CatalogueRefreshWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val catalogue: CatalogueRepository,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = when {
        catalogue.refresh() -> Result.success()
        runAttemptCount < MAX_RETRIES -> Result.retry()
        else -> Result.failure()
    }

    companion object {
        private const val NAME = "catalogue-refresh"
        private const val MAX_RETRIES = 3

        fun schedule(context: Context, enabled: Boolean) {
            val manager = WorkManager.getInstance(context)
            if (!enabled) {
                manager.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<CatalogueRefreshWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(24, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            manager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
