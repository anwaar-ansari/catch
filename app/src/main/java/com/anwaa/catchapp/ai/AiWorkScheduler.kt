package com.anwaa.catchapp.ai

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.anwaa.catchapp.CatchApp
import java.util.concurrent.TimeUnit

object AiWorkScheduler {
    private const val WORK_PREFIX = "catch_ai_note_"
    private const val AI_TAG = "catch_ai"

    fun cancel(context: Context, noteId: Long) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_PREFIX + noteId)
        }
    }

    fun cancelAll(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelAllWorkByTag(AI_TAG)
        }
    }

    /** KEEP is used for auto-processing; REPLACE is used when the user taps "Tidy with AI". */
    fun enqueue(context: Context, noteId: Long, replace: Boolean = false) {
        val appContext = context.applicationContext
        val request = OneTimeWorkRequestBuilder<AiWorker>()
            .setInputData(workDataOf(AiWorker.KEY_NOTE_ID to noteId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(AI_TAG)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            WORK_PREFIX + noteId,
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }
}

class AiWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val noteId = inputData.getLong(KEY_NOTE_ID, -1L)
        if (noteId <= 0L) return Result.failure()
        return runCatching {
            CatchApp.instance.repository.processNote(noteId)
            Result.success()
        }.getOrElse {
            Result.success()
        }
    }

    companion object {
        const val KEY_NOTE_ID = "note_id"
    }
}
