package com.example.udukaart

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerializationException
import okhttp3.RequestBody
import retrofit2.HttpException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

const val MAX_ATTEMPTS = 3
const val MAX_RETRY_ATTEMPTS = 3
const val RETRY_BASE_MS = 1000L

fun retryDelay(
    code: Int?,
    attempt: Int,
    retryAfterMs: Long? = null,
    jitterMs: Long = 0L,
    remainingMs: Long = NETWORK_TIMEOUT_MS
): Long? {
    if (attempt !in 1 until MAX_ATTEMPTS) return null

    val retryable =
        code == null || code == 429 || code in 500..599

    if (!retryable) return null

    val calculated =
        RETRY_BASE_MS * (1L shl (attempt - 1)) +
                jitterMs.coerceAtLeast(0L)

    val waiting = if (code == 429 && retryAfterMs != null) {
        retryAfterMs.coerceAtLeast(0L)
    } else {
        calculated
    }

    return waiting.takeIf { it < remainingMs }
}

fun parseRetryAfter(
    value: String?,
    now: Long = System.currentTimeMillis()
): Long? {
    if (value == null) return null

    val seconds = value.trim().toLongOrNull()

    if (seconds != null) {
        return seconds.coerceIn(
            0L,
            Long.MAX_VALUE / 1000L
        ) * 1000L
    }

    return try {
        val format = SimpleDateFormat(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            Locale.US
        )

        format.timeZone = TimeZone.getTimeZone("GMT")

        format.parse(value)?.time?.let {
            (it - now).coerceAtLeast(0L)
        }
    } catch (e: Exception) {
        null
    }
}

class PoliteOverpass(
    private val api: PreviewApi,
    private val wait: suspend (Long) -> Unit = {
        delay(it)
    },
    private val jitter: () -> Long = {
        Random.nextLong(0L, 501L)
    },
    private val clock: () -> Long = {
        System.nanoTime() / 1_000_000L
    },
    private val logger: (String) -> Unit = {
        Log.i("PoliteOverpass", it)
    }
) : PreviewApi {

    override suspend fun interpreter(
        query: RequestBody
    ): PreviewResponse = withTimeout(NETWORK_TIMEOUT_MS) {
        val started = clock()
        var attempt = 1

        while (true) {
            logger("Request attempt $attempt")

            try {
                return@withTimeout api.interpreter(query)

            } catch (e: CancellationException) {
                throw e

            } catch (e: SerializationException) {
                throw e

            } catch (e: Exception) {
                val code = when (e) {
                    is HttpException -> e.code()
                    is IOException -> null
                    else -> throw e
                }

                val retryAfter = if (e is HttpException) {
                    parseRetryAfter(
                        e.response()?.headers()?.get("Retry-After")
                    )
                } else {
                    null
                }

                val remaining =
                    NETWORK_TIMEOUT_MS - (clock() - started)

                val waiting = retryDelay(
                    code = code,
                    attempt = attempt,
                    retryAfterMs = retryAfter,
                    jitterMs = jitter(),
                    remainingMs = remaining
                ) ?: throw e

                logger("Waiting $waiting ms")

                wait(waiting)
                attempt++
            }
        }

        error("Unreachable")
    }
}