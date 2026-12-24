package com.anwaa.catchapp.ai

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.anwaa.catchapp.CatchApp
import java.util.concurrent.TimeUnit

/** On-device OCR. Runs even when the assistant is off. */
object OcrScheduler {
    private const val WORK_PREFIX = "catch_ocr_note_"
    private const val OCR_TAG = "catch_ocr"

    fun enqueue(context: Context, noteId: Long, replace: Boolean = false) {
        val appContext = context.applicationContext
        val request = OneTimeWorkRequestBuilder<OcrWorker>()
            .setInputData(workDataOf(OcrWorker.KEY_NOTE_ID to noteId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(OCR_TAG)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            WORK_PREFIX + noteId,
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun cancel(context: Context, noteId: Long) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_PREFIX + noteId)
        }
    }

    fun cancelAll(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelAllWorkByTag(OCR_TAG)
        }
    }
}

class OcrWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val noteId = inputData.getLong(KEY_NOTE_ID, -1L)
        if (noteId <= 0L) return Result.failure()
        runCatching { CatchApp.instance.repository.extractPhotoText(noteId) }
        return Result.success()
    }

    companion object {
        const val KEY_NOTE_ID = "note_id"
    }
}
