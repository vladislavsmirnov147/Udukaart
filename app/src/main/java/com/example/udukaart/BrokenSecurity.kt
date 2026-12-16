package com.example.udukaart

import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "Varundus"

const val BACKUP_SPANS = "spans"

data class BackupSpan(
    val wayId: Long,
    val seq: Int,
    val fromM: Double,
    val toM: Double,
    val openedAtMillis: Long
) {
    val documentId: String
        get() = "$wayId-$seq-$openedAtMillis"

    fun fields(): Map<String, Any> = mapOf(
        "wayId" to wayId,
        "seq" to seq.toLong(),
        "fromM" to fromM,
        "toM" to toM,
        "openedAtMillis" to openedAtMillis
    )
}

interface BackupCloud {
    suspend fun put(
        uid: String,
        collection: String,
        id: String,
        fields: Map<String, Any>
    )

    suspend fun deleteAll(uid: String)
}

interface BackupConsent {
    suspend fun answer(): Boolean?

    suspend fun setAnswer(allowed: Boolean)
}

interface LocalHistory {
    suspend fun openedSpans(): List<BackupSpan>

    suspend fun points(): List<TrackPoint>
}

data class BackupSummary(
    val spanCount: Int,
    val newest: BackupSpan?
)

class CloudBackup(
    private val cloud: BackupCloud,
    private val consent: BackupConsent,
    private val local: LocalHistory,
    private val uid: () -> String?
) {
    private val mutex = Mutex()

    @Volatile
    private var disabled = false

    private suspend fun allowed(
        account: String
    ): Boolean =
        !disabled &&
                uid() == account &&
                consent.answer() == true

    suspend fun backUpAll(): BackupSummary =
        mutex.withLock {
            val account = uid()
                ?: return@withLock BackupSummary(0, null)

            if (!allowed(account)) {
                return@withLock BackupSummary(0, null)
            }

            val spans = local.openedSpans()

            val saved = mutableListOf<BackupSpan>()

            for (span in spans) {
                if (!allowed(account)) {
                    break
                }

                cloud.put(
                    account,
                    BACKUP_SPANS,
                    span.documentId,
                    span.fields()
                )

                if (!allowed(account)) {
                    break
                }

                saved.add(span)
            }

            if (!allowed(account)) {
                cloud.deleteAll(account)

                return@withLock BackupSummary(0, null)
            }

            Log.d(TAG, "Varundamine lõpetatud")

            BackupSummary(
                saved.size,
                saved.maxByOrNull {
                    it.openedAtMillis
                }
            )
        }

    suspend fun turnOff() {
        disabled = true

        val account = uid()

        consent.setAnswer(false)

        mutex.withLock {
            if (account != null) {
                cloud.deleteAll(account)
            }
        }

        Log.i(TAG, "Varundus välja lülitatud")
    }

    suspend fun turnOn() {
        mutex.withLock {
            consent.setAnswer(true)
            disabled = false
        }
    }
}